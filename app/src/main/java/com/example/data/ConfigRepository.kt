package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.lyrics.LyricsParser
import com.example.model.BeatBand
import com.example.model.LyricFontChoice
import com.example.model.MotionMode
import com.example.model.PlayerConfig
import com.example.model.StagePalette
import com.example.model.TextEffectMode
import com.example.model.TrackItem
import com.example.model.VisualizerStyle
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.configDataStore: DataStore<Preferences> by preferencesDataStore(name = "lyripulse_config")

class ConfigRepository(private val context: Context) {

  private object Keys {
    val MOTION_MODE = stringPreferencesKey("motion_mode")
    val TEXT_EFFECT = stringPreferencesKey("text_effect")
    val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
    val BEAT_BAND = stringPreferencesKey("beat_band")
    val FONT_CHOICE = stringPreferencesKey("font_choice")
    val PALETTE = stringPreferencesKey("palette")
    val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
    val BEAT_SENSITIVITY = floatPreferencesKey("beat_sensitivity")
    val MOTION_INTENSITY = floatPreferencesKey("motion_intensity")
    val WHITE_GLOW_INTENSITY = floatPreferencesKey("white_glow_intensity")
    val LYRIC_OFFSET_MS = longPreferencesKey("lyric_offset_ms")
    val MANUAL_BPM = intPreferencesKey("manual_bpm")
    val SCATTER_SCREEN = booleanPreferencesKey("scatter_screen")
    val SHOW_VISUALIZER = booleanPreferencesKey("show_visualizer")
    val STAGE_FOCUS_MODE = booleanPreferencesKey("stage_focus_mode")
    val LOOP_TRACK = booleanPreferencesKey("loop_track")
    val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
    val OVERLAY_TOP_OFFSET_DP = floatPreferencesKey("overlay_top_offset_dp")
    val OVERLAY_FONT_SIZE_SP = floatPreferencesKey("overlay_font_size_sp")
  }

  val configFlow: Flow<PlayerConfig> =
      context.configDataStore.data.map { prefs ->
        PlayerConfig(
            motionMode = enumValueOrDefault(prefs[Keys.MOTION_MODE], MotionMode.KINETIC_BOUNCE),
            textEffectMode = enumValueOrDefault(prefs[Keys.TEXT_EFFECT], TextEffectMode.NEON_GLOW),
            visualizerStyle =
                enumValueOrDefault(prefs[Keys.VISUALIZER_STYLE], VisualizerStyle.AURORA_RINGS),
            beatBand = enumValueOrDefault(prefs[Keys.BEAT_BAND], BeatBand.BASS),
            fontChoice = enumValueOrDefault(prefs[Keys.FONT_CHOICE], LyricFontChoice.SPACE_GROTESK),
            palette = enumValueOrDefault(prefs[Keys.PALETTE], StagePalette.PURE_WHITE),
            fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 28f,
            beatSensitivity = prefs[Keys.BEAT_SENSITIVITY] ?: 1.15f,
            motionIntensity = prefs[Keys.MOTION_INTENSITY] ?: 1.15f,
            whiteGlowIntensity = prefs[Keys.WHITE_GLOW_INTENSITY] ?: 1.25f,
            lyricOffsetMs = prefs[Keys.LYRIC_OFFSET_MS] ?: 0L,
            manualBpmOverride = prefs[Keys.MANUAL_BPM] ?: 0,
            scatterAcrossScreen = prefs[Keys.SCATTER_SCREEN] ?: true,
            showVisualizer = prefs[Keys.SHOW_VISUALIZER] ?: true,
            stageFocusMode = prefs[Keys.STAGE_FOCUS_MODE] ?: false,
            loopTrack = prefs[Keys.LOOP_TRACK] ?: true,
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
            overlayTopOffsetDp = prefs[Keys.OVERLAY_TOP_OFFSET_DP] ?: 28f,
            overlayFontSizeSp = prefs[Keys.OVERLAY_FONT_SIZE_SP] ?: 19f,
        )
      }

  suspend fun saveConfig(config: PlayerConfig) {
    context.configDataStore.edit { prefs ->
      prefs[Keys.MOTION_MODE] = config.motionMode.name
      prefs[Keys.TEXT_EFFECT] = config.textEffectMode.name
      prefs[Keys.VISUALIZER_STYLE] = config.visualizerStyle.name
      prefs[Keys.BEAT_BAND] = config.beatBand.name
      prefs[Keys.FONT_CHOICE] = config.fontChoice.name
      prefs[Keys.PALETTE] = config.palette.name
      prefs[Keys.FONT_SIZE_SP] = config.fontSizeSp
      prefs[Keys.BEAT_SENSITIVITY] = config.beatSensitivity
      prefs[Keys.MOTION_INTENSITY] = config.motionIntensity
      prefs[Keys.WHITE_GLOW_INTENSITY] = config.whiteGlowIntensity
      prefs[Keys.LYRIC_OFFSET_MS] = config.lyricOffsetMs
      prefs[Keys.MANUAL_BPM] = config.manualBpmOverride
      prefs[Keys.SCATTER_SCREEN] = config.scatterAcrossScreen
      prefs[Keys.SHOW_VISUALIZER] = config.showVisualizer
      prefs[Keys.STAGE_FOCUS_MODE] = config.stageFocusMode
      prefs[Keys.LOOP_TRACK] = config.loopTrack
      prefs[Keys.OVERLAY_ENABLED] = config.overlayEnabled
      prefs[Keys.OVERLAY_TOP_OFFSET_DP] = config.overlayTopOffsetDp
      prefs[Keys.OVERLAY_FONT_SIZE_SP] = config.overlayFontSizeSp
    }
  }

  private val customTracksFile: File
    get() = File(context.filesDir, "custom_tracks.json")

  private val lyricsOverridesFile: File
    get() = File(context.filesDir, "lyrics_overrides.json")

  suspend fun loadCustomTracks(): List<TrackItem> =
      withContext(Dispatchers.IO) {
        val file = customTracksFile
        if (!file.exists()) return@withContext emptyList()
        try {
          val arr = JSONArray(file.readText())
          buildList {
            for (i in 0 until arr.length()) {
              val obj = arr.getJSONObject(i)
              val durationMs = obj.optLong("durationMs", 0L)
              val rawLyrics = obj.optString("rawLyricsText", "")
              add(
                  TrackItem(
                      id = obj.getString("id"),
                      title = obj.getString("title"),
                      artist = obj.optString("artist", "Unknown Artist"),
                      album = obj.optString("album", "Imported Audio"),
                      uriString = obj.getString("uriString"),
                      durationMs = durationMs,
                      bpm = obj.optInt("bpm", 120),
                      artCachePath = obj.optString("artCachePath", "").ifEmpty { null },
                      rawLyricsText = rawLyrics,
                      lyrics = LyricsParser.parse(rawLyrics, durationMs),
                      isBuiltIn = false,
                      sourceLabel = obj.optString("sourceLabel", "Device Audio"),
                  ),
              )
            }
          }
        } catch (_: Throwable) {
          emptyList()
        }
      }

  suspend fun saveCustomTracks(tracks: List<TrackItem>) =
      withContext(Dispatchers.IO) {
        val arr = JSONArray()
        tracks.filter { !it.isBuiltIn }.forEach { track ->
          arr.put(
              JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
                put("uriString", track.uriString)
                put("durationMs", track.durationMs)
                put("bpm", track.bpm)
                if (!track.artCachePath.isNullOrEmpty()) {
                  put("artCachePath", track.artCachePath)
                }
                put("rawLyricsText", track.rawLyricsText)
                put("sourceLabel", track.sourceLabel)
              },
          )
        }
        customTracksFile.writeText(arr.toString())
      }

  suspend fun loadBuiltInLyricsOverrides(): Map<String, Pair<String, Int>> =
      withContext(Dispatchers.IO) {
        val file = lyricsOverridesFile
        if (!file.exists()) return@withContext emptyMap()
        try {
          val root = JSONObject(file.readText())
          val map = mutableMapOf<String, Pair<String, Int>>()
          root.keys().forEach { key ->
            val obj = root.getJSONObject(key)
            map[key] = obj.optString("rawLyrics", "") to obj.optInt("bpm", 120)
          }
          map
        } catch (_: Throwable) {
          emptyMap()
        }
      }

  suspend fun saveBuiltInLyricsOverride(trackId: String, rawLyrics: String, bpm: Int) =
      withContext(Dispatchers.IO) {
        val root =
            if (lyricsOverridesFile.exists()) {
              try {
                JSONObject(lyricsOverridesFile.readText())
              } catch (_: Throwable) {
                JSONObject()
              }
            } else {
              JSONObject()
            }
        root.put(
            trackId,
            JSONObject().apply {
              put("rawLyrics", rawLyrics)
              put("bpm", bpm)
            },
        )
        lyricsOverridesFile.writeText(root.toString())
      }

  private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T {
    if (raw == null) return default
    return enumValues<T>().firstOrNull { it.name == raw } ?: default
  }
}
