package com.example.firebase

import androidx.annotation.Keep
import com.example.lyrics.LyricsParser
import com.example.model.BeatBand
import com.example.model.LyricFontChoice
import com.example.model.MotionMode
import com.example.model.PlayerConfig
import com.example.model.StagePalette
import com.example.model.TextEffectMode
import com.example.model.TrackItem
import com.example.model.VisualizerStyle
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserPlayerConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val motionMode: String = MotionMode.KINETIC_BOUNCE.name,
    val textEffectMode: String = TextEffectMode.NEON_GLOW.name,
    val visualizerStyle: String = VisualizerStyle.AURORA_RINGS.name,
    val beatBand: String = BeatBand.BASS.name,
    val fontChoice: String = LyricFontChoice.SPACE_GROTESK.name,
    val palette: String = StagePalette.PURE_WHITE.name,
    val fontSizeSp: Double = 28.0,
    val beatSensitivity: Double = 1.15,
    val motionIntensity: Double = 1.15,
    val whiteGlowIntensity: Double = 1.25,
    val lyricOffsetMs: Long = 0L,
    val manualBpmOverride: Long = 0L,
    val scatterAcrossScreen: Boolean = true,
    val showVisualizer: Boolean = true,
    val stageFocusMode: Boolean = false,
    val loopTrack: Boolean = true,
    val overlayEnabled: Boolean = false,
    val overlayTopOffsetDp: Double = 28.0,
    val overlayFontSizeSp: Double = 19.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toDomain(): PlayerConfig =
      PlayerConfig(
          motionMode = enumValueOrDefault(motionMode, MotionMode.KINETIC_BOUNCE),
          textEffectMode = enumValueOrDefault(textEffectMode, TextEffectMode.NEON_GLOW),
          visualizerStyle = enumValueOrDefault(visualizerStyle, VisualizerStyle.AURORA_RINGS),
          beatBand = enumValueOrDefault(beatBand, BeatBand.BASS),
          fontChoice = enumValueOrDefault(fontChoice, LyricFontChoice.SPACE_GROTESK),
          palette = enumValueOrDefault(palette, StagePalette.PURE_WHITE),
          fontSizeSp = fontSizeSp.toFloat().coerceIn(18f, 38f),
          beatSensitivity = beatSensitivity.toFloat().coerceIn(0.4f, 2.0f),
          motionIntensity = motionIntensity.toFloat().coerceIn(0f, 2.0f),
          whiteGlowIntensity = whiteGlowIntensity.toFloat().coerceIn(0.3f, 2.0f),
          lyricOffsetMs = lyricOffsetMs.coerceIn(-2500L, 2500L),
          manualBpmOverride =
              if (manualBpmOverride == 0L) 0 else manualBpmOverride.toInt().coerceIn(40, 220),
          scatterAcrossScreen = scatterAcrossScreen,
          showVisualizer = showVisualizer,
          stageFocusMode = stageFocusMode,
          loopTrack = loopTrack,
          overlayEnabled = overlayEnabled,
          overlayTopOffsetDp = overlayTopOffsetDp.toFloat().coerceIn(8f, 120f),
          overlayFontSizeSp = overlayFontSizeSp.toFloat().coerceIn(14f, 28f),
      )

  companion object {
    const val DOCUMENT_ID = "player_config"

    fun toCreateMap(userId: String, config: PlayerConfig): Map<String, Any> =
        toMutableFields(config) +
            mapOf(
                "userId" to userId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

    fun toUpdateMap(config: PlayerConfig): Map<String, Any> =
        toMutableFields(config) + mapOf("updatedAt" to FieldValue.serverTimestamp())

    private fun toMutableFields(config: PlayerConfig): Map<String, Any> {
      val safeBpm = if (config.manualBpmOverride == 0) 0L else config.manualBpmOverride.coerceIn(40, 220).toLong()
      return mapOf(
          "motionMode" to config.motionMode.name,
          "textEffectMode" to config.textEffectMode.name,
          "visualizerStyle" to config.visualizerStyle.name,
          "beatBand" to config.beatBand.name,
          "fontChoice" to config.fontChoice.name,
          "palette" to config.palette.name,
          "fontSizeSp" to config.fontSizeSp.toDouble().coerceIn(18.0, 38.0),
          "beatSensitivity" to config.beatSensitivity.toDouble().coerceIn(0.4, 2.0),
          "motionIntensity" to config.motionIntensity.toDouble().coerceIn(0.0, 2.0),
          "whiteGlowIntensity" to config.whiteGlowIntensity.toDouble().coerceIn(0.3, 2.0),
          "lyricOffsetMs" to config.lyricOffsetMs.coerceIn(-2500L, 2500L),
          "manualBpmOverride" to safeBpm,
          "scatterAcrossScreen" to config.scatterAcrossScreen,
          "showVisualizer" to config.showVisualizer,
          "stageFocusMode" to config.stageFocusMode,
          "loopTrack" to config.loopTrack,
          "overlayEnabled" to config.overlayEnabled,
          "overlayTopOffsetDp" to config.overlayTopOffsetDp.toDouble().coerceIn(8.0, 120.0),
          "overlayFontSizeSp" to config.overlayFontSizeSp.toDouble().coerceIn(14.0, 28.0),
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class UserTrackRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val uriString: String = "",
    val durationMs: Long = 0L,
    val bpm: Long = 120L,
    val rawLyricsText: String = "",
    val sourceLabel: String = "Custom",
    val builtInOverride: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toDomain(): TrackItem {
    val safeDuration = durationMs.coerceIn(0L, 86_400_000L)
    val safeBpm = bpm.toInt().coerceIn(40, 220)
    return TrackItem(
        id = id,
        title = title.ifBlank { "Untitled Track" },
        artist = artist.ifBlank { "Unknown Artist" },
        album = album,
        uriString = uriString,
        durationMs = safeDuration,
        bpm = safeBpm,
        rawLyricsText = rawLyricsText,
        lyrics = LyricsParser.parse(rawLyricsText, safeDuration),
        isBuiltIn = builtInOverride,
        sourceLabel = sourceLabel.ifBlank { "Cloud Sync" },
    )
  }

  companion object {
    fun toCreateMap(userId: String, track: TrackItem, builtInOverride: Boolean): Map<String, Any> =
        toFullMutableFields(track, builtInOverride) +
            mapOf(
                "userId" to userId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

    fun toFullUpdateMap(track: TrackItem, builtInOverride: Boolean): Map<String, Any> =
        toFullMutableFields(track, builtInOverride) +
            mapOf("updatedAt" to FieldValue.serverTimestamp())

    fun toLyricsUpdateMap(rawLyrics: String, bpm: Int, durationMs: Long): Map<String, Any> =
        mapOf(
            "bpm" to bpm.coerceIn(40, 220).toLong(),
            "rawLyricsText" to rawLyrics.take(50_000),
            "durationMs" to durationMs.coerceIn(0L, 86_400_000L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

    private fun toFullMutableFields(track: TrackItem, builtInOverride: Boolean): Map<String, Any> =
        mapOf(
            "title" to track.title.trim().ifBlank { "Untitled Track" }.take(200),
            "artist" to track.artist.trim().ifBlank { "Unknown Artist" }.take(200),
            "album" to track.album.trim().take(200),
            "uriString" to track.uriString.trim().ifBlank { "local://track" }.take(2000),
            "durationMs" to track.durationMs.coerceIn(0L, 86_400_000L),
            "bpm" to track.bpm.coerceIn(40, 220).toLong(),
            "rawLyricsText" to track.rawLyricsText.take(50_000),
            "sourceLabel" to track.sourceLabel.trim().ifBlank { "Custom" }.take(60),
            "builtInOverride" to builtInOverride,
        )
  }
}

private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T {
  if (raw == null) return default
  return enumValues<T>().firstOrNull { it.name == raw } ?: default
}
