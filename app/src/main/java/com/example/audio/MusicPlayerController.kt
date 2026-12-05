package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.model.TrackItem
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val audioSessionId: Int = 0,
    val errorMessage: String? = null,
    val endedTick: Int = 0,
)

class MusicPlayerController(private val context: Context) {

  private val player: ExoPlayer =
      ExoPlayer.Builder(context)
          .setAudioAttributes(
              AudioAttributes.Builder()
                  .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                  .setUsage(C.USAGE_MEDIA)
                  .build(),
              true,
          )
          .setHandleAudioBecomingNoisy(true)
          .build()

  private val _snapshot = MutableStateFlow(PlaybackSnapshot())
  val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

  private val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          refreshSnapshot()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED) {
            _snapshot.value =
                _snapshot.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    endedTick = _snapshot.value.endedTick + 1,
                )
          } else {
            refreshSnapshot()
          }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
          refreshSnapshot()
        }

        override fun onPlayerError(error: PlaybackException) {
          _snapshot.value =
              _snapshot.value.copy(
                  isPlaying = false,
                  isBuffering = false,
                  errorMessage = error.localizedMessage ?: "Unable to play this audio source.",
              )
        }
      }

  init {
    player.addListener(listener)
  }

  fun setLooping(loop: Boolean) {
    player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
  }

  fun loadTrack(track: TrackItem, autoPlay: Boolean) {
    _snapshot.value = _snapshot.value.copy(errorMessage = null, positionMs = 0L)
    val mediaItem = MediaItem.fromUri(Uri.parse(track.uriString))
    player.setMediaItem(mediaItem)
    player.prepare()
    player.playWhenReady = autoPlay
    refreshSnapshot()
  }

  fun stopAndClear() {
    player.stop()
    player.clearMediaItems()
    _snapshot.value = PlaybackSnapshot()
  }

  fun togglePlayPause() {
    if (player.playbackState == Player.STATE_ENDED) {
      player.seekTo(0L)
      player.play()
    } else if (player.isPlaying) {
      player.pause()
    } else {
      player.play()
    }
    refreshSnapshot()
  }

  fun seekTo(positionMs: Long) {
    val safePos = positionMs.coerceAtLeast(0L)
    player.seekTo(safePos)
    refreshSnapshot()
  }

  fun pollPosition() {
    val cur = player.currentPosition.coerceAtLeast(0L)
    val dur = player.duration.takeIf { it > 0L } ?: _snapshot.value.durationMs
    val sessionId = player.audioSessionId
    val prev = _snapshot.value
    if (prev.positionMs != cur || prev.durationMs != dur || prev.audioSessionId != sessionId) {
      _snapshot.value =
          prev.copy(
              isPlaying = player.isPlaying,
              isBuffering = player.playbackState == Player.STATE_BUFFERING,
              positionMs = cur,
              durationMs = dur,
              audioSessionId = sessionId,
          )
    }
  }

  private fun refreshSnapshot() {
    val dur = player.duration.takeIf { it > 0L } ?: _snapshot.value.durationMs
    _snapshot.value =
        _snapshot.value.copy(
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            audioSessionId = player.audioSessionId,
        )
  }

  suspend fun extractTrackFromUri(uri: Uri): TrackItem =
      withContext(Dispatchers.IO) {
        val trackId = "local_${UUID.randomUUID()}"
        val displayName = resolveDisplayName(uri) ?: "Audio Track"
        val baseTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
        var title = baseTitle
        var artist = "Local Audio"
        var album = "Device Library"
        var durationMs = 0L
        var artCachePath: String? = null

        val retriever = MediaMetadataRetriever()
        try {
          retriever.setDataSource(context, uri)
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
              ?.takeIf { it.isNotBlank() }
              ?.let { title = it.trim() }
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
              ?.takeIf { it.isNotBlank() }
              ?.let { artist = it.trim() }
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
              ?.takeIf { it.isNotBlank() }
              ?.let { album = it.trim() }
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
              ?.toLongOrNull()
              ?.let { durationMs = it }
          retriever.embeddedPicture?.let { rawBytes ->
            artCachePath = cacheDownsampledArt(trackId, rawBytes)
          }
        } catch (_: Throwable) {
        } finally {
          try {
            retriever.release()
          } catch (_: Throwable) {
          }
        }

        TrackItem(
            id = trackId,
            title = title,
            artist = artist,
            album = album,
            uriString = uri.toString(),
            durationMs = durationMs,
            bpm = 120,
            artCachePath = artCachePath,
            sourceLabel = "Device File",
        )
      }

  private fun cacheDownsampledArt(trackId: String, bytes: ByteArray): String? {
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      var sampleSize = 1
      val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxDim / sampleSize > 256) {
        sampleSize *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
      val dir = File(context.filesDir, "art_cache").apply { mkdirs() }
      val outFile = File(dir, "$trackId.jpg")
      FileOutputStream(outFile).use { fos ->
        decoded.compress(Bitmap.CompressFormat.JPEG, 85, fos)
      }
      decoded.recycle()
      outFile.absolutePath
    } catch (_: Throwable) {
      null
    }
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) {
              val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx >= 0) cursor.getString(idx) else null
            } else null
          }
    } catch (_: Throwable) {
      uri.lastPathSegment
    }
  }

  fun clearError() {
    _snapshot.value = _snapshot.value.copy(errorMessage = null)
  }

  fun release() {
    player.removeListener(listener)
    player.release()
  }
}
