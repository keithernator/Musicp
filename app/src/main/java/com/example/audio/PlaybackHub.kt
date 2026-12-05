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
import com.example.firebase.FirestoreSyncRepository
import com.example.lyrics.LyricsParser
import com.example.model.BeatFrame
import com.example.model.LyricLine
import com.example.model.PlayerConfig
import com.example.model.TrackItem
import com.example.service.LyriPulsePlaybackService
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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
    val isCloudSynced: Boolean = false,
    val cloudSyncError: String? = null,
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
  private var builtInDemos: List<TrackItem> = emptyList()
  @Volatile private var localLibraryReady = false

  private var activeSyncUserId: String? = null
  private var syncRepository: FirestoreSyncRepository? = null
  private var syncJob: Job? = null
  private var configPushJob: Job? = null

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
      builtInDemos = demos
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
      localLibraryReady = true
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

  fun bindUserSync(userId: String, repository: FirestoreSyncRepository) {
    if (!initialized || userId.isBlank()) return
    if (activeSyncUserId == userId && syncJob?.isActive == true) return
    unbindUserSync()

    activeSyncUserId = userId
    syncRepository = repository
    _uiState.update { it.copy(cloudSyncError = null) }

    syncJob =
        scope.launch {
          launch {
            repository
                .observeConfig(userId)
                .catch { error ->
                  val firestoreError =
                      generateSequence(error) { it.cause }
                          .filterIsInstance<FirebaseFirestoreException>()
                          .firstOrNull()
                  if (firestoreError == null && error is CancellationException) throw error
                  val rootError = firestoreError ?: error
                  _uiState.update {
                    it.copy(
                        isCloudSynced = false,
                        cloudSyncError = rootError.message ?: "Failed to sync studio settings",
                    )
                  }
                }
                .collect { remoteConfig ->
                  if (remoteConfig == null) {
                    repository.saveConfig(userId, _uiState.value.config).onFailure { err ->
                      _uiState.update {
                        it.copy(cloudSyncError = err.localizedMessage ?: "Cloud config upload failed")
                      }
                    }
                  } else {
                    val domain = remoteConfig.toDomain()
                    val canOverlay = Settings.canDrawOverlays(appContext)
                    val merged = domain.copy(overlayEnabled = domain.overlayEnabled && canOverlay)
                    _uiState.update {
                      it.copy(config = merged, isCloudSynced = true, cloudSyncError = null)
                    }
                    playerController.setLooping(merged.loopTrack)
                    configRepo.saveConfig(merged)
                    syncServiceState()
                  }
                }
          }

          launch {
            repository
                .observeTracks(userId)
                .catch { error ->
                  val firestoreError =
                      generateSequence(error) { it.cause }
                          .filterIsInstance<FirebaseFirestoreException>()
                          .firstOrNull()
                  if (firestoreError == null && error is CancellationException) throw error
                  val rootError = firestoreError ?: error
                  _uiState.update {
                    it.copy(
                        isCloudSynced = false,
                        cloudSyncError = rootError.message ?: "Failed to sync track library",
                    )
                  }
                }
                .collect { remoteRecords ->
                  while (!localLibraryReady) {
                    delay(50L)
                  }
                  applyRemoteTracksSnapshot(remoteRecords)
                  _uiState.update { it.copy(isCloudSynced = true, cloudSyncError = null) }
                }
          }
        }
  }

  private suspend fun applyRemoteTracksSnapshot(
      remoteRecords: List<com.example.firebase.UserTrackRecord>,
  ) {
    val currentState = _uiState.value
    val activeTrackId = currentState.currentTrack?.id

    val remoteBuiltInMap =
        remoteRecords.filter { it.builtInOverride }.associateBy { it.id }
    val remoteCustomMap =
        remoteRecords.filter { !it.builtInOverride }.associateBy { it.id }

    val baseDemos =
        builtInDemos.ifEmpty { currentState.tracks.filter { it.isBuiltIn } }
    val mergedDemos =
        baseDemos.map { demo ->
          val override = remoteBuiltInMap[demo.id]
          if (override != null) {
            val safeBpm = override.bpm.toInt().coerceIn(40, 220)
            demo.copy(
                bpm = safeBpm,
                rawLyricsText = override.rawLyricsText,
                lyrics = LyricsParser.parse(override.rawLyricsText, demo.durationMs),
            )
          } else {
            demo
          }
        }

    val existingLocalCustom = currentState.tracks.filter { !it.isBuiltIn }
    val mergedCustom = mutableListOf<TrackItem>()
    val seenIds = mutableSetOf<String>()

    // Preserve local device audio URIs/art while applying remote lyrics/BPM edits
    for (local in existingLocalCustom) {
      seenIds += local.id
      val remote = remoteCustomMap[local.id]
      if (remote != null) {
        val safeDuration = if (local.durationMs > 0L) local.durationMs else remote.durationMs
        val safeBpm = remote.bpm.toInt().coerceIn(40, 220)
        mergedCustom +=
            local.copy(
                title = remote.title.ifBlank { local.title },
                artist = remote.artist.ifBlank { local.artist },
                album = remote.album.ifBlank { local.album },
                bpm = safeBpm,
                rawLyricsText = remote.rawLyricsText,
                lyrics = LyricsParser.parse(remote.rawLyricsText, safeDuration),
            )
      } else {
        mergedCustom += local
      }
    }

    // Add cloud-only tracks (such as stream URLs synced from other sessions/devices)
    for (remote in remoteRecords) {
      if (!remote.builtInOverride && remote.id !in seenIds) {
        seenIds += remote.id
        mergedCustom += remote.toDomain()
      }
    }

    val mergedAll = mergedCustom + mergedDemos
    val resolvedIndex =
        activeTrackId
            ?.let { id -> mergedAll.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            ?: 0

    _uiState.update { it.copy(tracks = mergedAll, currentTrackIndex = resolvedIndex) }
    configRepo.saveCustomTracks(mergedAll)
    remoteBuiltInMap.values.forEach { override ->
      configRepo.saveBuiltInLyricsOverride(
          override.id,
          override.rawLyricsText,
          override.bpm.toInt().coerceIn(40, 220),
      )
    }
  }

  fun unbindUserSync() {
    syncJob?.cancel()
    syncJob = null
    configPushJob?.cancel()
    configPushJob = null
    activeSyncUserId = null
    syncRepository = null
    _uiState.update { it.copy(isCloudSynced = false, cloudSyncError = null) }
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

      val uid = activeSyncUserId
      val repo = syncRepository
      if (uid != null && repo != null) {
        imported.forEach { track ->
          repo.upsertTrack(uid, track, builtInOverride = false).onFailure { err ->
            _uiState.update {
              it.copy(cloudSyncError = err.localizedMessage ?: "Cloud track sync failed")
            }
          }
        }
      }
    }
  }

  fun addStreamUrl(title: String, artist: String, url: String, bpm: Int, rawLyrics: String) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return
    val cleanTitle =
        title.trim().ifEmpty {
          cleanUrl.substringAfterLast('/').substringBefore('?').ifEmpty { "Audio Stream" }
        }.take(200)
    val cleanArtist = artist.trim().ifEmpty { "Network Stream" }.take(200)
    val safeBpm = bpm.coerceIn(40, 220)
    val parsedLyrics = LyricsParser.parse(rawLyrics, 180_000L)
    val newTrack =
        TrackItem(
            id = "stream_${UUID.randomUUID()}",
            title = cleanTitle,
            artist = cleanArtist,
            album = "Stream Source",
            uriString = cleanUrl.take(2000),
            durationMs = 0L,
            bpm = safeBpm,
            rawLyricsText = rawLyrics.take(50_000),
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

      val uid = activeSyncUserId
      val repo = syncRepository
      if (uid != null && repo != null) {
        repo.upsertTrack(uid, newTrack, builtInOverride = false).onFailure { err ->
          _uiState.update {
            it.copy(cloudSyncError = err.localizedMessage ?: "Failed to sync stream track")
          }
        }
      }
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

      val uid = activeSyncUserId
      val repo = syncRepository
      if (uid != null && repo != null) {
        repo.deleteTrack(uid, trackId).onFailure { err ->
          _uiState.update {
            it.copy(cloudSyncError = err.localizedMessage ?: "Failed to delete cloud track")
          }
        }
      }
    }
  }

  fun updateTrackLyricsAndBpm(trackId: String, rawLyrics: String, bpm: Int) {
    scope.launch {
      val safeBpm = bpm.coerceIn(40, 220)
      val boundedLyrics = rawLyrics.take(50_000)
      val updated =
          _uiState.value.tracks.map { track ->
            if (track.id == trackId) {
              val dur =
                  if (track.durationMs > 0L) track.durationMs
                  else _uiState.value.playback.durationMs
              track.copy(
                  bpm = safeBpm,
                  rawLyricsText = boundedLyrics,
                  lyrics = LyricsParser.parse(boundedLyrics, dur),
              )
            } else {
              track
            }
          }
      _uiState.update { it.copy(tracks = updated, statusToast = "Lyrics & tempo updated") }
      val target = updated.firstOrNull { it.id == trackId }
      if (target != null) {
        if (target.isBuiltIn) {
          configRepo.saveBuiltInLyricsOverride(trackId, boundedLyrics, safeBpm)
        } else {
          configRepo.saveCustomTracks(updated)
        }
        val uid = activeSyncUserId
        val repo = syncRepository
        if (uid != null && repo != null) {
          repo.updateTrackLyricsAndBpm(uid, target, boundedLyrics, safeBpm).onFailure { err ->
            _uiState.update {
              it.copy(cloudSyncError = err.localizedMessage ?: "Failed to sync lyrics")
            }
          }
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

    val uid = activeSyncUserId
    val repo = syncRepository
    if (uid != null && repo != null) {
      configPushJob?.cancel()
      configPushJob =
          scope.launch {
            delay(450L)
            repo.saveConfig(uid, next)
                .onSuccess {
                  _uiState.update { it.copy(isCloudSynced = true, cloudSyncError = null) }
                }
                .onFailure { err ->
                  _uiState.update {
                    it.copy(cloudSyncError = err.localizedMessage ?: "Failed to save cloud settings")
                  }
                }
          }
    }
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

  fun clearCloudSyncError() {
    _uiState.update { it.copy(cloudSyncError = null) }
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
