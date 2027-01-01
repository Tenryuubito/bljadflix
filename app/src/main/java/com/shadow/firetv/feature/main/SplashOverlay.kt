package com.shadow.firetv.feature.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.shadow.firetv.R
import com.shadow.firetv.core.ui.components.LinearProgress
import com.shadow.firetv.core.ui.components.isCompactWidth
import com.shadow.firetv.core.ui.components.isTouchUi
import com.shadow.firetv.core.ui.theme.BljadflixColors
import kotlinx.coroutines.launch

@Composable
fun SplashOverlay(progressPercent: Int, statusText: String, animate: Boolean, onAnimationDone: () -> Unit, onSkip: () -> Unit) {
    val logoScale = remember { Animatable(if (animate) 0.5f else 1.15f) }
    val logoAlpha = remember { Animatable(if (animate) 0f else 1f) }
    val textAlpha = remember { Animatable(if (animate) 0f else 1f) }
    val animationDone by rememberUpdatedState(onAnimationDone)
    val skip by rememberUpdatedState(onSkip)
    val compact = isCompactWidth()

    LaunchedEffect(Unit) {
        if (!animate) return@LaunchedEffect
        launch { textAlpha.animateTo(1f, tween(700, delayMillis = 150)) }
        launch { logoAlpha.animateTo(1f, tween(1000)) }
        logoScale.animateTo(1.15f, tween(1000))
        animationDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFFD81414), Color(0xFF6E0000)), radius = 1800f))
            .pointerInput(Unit) { detectTapGestures { skip() } }
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.ic_hammer_sickle),
                contentDescription = null,
                modifier = Modifier
                    .size(if (compact) 110.dp else 150.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            )
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.app_name),
                style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                color = BljadflixColors.TextPrimary,
                modifier = Modifier.alpha(textAlpha.value)
            )
            Spacer(Modifier.height(36.dp))
            Column(
                Modifier
                    .widthIn(max = 450.dp)
                    .fillMaxWidth()
            ) {
                LinearProgress(
                    progress = progressPercent / 100f,
                    height = 10.dp,
                    color = BljadflixColors.Highlight,
                    trackColor = Color.Black.copy(alpha = 0.3f)
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BljadflixColors.TextPrimary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("$progressPercent%", style = MaterialTheme.typography.labelLarge, color = BljadflixColors.Highlight)
                }
            }
        }
        Text(
            stringResource(if (isTouchUi()) R.string.splash_skip_hint_touch else R.string.splash_skip_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = BljadflixColors.TextPrimary.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 24.dp, end = 24.dp, bottom = 40.dp)
        )
    }
}
