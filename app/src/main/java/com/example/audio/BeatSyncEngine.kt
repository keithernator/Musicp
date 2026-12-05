package com.example.audio

import android.media.audiofx.Visualizer
import com.example.model.BeatBand
import com.example.model.BeatFrame
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BeatSyncEngine {

  private var visualizer: Visualizer? = null
  private var attachedSessionId: Int = -1

  private val _beatFrame = MutableStateFlow(BeatFrame())
  val beatFrame: StateFlow<BeatFrame> = _beatFrame.asStateFlow()

  private var liveFftBass = 0f
  private var liveFftMid = 0f
  private var liveFftTreble = 0f
  private var liveFftBars = FloatArray(24)
  private var lastLiveFftTimestampMs = 0L

  private var rollingBandAverage = 0.15f
  private var currentBeatImpulse = 0f
  private var lastBeatPeakMs = 0L

  fun attachSession(audioSessionId: Int, hasRecordAudioPermission: Boolean) {
    if (!hasRecordAudioPermission || audioSessionId <= 0) {
      release()
      return
    }
    if (attachedSessionId == audioSessionId && visualizer != null) {
      return
    }
    release()
    try {
      val vis = Visualizer(audioSessionId)
      val captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(512)
      vis.captureSize = captureSize
      vis.setDataCaptureListener(
          object : Visualizer.OnDataCaptureListener {
            override fun onWaveFormDataCapture(
                visualizer: Visualizer?,
                waveform: ByteArray?,
                samplingRate: Int,
            ) = Unit

            override fun onFftDataCapture(
                visualizer: Visualizer?,
                fft: ByteArray?,
                samplingRate: Int,
            ) {
              if (fft == null || fft.size < 8) return
              processFft(fft)
            }
          },
          Visualizer.getMaxCaptureRate() / 2,
          false,
          true,
      )
      vis.enabled = true
      visualizer = vis
      attachedSessionId = audioSessionId
    } catch (_: Throwable) {
      release()
    }
  }

  private fun processFft(fft: ByteArray) {
    val numBins = fft.size / 2
    if (numBins <= 4) return

    val magnitudes = FloatArray(numBins)
    var totalEnergy = 0f
    for (k in 1 until numBins) {
      val real = fft[2 * k].toFloat()
      val imag = fft[2 * k + 1].toFloat()
      val mag = hypot(real, imag)
      val dbNorm = (log10(1f + mag) / 2.2f).coerceIn(0f, 1f)
      magnitudes[k] = dbNorm
      totalEnergy += dbNorm
    }

    if (totalEnergy < 0.05f) {
      return
    }

    // Bass: low bins, Mid: middle bins, Treble: upper bins
    val bassEnd = (numBins * 0.12f).toInt().coerceAtLeast(3)
    val midEnd = (numBins * 0.48f).toInt().coerceAtLeast(bassEnd + 2)

    val bassAvg = (1 until bassEnd).map { magnitudes[it] }.average().toFloat()
    val midAvg = (bassEnd until midEnd).map { magnitudes[it] }.average().toFloat()
    val trebleAvg = (midEnd until numBins).map { magnitudes[it] }.average().toFloat()

    val bars = FloatArray(24)
    for (b in 0 until 24) {
      val startRatio = (b / 24f).pow(1.45f)
      val endRatio = ((b + 1) / 24f).pow(1.45f)
      val sIdx = (1 + (startRatio * (numBins - 2)).toInt()).coerceIn(1, numBins - 1)
      val eIdx = (1 + (endRatio * (numBins - 2)).toInt()).coerceIn(sIdx + 1, numBins)
      var sum = 0f
      for (idx in sIdx until eIdx) sum += magnitudes[idx]
      bars[b] = (sum / (eIdx - sIdx).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    liveFftBass = bassAvg.coerceIn(0f, 1f)
    liveFftMid = midAvg.coerceIn(0f, 1f)
    liveFftTreble = trebleAvg.coerceIn(0f, 1f)
    liveFftBars = bars
    lastLiveFftTimestampMs = System.currentTimeMillis()
  }

  fun stepFrame(
      isPlaying: Boolean,
      positionMs: Long,
      trackBpm: Int,
      manualBpmOverride: Int,
      beatBand: BeatBand,
      sensitivity: Float,
  ) {
    val effectiveBpm = (if (manualBpmOverride in 40..220) manualBpmOverride else trackBpm).coerceIn(40, 220)
    if (!isPlaying) {
      currentBeatImpulse *= 0.85f
      val prev = _beatFrame.value
      _beatFrame.value =
          prev.copy(
              bass = prev.bass * 0.86f,
              mid = prev.mid * 0.86f,
              treble = prev.treble * 0.86f,
              overall = prev.overall * 0.86f,
              beatImpulse = currentBeatImpulse,
              spectrumBars = prev.spectrumBars.map { it * 0.85f },
              effectiveBpm = effectiveBpm,
          )
      return
    }

    val now = System.currentTimeMillis()
    val hasFreshFft = (now - lastLiveFftTimestampMs) < 350L

    // Compute BPM phase (0f..1f per beat)
    val beatDurationMs = 60_000f / effectiveBpm.toFloat()
    val beatPhase = ((positionMs % beatDurationMs.toLong()).toFloat() / beatDurationMs).coerceIn(0f, 1f)
    val tempoPulse = exp(-beatPhase * 4.5f)

    val bass: Float
    val mid: Float
    val treble: Float
    val bars: List<Float>

    if (hasFreshFft) {
      bass = (liveFftBass * sensitivity).coerceIn(0f, 1f)
      mid = (liveFftMid * sensitivity).coerceIn(0f, 1f)
      treble = (liveFftTreble * sensitivity).coerceIn(0f, 1f)
      bars = liveFftBars.map { (it * sensitivity).coerceIn(0f, 1f) }
    } else {
      // Rhythmic Tempo Beat Sync fallback (ensures smooth motion even without Visualizer HAL)
      val t = positionMs / 1000f
      val eighthPhase = ((positionMs % (beatDurationMs * 0.5f).toLong()).toFloat() / (beatDurationMs * 0.5f))
      bass = (tempoPulse * 0.85f * sensitivity).coerceIn(0f, 1f)
      mid = ((0.35f + 0.45f * sin(t * 3.1f) * 0.5f + 0.35f * tempoPulse) * sensitivity).coerceIn(0f, 1f)
      treble = ((exp(-eighthPhase * 5.0f) * 0.72f) * sensitivity).coerceIn(0f, 1f)
      bars =
          List(24) { idx ->
            val norm = idx / 23f
            val weight =
                when {
                  norm < 0.28f -> bass
                  norm < 0.68f -> mid
                  else -> treble
                }
            val wave = 0.65f + 0.35f * sin(t * (4f + idx * 0.35f) + idx * 0.5f)
            (weight * wave).coerceIn(0.04f, 1f)
          }
    }

    val targetEnergy =
        when (beatBand) {
          BeatBand.BASS -> bass
          BeatBand.VOCAL_MID -> mid
          BeatBand.TREBLE -> treble
          BeatBand.FULL_MIX -> (bass * 0.45f + mid * 0.35f + treble * 0.2f)
        }

    rollingBandAverage = rollingBandAverage * 0.90f + targetEnergy * 0.10f
    val minBeatIntervalMs = (beatDurationMs * 0.45f).toLong().coerceAtLeast(180L)

    val triggeredByFft =
        hasFreshFft &&
            targetEnergy > rollingBandAverage * 1.24f &&
            targetEnergy > 0.22f &&
            (now - lastBeatPeakMs) > minBeatIntervalMs
    val triggeredByTempo = !hasFreshFft && beatPhase < 0.14f && (now - lastBeatPeakMs) > minBeatIntervalMs

    if (triggeredByFft || triggeredByTempo) {
      currentBeatImpulse = (0.72f + targetEnergy * 0.35f).coerceIn(0.65f, 1f)
      lastBeatPeakMs = now
    } else {
      currentBeatImpulse *= 0.86f
    }

    val overall = (bass * 0.42f + mid * 0.38f + treble * 0.20f).coerceIn(0f, 1f)
    _beatFrame.value =
        BeatFrame(
            bass = bass,
            mid = mid,
            treble = treble,
            overall = overall,
            beatImpulse = currentBeatImpulse,
            beatPhase = beatPhase,
            spectrumBars = bars,
            isLiveFft = hasFreshFft,
            effectiveBpm = effectiveBpm,
        )
  }

  fun release() {
    try {
      visualizer?.enabled = false
      visualizer?.release()
    } catch (_: Throwable) {
    } finally {
      visualizer = null
      attachedSessionId = -1
    }
  }
}
