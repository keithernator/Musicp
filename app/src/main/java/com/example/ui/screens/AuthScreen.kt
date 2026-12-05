package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.model.StagePalette
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GrayMuted
import com.example.ui.theme.GraySecondary
import com.example.ui.theme.LyriPulseTheme
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SilverText
import com.example.ui.theme.WhiteGlow

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isCheckingSilentAuth by remember { mutableStateOf(true) }
  var isInteractiveLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          isCheckingSilentAuth = false
          onAuthSuccess()
        },
        onUnauthenticated = { isCheckingSilentAuth = false },
        scope = scope,
    )
  }

  val pulseTransition = rememberInfiniteTransition(label = "authPulse")
  val glowAlpha by
      pulseTransition.animateFloat(
          initialValue = 0.35f,
          targetValue = 0.85f,
          animationSpec =
              infiniteRepeatable(
                  animation = tween(durationMillis = 1800),
                  repeatMode = RepeatMode.Reverse,
              ),
          label = "glowAlpha",
      )

  LyriPulseTheme(palette = StagePalette.PURE_WHITE) {
    Box(
        modifier =
            Modifier.fillMaxSize()
                .background(PureBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
      // Subtle ambient radial monochrome aura
      Box(
          modifier =
              Modifier.size(340.dp)
                  .alpha(glowAlpha * 0.45f)
                  .background(
                      brush =
                          Brush.radialGradient(
                              colors = listOf(WhiteGlow.copy(alpha = 0.22f), Color.Transparent),
                          ),
                      shape = CircleShape,
                  ),
      )

      Column(
          modifier =
              Modifier.fillMaxWidth()
                  .widthIn(max = 460.dp)
                  .clip(RoundedCornerShape(28.dp))
                  .background(CharcoalSurface.copy(alpha = 0.94f))
                  .border(1.dp, GraphiteBorder, RoundedCornerShape(28.dp))
                  .padding(horizontal = 24.dp, vertical = 28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
            modifier =
                Modifier.size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(CharcoalCard)
                    .border(1.dp, WhiteGlow.copy(alpha = glowAlpha * 0.6f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
          Image(
              painter = painterResource(id = R.drawable.img_cover_synthwave_1796471264453),
              contentDescription = stringResource(R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().alpha(0.32f),
          )
          Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = WhiteGlow,
              modifier = Modifier.size(40.dp),
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.app_name),
            style =
                MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    shadow =
                        Shadow(
                            color = WhiteGlow.copy(alpha = 0.6f),
                            blurRadius = 18f,
                        ),
                ),
            color = WhiteGlow,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.auth_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = GraySecondary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CharcoalCard)
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AuthFeatureRow(
              icon = Icons.Rounded.GraphicEq,
              text = "Beat-synced white-glow floating lyrics",
          )
          AuthFeatureRow(
              icon = Icons.Rounded.Layers,
              text = "Universal tap-through Display Over Apps strip",
          )
          AuthFeatureRow(
              icon = Icons.Rounded.CloudDone,
              text = "Cloud-synced FX studio, streams & LRC timings",
          )
        }

        if (errorMessage != null) {
          Spacer(modifier = Modifier.height(14.dp))
          Box(
              modifier =
                  Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(CharcoalElevated)
                      .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
                      .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Text(
                text = errorMessage ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = SilverText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        Spacer(modifier = Modifier.height(22.dp))

        val isBusy = isCheckingSilentAuth || isInteractiveLoading
        Button(
            onClick = {
              errorMessage = null
              isInteractiveLoading = true
              onGoogleSignInClicked(
                  context = context,
                  credentialManager = credentialManager,
                  onAuthSuccess = {
                    isInteractiveLoading = false
                    onAuthSuccess()
                  },
                  onAuthError = { msg ->
                    isInteractiveLoading = false
                    errorMessage = msg
                  },
                  scope = scope,
                  onAuthCancelled = {
                    isInteractiveLoading = false
                  },
              )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = WhiteGlow,
                    contentColor = PureBlack,
                    disabledContainerColor = CharcoalElevated,
                    disabledContentColor = GrayMuted,
                ),
            modifier =
                Modifier.fillMaxWidth()
                    .height(52.dp)
                    .testTag("google_sign_in_button"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = PureBlack,
                strokeWidth = 2.2.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isCheckingSilentAuth) "Checking session..." else "Signing in...",
                style = MaterialTheme.typography.titleSmall,
            )
          } else {
            Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.sign_in_with_google),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AuthFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = WhiteGlow,
        modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = SilverText,
    )
  }
}
