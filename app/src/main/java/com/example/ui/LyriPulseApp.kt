package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.LyriPulseViewModel
import com.example.ui.components.BeatVisualizerCanvas
import com.example.ui.components.FloatingLyricsStage
import com.example.ui.components.TrackArtwork
import com.example.ui.screens.ConfigStudioSheet
import com.example.ui.screens.LibrarySheet
import com.example.ui.screens.LyricsEditorSheet
import com.example.ui.screens.formatMs
import com.example.ui.theme.LyriPulseTheme
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StageColors
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.toStageColors
import kotlinx.coroutines.delay

@Composable
fun LyriPulseApp(viewModel: LyriPulseViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  val stageColors = uiState.config.palette.toStageColors()

  var showConfigSheet by remember { mutableStateOf(false) }
  var showLibrarySheet by remember { mutableStateOf(false) }
  var editingLyricsTrackIndex by remember { mutableStateOf<Int?>(null) }

  // Runtime permission for real-time Visualizer FFT
  val audioPermissionLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission(),
      ) { granted ->
        viewModel.updateRecordAudioPermission(granted)
      }

  LaunchedEffect(Unit) {
    val hasPerm =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    viewModel.updateRecordAudioPermission(hasPerm)
  }

  // Zero-permission SAF Audio File Picker (supports any audio MIME)
  val pickAudioLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.OpenDocument(),
      ) { uri ->
        if (uri != null) {
          viewModel.importAudioUri(uri)
        }
      }

  // Zero-permission SAF Lyrics File Picker (.lrc, .srt, .txt)
  var pendingLyricsTargetTrackId by remember { mutableStateOf<String?>(null) }
  val pickLyricsLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.OpenDocument(),
      ) { uri ->
        val targetId = pendingLyricsTargetTrackId
        if (uri != null && targetId != null) {
          viewModel.importLyricsFile(uri, targetId)
        }
      }

  LaunchedEffect(uiState.statusToast) {
    if (uiState.statusToast != null) {
      delay(2600L)
      viewModel.clearToast()
    }
  }

  // Handle back button gracefully across overlays and focus mode
  BackHandler(
      enabled =
          showConfigSheet ||
              showLibrarySheet ||
              editingLyricsTrackIndex != null ||
              uiState.config.stageFocusMode,
  ) {
    when {
      editingLyricsTrackIndex != null -> editingLyricsTrackIndex = null
      showConfigSheet -> showConfigSheet = false
      showLibrarySheet -> showLibrarySheet = false
      uiState.config.stageFocusMode -> viewModel.updateConfig { it.copy(stageFocusMode = false) }
    }
  }

  LyriPulseTheme(palette = uiState.config.palette) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianVoid,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        // 1. Live Beat Visualizer Canvas Background
        BeatVisualizerCanvas(
            beatFrame = uiState.beatFrame,
            visualizerStyle = uiState.config.visualizerStyle,
            stageColors = stageColors,
            motionIntensity = uiState.config.motionIntensity,
            isPlaying = uiState.playback.isPlaying,
            showVisualizer = uiState.config.showVisualizer,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Main Foreground Stage Layout
        val currentTrack = uiState.currentTrack
        val effectiveDurationMs =
            when {
              uiState.playback.durationMs > 0L -> uiState.playback.durationMs
              (currentTrack?.durationMs ?: 0L) > 0L -> currentTrack!!.durationMs
              else -> 1L
            }

        Column(
            modifier =
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          // Top Header HUD
          AnimatedVisibility(
              visible = !uiState.config.stageFocusMode,
              enter = fadeIn() + slideInVertically { -it / 2 },
              exit = fadeOut() + slideOutVertically { -it / 2 },
          ) {
            StageTopBar(
                track = currentTrack,
                stageColors = stageColors,
                beatImpulse = uiState.beatFrame.beatImpulse,
                isLiveFft = uiState.beatFrame.isLiveFft,
                effectiveBpm = uiState.beatFrame.effectiveBpm,
                motionLabel = uiState.config.motionMode.label,
                onOpenLibrary = { showLibrarySheet = true },
                onImportAudio = { pickAudioLauncher.launch(arrayOf("audio/*")) },
                onEnterFocusMode = { viewModel.updateConfig { it.copy(stageFocusMode = true) } },
            )
          }

          // Center Floating Lyrics Stage
          Box(
              modifier = Modifier.weight(1f).fillMaxWidth(),
              contentAlignment = Alignment.Center,
          ) {
            FloatingLyricsStage(
                lyrics = currentTrack?.lyrics.orEmpty(),
                positionMs = uiState.playback.positionMs,
                durationMs = effectiveDurationMs,
                isPlaying = uiState.playback.isPlaying,
                beatFrame = uiState.beatFrame,
                config = uiState.config,
                stageColors = stageColors,
                onSeekToLine = { timestampMs -> viewModel.seekTo(timestampMs) },
                onOpenLyricsEditor = {
                  if (currentTrack != null) {
                    editingLyricsTrackIndex = uiState.currentTrackIndex
                  }
                },
            )

            // Focus mode minimal restore pill in top-right
            if (uiState.config.stageFocusMode) {
              Row(
                  modifier =
                      Modifier.align(Alignment.TopEnd)
                          .padding(16.dp)
                          .clip(RoundedCornerShape(50))
                          .background(ObsidianSurface.copy(alpha = 0.65f))
                          .border(
                              1.dp,
                              Color.White.copy(alpha = 0.12f),
                              RoundedCornerShape(50),
                          )
                          .clickable { viewModel.updateConfig { it.copy(stageFocusMode = false) } }
                          .minimumInteractiveComponentSize()
                          .padding(horizontal = 14.dp, vertical = 8.dp)
                          .testTag("exit_focus_button"),
                  verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                    imageVector = Icons.Rounded.FullscreenExit,
                    contentDescription = "Exit stage focus",
                    tint = stageColors.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Show Controls",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                )
              }
            }
          }

          // Bottom Transport & Studio Dock
          AnimatedVisibility(
              visible = !uiState.config.stageFocusMode,
              enter = fadeIn() + slideInVertically { it / 2 },
              exit = fadeOut() + slideOutVertically { it / 2 },
          ) {
            StageBottomDeck(
                positionMs = uiState.playback.positionMs,
                durationMs = effectiveDurationMs,
                isPlaying = uiState.playback.isPlaying,
                isBuffering = uiState.playback.isBuffering,
                beatImpulse = uiState.beatFrame.beatImpulse,
                stageColors = stageColors,
                onSeekTo = viewModel::seekTo,
                onTogglePlayPause = viewModel::togglePlayPause,
                onPrevious = { viewModel.previousTrack(autoPlay = true) },
                onNext = { viewModel.nextTrack(autoPlay = true) },
                onOpenConfig = { showConfigSheet = true },
                onOpenLyricsEditor = {
                  if (currentTrack != null) {
                    editingLyricsTrackIndex = uiState.currentTrackIndex
                  }
                },
                onOpenLibrary = { showLibrarySheet = true },
            )
          }
        }

        // Error or Toast Feedback Banner
        val activeError = uiState.playback.errorMessage
        val activeToast = uiState.statusToast
        if (activeError != null || activeToast != null) {
          Snackbar(
              modifier =
                  Modifier.align(Alignment.TopCenter)
                      .statusBarsPadding()
                      .padding(horizontal = 16.dp, vertical = 72.dp),
              containerColor = ObsidianCard,
              contentColor = TextPrimary,
              action = {
                if (activeError != null) {
                  TextButton(onClick = viewModel::clearPlaybackError) {
                    Text("Dismiss", color = stageColors.primary)
                  }
                }
              },
          ) {
            Text(activeError ?: activeToast ?: "")
          }
        }

        // Sheets
        if (showConfigSheet) {
          ConfigStudioSheet(
              config = uiState.config,
              stageColors = stageColors,
              hasRecordAudioPermission = uiState.hasRecordAudioPermission,
              isLiveFftActive = uiState.beatFrame.isLiveFft,
              effectiveBpm = uiState.beatFrame.effectiveBpm,
              onUpdateConfig = viewModel::updateConfig,
              onRequestRecordPermission = {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              },
              onDismiss = { showConfigSheet = false },
          )
        }

        if (showLibrarySheet) {
          LibrarySheet(
              tracks = uiState.tracks,
              currentTrackIndex = uiState.currentTrackIndex,
              stageColors = stageColors,
              onSelectTrack = { idx -> viewModel.selectTrack(idx, autoPlay = true) },
              onPickLocalAudio = { pickAudioLauncher.launch(arrayOf("audio/*")) },
              onAddStreamUrl = viewModel::addStreamUrl,
              onEditTrackLyrics = { idx ->
                showLibrarySheet = false
                editingLyricsTrackIndex = idx
              },
              onDeleteTrack = viewModel::removeCustomTrack,
              onDismiss = { showLibrarySheet = false },
          )
        }

        val editTrack = editingLyricsTrackIndex?.let { uiState.tracks.getOrNull(it) }
        if (editTrack != null) {
          LyricsEditorSheet(
              track = editTrack,
              isPlaying = uiState.playback.isPlaying,
              positionMs = uiState.playback.positionMs,
              stageColors = stageColors,
              onTogglePlayPause = viewModel::togglePlayPause,
              onSeekTo = viewModel::seekTo,
              onImportLyricsFile = {
                pendingLyricsTargetTrackId = editTrack.id
                pickLyricsLauncher.launch(arrayOf("text/*", "application/octet-stream"))
              },
              onSaveLyricsAndBpm = { raw, bpm ->
                viewModel.updateTrackLyricsAndBpm(editTrack.id, raw, bpm)
              },
              onSaveTappedLyrics = { lines, bpm ->
                viewModel.applyTappedSyncedLyrics(editTrack.id, lines, bpm)
              },
              onDismiss = { editingLyricsTrackIndex = null },
          )
        }
      }
    }
  }
}

@Composable
private fun StageTopBar(
    track: com.example.model.TrackItem?,
    stageColors: StageColors,
    beatImpulse: Float,
    isLiveFft: Boolean,
    effectiveBpm: Int,
    motionLabel: String,
    onOpenLibrary: () -> Unit,
    onImportAudio: () -> Unit,
    onEnterFocusMode: () -> Unit,
) {
  Row(
      modifier =
          Modifier.fillMaxWidth()
              .widthIn(max = 720.dp)
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(ObsidianSurface.copy(alpha = 0.72f))
              .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    TrackArtwork(
        track = track,
        stageColors = stageColors,
        size = 46.dp,
        cornerRadius = 12.dp,
        modifier =
            Modifier.clickable(onClick = onOpenLibrary)
                .graphicsLayer {
                  val s = 1f + beatImpulse * 0.06f
                  scaleX = s
                  scaleY = s
                },
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f).clickable(onClick = onOpenLibrary)) {
      Text(
          text = track?.title ?: "Select a Track",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier =
                Modifier.size(7.dp)
                    .graphicsLayer {
                      val s = 1f + beatImpulse * 0.6f
                      scaleX = s
                      scaleY = s
                    }
                    .clip(CircleShape)
                    .background(if (isLiveFft) stageColors.primary else stageColors.secondary),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${track?.artist ?: "LyriPulse"} • $effectiveBpm BPM • $motionLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
      }
    }

    IconButton(
        onClick = onImportAudio,
        modifier = Modifier.testTag("top_import_audio_button"),
    ) {
      Icon(
          imageVector = Icons.Rounded.AudioFile,
          contentDescription = "Pick any audio file",
          tint = stageColors.primary,
      )
    }

    IconButton(
        onClick = onEnterFocusMode,
        modifier = Modifier.testTag("enter_focus_button"),
    ) {
      Icon(
          imageVector = Icons.Rounded.Fullscreen,
          contentDescription = "Stage focus mode",
          tint = TextSecondary,
      )
    }
  }
}

@Composable
private fun StageBottomDeck(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    beatImpulse: Float,
    stageColors: StageColors,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenConfig: () -> Unit,
    onOpenLyricsEditor: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .widthIn(max = 640.dp)
              .padding(horizontal = 16.dp, vertical = 12.dp)
              .clip(RoundedCornerShape(26.dp))
              .background(ObsidianSurface.copy(alpha = 0.80f))
              .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(26.dp))
              .padding(horizontal = 18.dp, vertical = 12.dp),
  ) {
    // Timeline slider
    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    Slider(
        value = sliderFraction,
        onValueChange = { f -> onSeekTo((f * safeDuration).toLong()) },
        colors =
            SliderDefaults.colors(
                thumbColor = stageColors.primary,
                activeTrackColor = stageColors.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
            ),
        modifier = Modifier.fillMaxWidth().height(28.dp).testTag("seek_slider"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
          text = formatMs(positionMs),
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
      )
      Text(
          text = formatMs(durationMs),
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Transport Controls
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
          onClick = onOpenLibrary,
          modifier = Modifier.size(48.dp).testTag("open_library_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = "Open library",
            tint = TextSecondary,
        )
      }

      IconButton(
          onClick = onPrevious,
          modifier = Modifier.size(48.dp).testTag("previous_track_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous track",
            tint = TextPrimary,
            modifier = Modifier.size(30.dp),
        )
      }

      // Pulsing Play/Pause Orb
      Box(
          modifier =
              Modifier.size(60.dp)
                  .graphicsLayer {
                    val s = 1f + beatImpulse * 0.11f
                    scaleX = s
                    scaleY = s
                  }
                  .clip(CircleShape)
                  .background(
                      Brush.linearGradient(listOf(stageColors.primary, stageColors.secondary)),
                  )
                  .clickable(onClick = onTogglePlayPause)
                  .testTag("play_pause_button"),
          contentAlignment = Alignment.Center,
      ) {
        if (isBuffering) {
          CircularProgressIndicator(
              color = ObsidianVoid,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(24.dp),
          )
        } else {
          Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = ObsidianVoid,
              modifier = Modifier.size(32.dp),
          )
        }
      }

      IconButton(
          onClick = onNext,
          modifier = Modifier.size(48.dp).testTag("next_track_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = "Next track",
            tint = TextPrimary,
            modifier = Modifier.size(30.dp),
        )
      }

      IconButton(
          onClick = onOpenConfig,
          modifier = Modifier.size(48.dp).testTag("open_config_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "FX and beat configurations",
            tint = stageColors.primary,
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Quick Bottom Utility Pills
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      QuickDeckPill(
          icon = Icons.Rounded.Tune,
          label = "FX & Beat Studio",
          tint = stageColors.primary,
          onClick = onOpenConfig,
          modifier = Modifier.weight(1f).testTag("pill_fx_studio"),
      )
      QuickDeckPill(
          icon = Icons.Rounded.EditNote,
          label = "Lyrics & Tap-Sync",
          tint = stageColors.secondary,
          onClick = onOpenLyricsEditor,
          modifier = Modifier.weight(1f).testTag("pill_lyrics_sync"),
      )
    }
  }
}

@Composable
private fun QuickDeckPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  Row(
      modifier =
          modifier
              .clip(RoundedCornerShape(14.dp))
              .background(ObsidianCard.copy(alpha = 0.85f))
              .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
              .clickable(onClick = onClick)
              .minimumInteractiveComponentSize()
              .padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
  }
}
