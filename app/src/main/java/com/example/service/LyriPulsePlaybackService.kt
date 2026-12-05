package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.audio.PlaybackHub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class LyriPulsePlaybackService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

  companion object {
    private const val CHANNEL_ID = "lyripulse_playback_channel"
    private const val NOTIF_ID = 4102
    const val ACTION_TOGGLE_PLAY = "com.example.action.TOGGLE_PLAY"
    const val ACTION_NEXT_TRACK = "com.example.action.NEXT_TRACK"
    const val ACTION_HIDE_OVERLAY = "com.example.action.HIDE_OVERLAY"
    const val ACTION_STOP_IF_IDLE = "com.example.action.STOP_IF_IDLE"
  }

  private val lifecycleRegistry = LifecycleRegistry(this)
  private val savedStateController = SavedStateRegistryController.create(this)
  override val lifecycle: Lifecycle get() = lifecycleRegistry
  override val viewModelStore: ViewModelStore = ViewModelStore()
  override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var windowManager: WindowManager? = null
  private var overlayView: ComposeView? = null

  override fun onCreate() {
    super.onCreate()
    savedStateController.performRestore(null)
    lifecycleRegistry.currentState = Lifecycle.State.CREATED
    PlaybackHub.ensureInitialized(applicationContext)
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    createNotificationChannel()
    startForeground(NOTIF_ID, buildNotification())
    lifecycleRegistry.currentState = Lifecycle.State.STARTED
    lifecycleRegistry.currentState = Lifecycle.State.RESUMED

    serviceScope.launch {
      PlaybackHub.uiState
          .map {
            Triple(
                it.config.overlayEnabled && Settings.canDrawOverlays(this@LyriPulsePlaybackService),
                it.currentTrack?.title,
                it.playback.isPlaying,
            )
          }
          .distinctUntilChanged()
          .collect { (shouldShowOverlay, _, isPlaying) ->
            if (shouldShowOverlay) {
              attachOverlayIfNeeded()
            } else {
              detachOverlay()
            }

            if (!isPlaying && !shouldShowOverlay) {
              stopSelfCleanly()
            } else {
              val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
              nm.notify(NOTIF_ID, buildNotification())
            }
          }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_TOGGLE_PLAY -> PlaybackHub.togglePlayPause()
      ACTION_NEXT_TRACK -> PlaybackHub.nextTrack(autoPlay = true)
      ACTION_HIDE_OVERLAY -> PlaybackHub.updateConfig { it.copy(overlayEnabled = false) }
      ACTION_STOP_IF_IDLE -> {
        val state = PlaybackHub.uiState.value
        val overlayActive = state.config.overlayEnabled && Settings.canDrawOverlays(this)
        if (!state.playback.isPlaying && !overlayActive) {
          stopSelfCleanly()
        }
      }
    }
    return START_NOT_STICKY
  }

  private fun stopSelfCleanly() {
    detachOverlay()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      stopForeground(STOP_FOREGROUND_REMOVE)
    } else {
      @Suppress("DEPRECATION")
      stopForeground(true)
    }
    stopSelf()
  }

  private fun attachOverlayIfNeeded() {
    if (overlayView != null || !Settings.canDrawOverlays(this)) return
    val windowType =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
          @Suppress("DEPRECATION")
          WindowManager.LayoutParams.TYPE_PHONE
        }

    val params =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }

    val composeView =
        ComposeView(this).apply {
          setViewTreeLifecycleOwner(this@LyriPulsePlaybackService)
          setViewTreeViewModelStoreOwner(this@LyriPulsePlaybackService)
          setViewTreeSavedStateRegistryOwner(this@LyriPulsePlaybackService)
          setContent {
            val state by PlaybackHub.uiState.collectAsState()
            UniversalTopBannerOverlay(state = state)
          }
        }

    try {
      windowManager?.addView(composeView, params)
      overlayView = composeView
    } catch (_: Throwable) {
      composeView.disposeComposition()
      overlayView = null
    }
  }

  private fun detachOverlay() {
    val view = overlayView ?: return
    try {
      view.disposeComposition()
      windowManager?.removeView(view)
    } catch (_: Throwable) {
    } finally {
      overlayView = null
    }
  }

  private fun buildNotification(): Notification {
    val state = PlaybackHub.uiState.value
    val trackTitle = state.currentTrack?.title ?: "LyriPulse"
    val trackArtist = state.currentTrack?.artist ?: "Minimal Lyrics Player"
    val isPlaying = state.playback.isPlaying
    val overlayActive = state.config.overlayEnabled && Settings.canDrawOverlays(this)

    val openAppIntent =
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    val playPauseIntent =
        PendingIntent.getService(
            this,
            1,
            Intent(this, LyriPulsePlaybackService::class.java).apply { action = ACTION_TOGGLE_PLAY },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    val nextIntent =
        PendingIntent.getService(
            this,
            2,
            Intent(this, LyriPulsePlaybackService::class.java).apply { action = ACTION_NEXT_TRACK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    val builder =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lyripulse)
            .setContentTitle(trackTitle)
            .setContentText(
                if (overlayActive) "$trackArtist • Floating Over Apps" else trackArtist,
            )
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying || overlayActive)
            .setSilent(true)
            .addAction(
                0,
                if (isPlaying) "Pause" else "Play",
                playPauseIntent,
            )
            .addAction(0, "Next", nextIntent)

    if (overlayActive) {
      val hideOverlayIntent =
          PendingIntent.getService(
              this,
              3,
              Intent(this, LyriPulsePlaybackService::class.java).apply {
                action = ACTION_HIDE_OVERLAY
              },
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
      builder.addAction(0, "Hide Lyrics", hideOverlayIntent)
    }

    return builder.build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
          NotificationChannel(
              CHANNEL_ID,
              "LyriPulse Playback & Floating Lyrics",
              NotificationManager.IMPORTANCE_LOW,
          )
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.createNotificationChannel(channel)
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    detachOverlay()
    lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    viewModelStore.clear()
    serviceScope.cancel()
    super.onDestroy()
  }
}
