package com.example.model

import androidx.annotation.DrawableRes

data class LyricLine(
    val timestampMs: Long,
    val text: String,
)

data class TrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val uriString: String,
    val durationMs: Long,
    val bpm: Int = 120,
    @DrawableRes val coverResId: Int? = null,
    val embeddedArtBytes: ByteArray? = null,
    val artCachePath: String? = null,
    val lyrics: List<LyricLine> = emptyList(),
    val rawLyricsText: String = "",
    val isBuiltIn: Boolean = false,
    val sourceLabel: String = "Built-in",
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is TrackItem) return false
    return id == other.id &&
        title == other.title &&
        artist == other.artist &&
        album == other.album &&
        uriString == other.uriString &&
        durationMs == other.durationMs &&
        bpm == other.bpm &&
        coverResId == other.coverResId &&
        embeddedArtBytes.contentEquals(other.embeddedArtBytes) &&
        lyrics == other.lyrics &&
        rawLyricsText == other.rawLyricsText &&
        isBuiltIn == other.isBuiltIn &&
        sourceLabel == other.sourceLabel
  }

  override fun hashCode(): Int {
    var result = id.hashCode()
    result = 31 * result + title.hashCode()
    result = 31 * result + artist.hashCode()
    result = 31 * result + album.hashCode()
    result = 31 * result + uriString.hashCode()
    result = 31 * result + durationMs.hashCode()
    result = 31 * result + bpm
    result = 31 * result + (coverResId ?: 0)
    result = 31 * result + (embeddedArtBytes?.contentHashCode() ?: 0)
    result = 31 * result + lyrics.hashCode()
    result = 31 * result + rawLyricsText.hashCode()
    result = 31 * result + isBuiltIn.hashCode()
    result = 31 * result + sourceLabel.hashCode()
    return result
  }
}

enum class MotionMode(val label: String, val description: String) {
  KINETIC_BOUNCE("Kinetic Bounce", "Punchy beat-triggered spring leap"),
  ZERO_G_FLOAT("Zero-G Float", "Weightless drift along fluid paths"),
  WAVE_CASCADE("Wave Cascade", "Rhythmic sine ripple across words"),
  ORBITAL_DRIFT("Orbital Drift", "Curved arc glide around the pulse core"),
}

enum class TextEffectMode(val label: String, val description: String) {
  NEON_GLOW("White Glow", "Luminous white aura blooming with beats"),
  KARAOKE_SWEEP("Karaoke Sweep", "Real-time progressive white word fill"),
  CHROMATIC_SPLIT("Echo Split", "Layered silver ghost burst on transients"),
  CLEAN_EDITORIAL("Editorial Crisp", "High-contrast razor-sharp white type"),
}

enum class VisualizerStyle(val label: String) {
  AURORA_RINGS("Pulse Rings"),
  SPECTRUM_ARC("Spectrum Horizon"),
  BEAT_PARTICLES("Beat Dust"),
  AMBIENT_AURA("Soft Mist"),
}

enum class BeatBand(val label: String) {
  BASS("Bass / Kick"),
  FULL_MIX("Full Mix"),
  VOCAL_MID("Vocals / Mid"),
  TREBLE("Hi-Hat / Air"),
}

enum class LyricFontChoice(val label: String) {
  SPACE_GROTESK("Space Grotesk"),
  OUTFIT("Outfit"),
  PLAYFAIR_DISPLAY("Playfair Display"),
  JETBRAINS_MONO("JetBrains Mono"),
}

enum class StagePalette(val label: String) {
  PURE_WHITE("Pure White"),
  SILVER_MIST("Silver Mist"),
  ASH_MONO("Ash Mono"),
}

data class PlayerConfig(
    val motionMode: MotionMode = MotionMode.KINETIC_BOUNCE,
    val textEffectMode: TextEffectMode = TextEffectMode.NEON_GLOW,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.AURORA_RINGS,
    val beatBand: BeatBand = BeatBand.BASS,
    val fontChoice: LyricFontChoice = LyricFontChoice.SPACE_GROTESK,
    val palette: StagePalette = StagePalette.PURE_WHITE,
    val fontSizeSp: Float = 28f,
    val beatSensitivity: Float = 1.15f,
    val motionIntensity: Float = 1.15f,
    val whiteGlowIntensity: Float = 1.25f,
    val lyricOffsetMs: Long = 0L,
    val manualBpmOverride: Int = 0,
    val scatterAcrossScreen: Boolean = true,
    val showVisualizer: Boolean = true,
    val stageFocusMode: Boolean = false,
    val loopTrack: Boolean = true,
    val overlayEnabled: Boolean = false,
    val overlayTopOffsetDp: Float = 28f,
    val overlayFontSizeSp: Float = 19f,
)

data class BeatFrame(
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val overall: Float = 0f,
    val beatImpulse: Float = 0f,
    val beatPhase: Float = 0f,
    val spectrumBars: List<Float> = List(24) { 0f },
    val isLiveFft: Boolean = false,
    val effectiveBpm: Int = 120,
)
