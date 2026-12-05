package com.example.audio

import android.media.audiofx.Visualizer
import com.example.model.BeatBand
import com.example.model.BeatFrame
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
  private val liveFftBars = FloatArray(24)
  private var magnitudesScratch = FloatArray(512)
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
      val range = Visualizer.getCaptureSizeRange()
      val minSize = range.getOrElse(0) { 128 }
      val maxSize = range.getOrElse(1) { 1024 }
      vis.captureSize = 512.coerceIn(minSize, maxSize)
      val captureRate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1000)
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
          captureRate,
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

    if (magnitudesScratch.size < numBins) {
      magnitudesScratch = FloatArray(numBins)
    }

    var totalEnergy = 0f
    for (k in 1 until numBins) {
      val real = fft[2 * k].toFloat()
      val imag = fft[2 * k + 1].toFloat()
      val mag = hypot(real, imag)
      val dbNorm = (log10(1f + mag) / 2.2f).coerceIn(0f, 1f)
      magnitudesScratch[k] = dbNorm
      totalEnergy += dbNorm
    }

    if (totalEnergy < 0.05f) {
      return
    }

    val bassEnd = (numBins * 0.12f).toInt().coerceAtLeast(3)
    val midEnd = (numBins * 0.48f).toInt().coerceAtLeast(bassEnd + 2)

    var bassSum = 0f
    for (i in 1 until bassEnd) bassSum += magnitudesScratch[i]
    val bassAvg = bassSum / (bassEnd - 1).coerceAtLeast(1)

    var midSum = 0f
    for (i in bassEnd until midEnd) midSum += magnitudesScratch[i]
    val midAvg = midSum / (midEnd - bassEnd).coerceAtLeast(1)

    var trebleSum = 0f
    for (i in midEnd until numBins) trebleSum += magnitudesScratch[i]
    val trebleAvg = trebleSum / (numBins - midEnd).coerceAtLeast(1)

    for (b in 0 until 24) {
      val startRatio = (b / 24f).pow(1.45f)
      val endRatio = ((b + 1) / 24f).pow(1.45f)
      val sIdx = (1 + (startRatio * (numBins - 2)).toInt()).coerceIn(1, numBins - 1)
      val eIdx = (1 + (endRatio * (numBins - 2)).toInt()).coerceIn(sIdx + 1, numBins)
      var sum = 0f
      for (idx in sIdx until eIdx) sum += magnitudesScratch[idx]
      liveFftBars[b] = (sum / (eIdx - sIdx).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    liveFftBass = bassAvg.coerceIn(0f, 1f)
    liveFftMid = midAvg.coerceIn(0f, 1f)
    liveFftTreble = trebleAvg.coerceIn(0f, 1f)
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
    val effectiveBpm =
        (if (manualBpmOverride in 40..220) manualBpmOverride else trackBpm).coerceIn(40, 220)

    if (!isPlaying) {
      val prev = _beatFrame.value
      if (prev.overall < 0.005f && prev.beatImpulse < 0.005f && prev.effectiveBpm == effectiveBpm) {
        return
      }
      currentBeatImpulse *= 0.82f
      val decayedBars =
          if (prev.spectrumBars.any { it > 0.005f }) {
            prev.spectrumBars.map { if (it < 0.005f) 0f else it * 0.82f }
          } else {
            prev.spectrumBars
          }
      _beatFrame.value =
          prev.copy(
              bass = if (prev.bass < 0.005f) 0f else prev.bass * 0.82f,
              mid = if (prev.mid < 0.005f) 0f else prev.mid * 0.82f,
              treble = if (prev.treble < 0.005f) 0f else prev.treble * 0.82f,
              overall = if (prev.overall < 0.005f) 0f else prev.overall * 0.82f,
              beatImpulse = if (currentBeatImpulse < 0.005f) 0f else currentBeatImpulse,
              spectrumBars = decayedBars,
              effectiveBpm = effectiveBpm,
          )
      return
    }

    val safePosMs = positionMs.coerceAtLeast(0L)
    val now = System.currentTimeMillis()
    val hasFreshFft = (now - lastLiveFftTimestampMs) < 350L

    val beatDurationMs = 60_000f / effectiveBpm.toFloat()
    val beatDurationLong = beatDurationMs.toLong().coerceAtLeast(1L)
    val beatPhase = ((safePosMs % beatDurationLong).toFloat() / beatDurationMs).coerceIn(0f, 1f)
    val tempoPulse = exp(-beatPhase * 4.5f)

    val bass: Float
    val mid: Float
    val treble: Float
    val bars: List<Float>

    if (hasFreshFft) {
      bass = (liveFftBass * sensitivity).coerceIn(0f, 1f)
      mid = (liveFftMid * sensitivity).coerceIn(0f, 1f)
      treble = (liveFftTreble * sensitivity).coerceIn(0f, 1f)
      bars = List(24) { idx -> (liveFftBars[idx] * sensitivity).coerceIn(0f, 1f) }
    } else {
      val t = safePosMs / 1000f
      val halfBeatLong = (beatDurationMs * 0.5f).toLong().coerceAtLeast(1L)
      val eighthPhase = (safePosMs % halfBeatLong).toFloat() / (beatDurationMs * 0.5f)
      bass = (tempoPulse * 0.85f * sensitivity).coerceIn(0f, 1f)
      mid =
          ((0.35f + 0.45f * sin(t * 3.1f) * 0.5f + 0.35f * tempoPulse) * sensitivity).coerceIn(
              0f,
              1f,
          )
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
    val triggeredByTempo =
        !hasFreshFft && beatPhase < 0.14f && (now - lastBeatPeakMs) > minBeatIntervalMs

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
