package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.LyriPulseViewModel
import com.example.model.TrackItem
import com.example.ui.components.BeatVisualizerCanvas
import com.example.ui.components.FloatingLyricsStage
import com.example.ui.components.TrackArtwork
import com.example.ui.screens.ConfigStudioSheet
import com.example.ui.screens.LyricsEditorSheet
import com.example.ui.screens.SearchLibraryScreen
import com.example.ui.screens.formatMs
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GrayMuted
import com.example.ui.theme.GraySecondary
import com.example.ui.theme.LyriPulseTheme
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SilverText
import com.example.ui.theme.StageColors
import com.example.ui.theme.WhiteGlow
import com.example.ui.theme.toStageColors
import kotlinx.coroutines.delay

enum class MinimalMenuTab {
  HOME,
  SEARCH,
}

@Composable
fun LyriPulseApp(
    viewModel: LyriPulseViewModel,
    userDisplayName: String? = null,
    userEmail: String? = null,
    onSignOut: () -> Unit = {},
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val aiLyricsState by viewModel.aiLyricsState.collectAsStateWithLifecycle()
  val aiFxState by viewModel.aiFxState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val stageColors = uiState.config.palette.toStageColors()

  var activeTab by remember { mutableStateOf(MinimalMenuTab.HOME) }
  var showConfigSheet by remember { mutableStateOf(false) }
  var editingLyricsTrackIndex by remember { mutableStateOf<Int?>(null) }
  var waitingForOverlayGrant by remember { mutableStateOf(false) }

  // Refresh system overlay & audio permissions when returning from Android Settings
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemPermissions()
        if (waitingForOverlayGrant && Settings.canDrawOverlays(context)) {
          waitingForOverlayGrant = false
          viewModel.setOverlayEnabled(true)
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val audioPermissionLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission(),
      ) { granted ->
        viewModel.updateRecordAudioPermission(granted)
      }

  val notificationPermissionLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission(),
      ) { _ ->
      }

  // Zero-permission multi-file SAF Audio Picker (single or multiple files)
  val pickMultipleAudioLauncher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.OpenMultipleDocuments(),
      ) { uris ->
        if (uris.isNotEmpty()) {
          viewModel.importAudioUris(uris)
          activeTab = MinimalMenuTab.HOME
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

  val requestOverlayPermissionFlow = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    waitingForOverlayGrant = true
    val intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
    context.startActivity(intent)
  }

  val handleOverlayToggle: (Boolean) -> Unit = { enable ->
    if (enable && !Settings.canDrawOverlays(context)) {
      requestOverlayPermissionFlow()
    } else {
      if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
      viewModel.setOverlayEnabled(enable)
    }
  }

  LaunchedEffect(uiState.statusToast) {
    if (uiState.statusToast != null) {
      delay(2600L)
      viewModel.clearToast()
    }
  }

  BackHandler(
      enabled =
          showConfigSheet ||
              editingLyricsTrackIndex != null ||
              activeTab == MinimalMenuTab.SEARCH ||
              uiState.config.stageFocusMode,
  ) {
    when {
      editingLyricsTrackIndex != null -> editingLyricsTrackIndex = null
      showConfigSheet -> showConfigSheet = false
      activeTab == MinimalMenuTab.SEARCH -> activeTab = MinimalMenuTab.HOME
      uiState.config.stageFocusMode -> viewModel.updateConfig { it.copy(stageFocusMode = false) }
    }
  }

  LyriPulseTheme(palette = uiState.config.palette) {
    val currentTrack = uiState.currentTrack
    val effectiveDurationMs =
        when {
          uiState.playback.durationMs > 0L -> uiState.playback.durationMs
          (currentTrack?.durationMs ?: 0L) > 0L -> currentTrack!!.durationMs
          else -> 1L
        }

    Scaffold(
        containerColor = PureBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
          if (!uiState.config.stageFocusMode) {
            MinimalMonochromeBottomBar(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
            )
          }
        },
    ) { innerPadding ->
      Box(
          modifier = Modifier.fillMaxSize().background(PureBlack).padding(innerPadding),
      ) {
        when (activeTab) {
          MinimalMenuTab.HOME -> {
            // Live Monochrome Beat Visualizer Canvas
            BeatVisualizerCanvas(
                beatFrame = uiState.beatFrame,
                visualizerStyle = uiState.config.visualizerStyle,
                stageColors = stageColors,
                motionIntensity = uiState.config.motionIntensity,
                isPlaying = uiState.playback.isPlaying,
                showVisualizer = uiState.config.showVisualizer,
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .statusBarsPadding()
                        .let { mod ->
                          if (uiState.config.stageFocusMode) mod.navigationBarsPadding() else mod
                        },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              AnimatedVisibility(
                  visible = !uiState.config.stageFocusMode,
                  enter = fadeIn() + slideInVertically { -it / 2 },
                  exit = fadeOut() + slideOutVertically { -it / 2 },
              ) {
                MinimalTopBar(
                    track = currentTrack,
                    stageColors = stageColors,
                    beatImpulse = uiState.beatFrame.beatImpulse,
                    effectiveBpm = uiState.beatFrame.effectiveBpm,
                    overlayActive = uiState.config.overlayEnabled && uiState.canDrawOverlays,
                    onToggleOverlay = {
                      handleOverlayToggle(!(uiState.config.overlayEnabled && uiState.canDrawOverlays))
                    },
                    onOpenConfig = { showConfigSheet = true },
                    onEnterFocusMode = {
                      viewModel.updateConfig { it.copy(stageFocusMode = true) }
                    },
                )
              }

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

                if (uiState.config.stageFocusMode) {
                  Row(
                      modifier =
                          Modifier.align(Alignment.TopEnd)
                              .padding(16.dp)
                              .clip(RoundedCornerShape(50))
                              .background(CharcoalSurface.copy(alpha = 0.85f))
                              .border(1.dp, GraphiteBorder, RoundedCornerShape(50))
                              .clickable {
                                viewModel.updateConfig { it.copy(stageFocusMode = false) }
                              }
                              .minimumInteractiveComponentSize()
                              .padding(horizontal = 14.dp, vertical = 8.dp)
                              .testTag("exit_focus_button"),
                      verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = "Show controls",
                        tint = WhiteGlow,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Show Menu",
                        style = MaterialTheme.typography.labelLarge,
                        color = WhiteGlow,
                    )
                  }
                }
              }

              AnimatedVisibility(
                  visible = !uiState.config.stageFocusMode,
                  enter = fadeIn() + slideInVertically { it / 2 },
                  exit = fadeOut() + slideOutVertically { it / 2 },
              ) {
                MinimalPlaybackDeck(
                    positionMs = uiState.playback.positionMs,
                    durationMs = effectiveDurationMs,
                    isPlaying = uiState.playback.isPlaying,
                    isBuffering = uiState.playback.isBuffering,
                    beatImpulse = uiState.beatFrame.beatImpulse,
                    onSeekTo = viewModel::seekTo,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onPrevious = { viewModel.previousTrack(autoPlay = true) },
                    onNext = { viewModel.nextTrack(autoPlay = true) },
                    onOpenLyricsEditor = {
                      if (currentTrack != null) {
                        editingLyricsTrackIndex = uiState.currentTrackIndex
                      }
                    },
                    onOpenConfig = { showConfigSheet = true },
                )
              }
            }
          }

          MinimalMenuTab.SEARCH -> {
            SearchLibraryScreen(
                tracks = uiState.tracks,
                currentTrackIndex = uiState.currentTrackIndex,
                stageColors = stageColors,
                onSelectTrack = { idx ->
                  viewModel.selectTrack(idx, autoPlay = true)
                  activeTab = MinimalMenuTab.HOME
                },
                onPickMultipleAudioFiles = { pickMultipleAudioLauncher.launch(arrayOf("audio/*")) },
                onAddStreamUrl = { title, artist, url, bpm, lyrics ->
                  viewModel.addStreamUrl(title, artist, url, bpm, lyrics)
                  activeTab = MinimalMenuTab.HOME
                },
                onEditTrackLyrics = { idx -> editingLyricsTrackIndex = idx },
                onDeleteTrack = viewModel::removeCustomTrack,
                modifier = Modifier.statusBarsPadding(),
            )
          }
        }

        // Feedback Snackbar
        val activeError = uiState.playback.errorMessage ?: uiState.cloudSyncError
        val activeToast = uiState.statusToast
        if (activeError != null || activeToast != null) {
          Snackbar(
              modifier =
                  Modifier.align(Alignment.TopCenter)
                      .statusBarsPadding()
                      .padding(horizontal = 16.dp, vertical = 70.dp),
              containerColor = CharcoalElevated,
              contentColor = WhiteGlow,
              action = {
                if (activeError != null) {
                  TextButton(
                      onClick = {
                        viewModel.clearPlaybackError()
                        viewModel.clearCloudSyncError()
                      },
                  ) {
                    Text("Dismiss", color = WhiteGlow)
                  }
                }
              },
          ) {
            Text(activeError ?: activeToast ?: "")
          }
        }

        // FX & Overlay Config Studio Sheet
        if (showConfigSheet) {
          ConfigStudioSheet(
              config = uiState.config,
              stageColors = stageColors,
              hasRecordAudioPermission = uiState.hasRecordAudioPermission,
              canDrawOverlays = uiState.canDrawOverlays,
              isLiveFftActive = uiState.beatFrame.isLiveFft,
              effectiveBpm = uiState.beatFrame.effectiveBpm,
              userDisplayName = userDisplayName,
              userEmail = userEmail,
              isCloudSynced = uiState.isCloudSynced,
              cloudSyncError = uiState.cloudSyncError,
              aiFxState = aiFxState,
              onGenerateAiFxPreset = { vibe ->
                viewModel.applyAiFxPreset(currentTrack, uiState.beatFrame.effectiveBpm, vibe)
              },
              onUpdateConfig = viewModel::updateConfig,
              onToggleOverlay = handleOverlayToggle,
              onRequestOverlayPermission = requestOverlayPermissionFlow,
              onRequestRecordPermission = {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              },
              onSignOut = onSignOut,
              onDismiss = { showConfigSheet = false },
          )
        }

        // Lyrics & Tap-to-Sync Editor Sheet
        val editTrack = editingLyricsTrackIndex?.let { uiState.tracks.getOrNull(it) }
        if (editTrack != null) {
          LyricsEditorSheet(
              track = editTrack,
              isPlaying = uiState.playback.isPlaying,
              positionMs = uiState.playback.positionMs,
              stageColors = stageColors,
              aiLyricsState = aiLyricsState,
              onTogglePlayPause = viewModel::togglePlayPause,
              onSeekTo = viewModel::seekTo,
              onImportLyricsFile = {
                pendingLyricsTargetTrackId = editTrack.id
                pickLyricsLauncher.launch(arrayOf("text/*", "application/octet-stream"))
              },
              onGenerateAiLyrics = { note, translateMode ->
                viewModel.generateAiLyrics(
                    track = editTrack,
                    durationMs =
                        if (editTrack.durationMs > 0L) editTrack.durationMs
                        else effectiveDurationMs,
                    promptNote = note,
                    translateMode = translateMode,
                )
              },
              onResetAiState = viewModel::resetAiLyricsState,
              onSaveLyricsAndBpm = { raw, bpm ->
                viewModel.updateTrackLyricsAndBpm(editTrack.id, raw, bpm)
              },
              onSaveTappedLyrics = { lines, bpm ->
                viewModel.applyTappedSyncedLyrics(editTrack.id, lines, bpm)
              },
              onDismiss = {
                viewModel.resetAiLyricsState()
                editingLyricsTrackIndex = null
              },
          )
        }
      }
    }
  }
}

@Composable
private fun MinimalMonochromeBottomBar(
    activeTab: MinimalMenuTab,
    onSelectTab: (MinimalMenuTab) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().background(CharcoalSurface)) {
    HorizontalDivider(thickness = 1.dp, color = GraphiteBorder)
    NavigationBar(
        containerColor = CharcoalSurface,
        contentColor = WhiteGlow,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets.navigationBars,
    ) {
      NavigationBarItem(
          selected = activeTab == MinimalMenuTab.HOME,
          onClick = { onSelectTab(MinimalMenuTab.HOME) },
          icon = {
            Icon(
                imageVector =
                    if (activeTab == MinimalMenuTab.HOME) Icons.Rounded.Home
                    else Icons.Outlined.Home,
                contentDescription = "Home",
            )
          },
          label = { Text("Home") },
          colors =
              NavigationBarItemDefaults.colors(
                  selectedIconColor = PureBlack,
                  selectedTextColor = WhiteGlow,
                  indicatorColor = WhiteGlow,
                  unselectedIconColor = GrayMuted,
                  unselectedTextColor = GrayMuted,
              ),
          modifier = Modifier.testTag("nav_home_button"),
      )

      NavigationBarItem(
          selected = activeTab == MinimalMenuTab.SEARCH,
          onClick = { onSelectTab(MinimalMenuTab.SEARCH) },
          icon = {
            Icon(
                imageVector =
                    if (activeTab == MinimalMenuTab.SEARCH) Icons.Rounded.Search
                    else Icons.Outlined.Search,
                contentDescription = "Search",
            )
          },
          label = { Text("Search") },
          colors =
              NavigationBarItemDefaults.colors(
                  selectedIconColor = PureBlack,
                  selectedTextColor = WhiteGlow,
                  indicatorColor = WhiteGlow,
                  unselectedIconColor = GrayMuted,
                  unselectedTextColor = GrayMuted,
              ),
          modifier = Modifier.testTag("nav_search_button"),
      )
    }
  }
}

@Composable
private fun MinimalTopBar(
    track: TrackItem?,
    stageColors: StageColors,
    beatImpulse: Float,
    effectiveBpm: Int,
    overlayActive: Boolean,
    onToggleOverlay: () -> Unit,
    onOpenConfig: () -> Unit,
    onEnterFocusMode: () -> Unit,
) {
  Row(
      modifier =
          Modifier.fillMaxWidth()
              .widthIn(max = 720.dp)
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(CharcoalSurface.copy(alpha = 0.85f))
              .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
              .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    TrackArtwork(
        track = track,
        stageColors = stageColors,
        size = 42.dp,
        cornerRadius = 10.dp,
        modifier =
            Modifier.graphicsLayer {
              val s = 1f + beatImpulse * 0.05f
              scaleX = s
              scaleY = s
            },
    )

    Spacer(modifier = Modifier.width(10.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
          text = track?.title ?: "Select a Track",
          style = MaterialTheme.typography.titleMedium,
          color = WhiteGlow,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
      Text(
          text = "${track?.artist ?: "LyriPulse"} • $effectiveBpm BPM",
          style = MaterialTheme.typography.bodyMedium,
          color = GraySecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
    }

    // Universal Display Over Apps Pill
    Row(
        modifier =
            Modifier.clip(RoundedCornerShape(12.dp))
                .background(if (overlayActive) WhiteGlow else CharcoalCard)
                .border(1.dp, if (overlayActive) WhiteGlow else GraphiteBorder, RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleOverlay)
                .minimumInteractiveComponentSize()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("top_overlay_toggle_button"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
          imageVector = Icons.Rounded.Layers,
          contentDescription = "Display lyrics over apps",
          tint = if (overlayActive) PureBlack else SilverText,
          modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
          text = if (overlayActive) "Over Apps" else "Float",
          style = MaterialTheme.typography.labelSmall,
          color = if (overlayActive) PureBlack else SilverText,
      )
    }

    IconButton(
        onClick = onOpenConfig,
        modifier = Modifier.testTag("top_config_button"),
    ) {
      Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = "FX and overlay settings",
          tint = SilverText,
      )
    }

    IconButton(
        onClick = onEnterFocusMode,
        modifier = Modifier.testTag("enter_focus_button"),
    ) {
      Icon(
          imageVector = Icons.Rounded.Fullscreen,
          contentDescription = "Stage focus mode",
          tint = GraySecondary,
      )
    }
  }
}

@Composable
private fun MinimalPlaybackDeck(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    beatImpulse: Float,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenLyricsEditor: () -> Unit,
    onOpenConfig: () -> Unit,
) {
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .widthIn(max = 640.dp)
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(CharcoalSurface.copy(alpha = 0.88f))
              .border(1.dp, GraphiteBorder, RoundedCornerShape(22.dp))
              .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    Slider(
        value = sliderFraction,
        onValueChange = { f -> onSeekTo((f * safeDuration).toLong()) },
        colors =
            SliderDefaults.colors(
                thumbColor = WhiteGlow,
                activeTrackColor = WhiteGlow,
                inactiveTrackColor = CharcoalElevated,
            ),
        modifier = Modifier.fillMaxWidth().height(26.dp).testTag("seek_slider"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
          text = formatMs(positionMs),
          style = MaterialTheme.typography.labelSmall,
          color = GraySecondary,
      )
      Text(
          text = formatMs(durationMs),
          style = MaterialTheme.typography.labelSmall,
          color = GrayMuted,
      )
    }

    Spacer(modifier = Modifier.height(4.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
          onClick = onOpenLyricsEditor,
          modifier = Modifier.size(48.dp).testTag("open_lyrics_editor_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.EditNote,
            contentDescription = "Edit or sync lyrics",
            tint = GraySecondary,
        )
      }

      IconButton(
          onClick = onPrevious,
          modifier = Modifier.size(48.dp).testTag("previous_track_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous track",
            tint = WhiteGlow,
            modifier = Modifier.size(28.dp),
        )
      }

      Box(
          modifier =
              Modifier.size(56.dp)
                  .graphicsLayer {
                    val s = 1f + beatImpulse * 0.10f
                    scaleX = s
                    scaleY = s
                  }
                  .clip(CircleShape)
                  .background(WhiteGlow)
                  .clickable(onClick = onTogglePlayPause)
                  .testTag("play_pause_button"),
          contentAlignment = Alignment.Center,
      ) {
        if (isBuffering) {
          CircularProgressIndicator(
              color = PureBlack,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(22.dp),
          )
        } else {
          Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = PureBlack,
              modifier = Modifier.size(30.dp),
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
            tint = WhiteGlow,
            modifier = Modifier.size(28.dp),
        )
      }

      IconButton(
          onClick = onOpenConfig,
          modifier = Modifier.size(48.dp).testTag("open_config_button"),
      ) {
        Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "FX and overlay studio",
            tint = GraySecondary,
        )
      }
    }
  }
}
