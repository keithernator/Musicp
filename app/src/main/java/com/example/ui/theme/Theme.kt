package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import com.example.model.StagePalette

@Composable
fun LyriPulseTheme(
    palette: StagePalette = StagePalette.ELECTRIC_CYBER,
    content: @Composable () -> Unit,
) {
  val stageColors = palette.toStageColors()
  val colorScheme =
      darkColorScheme(
          primary = stageColors.primary,
          onPrimary = ObsidianVoid,
          secondary = stageColors.secondary,
          onSecondary = ObsidianVoid,
          tertiary = stageColors.tertiary,
          background = ObsidianVoid,
          onBackground = TextPrimary,
          surface = ObsidianSurface,
          onSurface = TextPrimary,
          surfaceVariant = ObsidianCard,
          onSurfaceVariant = TextSecondary,
          surfaceContainerHigh = ObsidianElevated,
          outline = TextMuted,
      )

  MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content,
  )
}
