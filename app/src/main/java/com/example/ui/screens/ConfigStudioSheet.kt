package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BeatBand
import com.example.model.LyricFontChoice
import com.example.model.MotionMode
import com.example.model.PlayerConfig
import com.example.model.StagePalette
import com.example.model.TextEffectMode
import com.example.model.VisualizerStyle
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GrayMuted
import com.example.ui.theme.GraySecondary
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SilverText
import com.example.ui.theme.StageColors
import com.example.ui.theme.WhiteGlow
import com.example.ui.theme.toStageColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConfigStudioSheet(
    config: PlayerConfig,
    stageColors: StageColors,
    hasRecordAudioPermission: Boolean,
    canDrawOverlays: Boolean,
    isLiveFftActive: Boolean,
    effectiveBpm: Int,
    onUpdateConfig: ((PlayerConfig) -> PlayerConfig) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestRecordPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
      onDismissRequest = onDismiss,
      sheetState = sheetState,
      containerColor = CharcoalSurface,
      scrimColor = Color.Black.copy(alpha = 0.55f),
  ) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Header
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = WhiteGlow,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
                text = "FX & Overlay Studio",
                style = MaterialTheme.typography.titleLarge,
                color = WhiteGlow,
            )
            Text(
                text =
                    if (isLiveFftActive) "Live FFT Sync • $effectiveBpm BPM"
                    else "Tempo Beat Engine • $effectiveBpm BPM",
                style = MaterialTheme.typography.bodyMedium,
                color = GraySecondary,
            )
          }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_config_button"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Close studio", tint = GraySecondary)
        }
      }

      // Universal Display Over Apps Section
      Column(
          modifier =
              Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(CharcoalCard)
                  .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                  .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
              modifier = Modifier.weight(1f).padding(end = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = WhiteGlow,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                  text = "Display Over Apps",
                  style = MaterialTheme.typography.titleMedium,
                  color = WhiteGlow,
              )
              Text(
                  text =
                      if (canDrawOverlays) "Tap-through top banner active across all apps"
                      else "Grant system overlay permission for floating top lyrics",
                  style = MaterialTheme.typography.bodyMedium,
                  color = GraySecondary,
              )
            }
          }
          if (canDrawOverlays) {
            Switch(
                checked = config.overlayEnabled,
                onCheckedChange = onToggleOverlay,
                colors =
                    SwitchDefaults.colors(
                        checkedThumbColor = PureBlack,
                        checkedTrackColor = WhiteGlow,
                        uncheckedThumbColor = GraySecondary,
                        uncheckedTrackColor = CharcoalElevated,
                    ),
                modifier = Modifier.testTag("toggle_overlay_switch"),
            )
          } else {
            TextButton(
                onClick = onRequestOverlayPermission,
                modifier = Modifier.testTag("grant_overlay_button"),
            ) {
              Text("Allow", color = WhiteGlow)
            }
          }
        }

        if (canDrawOverlays) {
          SliderRow(
              label = "Banner Top Position",
              valueLabel = "${config.overlayTopOffsetDp.roundToInt()} dp",
              value = config.overlayTopOffsetDp,
              range = 8f..120f,
              onValueChange = { v -> onUpdateConfig { it.copy(overlayTopOffsetDp = v) } },
          )
          SliderRow(
              label = "Overlay Lyric Size",
              valueLabel = "${config.overlayFontSizeSp.roundToInt()} sp",
              value = config.overlayFontSizeSp,
              range = 14f..28f,
              onValueChange = { v -> onUpdateConfig { it.copy(overlayFontSizeSp = v) } },
          )
        }
      }

      // Live FFT Permission Banner if not granted
      if (!hasRecordAudioPermission) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CharcoalCard)
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onRequestRecordPermission)
                    .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = WhiteGlow,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                  text = "Unlock Live Audio FFT",
                  style = MaterialTheme.typography.labelLarge,
                  color = WhiteGlow,
              )
              Text(
                  text = "Grant audio session access for live kick & vocal spectrum sync.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = GraySecondary,
              )
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
              text = "Enable",
              style = MaterialTheme.typography.labelLarge,
              color = WhiteGlow,
          )
        }
      }

      // 1. Float Motion Effect
      ConfigSectionTitle("Floating Motion Physics")
      FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MotionMode.entries.forEach { mode ->
          StyledConfigChip(
              label = mode.label,
              selected = config.motionMode == mode,
              onClick = { onUpdateConfig { it.copy(motionMode = mode) } },
              tag = "motion_${mode.name.lowercase()}",
          )
        }
      }

      // 2. Lyric Text Effect
      ConfigSectionTitle("White-Glow Text Animation")
      FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TextEffectMode.entries.forEach { fx ->
          StyledConfigChip(
              label = fx.label,
              selected = config.textEffectMode == fx,
              onClick = { onUpdateConfig { it.copy(textEffectMode = fx) } },
              tag = "textfx_${fx.name.lowercase()}",
          )
        }
      }

      // 3. Visualizer Backdrop
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
      ) {
        ConfigSectionTitle("Monochrome Visualizer")
        Switch(
            checked = config.showVisualizer,
            onCheckedChange = { enabled -> onUpdateConfig { it.copy(showVisualizer = enabled) } },
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = PureBlack,
                    checkedTrackColor = WhiteGlow,
                    uncheckedThumbColor = GraySecondary,
                    uncheckedTrackColor = CharcoalElevated,
                ),
            modifier = Modifier.testTag("toggle_visualizer"),
        )
      }
      if (config.showVisualizer) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VisualizerStyle.entries.forEach { style ->
            StyledConfigChip(
                label = style.label,
                selected = config.visualizerStyle == style,
                onClick = { onUpdateConfig { it.copy(visualizerStyle = style) } },
                tag = "vis_${style.name.lowercase()}",
            )
          }
        }
      }

      // 4. Beat Frequency Target
      ConfigSectionTitle("Beat Sync Frequency Target")
      FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BeatBand.entries.forEach { band ->
          StyledConfigChip(
              label = band.label,
              selected = config.beatBand == band,
              onClick = { onUpdateConfig { it.copy(beatBand = band) } },
              tag = "band_${band.name.lowercase()}",
          )
        }
      }

      // 5. Monochrome Glow Tone
      ConfigSectionTitle("White Glow Tone")
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StagePalette.entries.forEach { pal ->
          val palColors = pal.toStageColors()
          val selected = config.palette == pal
          Column(
              modifier =
                  Modifier.weight(1f)
                      .clip(RoundedCornerShape(14.dp))
                      .background(if (selected) CharcoalElevated else CharcoalCard)
                      .border(
                          width = if (selected) 1.5.dp else 1.dp,
                          color = if (selected) WhiteGlow else GraphiteBorder,
                          shape = RoundedCornerShape(14.dp),
                      )
                      .clickable { onUpdateConfig { it.copy(palette = pal) } }
                      .padding(vertical = 10.dp, horizontal = 6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
                modifier =
                    Modifier.size(22.dp)
                        .clip(CircleShape)
                        .background(palColors.primary)
                        .border(1.dp, GraphiteBorder, CircleShape),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pal.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) WhiteGlow else GrayMuted,
            )
          }
        }
      }

      // 6. Typography
      ConfigSectionTitle("Floating Lyric Typography")
      FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LyricFontChoice.entries.forEach { font ->
          StyledConfigChip(
              label = font.label,
              selected = config.fontChoice == font,
              onClick = { onUpdateConfig { it.copy(fontChoice = font) } },
              tag = "font_${font.name.lowercase()}",
          )
        }
      }

      // 7. Fine-Tuning Sliders
      Column(
          modifier =
              Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(CharcoalCard)
                  .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                  .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SliderRow(
            label = "White Glow Intensity",
            valueLabel = "%.2fx".format(config.whiteGlowIntensity),
            value = config.whiteGlowIntensity,
            range = 0.3f..2.0f,
            onValueChange = { v -> onUpdateConfig { it.copy(whiteGlowIntensity = v) } },
        )

        SliderRow(
            label = "Beat Sensitivity",
            valueLabel = "%.2fx".format(config.beatSensitivity),
            value = config.beatSensitivity,
            range = 0.4f..2.0f,
            onValueChange = { v -> onUpdateConfig { it.copy(beatSensitivity = v) } },
        )

        SliderRow(
            label = "Motion & Bounce Intensity",
            valueLabel = "%.2fx".format(config.motionIntensity),
            value = config.motionIntensity,
            range = 0f..2.0f,
            onValueChange = { v -> onUpdateConfig { it.copy(motionIntensity = v) } },
        )

        SliderRow(
            label = "Stage Lyric Font Size",
            valueLabel = "${config.fontSizeSp.roundToInt()} sp",
            value = config.fontSizeSp,
            range = 18f..38f,
            onValueChange = { v -> onUpdateConfig { it.copy(fontSizeSp = v) } },
        )

        Column {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Lyric Sync Offset", style = MaterialTheme.typography.bodyMedium, color = SilverText)
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                  text = "${if (config.lyricOffsetMs >= 0) "+" else ""}${config.lyricOffsetMs} ms",
                  style = MaterialTheme.typography.labelSmall,
                  color = WhiteGlow,
              )
              if (config.lyricOffsetMs != 0L) {
                IconButton(
                    onClick = { onUpdateConfig { it.copy(lyricOffsetMs = 0L) } },
                    modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                      Icons.Rounded.Refresh,
                      contentDescription = "Reset offset",
                      tint = GraySecondary,
                      modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
          Slider(
              value = config.lyricOffsetMs.toFloat(),
              onValueChange = { raw ->
                val snapped = ((raw / 50f).roundToInt() * 50L).coerceIn(-2500L, 2500L)
                onUpdateConfig { it.copy(lyricOffsetMs = snapped) }
              },
              valueRange = -2500f..2500f,
              colors =
                  SliderDefaults.colors(
                      thumbColor = WhiteGlow,
                      activeTrackColor = WhiteGlow,
                      inactiveTrackColor = CharcoalElevated,
                  ),
          )
        }

        Column {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Tempo BPM Override", style = MaterialTheme.typography.bodyMedium, color = SilverText)
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                  text =
                      if (config.manualBpmOverride == 0) "Auto ($effectiveBpm)"
                      else "${config.manualBpmOverride} BPM",
                  style = MaterialTheme.typography.labelSmall,
                  color = GraySecondary,
              )
              if (config.manualBpmOverride != 0) {
                TextButton(
                    onClick = { onUpdateConfig { it.copy(manualBpmOverride = 0) } },
                ) {
                  Text("Auto", color = WhiteGlow)
                }
              }
            }
          }
          Slider(
              value = (if (config.manualBpmOverride == 0) effectiveBpm else config.manualBpmOverride).toFloat(),
              onValueChange = { v -> onUpdateConfig { it.copy(manualBpmOverride = v.roundToInt()) } },
              valueRange = 60f..185f,
              colors =
                  SliderDefaults.colors(
                      thumbColor = WhiteGlow,
                      activeTrackColor = GraySecondary,
                      inactiveTrackColor = CharcoalElevated,
                  ),
          )
        }
      }

      // 8. Behavior Switches
      Column(
          modifier =
              Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(CharcoalCard)
                  .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                  .padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        ToggleRow(
            title = "Free-Float Scatter",
            subtitle = "Drift surrounding lines across screen pockets",
            checked = config.scatterAcrossScreen,
            onCheckedChange = { v -> onUpdateConfig { it.copy(scatterAcrossScreen = v) } },
        )
        ToggleRow(
            title = "Loop Current Track",
            subtitle = "Repeat active track continuously",
            checked = config.loopTrack,
            onCheckedChange = { v -> onUpdateConfig { it.copy(loopTrack = v) } },
        )
      }
    }
  }
}

@Composable
private fun ConfigSectionTitle(title: String) {
  Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = GraySecondary,
  )
}

@Composable
private fun StyledConfigChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
  FilterChip(
      selected = selected,
      onClick = onClick,
      label = { Text(label) },
      leadingIcon =
          if (selected) {
            {
              Icon(
                  imageVector = Icons.Rounded.GraphicEq,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
              )
            }
          } else null,
      colors =
          FilterChipDefaults.filterChipColors(
              containerColor = CharcoalCard,
              labelColor = GraySecondary,
              selectedContainerColor = WhiteGlow,
              selectedLabelColor = PureBlack,
              selectedLeadingIconColor = PureBlack,
          ),
      border =
          FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = GraphiteBorder,
              selectedBorderColor = WhiteGlow,
          ),
      modifier = Modifier.testTag(tag),
  )
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
  Column {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = SilverText)
      Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = WhiteGlow)
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = range,
        colors =
            SliderDefaults.colors(
                thumbColor = WhiteGlow,
                activeTrackColor = WhiteGlow,
                inactiveTrackColor = CharcoalElevated,
            ),
    )
  }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
  Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, color = SilverText)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = GrayMuted)
    }
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = PureBlack,
                checkedTrackColor = WhiteGlow,
                uncheckedThumbColor = GraySecondary,
                uncheckedTrackColor = CharcoalElevated,
            ),
    )
  }
}
