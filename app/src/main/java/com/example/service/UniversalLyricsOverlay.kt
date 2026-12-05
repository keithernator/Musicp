package com.example.service

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.LyriPulseUiState
import com.example.lyrics.LyricsParser
import com.example.model.MotionMode
import com.example.model.TextEffectMode
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SilverText
import com.example.ui.theme.WhiteGlow
import com.example.ui.theme.toFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalTopBannerOverlay(state: LyriPulseUiState) {
  val track = state.currentTrack ?: return
  val config = state.config
  val beat = state.beatFrame
  val lyrics = track.lyrics

  var clock by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(state.playback.isPlaying) {
    if (!state.playback.isPlaying) return@LaunchedEffect
    var lastNs = 0L
    while (true) {
      withFrameNanos { now ->
        if (lastNs != 0L) {
          val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
          clock += dt * (1f + beat.overall * 0.8f)
        }
        lastNs = now
      }
    }
  }

  val springImpulse by
      animateFloatAsState(
          targetValue = beat.beatImpulse,
          animationSpec =
              spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMediumLow,
              ),
          label = "overlayBeatSpring",
      )

  val effectivePosMs = (state.playback.positionMs + config.lyricOffsetMs).coerceAtLeast(0L)
  val activeIdx = remember(lyrics, effectivePosMs) { LyricsParser.findActiveIndex(lyrics, effectivePosMs) }
  val activeLine =
      when {
        activeIdx in lyrics.indices -> lyrics[activeIdx].text
        lyrics.isNotEmpty() -> lyrics.first().text
        else -> "${track.title} — ${track.artist}"
      }
  val nextLine =
      if (activeIdx >= 0 && activeIdx + 1 < lyrics.size) lyrics[activeIdx + 1].text else null
  val durationMs =
      if (state.playback.durationMs > 0L) state.playback.durationMs else track.durationMs
  val lineProgress =
      remember(lyrics, activeIdx, effectivePosMs, durationMs) {
        LyricsParser.lineProgress(lyrics, activeIdx, effectivePosMs, durationMs)
      }

  val intensity = config.motionIntensity
  val glowFactor = config.whiteGlowIntensity
  val fontFamily = config.fontChoice.toFontFamily()
  val fontSize = config.overlayFontSizeSp.sp

  // Motion physics for the top-banner floating strip
  val driftX =
      when (config.motionMode) {
        MotionMode.ZERO_G_FLOAT -> sin(clock * 1.4f) * 26f * intensity
        MotionMode.ORBITAL_DRIFT -> sin(clock * 1.1f) * 20f * intensity
        MotionMode.WAVE_CASCADE -> sin(clock * 1.7f) * 10f * intensity
        MotionMode.KINETIC_BOUNCE -> sin(clock * 1.2f) * 5f * intensity
      }
  val bounceY =
      when (config.motionMode) {
        MotionMode.KINETIC_BOUNCE -> -springImpulse * 10f * intensity
        MotionMode.ZERO_G_FLOAT -> cos(clock * 1.8f) * 5f * intensity - springImpulse * 6f * intensity
        else -> -springImpulse * 7f * intensity
      }
  val tiltDeg =
      if (config.motionMode == MotionMode.ZERO_G_FLOAT || config.motionMode == MotionMode.ORBITAL_DRIFT) {
        sin(clock * 1.1f) * 1.6f * intensity
      } else 0f
  val pulseScale = 1f + springImpulse * 0.08f * intensity

  Box(
      modifier =
          Modifier.fillMaxWidth()
              .padding(top = config.overlayTopOffsetDp.dp, start = 12.dp, end = 12.dp),
      contentAlignment = Alignment.TopCenter,
  ) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            PureBlack.copy(alpha = (0.72f + beat.bass * 0.14f).coerceAtMost(0.88f)),
                            PureBlack.copy(alpha = 0.44f),
                        ),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Subtle top beat pulse indicator + track tag
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
      ) {
        val barScale = (0.25f + beat.overall * 0.75f).coerceIn(0.2f, 1f)
        Box(
            modifier =
                Modifier.width((28f * barScale + springImpulse * 14f).dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(WhiteGlow.copy(alpha = 0.55f + springImpulse * 0.45f)),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = track.title,
            fontSize = 10.sp,
            color = SilverText.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      AnimatedContent(
          targetState = activeLine,
          transitionSpec = {
            (fadeIn() + slideInVertically { it / 3 }) togetherWith
                (fadeOut() + slideOutVertically { -it / 3 })
          },
          label = "overlayLyricTransition",
      ) { lineText ->
        val textStyle =
            TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize * 1.2f,
                textAlign = TextAlign.Center,
            )

        Box(
            modifier =
                Modifier.fillMaxWidth().graphicsLayer {
                  translationX = driftX
                  translationY = bounceY
                  rotationZ = tiltDeg
                  scaleX = pulseScale
                  scaleY = pulseScale
                },
            contentAlignment = Alignment.Center,
        ) {
          if (config.motionMode == MotionMode.WAVE_CASCADE) {
            val words = remember(lineText) { lineText.split(" ").filter { it.isNotEmpty() } }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
              words.forEachIndexed { idx, word ->
                val wy =
                    sin(beat.beatPhase * 2f * PI.toFloat() + idx * 0.8f + clock * 2f) *
                        (5f + springImpulse * 8f) *
                        intensity
                Text(
                    text = word,
                    style =
                        textStyle.copy(
                            color = WhiteGlow,
                            shadow =
                                Shadow(
                                    color = WhiteGlow.copy(alpha = 0.85f),
                                    blurRadius = (14f + springImpulse * 16f) * glowFactor,
                                ),
                        ),
                    modifier = Modifier.graphicsLayer { translationY = wy },
                )
              }
            }
          } else if (config.textEffectMode == TextEffectMode.KARAOKE_SWEEP) {
            val split = (lineText.length * lineProgress).roundToInt().coerceIn(0, lineText.length)
            val annotated =
                buildAnnotatedString {
                  withStyle(
                      SpanStyle(
                          color = WhiteGlow,
                          shadow =
                              Shadow(
                                  color = WhiteGlow.copy(alpha = 0.85f),
                                  blurRadius = (16f + springImpulse * 16f) * glowFactor,
                              ),
                      ),
                  ) {
                    append(lineText.substring(0, split))
                  }
                  withStyle(SpanStyle(color = SilverText.copy(alpha = 0.42f))) {
                    append(lineText.substring(split))
                  }
                }
            Text(text = annotated, style = textStyle, textAlign = TextAlign.Center)
          } else if (config.textEffectMode == TextEffectMode.CHROMATIC_SPLIT) {
            val splitPx = 2.5f + springImpulse * 9f * intensity
            Box(contentAlignment = Alignment.Center) {
              Text(
                  text = lineText,
                  style = textStyle.copy(color = Color.White.copy(alpha = 0.35f)),
                  modifier = Modifier.graphicsLayer { translationX = -splitPx },
              )
              Text(
                  text = lineText,
                  style = textStyle.copy(color = Color.White.copy(alpha = 0.35f)),
                  modifier = Modifier.graphicsLayer { translationX = splitPx },
              )
              Text(
                  text = lineText,
                  style =
                      textStyle.copy(
                          color = WhiteGlow,
                          shadow =
                              Shadow(
                                  color = WhiteGlow.copy(alpha = 0.85f),
                                  blurRadius = (14f + springImpulse * 16f) * glowFactor,
                              ),
                      ),
              )
            }
          } else {
            Text(
                text = lineText,
                style =
                    textStyle.copy(
                        color = WhiteGlow,
                        shadow =
                            Shadow(
                                color = WhiteGlow.copy(alpha = 0.78f + springImpulse * 0.22f),
                                blurRadius = (16f + springImpulse * 22f) * glowFactor,
                            ),
                    ),
                textAlign = TextAlign.Center,
            )
          }
        }
      }

      if (!nextLine.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = nextLine,
            fontFamily = fontFamily,
            fontSize = (config.overlayFontSizeSp * 0.64f).coerceAtLeast(11f).sp,
            color = SilverText.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
      }
    }
  }
}
