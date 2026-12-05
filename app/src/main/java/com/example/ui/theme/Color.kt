package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.StagePalette

val ObsidianVoid = Color(0xFF07080F)
val ObsidianSurface = Color(0xFF101322)
val ObsidianCard = Color(0xFF171B2E)
val ObsidianElevated = Color(0xFF212640)
val TextPrimary = Color(0xFFF6F7FC)
val TextSecondary = Color(0xFFA7B0CC)
val TextMuted = Color(0xFF6B7394)

data class StageColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val deepGlow: Color,
)

fun StagePalette.toStageColors(): StageColors =
    when (this) {
      StagePalette.ELECTRIC_CYBER ->
          StageColors(
              primary = Color(0xFF22F0FF),
              secondary = Color(0xFFE040FB),
              tertiary = Color(0xFF6C63FF),
              deepGlow = Color(0xFF0D1E3A),
          )
      StagePalette.SOLAR_EMBER ->
          StageColors(
              primary = Color(0xFFFFB347),
              secondary = Color(0xFFFF3D71),
              tertiary = Color(0xFFFF7A00),
              deepGlow = Color(0xFF2E1216),
          )
      StagePalette.EMERALD_PULSE ->
          StageColors(
              primary = Color(0xFF00F5A0),
              secondary = Color(0xFF00D9F5),
              tertiary = Color(0xFF7B61FF),
              deepGlow = Color(0xFF0A2923),
          )
      StagePalette.ROSE_NEON ->
          StageColors(
              primary = Color(0xFFFF6EC7),
              secondary = Color(0xFF9D4EDD),
              tertiary = Color(0xFF4CC9F0),
              deepGlow = Color(0xFF2B1033),
          )
    }
