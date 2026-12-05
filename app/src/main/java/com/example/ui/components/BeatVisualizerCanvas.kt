package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.model.BeatFrame
import com.example.model.VisualizerStyle
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StageColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class ParticleSeed(
    val xNorm: Float,
    val yOffset: Float,
    val speed: Float,
    val radius: Float,
    val phase: Float,
    val useSecondary: Boolean,
)

@Composable
fun BeatVisualizerCanvas(
    beatFrame: BeatFrame,
    visualizerStyle: VisualizerStyle,
    stageColors: StageColors,
    motionIntensity: Float,
    isPlaying: Boolean,
    showVisualizer: Boolean,
    modifier: Modifier = Modifier,
) {
  var clockSec by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isPlaying) {
    var lastNs = 0L
    while (true) {
      withFrameNanos { now ->
        if (lastNs != 0L) {
          val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
          val boost = if (isPlaying) 1f + beatFrame.beatImpulse * 1.4f * motionIntensity else 0.3f
          clockSec += dt * boost
        }
        lastNs = now
      }
    }
  }

  val particles =
      remember {
        List(30) { i ->
          val hash1 = ((i * 73 + 19) % 100) / 100f
          val hash2 = ((i * 41 + 7) % 100) / 100f
          val hash3 = ((i * 29 + 13) % 100) / 100f
          ParticleSeed(
              xNorm = hash1,
              yOffset = hash2,
              speed = 0.04f + hash3 * 0.09f,
              radius = 2.5f + (i % 5) * 1.6f,
              phase = i * 0.6f,
              useSecondary = i % 3 == 0,
          )
        }
      }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.46f
    val minDim = min(w, h)

    // Base atmospheric gradient pulsing with bass
    val pulseRadius = minDim * (0.55f + beatFrame.bass * 0.35f + beatFrame.beatImpulse * 0.2f)
    drawRect(color = ObsidianVoid)
    drawCircle(
        brush =
            Brush.radialGradient(
                colors =
                    listOf(
                        stageColors.primary.copy(alpha = 0.14f + beatFrame.bass * 0.18f),
                        stageColors.secondary.copy(alpha = 0.08f + beatFrame.mid * 0.12f),
                        stageColors.deepGlow.copy(alpha = 0.4f),
                        Color.Transparent,
                    ),
                center = Offset(cx, cy),
                radius = pulseRadius.coerceAtLeast(100f),
            ),
        radius = pulseRadius,
        center = Offset(cx, cy),
    )

    if (!showVisualizer) return@Canvas

    when (visualizerStyle) {
      VisualizerStyle.AURORA_RINGS -> {
        val ringCount = 4
        for (i in 0 until ringCount) {
          val phase = ((beatFrame.beatPhase + i / ringCount.toFloat()) % 1f)
          val radius = minDim * (0.14f + phase * 0.46f) + beatFrame.beatImpulse * 20f * motionIntensity
          val alpha = ((1f - phase) * (0.28f + beatFrame.bass * 0.45f)).coerceIn(0f, 0.7f)
          val ringColor = if (i % 2 == 0) stageColors.primary else stageColors.secondary
          drawCircle(
              color = ringColor.copy(alpha = alpha),
              radius = radius,
              center = Offset(cx, cy),
              style = Stroke(width = (2.5f + beatFrame.beatImpulse * 4f).dp.toPx()),
          )
        }
        // Rotating harmonic wave loop
        val waveRadius = minDim * (0.26f + beatFrame.mid * 0.08f)
        val path = Path()
        val points = 72
        for (p in 0..points) {
          val angle = (p.toFloat() / points) * (2.0 * PI)
          val barIdx = (p * beatFrame.spectrumBars.size / points) % beatFrame.spectrumBars.size
          val amp = beatFrame.spectrumBars[barIdx] * 34f * motionIntensity
          val r = waveRadius + amp + sin(angle * 4.0 + clockSec * 2.2) * 8f
          val px = cx + (cos(angle) * r).toFloat()
          val py = cy + (sin(angle) * r).toFloat()
          if (p == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        drawPath(
            path = path,
            brush =
                Brush.sweepGradient(
                    listOf(stageColors.primary, stageColors.secondary, stageColors.tertiary, stageColors.primary),
                    center = Offset(cx, cy),
                ),
            alpha = 0.55f + beatFrame.beatImpulse * 0.35f,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      VisualizerStyle.SPECTRUM_ARC -> {
        val bars = beatFrame.spectrumBars
        val count = bars.size
        val barAreaWidth = w * 0.88f
        val startX = (w - barAreaWidth) * 0.5f
        val barSlot = barAreaWidth / count
        val barWidth = (barSlot * 0.56f).coerceAtLeast(4f)
        val baseY = h * 0.72f
        val maxBarH = h * 0.28f

        bars.forEachIndexed { idx, level ->
          val scaled = (level * (0.7f + 0.5f * motionIntensity)).coerceIn(0.05f, 1f)
          val barH = scaled * maxBarH
          val x = startX + idx * barSlot + (barSlot - barWidth) * 0.5f
          val t = idx / (count - 1).coerceAtLeast(1).toFloat()
          val barColor =
              if (t < 0.5f) stageColors.primary else stageColors.secondary
          drawRoundRect(
              brush =
                  Brush.verticalGradient(
                      listOf(
                          barColor.copy(alpha = 0.85f),
                          barColor.copy(alpha = 0.16f),
                      ),
                      startY = baseY - barH,
                      endY = baseY + barH * 0.25f,
                  ),
              topLeft = Offset(x, baseY - barH),
              size = Size(barWidth, barH * 1.2f),
              cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
          )
        }
      }

      VisualizerStyle.BEAT_PARTICLES -> {
        particles.forEach { p ->
          val yProgress = (p.yOffset + clockSec * p.speed) % 1f
          val y = h * (1f - yProgress)
          val sway = sin(clockSec * 1.8f + p.phase) * 28f * motionIntensity
          val x = p.xNorm * w + sway
          val r = (p.radius + beatFrame.beatImpulse * 5.5f * motionIntensity).dp.toPx()
          val color = if (p.useSecondary) stageColors.secondary else stageColors.primary
          val edgeFade = sin(yProgress * PI.toFloat()).coerceIn(0f, 1f)
          drawCircle(
              color = color.copy(alpha = (0.28f + beatFrame.overall * 0.5f) * edgeFade),
              radius = r * 2.1f,
              center = Offset(x, y),
          )
          drawCircle(
              color = Color.White.copy(alpha = 0.72f * edgeFade),
              radius = r * 0.55f,
              center = Offset(x, y),
          )
        }
      }

      VisualizerStyle.AMBIENT_AURA -> {
        val driftX = sin(clockSec * 0.6f) * w * 0.12f
        val driftY = cos(clockSec * 0.45f) * h * 0.08f
        drawCircle(
            brush =
                Brush.radialGradient(
                    listOf(
                        stageColors.secondary.copy(alpha = 0.22f + beatFrame.beatImpulse * 0.18f),
                        Color.Transparent,
                    ),
                    center = Offset(cx + driftX, cy + driftY),
                    radius = minDim * 0.48f,
                ),
            radius = minDim * 0.48f,
            center = Offset(cx + driftX, cy + driftY),
        )
      }
    }
  }
}
