package com.example

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LyriPulseUiState
import com.example.audio.PlaybackHub
import com.example.firebase.AiFxPresetResult
import com.example.firebase.AiTaskState
import com.example.firebase.FirestoreSyncRepository
import com.example.firebase.GeminiLyricAssistant
import com.example.model.LyricLine
import com.example.model.PlayerConfig
import com.example.model.TrackItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LyriPulseViewModel(
    private val currentUserId: String,
    private val syncRepository: FirestoreSyncRepository,
    private val aiAssistant: GeminiLyricAssistant = GeminiLyricAssistant(),
) : ViewModel() {

  init {
    PlaybackHub.bindUserSync(currentUserId, syncRepository)
  }

  val uiState: StateFlow<LyriPulseUiState> = PlaybackHub.uiState

  private val _aiLyricsState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
  val aiLyricsState: StateFlow<AiTaskState<String>> = _aiLyricsState.asStateFlow()

  private val _aiFxState = MutableStateFlow<AiTaskState<AiFxPresetResult>>(AiTaskState.Idle)
  val aiFxState: StateFlow<AiTaskState<AiFxPresetResult>> = _aiFxState.asStateFlow()

  private var aiLyricsJob: Job? = null
  private var aiFxJob: Job? = null

  fun generateAiLyrics(
      track: TrackItem,
      durationMs: Long,
      promptNote: String,
      translateMode: Boolean,
  ) {
    aiLyricsJob?.cancel()
    aiLyricsJob =
        viewModelScope.launch {
          aiAssistant
              .streamGeneratedLrcLyrics(track, durationMs, promptNote, translateMode)
              .collect { state -> _aiLyricsState.value = state }
        }
  }

  fun resetAiLyricsState() {
    aiLyricsJob?.cancel()
    _aiLyricsState.value = AiTaskState.Idle
  }

  fun applyAiFxPreset(track: TrackItem?, effectiveBpm: Int, vibePrompt: String) {
    aiFxJob?.cancel()
    aiFxJob =
        viewModelScope.launch {
          _aiFxState.value = AiTaskState.Loading
          val result =
              aiAssistant.recommendFxPreset(
                  track = track,
                  effectiveBpm = effectiveBpm,
                  currentConfig = uiState.value.config,
                  vibePrompt = vibePrompt,
              )
          if (result is AiTaskState.Success) {
            updateConfig { result.data.updatedConfig }
          }
          _aiFxState.value = result
        }
  }

  fun resetAiFxState() {
    aiFxJob?.cancel()
    _aiFxState.value = AiTaskState.Idle
  }

  fun prepareSignOut() {
    aiLyricsJob?.cancel()
    aiFxJob?.cancel()
    PlaybackHub.unbindUserSync()
  }

  override fun onCleared() {
    super.onCleared()
    aiLyricsJob?.cancel()
    aiFxJob?.cancel()
    PlaybackHub.unbindUserSync()
  }

  fun refreshSystemPermissions() = PlaybackHub.refreshSystemPermissions()

  fun updateRecordAudioPermission(granted: Boolean) =
      PlaybackHub.updateRecordAudioPermission(granted)

  fun togglePlayPause() = PlaybackHub.togglePlayPause()

  fun seekTo(positionMs: Long) = PlaybackHub.seekTo(positionMs)

  fun selectTrack(index: Int, autoPlay: Boolean = true) = PlaybackHub.selectTrack(index, autoPlay)

  fun nextTrack(autoPlay: Boolean = true) = PlaybackHub.nextTrack(autoPlay)

  fun previousTrack(autoPlay: Boolean = true) = PlaybackHub.previousTrack(autoPlay)

  fun importAudioUris(uris: List<Uri>) = PlaybackHub.importAudioUris(uris)

  fun addStreamUrl(title: String, artist: String, url: String, bpm: Int, rawLyrics: String) =
      PlaybackHub.addStreamUrl(title, artist, url, bpm, rawLyrics)

  fun removeCustomTrack(trackId: String) = PlaybackHub.removeCustomTrack(trackId)

  fun updateTrackLyricsAndBpm(trackId: String, rawLyrics: String, bpm: Int) =
      PlaybackHub.updateTrackLyricsAndBpm(trackId, rawLyrics, bpm)

  fun applyTappedSyncedLyrics(trackId: String, lines: List<LyricLine>, bpm: Int) =
      PlaybackHub.applyTappedSyncedLyrics(trackId, lines, bpm)

  fun importLyricsFile(uri: Uri, targetTrackId: String) =
      PlaybackHub.importLyricsFile(uri, targetTrackId)

  fun updateConfig(transform: (PlayerConfig) -> PlayerConfig) = PlaybackHub.updateConfig(transform)

  fun setOverlayEnabled(enabled: Boolean) = PlaybackHub.setOverlayEnabled(enabled)

  fun showToast(msg: String) = PlaybackHub.showToast(msg)

  fun clearToast() = PlaybackHub.clearToast()

  fun clearPlaybackError() = PlaybackHub.clearPlaybackError()

  fun clearCloudSyncError() = PlaybackHub.clearCloudSyncError()
}
