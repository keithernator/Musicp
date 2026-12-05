package com.example.audio

import android.content.Context
import com.example.R
import com.example.lyrics.LyricsParser
import com.example.model.TrackItem
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

object ProceduralSynthAudioGenerator {

  private const val SAMPLE_RATE = 22050

  private data class DemoSpec(
      val id: String,
      val fileName: String,
      val title: String,
      val artist: String,
      val album: String,
      val bpm: Int,
      val durationSec: Int,
      val style: SynthStyle,
      val coverResId: Int,
      val lrc: String,
  )

  private enum class SynthStyle {
    SYNTHWAVE,
    LOFI,
    CYBER_BASS,
  }

  private val demos =
      listOf(
          DemoSpec(
              id = "demo_neon_horizon",
              fileName = "demo_neon_horizon.wav",
              title = "Neon Horizon",
              artist = "LyriPulse Synth",
              album = "Electric Pulse Vol. 1",
              bpm = 124,
              durationSec = 36,
              style = SynthStyle.SYNTHWAVE,
              coverResId = R.drawable.img_cover_synthwave_1796471264453,
              lrc =
                  """
                  [00:00.20] Neon skyline wakes beneath the night
                  [00:03.80] Silver frequencies begin to ignite
                  [00:07.60] Feel the kick drum lifting off the floor
                  [00:11.40] Every lyric floating higher than before
                  [00:15.20] Pulse in sync with the laser horizon glow
                  [00:19.00] Drift in zero gravity where soundwaves flow
                  [00:22.80] Bassline echoes through the midnight air
                  [00:26.60] Glowing words suspended everywhere
                  [00:30.40] Hold the rhythm till the final fade
                  [00:33.80] Dancing inside the spectrum we made
                  """
                      .trimIndent(),
          ),
          DemoSpec(
              id = "demo_midnight_rain",
              fileName = "demo_midnight_rain.wav",
              title = "Midnight Rain",
              artist = "Amber Window",
              album = "24HR Tape Loops",
              bpm = 92,
              durationSec = 36,
              style = SynthStyle.LOFI,
              coverResId = R.drawable.img_cover_lofi_1796471265053,
              lrc =
                  """
                  [00:00.40] Raindrops trace the glass at two AM
                  [00:04.50] Warm amber chords breathing slow again
                  [00:08.80] City lights blur into golden streams
                  [00:13.10] Softly floating through quiet neon dreams
                  [00:17.40] Every snare lands like a gentle sigh
                  [00:21.70] Paper lanterns drifting across the sky
                  [00:26.00] Turn the page and let the tempo sway
                  [00:30.30] Midnight lingers till the break of day
                  """
                      .trimIndent(),
          ),
          DemoSpec(
              id = "demo_hyperdrive",
              fileName = "demo_hyperdrive.wav",
              title = "Hyperdrive Core",
              artist = "Prism Kinetic",
              album = "Subharmonic",
              bpm = 138,
              durationSec = 36,
              style = SynthStyle.CYBER_BASS,
              coverResId = R.drawable.img_cover_cyber_1796471264527,
              lrc =
                  """
                  [00:00.20] Lock the signal into overdrive
                  [00:03.40] Sub-bass shockwaves coming alive
                  [00:06.80] Emerald rings spinning faster now
                  [00:10.20] Kinetic motion breaking every vow
                  [00:13.60] Rise with the beat on the ultraviolet tide
                  [00:17.20] Nowhere to pause and nowhere to hide
                  [00:20.80] Shatter the silence with crystalline fire
                  [00:24.40] Floating lyrics climbing ever higher
                  [00:28.00] Hold the frequency at maximum peak
                  [00:31.60] Pure resonance is all that we seek
                  """
                      .trimIndent(),
          ),
      )

  fun ensureDemoTracks(context: Context): List<TrackItem> {
    val dir = File(context.filesDir, "demo_audio").apply { mkdirs() }
    return demos.map { spec ->
      val wavFile = File(dir, spec.fileName)
      if (!wavFile.exists() || wavFile.length() < 1024L) {
        writeWavFile(wavFile, spec.bpm, spec.durationSec, spec.style)
      }
      val durationMs = spec.durationSec * 1000L
      TrackItem(
          id = spec.id,
          title = spec.title,
          artist = spec.artist,
          album = spec.album,
          uriString = wavFile.toURI().toString(),
          durationMs = durationMs,
          bpm = spec.bpm,
          coverResId = spec.coverResId,
          lyrics = LyricsParser.parse(spec.lrc, durationMs),
          rawLyricsText = spec.lrc,
          isBuiltIn = true,
          sourceLabel = "Built-in Synth",
      )
    }
  }

  private fun writeWavFile(file: File, bpm: Int, durationSec: Int, style: SynthStyle) {
    val totalSamples = SAMPLE_RATE * durationSec
    val dataSize = totalSamples * 2
    val beatDurationSec = 60.0 / bpm
    val chordProg =
        when (style) {
          SynthStyle.SYNTHWAVE ->
              arrayOf(
                  doubleArrayOf(220.0, 261.63, 329.63), // Am
                  doubleArrayOf(174.61, 220.0, 261.63), // F
                  doubleArrayOf(130.81, 196.0, 261.63), // C
                  doubleArrayOf(196.0, 246.94, 293.66), // G
              )
          SynthStyle.LOFI ->
              arrayOf(
                  doubleArrayOf(174.61, 220.0, 261.63, 329.63), // Fmaj7
                  doubleArrayOf(164.81, 196.0, 246.94, 293.66), // Em7
                  doubleArrayOf(146.83, 174.61, 220.0, 261.63), // Dm7
                  doubleArrayOf(130.81, 164.81, 196.0, 246.94), // Cmaj7
              )
          SynthStyle.CYBER_BASS ->
              arrayOf(
                  doubleArrayOf(146.83, 220.0, 293.66), // Dm
                  doubleArrayOf(155.56, 233.08, 311.13), // Ebm
                  doubleArrayOf(130.81, 196.0, 261.63), // Cm
                  doubleArrayOf(116.54, 174.61, 233.08), // Bb
              )
        }

    BufferedOutputStream(FileOutputStream(file), 32768).use { out ->
      // RIFF/WAV header
      out.write("RIFF".toByteArray())
      out.writeIntLE(36 + dataSize)
      out.write("WAVE".toByteArray())
      out.write("fmt ".toByteArray())
      out.writeIntLE(16) // PCM chunk size
      out.writeShortLE(1) // PCM format
      out.writeShortLE(1) // Mono
      out.writeIntLE(SAMPLE_RATE)
      out.writeIntLE(SAMPLE_RATE * 2) // Byte rate
      out.writeShortLE(2) // Block align
      out.writeShortLE(16) // Bits per sample
      out.write("data".toByteArray())
      out.writeIntLE(dataSize)

      var noiseSeed = 1337L
      val chunk = ByteArray(4096)
      var chunkPos = 0

      for (i in 0 until totalSamples) {
        val t = i.toDouble() / SAMPLE_RATE
        val beatIndex = (t / beatDurationSec).toInt()
        val beatPos = (t % beatDurationSec) / beatDurationSec
        val barBeat = beatIndex % 4
        val chord = chordProg[(beatIndex / 4) % chordProg.size]

        // 1. Punchy kick on every beat (or 1 & 3 for LoFi with syncopation)
        val hasKick =
            when (style) {
              SynthStyle.LOFI -> barBeat == 0 || barBeat == 2 || (barBeat == 3 && beatPos > 0.5)
              else -> true
            }
        val kickLocalT =
            if (style == SynthStyle.LOFI && barBeat == 3 && beatPos > 0.5) {
              (beatPos - 0.5) * beatDurationSec
            } else {
              beatPos * beatDurationSec
            }
        val kick =
            if (hasKick && kickLocalT < 0.28) {
              val pitch = 42.0 + 130.0 * exp(-kickLocalT * 28.0)
              sin(2.0 * PI * pitch * kickLocalT) * exp(-kickLocalT * 11.0) * 0.72
            } else 0.0

        // 2. Snare / Clap on beats 1 and 3 (backbeat)
        noiseSeed = (noiseSeed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        val whiteNoise = ((noiseSeed and 0xFFFF).toDouble() / 32768.0) - 1.0
        val snareT = beatPos * beatDurationSec
        val snare =
            if ((barBeat == 1 || barBeat == 3) && snareT < 0.16) {
              val body = sin(2.0 * PI * 190.0 * snareT) * exp(-snareT * 24.0)
              (whiteNoise * 0.55 + body * 0.45) * exp(-snareT * 18.0) * 0.45
            } else 0.0

        // 3. Hi-hat on 8th notes
        val eighthPos = (t % (beatDurationSec * 0.5))
        val hihat =
            if (eighthPos < 0.045) {
              whiteNoise * exp(-eighthPos * 90.0) * (if (style == SynthStyle.LOFI) 0.09 else 0.16)
            } else 0.0

        // 4. Bassline (octave below root)
        val bassFreq = chord[0] * 0.5
        val bassGate =
            when (style) {
              SynthStyle.SYNTHWAVE -> (1.0 - (t % (beatDurationSec * 0.5)) / (beatDurationSec * 0.5)).pow(0.4)
              SynthStyle.CYBER_BASS -> 0.5 + 0.5 * sin(2.0 * PI * (bpm / 60.0) * 2.0 * t)
              SynthStyle.LOFI -> exp(-beatPos * 1.4)
            }
        val bassWave =
            (sin(2.0 * PI * bassFreq * t) * 0.7 +
                sin(2.0 * PI * bassFreq * 2.0 * t) * 0.25) * bassGate * 0.34

        // 5. Lush chord pad + rhythmic arp
        var pad = 0.0
        for (freq in chord) {
          pad += sin(2.0 * PI * freq * t)
        }
        pad = (pad / chord.size) * 0.22 * (0.75 + 0.25 * sin(2.0 * PI * 0.5 * t))

        val arpStep = ((t / (beatDurationSec * 0.25)).toInt()) % chord.size
        val arpLocal = t % (beatDurationSec * 0.25)
        val arpFreq = chord[arpStep] * 2.0
        val arp =
            sin(2.0 * PI * arpFreq * t) *
                exp(-arpLocal * 9.0) *
                (if (style == SynthStyle.LOFI) 0.08 else 0.18)

        // Master fade in/out
        val fade =
            when {
              t < 0.15 -> t / 0.15
              t > durationSec - 0.5 -> ((durationSec - t) / 0.5).coerceAtLeast(0.0)
              else -> 1.0
            }

        val mixed = ((kick + snare + hihat + bassWave + pad + arp) * fade).coerceIn(-0.98, 0.98)
        val pcm = (mixed * 32767.0).toInt().toShort()
        chunk[chunkPos++] = (pcm.toInt() and 0xFF).toByte()
        chunk[chunkPos++] = ((pcm.toInt() shr 8) and 0xFF).toByte()
        if (chunkPos == chunk.size) {
          out.write(chunk, 0, chunkPos)
          chunkPos = 0
        }
      }
      if (chunkPos > 0) {
        out.write(chunk, 0, chunkPos)
      }
    }
  }

  private fun BufferedOutputStream.writeIntLE(value: Int) {
    write(value and 0xFF)
    write((value shr 8) and 0xFF)
    write((value shr 16) and 0xFF)
    write((value shr 24) and 0xFF)
  }

  private fun BufferedOutputStream.writeShortLE(value: Int) {
    write(value and 0xFF)
    write((value shr 8) and 0xFF)
  }
}
