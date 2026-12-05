package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import com.example.model.StagePalette

@Composable
fun LyriPulseTheme(
    palette: StagePalette = StagePalette.PURE_WHITE,
    content: @Composable () -> Unit,
) {
  val stageColors = palette.toStageColors()
  val colorScheme =
      darkColorScheme(
          primary = stageColors.primary,
          onPrimary = PureBlack,
          secondary = stageColors.secondary,
          onSecondary = PureBlack,
          tertiary = stageColors.tertiary,
          background = PureBlack,
          onBackground = WhiteGlow,
          surface = CharcoalSurface,
          onSurface = SilverText,
          surfaceVariant = CharcoalCard,
          onSurfaceVariant = GraySecondary,
          surfaceContainerHigh = CharcoalElevated,
          outline = GraphiteBorder,
      )

  MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content,
  )
}
