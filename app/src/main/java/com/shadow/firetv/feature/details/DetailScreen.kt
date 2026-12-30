package com.shadow.firetv.feature.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Tab
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.TabRow
import androidx.tv.material3.TabRowDefaults
import androidx.tv.material3.Text
import com.shadow.firetv.R
import com.shadow.firetv.core.model.Episode
import com.shadow.firetv.core.ui.components.CoverImage
import com.shadow.firetv.core.ui.components.LinearProgress
import com.shadow.firetv.core.ui.components.LoadingIndicator
import com.shadow.firetv.core.ui.components.TvActionButton
import com.shadow.firetv.core.ui.components.isCompactWidth
import com.shadow.firetv.core.ui.components.isTouchUi
import com.shadow.firetv.core.ui.components.touchClick
import com.shadow.firetv.core.ui.theme.BljadflixColors
import com.shadow.firetv.core.ui.theme.ScreenBackground
import kotlin.math.ceil
import kotlinx.coroutines.launch

data class DetailActions(
    val onPlayEpisode: (Episode) -> Unit,
    val onToggleWatchlist: () -> Unit,
    val onReindex: () -> Unit,
    val onSelectSeason: (String) -> Unit
)

private const val HEADER_ITEM_COUNT = 1

@OptIn(ExperimentalFoundationApi::class)
private val MinimalBringIntoViewSpec = object : BringIntoViewSpec {}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(state: SeriesDetailUiState, actions: DetailActions) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val continueFocus = remember { FocusRequester() }
    val watchlistFocus = remember { FocusRequester() }
    val selectedTabFocus = remember { FocusRequester() }
    val targetEpisodeFocus = remember { FocusRequester() }
    var initialFocusDone by rememberSaveable { mutableStateOf(false) }

    val allEpisodes = remember(state.seasonsData, state.seasonsList) {
        state.seasonsList.flatMap { state.seasonsData[it] ?: emptyList() }
    }
    val continueEpisode = state.continueEpisode
    val targetIndex = state.currentEpisodes.indexOfFirst { it.id == continueEpisode?.id }.takeIf { it != -1 } ?: 0

    val touch = isTouchUi()
    val compact = isCompactWidth()
    LaunchedEffect(Unit) { if (!touch) runCatching { watchlistFocus.requestFocus() } }
    LaunchedEffect(continueEpisode != null) {
        if (continueEpisode != null && !initialFocusDone && !touch) {
            initialFocusDone = true
            runCatching { continueFocus.requestFocus() }
        }
    }

    val focusEpisodes: () -> Boolean = {
        if (state.currentEpisodes.isEmpty()) {
            false
        } else {
            scope.launch {
                listState.scrollToItem(HEADER_ITEM_COUNT + targetIndex, -200)
                runCatching { targetEpisodeFocus.requestFocus() }
            }
            true
        }
    }

    Box(Modifier.fillMaxSize()) {
        ScreenBackground {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(start = if (compact) 16.dp else 48.dp, end = if (compact) 16.dp else 48.dp, top = if (compact) 16.dp else 32.dp)
            ) {
                if (!compact) {
                    DetailCover(state, Modifier.width(240.dp).height(360.dp))
                    Spacer(Modifier.width(36.dp))
                }
                CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 40.dp, start = if (compact) 0.dp else 8.dp, end = if (compact) 0.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            DetailHeader(
                                state = state,
                                compact = compact,
                                allEpisodes = allEpisodes,
                                continueFocus = continueFocus,
                                watchlistFocus = watchlistFocus,
                                selectedTabFocus = selectedTabFocus,
                                onTabsDown = focusEpisodes,
                                onActionsFocused = {
                                    scope.launch {
                                        withFrameNanos { }
                                        listState.animateScrollToItem(0)
                                    }
                                },
                                actions = actions
                            )
                        }
                        itemsIndexed(state.currentEpisodes, key = { _, ep -> ep.id }) { index, episode ->
                            EpisodeRow(
                                episode = episode,
                                isContinue = episode.id == continueEpisode?.id,
                                onClick = { actions.onPlayEpisode(episode) },
                                modifier = if (index == targetIndex) Modifier.focusRequester(targetEpisodeFocus) else Modifier
                            )
                        }
                    }
                }
            }
        }
        if (state.isLoading) {
            LoadingIndicator(Modifier.align(Alignment.Center), size = 56.dp)
        }
    }
}

@Composable
private fun DetailCover(state: SeriesDetailUiState, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(18.dp))) {
        CoverImage(state.coverUrl, state.source, state.contentId, state.title, Modifier.fillMaxSize())
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(
    state: SeriesDetailUiState,
    compact: Boolean,
    allEpisodes: List<Episode>,
    continueFocus: FocusRequester,
    watchlistFocus: FocusRequester,
    selectedTabFocus: FocusRequester,
    onTabsDown: () -> Boolean,
    onActionsFocused: () -> Unit,
    actions: DetailActions
) {
    val scrollToTop = Modifier.onFocusChanged { if (it.isFocused) onActionsFocused() }
    Column {
        if (compact) {
            DetailCover(state, Modifier.width(140.dp).height(210.dp).align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(16.dp))
        }
        Text(
            state.title,
            style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
            color = BljadflixColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val meta = buildList {
            if (state.seasonsList.isNotEmpty()) {
                add(pluralStringResource(R.plurals.detail_season_count, state.seasonsList.size, state.seasonsList.size))
                add(pluralStringResource(R.plurals.detail_episode_count, allEpisodes.size, allEpisodes.size))
            }
            state.genre?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        }
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                meta.joinToString(" · "),
                style = MaterialTheme.typography.titleSmall,
                color = BljadflixColors.TextSecondary,
                maxLines = if (compact) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (state.description.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                state.description,
                style = MaterialTheme.typography.bodyLarge,
                color = BljadflixColors.TextBody,
                maxLines = if (compact) 5 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(24.dp))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val continueEpisode = state.continueEpisode
            if (continueEpisode != null) {
                val hasWatched = allEpisodes.any { it.last_watched_at > 0 || it.progress_seconds > 0 }
                val isAllCompleted = allEpisodes.isNotEmpty() && allEpisodes.all { it.is_completed }
                val season = state.continueSeasonNumber
                val episodeNumber = continueEpisode.episode_number.toString()
                val label = when {
                    isAllCompleted && continueEpisode == allEpisodes.firstOrNull() -> stringResource(R.string.btn_watch_restart, season, episodeNumber)
                    !hasWatched -> stringResource(R.string.btn_watch_start, season, episodeNumber)
                    else -> stringResource(R.string.btn_watch_continue, season, episodeNumber)
                }
                TvActionButton(
                    text = label,
                    onClick = { actions.onPlayEpisode(continueEpisode) },
                    isPrimary = true,
                    pill = true,
                    icon = painterResource(R.drawable.ic_play),
                    modifier = Modifier
                        .focusRequester(continueFocus)
                        .then(scrollToTop)
                )
            }
            TvActionButton(
                text = stringResource(if (state.isWatchlisted) R.string.btn_watchlist_added else R.string.btn_watchlist_add),
                onClick = actions.onToggleWatchlist,
                pill = true,
                icon = painterResource(if (state.isWatchlisted) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
                iconTint = if (state.isWatchlisted) Color.Unspecified else null,
                modifier = Modifier
                    .focusRequester(watchlistFocus)
                    .then(scrollToTop)
            )
            IconButton(
                onClick = actions.onReindex,
                enabled = !state.isReindexing,
                modifier = Modifier
                    .size(52.dp)
                    .touchClick(enabled = !state.isReindexing, onClick = actions.onReindex)
                    .then(scrollToTop),
                colors = IconButtonDefaults.colors(
                    containerColor = BljadflixColors.SurfaceElevated,
                    contentColor = BljadflixColors.TextPrimary,
                    focusedContainerColor = BljadflixColors.TextPrimary,
                    focusedContentColor = BljadflixColors.Background,
                    disabledContainerColor = BljadflixColors.SurfaceElevated,
                    disabledContentColor = BljadflixColors.TextMuted
                )
            ) {
                if (state.isReindexing) {
                    LoadingIndicator(size = 22.dp, color = BljadflixColors.TextPrimary)
                } else {
                    Icon(
                        painterResource(R.drawable.ic_sync),
                        contentDescription = stringResource(R.string.btn_reindex),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        if (state.isReindexing) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.btn_reindex_running), style = MaterialTheme.typography.bodyMedium, color = BljadflixColors.TextSecondary)
        }

        if (state.seasonsList.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SeasonTabs(state, selectedTabFocus, onTabsDown, actions.onSelectSeason)
                }
                Spacer(Modifier.width(16.dp))
                val watched = state.currentEpisodes.count { it.is_completed }
                Text(
                    stringResource(R.string.season_progress, watched, state.currentEpisodes.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BljadflixColors.TextSecondary
                )
            }
        }

        val message = state.errorMessage
        if (!state.isLoading && message != null) {
            Spacer(Modifier.height(20.dp))
            Text(message, style = MaterialTheme.typography.bodyLarge, color = BljadflixColors.TextMuted)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SeasonTabs(
    state: SeriesDetailUiState,
    selectedTabFocus: FocusRequester,
    onTabsDown: () -> Boolean,
    onSelectSeason: (String) -> Unit
) {
    val selectedIndex = state.seasonsList.indexOf(state.selectedSeason).coerceAtLeast(0)
    val primary = MaterialTheme.colorScheme.primary
    TabRow(
        selectedTabIndex = selectedIndex,
        modifier = Modifier
            .focusProperties { enter = { selectedTabFocus } }
            .onPreviewKeyEvent { it.key == Key.DirectionDown && it.type == KeyEventType.KeyDown && onTabsDown() },
        separator = { Spacer(Modifier.width(10.dp)) },
        indicator = { tabPositions, doesTabRowHaveFocus ->
            tabPositions.getOrNull(selectedIndex)?.let { position ->
                TabRowDefaults.PillIndicator(
                    currentTabPosition = position,
                    doesTabRowHaveFocus = doesTabRowHaveFocus,
                    activeColor = BljadflixColors.TextPrimary,
                    inactiveColor = primary
                )
            }
        }
    ) {
        state.seasonsList.forEachIndexed { index, season ->
            val episodes = state.seasonsData[season] ?: emptyList()
            val isCompleted = episodes.isNotEmpty() && episodes.all { it.is_completed }
            Tab(
                selected = index == selectedIndex,
                onFocus = { if (season != state.selectedSeason) onSelectSeason(season) },
                onClick = { onTabsDown() },
                modifier = Modifier
                    .touchClick { onSelectSeason(season) }
                    .then(if (index == selectedIndex) Modifier.focusRequester(selectedTabFocus) else Modifier),
                colors = TabDefaults.pillIndicatorTabColors(
                    contentColor = BljadflixColors.TextSecondary,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                    focusedContentColor = BljadflixColors.Background,
                    focusedSelectedContentColor = BljadflixColors.Background
                )
            ) {
                Row(
                    Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.season_label, season), style = MaterialTheme.typography.titleSmall)
                    if (isCompleted) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, isContinue: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val context = LocalContext.current
    val remaining = episode.duration_seconds - episode.progress_seconds
    val inProgress = !episode.is_completed && episode.progress_seconds > 0
    val status = when {
        episode.is_completed -> context.getString(R.string.episode_watched)
        inProgress && remaining > 0 -> context.getString(R.string.episode_remaining, ceil(remaining / 60f).toInt().coerceAtLeast(1))
        episode.duration_seconds > 0 -> context.getString(R.string.episode_duration, ceil(episode.duration_seconds / 60f).toInt())
        else -> null
    }
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .touchClick(onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isContinue) BljadflixColors.SurfaceElevated else BljadflixColors.Surface,
            contentColor = BljadflixColors.TextPrimary,
            focusedContainerColor = BljadflixColors.SurfaceFocused,
            focusedContentColor = BljadflixColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, BljadflixColors.TextPrimary), shape = shape)
        )
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                episode.episode_number.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = BljadflixColors.TextMuted,
                modifier = Modifier.width(36.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    episode.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (episode.is_completed) BljadflixColors.TextSecondary else BljadflixColors.TextPrimary
                )
                if (inProgress) {
                    Spacer(Modifier.height(8.dp))
                    val progress = if (episode.duration_seconds > 0) episode.progress_seconds / episode.duration_seconds else 0.5f
                    LinearProgress(progress = progress, modifier = Modifier.fillMaxWidth(0.5f), trackColor = BljadflixColors.Border)
                }
            }
            if (status != null) {
                Spacer(Modifier.width(16.dp))
                Text(
                    status,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        episode.is_completed -> BljadflixColors.Success
                        inProgress -> BljadflixColors.TextPrimary
                        else -> BljadflixColors.TextMuted
                    }
                )
            }
        }
    }
}
