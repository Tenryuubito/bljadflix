package com.shadow.firetv.feature.player

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.shadow.firetv.R
import com.shadow.firetv.core.model.Episode
import com.shadow.firetv.core.ui.components.LinearProgress
import com.shadow.firetv.core.ui.components.LoadingIndicator
import com.shadow.firetv.core.ui.components.TvActionButton
import com.shadow.firetv.core.ui.components.isTouchUi
import com.shadow.firetv.core.ui.components.touchClick
import com.shadow.firetv.core.ui.theme.BljadflixColors
import java.util.Locale

enum class PlayerPanel { ERROR, OPTIONS }

data class PlayerPanelActions(
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onRetry: () -> Unit,
    val onOtherHoster: () -> Unit,
    val onClose: () -> Unit
)

data class PlayerTouchActions(
    val onTap: () -> Unit,
    val onSeek: (Int) -> Unit,
    val onSeekTo: (Float) -> Unit,
    val onPlayPause: () -> Unit,
    val onOptions: () -> Unit,
    val onBack: () -> Unit,
    val onPlayNext: () -> Unit,
    val onCancelNext: () -> Unit,
    val onKeepVisible: () -> Unit
)

fun formatPlaybackTime(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s)
    else String.format(Locale.getDefault(), "%02d:%02d", m, s)
}

@Composable
private fun episodeLabel(episode: Episode): String {
    val base = stringResource(R.string.player_episode_label, episode.season_number, episode.episode_number)
    return if (episode.title.isNullOrBlank()) base else "$base – ${episode.title}"
}

@Composable
fun PlayerOverlay(
    state: PlayerUiState,
    controlsVisible: Boolean,
    seekText: String?,
    panel: PlayerPanel?,
    showSpinner: Boolean,
    actions: PlayerPanelActions,
    touch: PlayerTouchActions
) {
    val touchUi = isTouchUi()
    Box(Modifier.fillMaxSize()) {
        if (touchUi) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(touch) {
                        detectTapGestures(
                            onTap = { touch.onTap() },
                            onDoubleTap = { touch.onSeek(if (it.x < size.width / 2) -1 else 1) }
                        )
                    }
            )
        }
        AnimatedVisibility(
            visible = controlsVisible && panel == null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerControls(state, if (touchUi) touch else null)
        }

        AnimatedVisibility(
            visible = seekText != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                seekText.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = BljadflixColors.TextPrimary,
                modifier = Modifier
                    .background(BljadflixColors.Background.copy(alpha = 0.8f), RoundedCornerShape(percent = 50))
                    .padding(horizontal = 32.dp, vertical = 14.dp)
            )
        }

        val next = state.nextEpisode
        if (state.showNextEpisodeCard && next != null && panel == null) {
            NextEpisodeCard(state, next, if (touchUi) touch else null)
        }

        if (showSpinner) {
            LoadingIndicator(Modifier.align(Alignment.Center), size = 64.dp)
        }

        if (panel != null) {
            PlayerPanelView(state, panel, actions, touchUi)
        }
    }
}

@Composable
private fun PlayerControls(state: PlayerUiState, touch: PlayerTouchActions?) {
    val edge = if (touch != null) 24.dp else 48.dp
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                .padding(start = edge, end = edge, top = if (touch != null) 16.dp else 32.dp, bottom = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (touch != null) {
                RoundIconButton(R.drawable.ic_arrow_back, stringResource(R.string.player_back), 44.dp, onClick = touch.onBack)
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                if (state.seriesTitle.isNotBlank()) {
                    Text(state.seriesTitle, style = MaterialTheme.typography.headlineMedium, color = BljadflixColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                state.currentEpisode?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(episodeLabel(it), style = MaterialTheme.typography.titleMedium, color = BljadflixColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (touch != null) {
                Spacer(Modifier.width(16.dp))
                RoundIconButton(R.drawable.ic_more, stringResource(R.string.player_options), 44.dp, onClick = touch.onOptions)
            }
        }
        if (touch != null && !state.isLoading) {
            Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(R.drawable.ic_replay, stringResource(R.string.player_seek_back), 56.dp, onClick = { touch.onSeek(-1) })
                RoundIconButton(
                    if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                    stringResource(R.string.player_play_pause),
                    72.dp,
                    onClick = touch.onPlayPause
                )
                RoundIconButton(R.drawable.ic_replay, stringResource(R.string.player_seek_forward), 56.dp, mirrored = true, onClick = { touch.onSeek(1) })
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                .padding(start = edge, end = edge, top = 64.dp, bottom = if (touch != null) 20.dp else 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (touch == null) {
                    Icon(
                        painterResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = stringResource(R.string.player_play_pause),
                        tint = BljadflixColors.TextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.width(20.dp))
                }
                val duration = state.duration.takeIf { it > 0 } ?: 0f
                val current = if (duration > 0) state.currentTime else 0f
                Text(formatPlaybackTime(current.toInt()), style = MaterialTheme.typography.titleSmall, color = BljadflixColors.TextPrimary)
                Spacer(Modifier.width(16.dp))
                SeekBar(
                    progress = if (duration > 0) (current / duration).coerceIn(0f, 1f) else 0f,
                    modifier = Modifier.weight(1f),
                    touch = touch
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    stringResource(R.string.player_remaining, formatPlaybackTime((duration - current).coerceAtLeast(0f).toInt())),
                    style = MaterialTheme.typography.titleSmall,
                    color = BljadflixColors.TextSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(if (touch != null) R.string.player_touch_hint else R.string.player_controls_hint), style = MaterialTheme.typography.bodyMedium, color = BljadflixColors.TextMuted)
        }
    }
}

@Composable
private fun SeekBar(progress: Float, modifier: Modifier = Modifier, touch: PlayerTouchActions? = null) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val shown = dragFraction ?: progress
    val gestures = if (touch == null) {
        Modifier
    } else {
        Modifier
            .pointerInput(touch) {
                detectTapGestures { touch.onSeekTo((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(touch) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        touch.onKeepVisible()
                        dragFraction = (it.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragFraction?.let(touch.onSeekTo)
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null }
                ) { change, _ ->
                    touch.onKeepVisible()
                    dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            }
    }
    BoxWithConstraints(modifier.height(if (touch != null) 40.dp else 16.dp).then(gestures), contentAlignment = Alignment.CenterStart) {
        LinearProgress(progress = shown, modifier = Modifier.fillMaxWidth(), height = 6.dp, trackColor = Color.White.copy(alpha = 0.25f))
        Box(
            Modifier
                .offset(x = (maxWidth - 16.dp) * shown)
                .size(16.dp)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
private fun RoundIconButton(
    @DrawableRes icon: Int,
    description: String,
    size: Dp,
    mirrored: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .touchClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            tint = BljadflixColors.TextPrimary,
            modifier = Modifier
                .size(size * 0.55f)
                .graphicsLayer { if (mirrored) scaleX = -1f }
        )
    }
}

@Composable
private fun KeyChip(text: String, filled: Boolean) {
    val shape = RoundedCornerShape(percent = 50)
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (filled) BljadflixColors.Background else BljadflixColors.TextPrimary,
        modifier = Modifier
            .then(
                if (filled) Modifier.background(BljadflixColors.TextPrimary, shape)
                else Modifier.border(BorderStroke(1.dp, BljadflixColors.Border), shape)
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun BoxScope.NextEpisodeCard(state: PlayerUiState, next: Episode, touch: PlayerTouchActions?) {
    val countdown = state.countdownSeconds
    Column(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = if (touch != null) 24.dp else 48.dp, bottom = if (touch != null) 96.dp else 120.dp)
            .width(400.dp)
            .background(BljadflixColors.Surface.copy(alpha = 0.96f), RoundedCornerShape(18.dp))
            .border(BorderStroke(1.dp, BljadflixColors.Border), RoundedCornerShape(18.dp))
            .padding(22.dp)
    ) {
        Text(
            if (countdown != null) stringResource(R.string.player_next_in, countdown) else stringResource(R.string.player_next_episode),
            style = MaterialTheme.typography.labelLarge,
            color = BljadflixColors.TextSecondary
        )
        Spacer(Modifier.height(6.dp))
        Text(episodeLabel(next), style = MaterialTheme.typography.titleMedium, color = BljadflixColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (countdown != null) {
            Spacer(Modifier.height(12.dp))
            LinearProgress(progress = countdown / PlayerViewModel.COUNTDOWN_SECONDS, height = 5.dp, trackColor = BljadflixColors.Border)
        }
        Spacer(Modifier.height(14.dp))
        if (touch != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvActionButton(text = stringResource(R.string.player_play_now), onClick = touch.onPlayNext, isPrimary = true, pill = true)
                if (countdown != null) {
                    TvActionButton(text = stringResource(R.string.player_cancel), onClick = touch.onCancelNext, pill = true)
                }
            }
        } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (countdown != null) {
                KeyChip(stringResource(R.string.player_next_play_now), filled = true)
                KeyChip(stringResource(R.string.player_next_cancel), filled = false)
            } else {
                KeyChip(stringResource(R.string.player_next_hint), filled = true)
            }
        }
    }
}

@Composable
private fun PlayerPanelView(state: PlayerUiState, panel: PlayerPanel, actions: PlayerPanelActions, touchUi: Boolean) {
    val firstButton = remember { FocusRequester() }
    LaunchedEffect(panel) { if (!touchUi) runCatching { firstButton.requestFocus() } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .background(BljadflixColors.Surface, RoundedCornerShape(20.dp))
                .border(BorderStroke(1.dp, BljadflixColors.Border), RoundedCornerShape(20.dp))
                .padding(if (touchUi) 24.dp else 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isError = panel == PlayerPanel.ERROR
            Text(
                stringResource(if (isError) R.string.player_error_title else R.string.player_options_title),
                style = MaterialTheme.typography.headlineSmall,
                color = if (isError) BljadflixColors.Error else BljadflixColors.TextPrimary
            )
            val message = if (isError) state.errorMessage.orEmpty() else state.currentEpisode?.let { episodeLabel(it) }.orEmpty()
            if (message.isNotEmpty()) {
                Text(message, style = MaterialTheme.typography.bodyLarge, color = BljadflixColors.TextSecondary)
            }
            Spacer(Modifier.height(4.dp))

            val buttons = buildList {
                if (!isError && state.nextEpisode != null) add(Triple(stringResource(R.string.player_next_episode), actions.onNext, true))
                if (!isError && state.previousEpisode != null) add(Triple(stringResource(R.string.player_previous_episode), actions.onPrevious, false))
                add(Triple(stringResource(if (isError) R.string.player_retry else R.string.player_reload), actions.onRetry, isError))
                add(Triple(stringResource(R.string.player_other_hoster), actions.onOtherHoster, false))
                add(Triple(stringResource(if (isError) R.string.player_back_to_overview else R.string.player_continue_watching), actions.onClose, false))
            }
            buttons.forEachIndexed { index, (label, onClick, primary) ->
                TvActionButton(
                    text = label,
                    onClick = onClick,
                    isPrimary = primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (index == 0) Modifier.focusRequester(firstButton) else Modifier)
                )
            }
        }
    }
}
