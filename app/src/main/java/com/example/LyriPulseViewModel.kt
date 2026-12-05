package com.example

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.example.audio.LyriPulseUiState
import com.example.audio.PlaybackHub
import com.example.model.LyricLine
import com.example.model.PlayerConfig
import kotlinx.coroutines.flow.StateFlow

class LyriPulseViewModel(application: Application) : AndroidViewModel(application) {

  init {
    PlaybackHub.ensureInitialized(application.applicationContext)
  }

  val uiState: StateFlow<LyriPulseUiState> = PlaybackHub.uiState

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
}
