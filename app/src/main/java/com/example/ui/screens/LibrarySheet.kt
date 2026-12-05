package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TrackItem
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StageColors
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySheet(
    tracks: List<TrackItem>,
    currentTrackIndex: Int,
    stageColors: StageColors,
    onSelectTrack: (Int) -> Unit,
    onPickLocalAudio: () -> Unit,
    onAddStreamUrl: (title: String, artist: String, url: String, bpm: Int, rawLyrics: String) -> Unit,
    onEditTrackLyrics: (Int) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showUrlDialog by remember { mutableStateOf(false) }

  ModalBottomSheet(
      onDismissRequest = onDismiss,
      sheetState = sheetState,
      containerColor = ObsidianSurface,
  ) {
    Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp),
    ) {
      Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
              text = "Music & Lyrics Library",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary,
          )
          Text(
              text = "MP3, WAV, FLAC, M4A, OGG, or any audio stream URL",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close library", tint = TextSecondary)
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Import action bar
      Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
            onClick = onPickLocalAudio,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = stageColors.primary,
                    contentColor = ObsidianVoid,
                ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_audio_button"),
        ) {
          Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Pick Any Audio")
        }

        FilledTonalButton(
            onClick = { showUrlDialog = true },
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = ObsidianCard,
                    contentColor = stageColors.secondary,
                ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("add_stream_url_button"),
        ) {
          Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Stream URL")
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      LazyColumn(
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        itemsIndexed(tracks, key = { _, item -> item.id }) { index, track ->
          val isSelected = index == currentTrackIndex
          Row(
              modifier =
                  Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(18.dp))
                      .background(
                          if (isSelected) stageColors.primary.copy(alpha = 0.14f) else ObsidianCard,
                      )
                      .border(
                          width = 1.dp,
                          color =
                              if (isSelected) stageColors.primary.copy(alpha = 0.5f)
                              else Color.White.copy(alpha = 0.06f),
                          shape = RoundedCornerShape(18.dp),
                      )
                      .clickable {
                        onSelectTrack(index)
                        onDismiss()
                      }
                      .padding(12.dp)
                      .testTag("track_row_${track.id}"),
              verticalAlignment = Alignment.CenterVertically,
          ) {
            TrackArtwork(track = track, stageColors = stageColors, size = 54.dp, cornerRadius = 12.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelected) {
                  Icon(
                      imageVector = Icons.Rounded.GraphicEq,
                      contentDescription = "Now playing",
                      tint = stageColors.primary,
                      modifier = Modifier.size(16.dp).padding(end = 4.dp),
                  )
                }
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) stageColors.primary else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                  text = track.artist,
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetadataBadge(text = track.sourceLabel, tint = stageColors.secondary)
                MetadataBadge(text = "${track.bpm} BPM", tint = TextSecondary)
                MetadataBadge(
                    text =
                        if (track.lyrics.isEmpty()) "No lyrics"
                        else "${track.lyrics.size} lines",
                    tint = if (track.lyrics.isEmpty()) TextMuted else stageColors.primary,
                )
              }
            }

            IconButton(
                onClick = { onEditTrackLyrics(index) },
                modifier = Modifier.testTag("edit_lyrics_${track.id}"),
            ) {
              Icon(
                  imageVector = Icons.Rounded.EditNote,
                  contentDescription = "Edit or sync lyrics",
                  tint = TextSecondary,
              )
            }

            if (!track.isBuiltIn) {
              IconButton(
                  onClick = { onDeleteTrack(track.id) },
                  modifier = Modifier.testTag("delete_track_${track.id}"),
              ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove track",
                    tint = TextMuted,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showUrlDialog) {
    AddStreamUrlDialog(
        stageColors = stageColors,
        onDismiss = { showUrlDialog = false },
        onConfirm = { title, artist, url, bpm, lyrics ->
          showUrlDialog = false
          onAddStreamUrl(title, artist, url, bpm, lyrics)
          onDismiss()
        },
    )
  }
}

@Composable
private fun MetadataBadge(text: String, tint: Color) {
  Box(
      modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .padding(horizontal = 7.dp, vertical = 2.dp),
  ) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = tint,
    )
  }
}

@Composable
private fun AddStreamUrlDialog(
    stageColors: StageColors,
    onDismiss: () -> Unit,
    onConfirm: (title: String, artist: String, url: String, bpm: Int, rawLyrics: String) -> Unit,
) {
  var url by remember { mutableStateOf("") }
  var title by remember { mutableStateOf("") }
  var artist by remember { mutableStateOf("") }
  var bpmText by remember { mutableStateOf("120") }
  var lyrics by remember { mutableStateOf("") }

  AlertDialog(
      onDismissRequest = onDismiss,
      containerColor = ObsidianSurface,
      title = {
        Text("Add Any Audio Stream URL", color = TextPrimary)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
              value = url,
              onValueChange = { url = it },
              label = { Text("Audio URL (MP3, WAV, AAC, M3U8, FLAC)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("stream_url_input"),
          )
          OutlinedTextField(
              value = title,
              onValueChange = { title = it },
              label = { Text("Track Title (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text("Artist") },
                singleLine = true,
                modifier = Modifier.weight(1.4f),
            )
            OutlinedTextField(
                value = bpmText,
                onValueChange = { bpmText = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("BPM") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.8f),
            )
          }
          OutlinedTextField(
              value = lyrics,
              onValueChange = { lyrics = it },
              label = { Text("LRC or Plain Lyrics (optional)") },
              minLines = 3,
              maxLines = 5,
              modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
            onClick = {
              val bpm = bpmText.toIntOrNull()?.coerceIn(40, 220) ?: 120
              onConfirm(title, artist, url, bpm, lyrics)
            },
            enabled = url.trim().startsWith("http", ignoreCase = true),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = stageColors.primary,
                    contentColor = ObsidianVoid,
                ),
            modifier = Modifier.testTag("confirm_stream_url_button"),
        ) {
          Text("Play Stream")
        }
      },
      dismissButton = {
        TextButton(onClick = onDismiss) {
          Text("Cancel", color = TextSecondary)
        }
      },
  )
}
