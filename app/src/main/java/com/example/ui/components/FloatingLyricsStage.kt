package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lyrics.LyricsParser
import com.example.model.BeatFrame
import com.example.model.LyricLine
import com.example.model.MotionMode
import com.example.model.PlayerConfig
import com.example.model.TextEffectMode
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.GrayMuted
import com.example.ui.theme.GraySecondary
import com.example.ui.theme.StageColors
import com.example.ui.theme.WhiteGlow
import com.example.ui.theme.toFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FloatingLyricsStage(
    lyrics: List<LyricLine>,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    beatFrame: BeatFrame,
    config: PlayerConfig,
    stageColors: StageColors,
    onSeekToLine: (Long) -> Unit,
    onOpenLyricsEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
  var animClock by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isPlaying, config.motionIntensity) {
    if (!isPlaying) return@LaunchedEffect
    var lastNs = 0L
    while (true) {
      withFrameNanos { now ->
        if (lastNs != 0L) {
          val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
          val speed = 1f + beatFrame.overall * 0.9f
          animClock += dt * speed
        }
        lastNs = now
      }
    }
  }

  val effectivePosMs = (positionMs + config.lyricOffsetMs).coerceAtLeast(0L)
  val activeIndex =
      remember(lyrics, effectivePosMs) { LyricsParser.findActiveIndex(lyrics, effectivePosMs) }
  val activeProgress =
      remember(lyrics, activeIndex, effectivePosMs, durationMs) {
        LyricsParser.lineProgress(lyrics, activeIndex, effectivePosMs, durationMs)
      }

  val springImpulse by
      animateFloatAsState(
          targetValue = beatFrame.beatImpulse,
          animationSpec =
              spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMediumLow,
              ),
          label = "beatImpulseSpring",
      )

  if (lyrics.isEmpty()) {
    EmptyLyricsStagePrompt(
        beatImpulse = springImpulse,
        onOpenLyricsEditor = onOpenLyricsEditor,
        modifier = modifier,
    )
    return
  }

  val displayCenterIdx = if (activeIndex >= 0) activeIndex else 0
  val visibleRange =
      ((displayCenterIdx - 2).coerceAtLeast(0))..((displayCenterIdx + 3).coerceAtMost(lyrics.lastIndex))

  BoxWithConstraints(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
  ) {
    val maxWidthPx = constraints.maxWidth.toFloat()
    val maxHeightPx = constraints.maxHeight.toFloat()
    val fontFamily = config.fontChoice.toFontFamily()
    val intensity = config.motionIntensity

    val anchorIdx = if (activeIndex >= 0) activeIndex else 0
    visibleRange.forEach { lineIdx ->
      val line = lyrics[lineIdx]
      val relOffset = lineIdx - anchorIdx
      val isActive = lineIdx == activeIndex
      val absDist = kotlin.math.abs(relOffset)

      val baseStepY = maxHeightPx * 0.125f
      val targetY = relOffset * baseStepY
      val animatedBaseY by
          animateFloatAsState(
              targetValue = targetY,
              animationSpec =
                  spring(
                      dampingRatio = Spring.DampingRatioNoBouncy,
                      stiffness = Spring.StiffnessLow,
                  ),
              label = "lineY_$lineIdx",
          )

      val seed = (lineIdx * 1.37f)
      var floatX = 0f
      var floatY = 0f
      var rotationDeg = 0f
      var scale = if (isActive) 1.05f else (0.84f - absDist * 0.08f).coerceAtLeast(0.60f)

      val scatterMultiplier = if (config.scatterAcrossScreen && !isActive) 1f else 0.25f

      when (config.motionMode) {
        MotionMode.KINETIC_BOUNCE -> {
          val impulsePush =
              if (isActive) {
                -springImpulse * 26f * intensity
              } else {
                relOffset * springImpulse * 16f * intensity
              }
          floatY += impulsePush + sin(animClock * 1.8f + seed) * 7f * intensity
          floatX +=
              if (config.scatterAcrossScreen && !isActive) {
                sin(seed * 2.1f + animClock * 0.7f) * maxWidthPx * 0.14f * intensity
              } else {
                sin(animClock * 1.1f + seed) * 6f * intensity
              }
          if (isActive) {
            scale += springImpulse * 0.14f * intensity + beatFrame.bass * 0.05f * intensity
          }
        }

        MotionMode.ZERO_G_FLOAT -> {
          floatX +=
              sin(animClock * 0.9f + seed * 1.7f) *
                  (maxWidthPx * 0.16f * scatterMultiplier * intensity)
          floatY +=
              cos(animClock * 1.15f + seed * 2.3f) * (24f * intensity) -
                  (if (isActive) springImpulse * 16f * intensity else 0f)
          rotationDeg = sin(animClock * 0.8f + seed) * (if (isActive) 1.8f else 3.8f) * intensity
          if (isActive) {
            scale += beatFrame.overall * 0.10f * intensity + springImpulse * 0.08f * intensity
          }
        }

        MotionMode.WAVE_CASCADE -> {
          floatX += sin(animClock * 1.4f + relOffset * 0.9f) * 14f * intensity
          floatY += cos(animClock * 1.6f + seed) * 10f * intensity
          if (isActive) {
            scale += springImpulse * 0.09f * intensity
          }
        }

        MotionMode.ORBITAL_DRIFT -> {
          val orbitAngle = relOffset * 0.58f + sin(animClock * 0.7f) * 0.15f
          floatX += sin(orbitAngle) * maxWidthPx * 0.18f * scatterMultiplier * intensity
          floatY += -springImpulse * (if (isActive) 18f else 8f) * intensity
          rotationDeg = (orbitAngle * 6f) * scatterMultiplier * intensity
          if (isActive) {
            scale += springImpulse * 0.12f * intensity
          }
        }
      }

      val targetAlpha =
          when {
            isActive -> 1f
            activeIndex < 0 && lineIdx == 0 -> 0.85f
            relOffset < 0 -> (0.34f - absDist * 0.09f).coerceAtLeast(0.12f)
            else -> (0.50f - absDist * 0.13f).coerceAtLeast(0.14f)
          }
      val animatedAlpha by
          animateFloatAsState(
              targetValue = targetAlpha,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "lineAlpha_$lineIdx",
          )

      val animatedScale by
          animateFloatAsState(
              targetValue = scale,
              animationSpec =
                  spring(
                      dampingRatio = Spring.DampingRatioMediumBouncy,
                      stiffness = Spring.StiffnessMedium,
                  ),
              label = "lineScale_$lineIdx",
          )

      Box(
          modifier =
              Modifier.offset {
                    IntOffset(
                        x = floatX.roundToInt(),
                        y = (animatedBaseY + floatY).roundToInt(),
                    )
                  }
                  .widthIn(max = 560.dp)
                  .fillMaxWidth(0.90f)
                  .graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    rotationZ = rotationDeg
                    alpha = animatedAlpha
                  }
                  .clip(RoundedCornerShape(18.dp))
                  .clickable(
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                  ) {
                    onSeekToLine(line.timestampMs)
                  }
                  .padding(horizontal = 12.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center,
      ) {
        FloatingLyricLineContent(
            text = line.text,
            isActive = isActive,
            lineProgress = if (isActive) activeProgress else 0f,
            beatImpulse = springImpulse,
            beatPhase = beatFrame.beatPhase,
            config = config,
            fontFamily = fontFamily,
            stageColors = stageColors,
            animClock = animClock,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloatingLyricLineContent(
    text: String,
    isActive: Boolean,
    lineProgress: Float,
    beatImpulse: Float,
    beatPhase: Float,
    config: PlayerConfig,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    stageColors: StageColors,
    animClock: Float,
) {
  val fontSize =
      if (isActive) config.fontSizeSp.sp else (config.fontSizeSp * 0.70f).coerceAtLeast(14f).sp
  val lineHeight = fontSize * 1.24f
  val fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
  val glowScale = config.whiteGlowIntensity

  val baseStyle =
      TextStyle(
          fontFamily = fontFamily,
          fontWeight = fontWeight,
          fontSize = fontSize,
          lineHeight = lineHeight,
          textAlign = TextAlign.Center,
      )

  if (!isActive) {
    Text(
        text = text,
        style = baseStyle.copy(color = GraySecondary),
        textAlign = TextAlign.Center,
    )
    return
  }

  // Wave Cascade splits active line into individually undulating white-glow words
  if (config.motionMode == MotionMode.WAVE_CASCADE) {
    val words = remember(text) { text.split(" ").filter { it.isNotEmpty() } }
    val filledWordCount = (words.size * lineProgress).toInt()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
      words.forEachIndexed { idx, word ->
        val waveY =
            sin(beatPhase * 2f * PI.toFloat() + idx * 0.75f + animClock * 2f) *
                (7f + beatImpulse * 12f) *
                config.motionIntensity
        val wordColor =
            when (config.textEffectMode) {
              TextEffectMode.KARAOKE_SWEEP ->
                  if (idx <= filledWordCount) WhiteGlow else WhiteGlow.copy(alpha = 0.35f)
              else -> WhiteGlow
            }
        val shadow =
            if (config.textEffectMode == TextEffectMode.CLEAN_EDITORIAL) null
            else {
              Shadow(
                  color = stageColors.primary.copy(alpha = (0.75f + beatImpulse * 0.25f).coerceIn(0f, 1f)),
                  blurRadius = (18f + beatImpulse * 22f) * glowScale,
              )
            }
        Text(
            text = word,
            style = baseStyle.copy(color = wordColor, shadow = shadow),
            modifier = Modifier.graphicsLayer { translationY = waveY },
        )
      }
    }
    return
  }

  when (config.textEffectMode) {
    TextEffectMode.NEON_GLOW -> {
      val glowRadius = (20f + beatImpulse * 28f * config.motionIntensity) * glowScale
      Text(
          text = text,
          style =
              baseStyle.copy(
                  color = WhiteGlow,
                  shadow =
                      Shadow(
                          color = stageColors.primary.copy(alpha = (0.78f + beatImpulse * 0.22f).coerceIn(0f, 1f)),
                          blurRadius = glowRadius,
                      ),
              ),
          textAlign = TextAlign.Center,
      )
    }

    TextEffectMode.KARAOKE_SWEEP -> {
      val splitIdx = (text.length * lineProgress).roundToInt().coerceIn(0, text.length)
      val annotated =
          buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = WhiteGlow,
                    shadow =
                        Shadow(
                            color = stageColors.primary.copy(alpha = 0.85f),
                            blurRadius = (18f + beatImpulse * 16f) * glowScale,
                        ),
                ),
            ) {
              append(text.substring(0, splitIdx))
            }
            withStyle(SpanStyle(color = GraySecondary.copy(alpha = 0.48f))) {
              append(text.substring(splitIdx))
            }
          }
      Text(
          text = annotated,
          style = baseStyle,
          textAlign = TextAlign.Center,
      )
    }

    TextEffectMode.CHROMATIC_SPLIT -> {
      val splitPx = (3f + beatImpulse * 12f * config.motionIntensity)
      Box(contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = baseStyle.copy(color = Color.White.copy(alpha = 0.28f)),
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { translationX = -splitPx },
        )
        Text(
            text = text,
            style = baseStyle.copy(color = stageColors.secondary.copy(alpha = 0.28f)),
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { translationX = splitPx },
        )
        Text(
            text = text,
            style =
                baseStyle.copy(
                    color = WhiteGlow,
                    shadow =
                        Shadow(
                            color = WhiteGlow.copy(alpha = 0.72f),
                            blurRadius = (16f + beatImpulse * 16f) * glowScale,
                        ),
                ),
            textAlign = TextAlign.Center,
        )
      }
    }

    TextEffectMode.CLEAN_EDITORIAL -> {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = text,
            style =
                baseStyle.copy(
                    color = WhiteGlow,
                    shadow = Shadow(color = WhiteGlow.copy(alpha = 0.35f), blurRadius = 8f * glowScale),
                ),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier =
                Modifier.fillMaxWidth((0.28f + lineProgress * 0.52f).coerceIn(0.2f, 0.85f))
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(WhiteGlow.copy(alpha = 0.85f)),
        )
      }
    }
  }
}

@Composable
private fun EmptyLyricsStagePrompt(
    beatImpulse: Float,
    onOpenLyricsEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
  Column(
      modifier = modifier.fillMaxWidth().padding(32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
  ) {
    Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = "No lyrics attached",
        tint = WhiteGlow,
        modifier =
            Modifier.size(56.dp).graphicsLayer {
              val s = 1f + beatImpulse * 0.22f
              scaleX = s
              scaleY = s
            },
    )
    Spacer(modifier = Modifier.height(14.dp))
    Text(
        text = "No Lyrics Attached Yet",
        style = MaterialTheme.typography.titleLarge,
        color = WhiteGlow,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Paste plain lyrics, import an .LRC file, or tap along to the beat to sync any track.",
        style = MaterialTheme.typography.bodyMedium,
        color = GrayMuted,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(18.dp))
    FilledTonalButton(
        onClick = onOpenLyricsEditor,
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = CharcoalCard,
                contentColor = WhiteGlow,
            ),
        modifier = Modifier.testTag("empty_add_lyrics_button"),
    ) {
      Icon(
          imageVector = Icons.Rounded.EditNote,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.size(8.dp))
      Text("Add or Tap-Sync Lyrics")
    }
  }
}
