package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.TrackItem
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.StageColors
import java.io.File

@Composable
fun TrackArtwork(
    track: TrackItem?,
    stageColors: StageColors,
    size: Dp = 52.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
  val cachedBitmap =
      remember(track?.id, track?.artCachePath, track?.embeddedArtBytes) {
        val path = track?.artCachePath
        if (!path.isNullOrEmpty() && File(path).exists()) {
          try {
            BitmapFactory.decodeFile(path)?.asImageBitmap()
          } catch (_: Throwable) {
            null
          }
        } else {
          track?.embeddedArtBytes?.let { bytes ->
            try {
              val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
              BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
              var sample = 1
              val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
              while (maxDim / sample > 256) sample *= 2
              val opts = BitmapFactory.Options().apply { inSampleSize = sample }
              BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            } catch (_: Throwable) {
              null
            }
          }
        }
      }

  Box(
      modifier =
          modifier
              .size(size)
              .clip(RoundedCornerShape(cornerRadius))
              .background(CharcoalElevated)
              .border(1.dp, GraphiteBorder, RoundedCornerShape(cornerRadius)),
      contentAlignment = Alignment.Center,
  ) {
    when {
      cachedBitmap != null -> {
        Image(
            bitmap = cachedBitmap,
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
