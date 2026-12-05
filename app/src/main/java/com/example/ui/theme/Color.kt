package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.StagePalette

val PureBlack = Color(0xFF000000)
val CharcoalSurface = Color(0xFF101012)
val CharcoalCard = Color(0xFF18181C)
val CharcoalElevated = Color(0xFF232329)
val GraphiteBorder = Color(0xFF2E2E36)

val WhiteGlow = Color(0xFFFFFFFF)
val SilverText = Color(0xFFE4E4EA)
val GraySecondary = Color(0xFF9A9AA4)
val GrayMuted = Color(0xFF666670)

// Aliases kept clean for consistent monochrome references
val ObsidianVoid = PureBlack
val ObsidianSurface = CharcoalSurface
val ObsidianCard = CharcoalCard
val ObsidianElevated = CharcoalElevated
val TextPrimary = WhiteGlow
val TextSecondary = GraySecondary
val TextMuted = GrayMuted

data class StageColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val deepGlow: Color,
)

fun StagePalette.toStageColors(): StageColors =
    when (this) {
      StagePalette.PURE_WHITE ->
          StageColors(
              primary = Color(0xFFFFFFFF),
              secondary = Color(0xFFD0D0D8),
              tertiary = Color(0xFF8E8E98),
              deepGlow = Color(0xFF16161A),
          )
      StagePalette.SILVER_MIST ->
          StageColors(
              primary = Color(0xFFF2F3F7),
              secondary = Color(0xFFB8BAC4),
              tertiary = Color(0xFF767884),
              deepGlow = Color(0xFF141418),
          )
      StagePalette.ASH_MONO ->
          StageColors(
              primary = Color(0xFFE6E6EA),
              secondary = Color(0xFF9E9EA8),
              tertiary = Color(0xFF5A5A64),
              deepGlow = Color(0xFF101012),
          )
    }
