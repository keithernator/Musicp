package com.example.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.ConfigRepository
import com.example.lyrics.LyricsParser
import com.example.model.BeatFrame
import com.example.model.LyricLine
import com.example.model.PlayerConfig
import com.example.model.TrackItem
import com.example.service.LyriPulsePlaybackService
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LyriPulseUiState(
    val tracks: List<TrackItem> = emptyList(),
    val currentTrackIndex: Int = 0,
    val config: PlayerConfig = PlayerConfig(),
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val beatFrame: BeatFrame = BeatFrame(),
    val hasRecordAudioPermission: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val statusToast: String? = null,
) {
  val currentTrack: TrackItem?
    get() = tracks.getOrNull(currentTrackIndex)
}

object PlaybackHub {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile private var initialized = false
  private lateinit var appContext: Context
  private lateinit var configRepo: ConfigRepository
  private lateinit var playerController: MusicPlayerController
  private val beatSyncEngine = BeatSyncEngine()

  private val _uiState = MutableStateFlow(LyriPulseUiState())
  val uiState: StateFlow<LyriPulseUiState> = _uiState.asStateFlow()

  private var lastHandledEndedTick = 0

  fun ensureInitialized(context: Context) {
    if (initialized) return
    synchronized(this) {
      if (initialized) return
      appContext = context.applicationContext
      configRepo = ConfigRepository(appContext)
      playerController = MusicPlayerController(appContext)
      initialized = true
      startLoops()
    }
  }

  private fun startLoops() {
    refreshSystemPermissions()

    scope.launch {
      configRepo.configFlow.collect { savedConfig ->
        _uiState.update { it.copy(config = savedConfig) }
        playerController.setLooping(savedConfig.loopTrack)
        syncServiceState()
      }
    }

    scope.launch {
      val demos =
          withContext(Dispatchers.IO) { ProceduralSynthAudioGenerator.ensureDemoTracks(appContext) }
      val overrides = configRepo.loadBuiltInLyricsOverrides()
      val mergedDemos =
          demos.map { demo ->
            val override = overrides[demo.id]
            if (override != null) {
              val (rawLyrics, bpm) = override
              demo.copy(
                  bpm = bpm,
                  rawLyricsText = rawLyrics,
                  lyrics = LyricsParser.parse(rawLyrics, demo.durationMs),
              )
            } else {
              demo
            }
          }
      val customTracks = configRepo.loadCustomTracks()
      val allTracks = customTracks + mergedDemos
      _uiState.update { it.copy(tracks = allTracks, currentTrackIndex = 0) }
      allTracks.firstOrNull()?.let { first -> playerController.loadTrack(first, autoPlay = false) }
    }

    scope.launch {
      playerController.snapshot.collect { snap ->
        _uiState.update { state ->
          val updatedTracks =
              if (snap.durationMs > 0L &&
                  state.currentTrack != null &&
                  state.currentTrack!!.durationMs <= 0L
              ) {
                state.tracks.mapIndexed { idx, t ->
                  if (idx == state.currentTrackIndex) {
                    val reparsed =
                        if (t.rawLyricsText.isNotBlank()) {
                          LyricsParser.parse(t.rawLyricsText, snap.durationMs)
                        } else {
                          t.lyrics
                        }
                    t.copy(durationMs = snap.durationMs, lyrics = reparsed)
                  } else {
                    t
                  }
                }
              } else {
                state.tracks
              }
          state.copy(tracks = updatedTracks, playback = snap)
        }

        if (snap.endedTick > lastHandledEndedTick) {
          lastHandledEndedTick = snap.endedTick
          if (!_uiState.value.config.loopTrack) {
            nextTrack(autoPlay = true)
          }
        }

        if (snap.audioSessionId > 0) {
          beatSyncEngine.attachSession(snap.audioSessionId, _uiState.value.hasRecordAudioPermission)
        }
      }
    }

    scope.launch {
      beatSyncEngine.beatFrame.collect { frame -> _uiState.update { it.copy(beatFrame = frame) } }
    }

    scope.launch {
      while (isActive) {
        playerController.pollPosition()
        val state = _uiState.value
        val track = state.currentTrack
        beatSyncEngine.stepFrame(
            isPlaying = state.playback.isPlaying,
            positionMs = state.playback.positionMs,
            trackBpm = track?.bpm ?: 120,
            manualBpmOverride = state.config.manualBpmOverride,
            beatBand = state.config.beatBand,
            sensitivity = state.config.beatSensitivity,
        )
        delay(16L)
      }
    }
  }

  fun refreshSystemPermissions() {
    if (!initialized) return
    val hasRecord =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    val canOverlay = Settings.canDrawOverlays(appContext)
    _uiState.update {
      it.copy(hasRecordAudioPermission = hasRecord, canDrawOverlays = canOverlay)
    }
    val sessionId = _uiState.value.playback.audioSessionId
    if (sessionId > 0) {
      beatSyncEngine.attachSession(sessionId, hasRecord)
    }
    syncServiceState()
  }

  fun updateRecordAudioPermission(granted: Boolean) {
    _uiState.update { it.copy(hasRecordAudioPermission = granted) }
    val sessionId = _uiState.value.playback.audioSessionId
    if (sessionId > 0) {
      beatSyncEngine.attachSession(sessionId, granted)
    }
  }

  fun togglePlayPause() {
    playerController.togglePlayPause()
    syncServiceState(forceStart = playerController.snapshot.value.isPlaying)
  }

  fun seekTo(positionMs: Long) {
    playerController.seekTo(positionMs)
  }

  fun selectTrack(index: Int, autoPlay: Boolean = true) {
    val tracks = _uiState.value.tracks
    if (index !in tracks.indices) return
    _uiState.update { it.copy(currentTrackIndex = index) }
    playerController.loadTrack(tracks[index], autoPlay = autoPlay)
    if (autoPlay) syncServiceState(forceStart = true)
  }

  fun nextTrack(autoPlay: Boolean = true) {
    val tracks = _uiState.value.tracks
    if (tracks.isEmpty()) return
    val next = (_uiState.value.currentTrackIndex + 1) % tracks.size
    selectTrack(next, autoPlay)
  }

  fun previousTrack(autoPlay: Boolean = true) {
    val tracks = _uiState.value.tracks
    if (tracks.isEmpty()) return
    if (_uiState.value.playback.positionMs > 3000L) {
      seekTo(0L)
      return
    }
    val prev =
        if (_uiState.value.currentTrackIndex - 1 < 0) tracks.lastIndex
        else _uiState.value.currentTrackIndex - 1
    selectTrack(prev, autoPlay)
  }

  fun importAudioUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    scope.launch {
      val imported = mutableListOf<TrackItem>()
      for (uri in uris) {
        try {
          appContext.contentResolver.takePersistableUriPermission(
              uri,
              Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: SecurityException) {
        }
        imported += playerController.extractTrackFromUri(uri)
      }
      if (imported.isEmpty()) return@launch
      val updated = imported + _uiState.value.tracks
      val toastMsg =
          if (imported.size == 1) "Added \"${imported.first().title}\""
          else "Added ${imported.size} audio files"
      _uiState.update {
        it.copy(
            tracks = updated,
            currentTrackIndex = 0,
            statusToast = toastMsg,
        )
      }
      configRepo.saveCustomTracks(updated)
      playerController.loadTrack(imported.first(), autoPlay = true)
      syncServiceState(forceStart = true)
    }
  }

  fun addStreamUrl(title: String, artist: String, url: String, bpm: Int, rawLyrics: String) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return
    val cleanTitle =
        title.trim().ifEmpty {
          cleanUrl.substringAfterLast('/').substringBefore('?').ifEmpty { "Audio Stream" }
        }
    val cleanArtist = artist.trim().ifEmpty { "Network Stream" }
    val safeBpm = bpm.coerceIn(40, 220)
    val parsedLyrics = LyricsParser.parse(rawLyrics, 180_000L)
    val newTrack =
        TrackItem(
            id = "stream_${UUID.randomUUID()}",
            title = cleanTitle,
            artist = cleanArtist,
            album = "Stream Source",
            uriString = cleanUrl,
            durationMs = 0L,
            bpm = safeBpm,
            rawLyricsText = rawLyrics,
            lyrics = parsedLyrics,
            isBuiltIn = false,
            sourceLabel = "Stream URL",
        )
    scope.launch {
      val updated = listOf(newTrack) + _uiState.value.tracks
      _uiState.update {
        it.copy(
            tracks = updated,
            currentTrackIndex = 0,
            statusToast = "Streaming \"$cleanTitle\"",
        )
      }
      configRepo.saveCustomTracks(updated)
      playerController.loadTrack(newTrack, autoPlay = true)
      syncServiceState(forceStart = true)
    }
  }

  fun removeCustomTrack(trackId: String) {
    scope.launch {
      val currentList = _uiState.value.tracks
      val removedIdx = currentList.indexOfFirst { it.id == trackId }
      if (removedIdx < 0 || currentList[removedIdx].isBuiltIn) return@launch
      val removedTrack = currentList[removedIdx]
      removedTrack.artCachePath?.let { path ->
        withContext(Dispatchers.IO) {
          try {
            File(path).delete()
          } catch (_: Throwable) {
          }
        }
      }
      val updated = currentList.filterNot { it.id == trackId }
      val prevIndex = _uiState.value.currentTrackIndex
      val newIndex =
          when {
            updated.isEmpty() -> 0
            prevIndex == removedIdx -> 0
            prevIndex > removedIdx -> prevIndex - 1
            else -> prevIndex
          }
      _uiState.update { it.copy(tracks = updated, currentTrackIndex = newIndex) }
      configRepo.saveCustomTracks(updated)
      if (updated.isEmpty()) {
        playerController.stopAndClear()
      } else if (prevIndex == removedIdx) {
        updated.getOrNull(newIndex)?.let { playerController.loadTrack(it, autoPlay = false) }
      }
    }
  }

  fun updateTrackLyricsAndBpm(trackId: String, rawLyrics: String, bpm: Int) {
    scope.launch {
      val safeBpm = bpm.coerceIn(40, 220)
      val updated =
          _uiState.value.tracks.map { track ->
            if (track.id == trackId) {
              val dur =
                  if (track.durationMs > 0L) track.durationMs
                  else _uiState.value.playback.durationMs
              track.copy(
                  bpm = safeBpm,
                  rawLyricsText = rawLyrics,
                  lyrics = LyricsParser.parse(rawLyrics, dur),
              )
            } else {
              track
            }
          }
      _uiState.update { it.copy(tracks = updated, statusToast = "Lyrics & tempo updated") }
      val target = updated.firstOrNull { it.id == trackId }
      if (target != null) {
        if (target.isBuiltIn) {
          configRepo.saveBuiltInLyricsOverride(trackId, rawLyrics, safeBpm)
        } else {
          configRepo.saveCustomTracks(updated)
        }
      }
    }
  }

  fun applyTappedSyncedLyrics(trackId: String, lines: List<LyricLine>, bpm: Int) {
    val lrc = LyricsParser.toLrcString(lines)
    updateTrackLyricsAndBpm(trackId, lrc, bpm)
  }

  fun importLyricsFile(uri: Uri, targetTrackId: String) {
    scope.launch {
      val text =
          withContext(Dispatchers.IO) {
            try {
              appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (_: Throwable) {
              null
            }
          }
      if (text.isNullOrBlank()) {
        _uiState.update { it.copy(statusToast = "Could not read lyrics file") }
        return@launch
      }
      val track = _uiState.value.tracks.firstOrNull { it.id == targetTrackId } ?: return@launch
      updateTrackLyricsAndBpm(targetTrackId, text, track.bpm)
    }
  }

  fun updateConfig(transform: (PlayerConfig) -> PlayerConfig) {
    val next = transform(_uiState.value.config)
    _uiState.update { it.copy(config = next) }
    playerController.setLooping(next.loopTrack)
    scope.launch { configRepo.saveConfig(next) }
    syncServiceState(forceStart = next.overlayEnabled)
  }

  fun setOverlayEnabled(enabled: Boolean) {
    val canDraw = Settings.canDrawOverlays(appContext)
    _uiState.update { it.copy(canDrawOverlays = canDraw) }
    if (enabled && !canDraw) {
      _uiState.update { it.copy(statusToast = "Allow Display Over Other Apps first") }
      return
    }
    updateConfig { it.copy(overlayEnabled = enabled) }
    if (enabled) {
      _uiState.update {
        it.copy(statusToast = "Universal top-banner lyrics active over all apps")
      }
    }
  }

  fun showToast(msg: String) {
    _uiState.update { it.copy(statusToast = msg) }
  }

  fun clearToast() {
    _uiState.update { it.copy(statusToast = null) }
  }

  fun clearPlaybackError() {
    playerController.clearError()
  }

  fun syncServiceState(forceStart: Boolean = false) {
    if (!initialized) return
    val state = _uiState.value
    val shouldRun =
        forceStart ||
            state.playback.isPlaying ||
            (state.config.overlayEnabled && state.canDrawOverlays)
    try {
      val intent = Intent(appContext, LyriPulsePlaybackService::class.java)
      if (shouldRun) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          ContextCompat.startForegroundService(appContext, intent)
        } else {
          appContext.startService(intent)
        }
      }
    } catch (_: Throwable) {
    }
  }
}
