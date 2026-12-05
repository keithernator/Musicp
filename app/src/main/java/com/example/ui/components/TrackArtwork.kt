package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.TrackItem
import com.example.ui.theme.StageColors

@Composable
fun TrackArtwork(
    track: TrackItem?,
    stageColors: StageColors,
    size: Dp = 52.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
  val embeddedBitmap =
      remember(track?.id, track?.embeddedArtBytes) {
        track?.embeddedArtBytes?.let { bytes ->
          try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
          } catch (_: Throwable) {
            null
          }
        }
      }

  Box(
      modifier =
          modifier
              .size(size)
              .clip(RoundedCornerShape(cornerRadius))
              .background(
                  Brush.linearGradient(
                      listOf(
                          stageColors.primary.copy(alpha = 0.28f),
                          stageColors.secondary.copy(alpha = 0.28f),
                          stageColors.deepGlow,
                      ),
                  ),
              ),
      contentAlignment = Alignment.Center,
  ) {
    when {
      embeddedBitmap != null -> {
        Image(
            bitmap = embeddedBitmap,
            contentDescription = track?.title ?: "Album art",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
      }
      track?.coverResId != null -> {
        Image(
            painter = painterResource(id = track.coverResId),
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
      }
      else -> {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = track?.title ?: "Audio track",
            tint = stageColors.primary,
            modifier = Modifier.size(size * 0.48f),
        )
      }
    }
  }
}
