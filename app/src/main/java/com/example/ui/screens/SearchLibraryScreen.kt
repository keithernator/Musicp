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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TrackItem
import com.example.ui.components.TrackArtwork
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

@Composable
fun SearchLibraryScreen(
    tracks: List<TrackItem>,
    currentTrackIndex: Int,
    stageColors: StageColors,
    onSelectTrack: (Int) -> Unit,
    onPickMultipleAudioFiles: () -> Unit,
    onAddStreamUrl: (title: String, artist: String, url: String, bpm: Int, rawLyrics: String) -> Unit,
    onEditTrackLyrics: (Int) -> Unit,
    onDeleteTrack: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
  var query by remember { mutableStateOf("") }
  var showUrlDialog by remember { mutableStateOf(false) }

  val filteredEntries =
      remember(tracks, query) {
        val q = query.trim().lowercase()
        tracks.mapIndexedNotNull { originalIndex, track ->
          if (q.isEmpty()) {
            IndexedTrackMatch(originalIndex, track, matchedLyricLine = null)
          } else {
            val metaMatch =
                track.title.lowercase().contains(q) ||
                    track.artist.lowercase().contains(q) ||
                    track.album.lowercase().contains(q) ||
                    track.sourceLabel.lowercase().contains(q)
            val lyricMatch = track.lyrics.firstOrNull { it.text.lowercase().contains(q) }?.text
            if (metaMatch || lyricMatch != null) {
              IndexedTrackMatch(originalIndex, track, matchedLyricLine = lyricMatch)
            } else {
              null
            }
          }
        }
      }

  Column(
      modifier = modifier.fillMaxSize().background(PureBlack).padding(horizontal = 16.dp),
  ) {
    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "Search & Files",
        style = MaterialTheme.typography.headlineMedium,
        color = WhiteGlow,
    )
    Text(
        text = "Find songs or lyrics, and add music files from your device",
        style = MaterialTheme.typography.bodyMedium,
        color = GraySecondary,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Minimal Search Input
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = {
          Text("Search tracks, artists, or lyrics...", color = GrayMuted)
        },
        leadingIcon = {
          Icon(Icons.Rounded.Search, contentDescription = "Search", tint = GraySecondary)
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = GraySecondary)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CharcoalSurface,
                unfocusedContainerColor = CharcoalSurface,
                focusedBorderColor = WhiteGlow.copy(alpha = 0.55f),
                unfocusedBorderColor = GraphiteBorder,
                focusedTextColor = WhiteGlow,
                unfocusedTextColor = SilverText,
                cursorColor = WhiteGlow,
            ),
        modifier = Modifier.fillMaxWidth().testTag("search_tracks_input"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Add Music From Files + Stream URL row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
          onClick = onPickMultipleAudioFiles,
          shape = RoundedCornerShape(14.dp),
          colors =
              ButtonDefaults.buttonColors(
                  containerColor = WhiteGlow,
                  contentColor = PureBlack,
              ),
          modifier = Modifier.weight(1.35f).height(48.dp).testTag("pick_audio_button"),
      ) {
        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add Music from Files", maxLines = 1, overflow = TextOverflow.Ellipsis)
      }

      OutlinedButton(
          onClick = { showUrlDialog = true },
          shape = RoundedCornerShape(14.dp),
          colors =
              ButtonDefaults.outlinedButtonColors(
                  containerColor = CharcoalCard,
                  contentColor = SilverText,
              ),
          modifier = Modifier.weight(0.85f).height(48.dp).testTag("add_stream_url_button"),
      ) {
        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("URL", maxLines = 1)
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    if (filteredEntries.isEmpty()) {
      Box(
          modifier =
              Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(CharcoalSurface)
                  .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                  .padding(28.dp),
          contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = GrayMuted,
              modifier = Modifier.size(36.dp),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Text(
              text = "No matching tracks or lyrics",
              style = MaterialTheme.typography.titleMedium,
              color = SilverText,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
              text = "Try another keyword or add audio files from your device.",
              style = MaterialTheme.typography.bodyMedium,
              color = GrayMuted,
          )
        }
      }
    } else {
      LazyColumn(
          contentPadding = PaddingValues(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
      ) {
        items(filteredEntries, key = { it.track.id }) { entry ->
          val track = entry.track
          val isSelected = entry.originalIndex == currentTrackIndex
          Row(
              modifier =
                  Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .background(if (isSelected) CharcoalElevated else CharcoalCard)
                      .border(
                          width = 1.dp,
                          color = if (isSelected) WhiteGlow.copy(alpha = 0.55f) else GraphiteBorder,
                          shape = RoundedCornerShape(16.dp),
                      )
                      .clickable { onSelectTrack(entry.originalIndex) }
                      .padding(12.dp)
                      .testTag("track_row_${track.id}"),
              verticalAlignment = Alignment.CenterVertically,
          ) {
            TrackArtwork(
                track = track,
                stageColors = stageColors,
                size = 52.dp,
                cornerRadius = 12.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelected) {
                  Icon(
                      imageVector = Icons.Rounded.GraphicEq,
                      contentDescription = "Now playing",
                      tint = WhiteGlow,
                      modifier = Modifier.size(16.dp).padding(end = 4.dp),
                  )
                }
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) WhiteGlow else SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                  text = track.artist,
                  style = MaterialTheme.typography.bodyMedium,
                  color = GraySecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
              )
              if (entry.matchedLyricLine != null) {
                Text(
                    text = "\"${entry.matchedLyricLine}\"",
                    style = MaterialTheme.typography.labelSmall,
                    color = WhiteGlow.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
              } else {
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  MonoBadge(text = track.sourceLabel)
                  MonoBadge(text = "${track.bpm} BPM")
                  MonoBadge(
                      text =
                          if (track.lyrics.isEmpty()) "No lyrics"
                          else "${track.lyrics.size} lines",
                  )
                }
              }
            }

            IconButton(
                onClick = { onEditTrackLyrics(entry.originalIndex) },
                modifier = Modifier.testTag("edit_lyrics_${track.id}"),
            ) {
              Icon(
                  imageVector = Icons.Rounded.EditNote,
                  contentDescription = "Edit or sync lyrics",
                  tint = GraySecondary,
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
                    tint = GrayMuted,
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
        onDismiss = { showUrlDialog = false },
        onConfirm = { title, artist, url, bpm, lyrics ->
          showUrlDialog = false
          onAddStreamUrl(title, artist, url, bpm, lyrics)
        },
    )
  }
}

private data class IndexedTrackMatch(
    val originalIndex: Int,
    val track: TrackItem,
    val matchedLyricLine: String?,
)

@Composable
private fun MonoBadge(text: String) {
  Box(
      modifier =
          Modifier.clip(RoundedCornerShape(6.dp))
              .background(CharcoalSurface)
              .border(1.dp, GraphiteBorder, RoundedCornerShape(6.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = GraySecondary,
    )
  }
}

@Composable
private fun AddStreamUrlDialog(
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
      containerColor = CharcoalSurface,
      title = { Text("Add Audio Stream URL", color = WhiteGlow) },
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
                    containerColor = WhiteGlow,
                    contentColor = PureBlack,
                ),
            modifier = Modifier.testTag("confirm_stream_url_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Play Stream")
        }
      },
      dismissButton = {
        TextButton(onClick = onDismiss) {
          Text("Cancel", color = GraySecondary)
        }
      },
  )
}
