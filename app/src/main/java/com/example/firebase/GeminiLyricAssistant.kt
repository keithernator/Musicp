package com.example.firebase

import android.util.Log
import com.example.model.BeatBand
import com.example.model.LyricFontChoice
import com.example.model.MotionMode
import com.example.model.PlayerConfig
import com.example.model.StagePalette
import com.example.model.TextEffectMode
import com.example.model.TrackItem
import com.example.model.VisualizerStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiLyricAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
    listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
    )

sealed interface AiTaskState<out T> {
  data object Idle : AiTaskState<Nothing>
  data object Loading : AiTaskState<Nothing>
  data class Streaming(val partialText: String) : AiTaskState<Nothing>
  data class Success<T>(val data: T) : AiTaskState<T>
  data class Error(val message: String) : AiTaskState<Nothing>
}

data class AiFxPresetResult(
    val updatedConfig: PlayerConfig,
    val summary: String,
)

class GeminiLyricAssistant {

  private val fxPresetSchema =
      Schema.obj(
          properties =
              mapOf(
                  "motionMode" to
                      Schema.enumeration(
                          values = MotionMode.entries.map { it.name },
                          description = "Floating lyric physics preset",
                      ),
                  "textEffectMode" to
                      Schema.enumeration(
                          values = TextEffectMode.entries.map { it.name },
                          description = "White-glow text animation style",
                      ),
                  "visualizerStyle" to
                      Schema.enumeration(
                          values = VisualizerStyle.entries.map { it.name },
                          description = "Monochrome canvas visualizer style",
                      ),
                  "beatBand" to
                      Schema.enumeration(
                          values = BeatBand.entries.map { it.name },
                          description = "Frequency band driving beat impulses",
                      ),
                  "fontChoice" to
                      Schema.enumeration(
                          values = LyricFontChoice.entries.map { it.name },
                          description = "Display typeface for floating lyrics",
                      ),
                  "palette" to
                      Schema.enumeration(
                          values = StagePalette.entries.map { it.name },
                          description = "Monochrome white-glow tone",
                      ),
                  "beatSensitivity" to
                      Schema.double(description = "Beat detection multiplier between 0.5 and 1.8"),
                  "motionIntensity" to
                      Schema.double(description = "Floating bounce amplitude between 0.3 and 1.8"),
                  "whiteGlowIntensity" to
                      Schema.double(description = "White glow bloom between 0.5 and 1.9"),
                  "rationale" to
                      Schema.string(description = "One concise sentence explaining the FX preset"),
              ),
      )

  private fun createLyricModel(modelName: String, level: ThinkingLevel): GenerativeModel =
      Firebase.ai.generativeModel(
          modelName = modelName,
          generationConfig =
              generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
              },
          systemInstruction =
              content {
                text(
                    "You are a concise music lyricist and LRC timing engineer for LyriPulse. " +
                        "Output ONLY valid timestamped [mm:ss.xx] LRC lines without markdown code fences or commentary.",
                )
              },
      )

  private val primaryLyricModel by lazy {
    createLyricModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackLyricModel by lazy {
    createLyricModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private fun createFxPresetModel(modelName: String, level: ThinkingLevel): GenerativeModel =
      Firebase.ai.generativeModel(
          modelName = modelName,
          generationConfig =
              generationConfig {
                responseMimeType = "application/json"
                responseSchema = fxPresetSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
              },
          systemInstruction =
              content {
                text(
                    "You design monochrome beat-synced lyric FX presets for LyriPulse. " +
                        "Choose motion, text effect, visualizer, beat band, font, and numeric intensities matching the song tempo and mood.",
                )
              },
      )

  private val primaryFxModel by lazy {
    createFxPresetModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackFxModel by lazy {
    createFxPresetModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
          TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
      primary: GenerativeModel,
      fallback: GenerativeModel,
      block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  fun streamGeneratedLrcLyrics(
      track: TrackItem,
      durationMs: Long,
      promptNote: String,
      translateMode: Boolean,
  ): Flow<AiTaskState<String>> = flow {
    emit(AiTaskState.Loading)
    val safeSec = ((if (durationMs > 1000L) durationMs else 40_000L) / 1000L).coerceIn(20L, 600L)
    val prompt =
        if (translateMode && track.rawLyricsText.isNotBlank()) {
          """
          Transform or translate the following lyrics for "${track.title}" by ${track.artist} (${track.bpm} BPM, ${safeSec}s total).
          Instruction: ${promptNote.ifBlank { "Translate to natural English while preserving rhythm and timestamps" }}
          Existing lyrics:
          ${track.rawLyricsText.take(4000)}
          Output ONLY valid [mm:ss.xx] LRC lines within 00:00.00 to ${"%02d:%02d.00".format(safeSec / 60, safeSec % 60)}.
          """.trimIndent()
        } else {
          """
          Write original beat-synced [mm:ss.xx] LRC lyrics for a track titled "${track.title}" by ${track.artist}.
          Tempo: ${track.bpm} BPM. Duration: ${safeSec} seconds.
          Theme / vibe: ${promptNote.ifBlank { "Atmospheric night drive, rhythmic pulse, glowing light" }}.
          Include 8 to 14 evocative, concise lines spaced cleanly across 00:00.50 to ${"%02d:%02d.00".format((safeSec - 2) / 60, (safeSec - 2) % 60)}.
          Output ONLY [mm:ss.xx] LRC lines.
          """.trimIndent()
        }

    try {
      val fullText =
          runWithFallback(primaryLyricModel, fallbackLyricModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
              val delta = chunk.text
              if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                emit(AiTaskState.Streaming(accumulated.toString()))
              }
            }
            accumulated.toString().trim()
          }

      if (fullText.isBlank()) {
        emit(AiTaskState.Error("Gemini returned an empty response. Try another prompt."))
      } else {
        emit(AiTaskState.Success(fullText))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Lyrics generation timed out after fallback attempt", e)
      emit(AiTaskState.Error("Gemini lyrics generation timed out. Please try again."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini lyrics generation failed", e)
      emit(AiTaskState.Error(e.localizedMessage ?: "Failed to generate lyrics with Gemini."))
    }
  }

  suspend fun recommendFxPreset(
      track: TrackItem?,
      effectiveBpm: Int,
      currentConfig: PlayerConfig,
      vibePrompt: String,
  ): AiTaskState<AiFxPresetResult> {
    val trackTitle = track?.title ?: "Ambient Mix"
    val trackArtist = track?.artist ?: "Unknown Artist"
    val sampleLyrics =
        track?.lyrics?.take(4)?.joinToString(" / ") { it.text }.orEmpty()

    val prompt =
        """
        Design the best floating lyric & visualizer preset for:
        Track: "$trackTitle" by $trackArtist
        Tempo: $effectiveBpm BPM
        Sample lyrics: ${sampleLyrics.ifBlank { "Instrumental / minimal beat" }}
        User vibe request: ${vibePrompt.ifBlank { "Auto-match the song's tempo and mood" }}
        """.trimIndent()

    return try {
      val jsonString =
          runWithFallback(primaryFxModel, fallbackFxModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
              buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
          }
      if (jsonString.isBlank()) {
        return AiTaskState.Error("Gemini returned an empty FX configuration.")
      }

      val json = JSONObject(jsonString)
      val nextConfig =
          currentConfig.copy(
              motionMode = enumValueOrDefault(json.optString("motionMode"), currentConfig.motionMode),
              textEffectMode =
                  enumValueOrDefault(json.optString("textEffectMode"), currentConfig.textEffectMode),
              visualizerStyle =
                  enumValueOrDefault(json.optString("visualizerStyle"), currentConfig.visualizerStyle),
              beatBand = enumValueOrDefault(json.optString("beatBand"), currentConfig.beatBand),
              fontChoice = enumValueOrDefault(json.optString("fontChoice"), currentConfig.fontChoice),
              palette = enumValueOrDefault(json.optString("palette"), currentConfig.palette),
              beatSensitivity =
                  json.optDouble("beatSensitivity", currentConfig.beatSensitivity.toDouble())
                      .toFloat()
                      .coerceIn(0.4f, 2.0f),
              motionIntensity =
                  json.optDouble("motionIntensity", currentConfig.motionIntensity.toDouble())
                      .toFloat()
                      .coerceIn(0f, 2.0f),
              whiteGlowIntensity =
                  json.optDouble("whiteGlowIntensity", currentConfig.whiteGlowIntensity.toDouble())
                      .toFloat()
                      .coerceIn(0.3f, 2.0f),
          )
      val rationale = json.optString("rationale").ifBlank { "Applied Gemini FX preset for $trackTitle." }
      AiTaskState.Success(AiFxPresetResult(nextConfig, rationale))
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "FX preset generation timed out after fallback attempt", e)
      AiTaskState.Error("Gemini FX tuning timed out. Please try again.")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini FX preset generation failed", e)
      AiTaskState.Error(e.localizedMessage ?: "Failed to generate FX preset with Gemini.")
    }
  }
}

private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T {
  if (raw.isNullOrBlank()) return default
  return enumValues<T>().firstOrNull { it.name == raw } ?: default
}
