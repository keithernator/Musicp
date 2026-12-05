package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.firebase.AiTaskState
import com.example.lyrics.LyricsParser
import com.example.model.LyricLine
import com.example.model.TrackItem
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsEditorSheet(
    track: TrackItem,
    isPlaying: Boolean,
    positionMs: Long,
    stageColors: StageColors,
    aiLyricsState: AiTaskState<String>,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onImportLyricsFile: () -> Unit,
    onGenerateAiLyrics: (promptNote: String, translateMode: Boolean) -> Unit,
    onResetAiState: () -> Unit,
    onSaveLyricsAndBpm: (rawLyrics: String, bpm: Int) -> Unit,
    onSaveTappedLyrics: (lines: List<LyricLine>, bpm: Int) -> Unit,
    onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedTab by remember { mutableIntStateOf(0) }
  var rawText by remember(track.id, track.rawLyricsText) { mutableStateOf(track.rawLyricsText) }
  var aiPrompt by remember(track.id) { mutableStateOf("") }
  var bpm by remember(track.id, track.bpm) { mutableIntStateOf(track.bpm) }
  val tapTimestamps = remember { mutableStateListOf<Long>() }

  LaunchedEffect(aiLyricsState) {
    when (aiLyricsState) {
      is AiTaskState.Streaming -> rawText = aiLyricsState.partialText
      is AiTaskState.Success -> rawText = aiLyricsState.data
      else -> Unit
    }
  }

  val plainLinesForSync =
      remember(rawText) {
        val parsed = LyricsParser.parseLrc(rawText)
        if (parsed.isNotEmpty()) {
          parsed.map { it.text }
        } else {
          rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }
      }
  val syncedLines = remember(track.id) { mutableStateListOf<LyricLine>() }
  var syncCursor by remember(track.id) { mutableIntStateOf(0) }

  ModalBottomSheet(
      onDismissRequest = {
        onResetAiState()
        onDismiss()
      },
      sheetState = sheetState,
      containerColor = CharcoalSurface,
  ) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
              text = "Lyrics & Beat Timing",
              style = MaterialTheme.typography.titleLarge,
              color = WhiteGlow,
          )
          Text(
              text = track.title,
              style = MaterialTheme.typography.bodyMedium,
              color = GraySecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close lyrics editor", tint = GraySecondary)
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // BPM Controls + Tap Tempo
      Row(
          modifier =
              Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(CharcoalCard)
                  .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
                  .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("Track Tempo", style = MaterialTheme.typography.labelSmall, color = GrayMuted)
          Text("$bpm BPM", style = MaterialTheme.typography.titleMedium, color = WhiteGlow)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { bpm = (bpm - 1).coerceAtLeast(40) }) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease BPM", tint = GraySecondary)
          }
          IconButton(onClick = { bpm = (bpm + 1).coerceAtMost(220) }) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase BPM", tint = GraySecondary)
          }
          FilledTonalButton(
              onClick = {
                val now = System.currentTimeMillis()
                if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > 2500L) {
                  tapTimestamps.clear()
                }
                tapTimestamps.add(now)
                if (tapTimestamps.size > 6) tapTimestamps.removeAt(0)
                if (tapTimestamps.size >= 2) {
                  val diffs = tapTimestamps.zipWithNext { a, b -> b - a }
                  val avgMs = diffs.average()
                  if (avgMs > 0.0) {
                    bpm = (60_000.0 / avgMs).toInt().coerceIn(40, 220)
                  }
                }
              },
              colors =
                  ButtonDefaults.filledTonalButtonColors(
                      containerColor = CharcoalElevated,
                      contentColor = WhiteGlow,
                  ),
              modifier = Modifier.testTag("tap_tempo_button"),
          ) {
            Text("Tap Tempo")
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      TabRow(
          selectedTabIndex = selectedTab,
          containerColor = Color.Transparent,
          contentColor = WhiteGlow,
          indicator = { tabPositions ->
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                color = WhiteGlow,
            )
          },
      ) {
        Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Paste / .LRC") },
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Live Tap-to-Sync") },
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      if (selectedTab == 0) {
        val isAiBusy =
            aiLyricsState is AiTaskState.Loading || aiLyricsState is AiTaskState.Streaming
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CharcoalCard)
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
              value = aiPrompt,
              onValueChange = { aiPrompt = it },
              placeholder = { Text("Vibe or language (e.g. midnight cyber, Spanish)", color = GrayMuted) },
              singleLine = true,
              colors =
                  OutlinedTextFieldDefaults.colors(
                      focusedBorderColor = WhiteGlow.copy(alpha = 0.6f),
                      unfocusedBorderColor = GraphiteBorder,
                      focusedTextColor = WhiteGlow,
                      unfocusedTextColor = SilverText,
                      cursorColor = WhiteGlow,
                  ),
              modifier = Modifier.fillMaxWidth().testTag("ai_lyrics_prompt_input"),
          )
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
                onClick = { onGenerateAiLyrics(aiPrompt, false) },
                enabled = !isAiBusy,
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = CharcoalElevated,
                        contentColor = WhiteGlow,
                    ),
                modifier = Modifier.weight(1f).height(44.dp).testTag("ai_generate_lyrics_button"),
            ) {
              if (isAiBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = WhiteGlow,
                    strokeWidth = 2.dp,
                )
              } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (isAiBusy) "Writing..." else "AI Write LRC", maxLines = 1)
            }

            if (rawText.isNotBlank()) {
              FilledTonalButton(
                  onClick = { onGenerateAiLyrics(aiPrompt, true) },
                  enabled = !isAiBusy,
                  colors =
                      ButtonDefaults.filledTonalButtonColors(
                          containerColor = CharcoalElevated,
                          contentColor = SilverText,
                      ),
                  modifier = Modifier.weight(1f).height(44.dp).testTag("ai_translate_lyrics_button"),
              ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI Format/Trans", maxLines = 1)
              }
            }
          }
          if (aiLyricsState is AiTaskState.Error) {
            Text(
                text = aiLyricsState.message,
                style = MaterialTheme.typography.bodySmall,
                color = SilverText,
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onImportLyricsFile,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("import_lrc_button"),
        ) {
          Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Import .LRC / .SRT / .TXT")
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            label = { Text("Paste LRC ([00:12.30] Line) or plain lines") },
            minLines = 6,
            maxLines = 9,
            modifier = Modifier.fillMaxWidth().testTag("lyrics_text_editor"),
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text =
                "Plain lyrics without timestamps are automatically timed across the song, or switch to Live Tap-to-Sync.",
            style = MaterialTheme.typography.bodyMedium,
            color = GrayMuted,
        )

        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = {
              onSaveLyricsAndBpm(rawText, bpm)
              onDismiss()
            },
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = WhiteGlow,
                    contentColor = PureBlack,
                ),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_lyrics_button"),
        ) {
          Text("Apply Lyrics & Tempo")
        }
      } else {
        if (plainLinesForSync.isEmpty()) {
          Box(
              modifier =
                  Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .background(CharcoalCard)
                      .border(1.dp, GraphiteBorder, RoundedCornerShape(16.dp))
                      .padding(24.dp),
              contentAlignment = Alignment.Center,
          ) {
            Text(
                text =
                    "Paste your lyric lines in the first tab, then come back here to tap each line in sync with the beat.",
                style = MaterialTheme.typography.bodyMedium,
                color = GraySecondary,
            )
          }
        } else {
          Row(
              modifier =
                  Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .background(CharcoalCard)
                      .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
                      .padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = onTogglePlayPause) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = WhiteGlow,
                )
              }
              Text(
                  text = formatMs(positionMs),
                  style = MaterialTheme.typography.labelLarge,
                  color = WhiteGlow,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                  onClick = {
                    if (syncedLines.isNotEmpty() && syncCursor > 0) {
                      syncedLines.removeAt(syncedLines.lastIndex)
                      syncCursor--
                    }
                  },
                  enabled = syncedLines.isNotEmpty(),
              ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo last stamp",
                    tint = if (syncedLines.isNotEmpty()) WhiteGlow else GrayMuted,
                )
              }
              IconButton(
                  onClick = {
                    syncedLines.clear()
                    syncCursor = 0
                    onSeekTo(0L)
                  },
              ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Restart sync", tint = GraySecondary)
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          LazyColumn(
              modifier = Modifier.fillMaxWidth().height(210.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            itemsIndexed(plainLinesForSync) { idx, lineText ->
              val stamped = syncedLines.getOrNull(idx)
              val isNext = idx == syncCursor
              Row(
                  modifier =
                      Modifier.fillMaxWidth()
                          .clip(RoundedCornerShape(12.dp))
                          .background(if (isNext) CharcoalElevated else CharcoalCard)
                          .border(
                              width = 1.dp,
                              color = if (isNext) WhiteGlow.copy(alpha = 0.6f) else GraphiteBorder,
                              shape = RoundedCornerShape(12.dp),
                          )
                          .padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                    text = lineText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isNext) WhiteGlow else SilverText,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text =
                        stamped?.let { formatMs(it.timestampMs) }
                            ?: if (isNext) "NEXT" else "--:--",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (stamped != null) WhiteGlow else GrayMuted,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
                onClick = {
                  if (syncCursor < plainLinesForSync.size) {
                    syncedLines.add(
                        LyricLine(
                            timestampMs = positionMs,
                            text = plainLinesForSync[syncCursor],
                        ),
                    )
                    syncCursor++
                  }
                },
                enabled = syncCursor < plainLinesForSync.size,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = CharcoalElevated,
                        contentColor = WhiteGlow,
                    ),
                modifier = Modifier.weight(1.4f).height(52.dp).testTag("stamp_line_button"),
            ) {
              Icon(Icons.Rounded.TouchApp, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                  if (syncCursor < plainLinesForSync.size) "Stamp Line ${syncCursor + 1}"
                  else "All Lines Synced",
              )
            }

            Button(
                onClick = {
                  if (syncedLines.isNotEmpty()) {
                    onSaveTappedLyrics(syncedLines.toList(), bpm)
                    onDismiss()
                  }
                },
                enabled = syncedLines.isNotEmpty(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = WhiteGlow,
                        contentColor = PureBlack,
                    ),
                modifier = Modifier.weight(1f).height(52.dp).testTag("save_tapped_sync_button"),
            ) {
              Text("Save Sync")
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

fun formatMs(ms: Long): String {
  val totalSec = (ms.coerceAtLeast(0L) / 1000L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
