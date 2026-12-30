package com.shadow.firetv.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.shadow.firetv.R
import com.shadow.firetv.core.model.CalendarEntry
import com.shadow.firetv.core.model.ContinueWatchingItem
import com.shadow.firetv.core.model.Movie
import com.shadow.firetv.core.ui.components.CoverImage
import com.shadow.firetv.core.ui.components.LinearProgress
import com.shadow.firetv.core.ui.components.LoadingIndicator
import com.shadow.firetv.core.ui.components.TvActionButton
import com.shadow.firetv.core.ui.components.TvTextField
import com.shadow.firetv.core.ui.components.isCompactWidth
import com.shadow.firetv.core.ui.components.isTouchUi
import com.shadow.firetv.core.ui.components.touchClick
import com.shadow.firetv.core.ui.theme.BljadflixColors
import com.shadow.firetv.core.ui.theme.ScreenBackground
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.flow.distinctUntilChanged

const val GRID_COLUMNS = 5
private const val COMPACT_GRID_COLUMNS = 3
private const val CONTINUE_COLUMNS = 3

data class MainActions(
    val onSidebarSelect: (Int) -> Unit,
    val onSearchChange: (String) -> Unit,
    val onOpenSettings: () -> Unit,
    val onMovieClick: (Movie) -> Unit,
    val onContinueClick: (ContinueWatchingItem) -> Unit,
    val onContinueOptions: (ContinueWatchingItem) -> Unit,
    val onScheduleDay: (LocalDate) -> Unit,
    val onScheduleWatchlistToggle: () -> Unit,
    val onScheduleClick: (CalendarEntry) -> Unit,
    val onLoadMore: () -> Unit,
    val onRetry: () -> Unit
)

@Composable
fun MainScreen(state: MainUiState, isSplashVisible: Boolean, actions: MainActions) {
    var searchText by rememberSaveable { mutableStateOf("") }
    var focusResultsPending by remember { mutableStateOf(false) }
    val selectedItemFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val hasSearchResults = state.mode == MainMode.SEARCH && !state.isLoading && state.movies.isNotEmpty() &&
        state.currentQuery == searchText.trim()
    val exitContentLeft: () -> Boolean = {
        runCatching {
            if (state.mode == MainMode.SEARCH) searchFocus.requestFocus() else selectedItemFocus.requestFocus()
        }.isSuccess
    }
    val gridStates = remember { mutableMapOf<String, LazyGridState>() }
    val gridKey = when (state.mode) {
        MainMode.GENRE -> "genre:${state.selectedSource.id}:${state.currentGenre}"
        MainMode.SEARCH -> "search:${state.currentQuery}"
        else -> state.mode.name
    }
    val gridState = gridStates.getOrPut(gridKey) { LazyGridState() }

    val touch = isTouchUi()
    LaunchedEffect(isSplashVisible) {
        if (!isSplashVisible && !touch) runCatching { selectedItemFocus.requestFocus() }
    }

    LaunchedEffect(focusResultsPending, state.isLoading, state.movies, state.mode) {
        if (!focusResultsPending || state.mode != MainMode.SEARCH || state.isLoading) return@LaunchedEffect
        focusResultsPending = false
        if (state.movies.isNotEmpty()) {
            gridState.scrollToItem(0)
            runCatching { firstResultFocus.requestFocus() }
        }
    }

    val compact = isCompactWidth()
    val clearSearch = {
        if (searchText.isNotEmpty()) {
            searchText = ""
            actions.onSearchChange("")
        }
    }
    val onSelect: (Int) -> Unit = { index ->
        clearSearch()
        actions.onSidebarSelect(index)
    }
    val onSearchChange: (String) -> Unit = {
        searchText = it
        actions.onSearchChange(it.trim())
    }
    val onSearchSubmit = {
        if (searchText.isNotBlank()) {
            focusResultsPending = !touch
            actions.onSearchChange(searchText.trim())
        }
    }
    val layout = GridLayout(
        posterColumns = if (compact) COMPACT_GRID_COLUMNS else GRID_COLUMNS,
        continueColumns = if (compact) 1 else CONTINUE_COLUMNS,
        spacing = if (compact) 12.dp else 22.dp
    )

    ScreenBackground {
        if (compact) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
                    AppTitleRow(actions.onOpenSettings)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.padding(end = 8.dp)) {
                        SearchField(searchText, onSearchChange, onSearchSubmit, Modifier.focusRequester(searchFocus))
                    }
                }
                MainBody(
                    state = state,
                    layout = layout,
                    gridState = gridState,
                    firstResultFocus = firstResultFocus,
                    onExitLeft = exitContentLeft,
                    onSelect = onSelect,
                    actions = actions,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                )
                BottomNav(state, onSelect)
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Sidebar(
                    state = state,
                    searchText = searchText,
                    selectedItemFocus = selectedItemFocus,
                    searchFocus = searchFocus,
                    onSearchDown = {
                        hasSearchResults && runCatching { firstResultFocus.requestFocus() }.isSuccess
                    },
                    onSearchChange = onSearchChange,
                    onSearchSubmit = onSearchSubmit,
                    onSelect = onSelect,
                    onOpenSettings = actions.onOpenSettings
                )
                MainBody(
                    state = state,
                    layout = layout,
                    gridState = gridState,
                    firstResultFocus = firstResultFocus,
                    onExitLeft = exitContentLeft,
                    onSelect = onSelect,
                    actions = actions,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 32.dp, end = 48.dp, top = 28.dp)
                )
            }
        }
    }
}

private data class GridLayout(val posterColumns: Int, val continueColumns: Int, val spacing: Dp)

@Composable
private fun MainBody(
    state: MainUiState,
    layout: GridLayout,
    gridState: LazyGridState,
    firstResultFocus: FocusRequester,
    onExitLeft: () -> Boolean,
    onSelect: (Int) -> Unit,
    actions: MainActions,
    modifier: Modifier
) {
    Column(modifier) {
        ContentHeader(state)
        Spacer(Modifier.height(18.dp))
        if (state.mode == MainMode.GENRE && state.sidebarItems.size > BASE_SECTION_COUNT) {
            GenreChips(state, onSelect = onSelect)
            Spacer(Modifier.height(18.dp))
        }
        if (state.mode == MainMode.SCHEDULE && state.scheduleDays.isNotEmpty()) {
            ScheduleChips(state, actions)
            Spacer(Modifier.height(18.dp))
        }
        Box(Modifier.fillMaxSize()) {
            MainContent(state, layout, gridState, firstResultFocus, onExitLeft, actions)
        }
    }
}

@Composable
private fun ContentHeader(state: MainUiState) {
    val title = when (state.mode) {
        MainMode.CONTINUE_WATCHING -> stringResource(R.string.main_title_continue)
        MainMode.WATCHLIST -> stringResource(R.string.main_title_watchlist)
        MainMode.SCHEDULE -> stringResource(R.string.main_title_schedule)
        MainMode.SEARCH -> stringResource(R.string.main_title_search, state.currentQuery)
        MainMode.GENRE -> if (state.currentGenre.equals("Alle", ignoreCase = true)) {
            stringResource(R.string.main_title_all)
        } else {
            state.currentGenre
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = BljadflixColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(16.dp))
        Row(
            Modifier
                .background(BljadflixColors.SurfaceElevated, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (isCompactWidth()) state.selectedSource.displayName else stringResource(R.string.main_source_chip, state.selectedSource.displayName),
                style = MaterialTheme.typography.labelLarge,
                color = BljadflixColors.TextPrimary
            )
        }
    }
    if (state.mode == MainMode.SCHEDULE && state.scheduleEntries.isNotEmpty() && !isCompactWidth()) {
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.schedule_hint), style = MaterialTheme.typography.bodyMedium, color = BljadflixColors.TextMuted)
    }
    if (state.mode == MainMode.CONTINUE_WATCHING && state.continueWatchingItems.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        Text(stringResource(if (isTouchUi()) R.string.continue_watching_hint_touch else R.string.continue_watching_hint), style = MaterialTheme.typography.bodyMedium, color = BljadflixColors.TextMuted)
    }
}

@Composable
private fun BoxScope.MainContent(
    state: MainUiState,
    layout: GridLayout,
    gridState: LazyGridState,
    firstResultFocus: FocusRequester,
    onExitLeft: () -> Boolean,
    actions: MainActions
) {
    val isContentEmpty = state.movies.isEmpty() && state.continueWatchingItems.isEmpty() && state.scheduleEntries.isEmpty()
    when {
        state.errorMessage != null && isContentEmpty -> EmptyState(state.errorMessage, state.canRetry, actions.onRetry)
        state.mode == MainMode.CONTINUE_WATCHING -> {
            if (state.isLoading && isContentEmpty) {
                LoadingIndicator(Modifier.align(Alignment.Center))
            } else {
                ContinueWatchingList(state.continueWatchingItems, layout, onExitLeft, actions)
            }
        }
        state.mode == MainMode.SCHEDULE -> {
            val entries = state.visibleScheduleEntries
            when {
                state.isLoading && state.scheduleEntries.isEmpty() -> LoadingIndicator(Modifier.align(Alignment.Center))
                entries.isEmpty() -> Text(
                    stringResource(R.string.schedule_day_empty),
                    style = MaterialTheme.typography.titleLarge,
                    color = BljadflixColors.TextSecondary,
                    modifier = Modifier.align(Alignment.Center)
                )
                else -> key(state.selectedScheduleDay, state.scheduleWatchlistOnly) { ScheduleGrid(entries, layout, onExitLeft, actions) }
            }
        }
        state.isLoading && state.movies.isEmpty() -> SkeletonGrid(layout)
        else -> MovieGrid(state, layout, gridState, firstResultFocus, onExitLeft, actions)
    }
}

@Composable
private fun BoxScope.EmptyState(message: String, canRetry: Boolean, onRetry: () -> Unit) {
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, style = MaterialTheme.typography.titleLarge, color = BljadflixColors.TextSecondary)
        if (canRetry) {
            Spacer(Modifier.height(20.dp))
            TvActionButton(text = stringResource(R.string.btn_retry), onClick = onRetry, isPrimary = true)
        }
    }
}

@Composable
private fun Sidebar(
    state: MainUiState,
    searchText: String,
    selectedItemFocus: FocusRequester,
    searchFocus: FocusRequester,
    onSearchDown: () -> Boolean,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelect: (Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val listState = rememberLazyListState()
    Column(
        Modifier
            .width(280.dp)
            .fillMaxHeight()
            .background(BljadflixColors.Sidebar)
            .padding(start = 28.dp, end = 20.dp, top = 28.dp)
    ) {
        AppTitleRow(onOpenSettings)
        Spacer(Modifier.height(20.dp))
        SearchField(
            searchText = searchText,
            onSearchChange = onSearchChange,
            onSearchSubmit = onSearchSubmit,
            modifier = Modifier
                .focusRequester(searchFocus)
                .onPreviewKeyEvent { it.isKeyDown(Key.DirectionDown) && onSearchDown() }
        )
        Spacer(Modifier.height(16.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .focusRestorerCompat(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(state.sidebarItems.take(BASE_SECTION_COUNT), key = { _, item -> item }) { index, _ ->
                val selected = isNavSelected(state, index)
                val currentSelected by rememberUpdatedState(state.selectedSidebarIndex)
                SidebarItem(
                    label = stringResource(NAV_LABELS[index]),
                    icon = painterResource(NAV_ICONS[index]),
                    selected = selected,
                    onClick = { onSelect(index) },
                    modifier = Modifier
                        .then(if (selected || (state.selectedSidebarIndex == -1 && index == 0)) Modifier.focusRequester(selectedItemFocus) else Modifier)
                        .onFocusChanged {
                            val keepsGenre = index == ALL_SERIES_INDEX && currentSelected > ALL_SERIES_INDEX
                            if (it.isFocused && index != currentSelected && !keepsGenre) onSelect(index)
                        }
                )
            }
        }
    }
}

@Composable
private fun AppTitleRow(onOpenSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(44.dp)
                .touchClick(onClick = onOpenSettings),
            colors = IconButtonDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = BljadflixColors.TextSecondary,
                focusedContainerColor = BljadflixColors.TextPrimary,
                focusedContentColor = BljadflixColors.Background
            )
        ) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.main_settings), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SearchField(searchText: String, onSearchChange: (String) -> Unit, onSearchSubmit: () -> Unit, modifier: Modifier) {
    TvTextField(
        value = searchText,
        onValueChange = onSearchChange,
        placeholder = stringResource(R.string.main_search_hint),
        imeAction = ImeAction.Search,
        leadingIcon = painterResource(R.drawable.ic_search),
        onImeAction = onSearchSubmit,
        modifier = modifier
    )
}

@Composable
private fun BottomNav(state: MainUiState, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(BljadflixColors.Sidebar)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        repeat(BASE_SECTION_COUNT) { index ->
            val selected = isNavSelected(state, index)
            val color = if (selected) MaterialTheme.colorScheme.primary else BljadflixColors.TextSecondary
            Surface(
                selected = selected,
                onClick = { onSelect(index) },
                modifier = Modifier
                    .weight(1f)
                    .touchClick { onSelect(index) },
                shape = SelectableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                scale = SelectableSurfaceDefaults.scale(focusedScale = 1f),
                colors = SelectableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = Color.Transparent,
                    focusedContainerColor = BljadflixColors.SurfaceElevated,
                    focusedSelectedContainerColor = BljadflixColors.SurfaceElevated
                )
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(painterResource(NAV_ICONS[index]), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(NAV_SHORT_LABELS[index]),
                        style = MaterialTheme.typography.labelMedium,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun isNavSelected(state: MainUiState, index: Int): Boolean =
    index == state.selectedSidebarIndex || (index == ALL_SERIES_INDEX && state.selectedSidebarIndex > ALL_SERIES_INDEX)

private const val BASE_SECTION_COUNT = 4
private const val ALL_SERIES_INDEX = 3
private val NAV_LABELS = listOf(R.string.main_title_continue, R.string.main_title_watchlist, R.string.main_title_schedule, R.string.main_title_all)
private val NAV_SHORT_LABELS = listOf(R.string.main_title_continue, R.string.nav_watchlist_short, R.string.main_title_schedule, R.string.main_title_all)
private val NAV_ICONS = listOf(R.drawable.ic_nav_continue, R.drawable.ic_nav_watchlist, R.drawable.ic_nav_schedule, R.drawable.ic_nav_all)
private val SCHEDULE_DAY_FORMAT = DateTimeFormatter.ofPattern("EE dd.MM.", Locale.GERMAN)
private val GENERIC_EPISODE_TITLE = Regex("(?i)(folge|episode)\\s*\\d+")

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.focusRestorerCompat(): Modifier = this.focusRestorer()

@Composable
private fun SidebarItem(label: String, icon: Painter, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .touchClick(onClick = onClick),
        shape = SelectableSurfaceDefaults.shape(shape),
        scale = SelectableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = BljadflixColors.TextSecondary,
            selectedContainerColor = BljadflixColors.SurfaceElevated,
            selectedContentColor = BljadflixColors.TextPrimary,
            focusedContainerColor = BljadflixColors.TextPrimary,
            focusedContentColor = BljadflixColors.Background,
            focusedSelectedContainerColor = BljadflixColors.TextPrimary,
            focusedSelectedContentColor = BljadflixColors.Background
        )
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GenreChips(state: MainUiState, onSelect: (Int) -> Unit) {
    val indices = listOf(ALL_SERIES_INDEX) + (BASE_SECTION_COUNT until state.sidebarItems.size)
    LazyRow(
        modifier = Modifier.focusRestorer(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
    ) {
        items(indices, key = { it }) { index ->
            val label = if (index == ALL_SERIES_INDEX) stringResource(R.string.genre_all) else state.sidebarItems[index]
            ChipSurface(selected = index == state.selectedSidebarIndex, onClick = { onSelect(index) }) {
                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp))
            }
        }
    }
}

@Composable
private fun scheduleDayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today.minusDays(1) -> stringResource(R.string.schedule_yesterday)
        today -> stringResource(R.string.schedule_today)
        today.plusDays(1) -> stringResource(R.string.schedule_tomorrow)
        else -> day.format(SCHEDULE_DAY_FORMAT)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ScheduleChips(state: MainUiState, actions: MainActions) {
    val selectedDay = remember { FocusRequester() }
    val listState = rememberLazyListState()
    LaunchedEffect(state.scheduleDays) {
        listState.scrollToItem(state.scheduleDays.indexOf(state.selectedScheduleDay).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        modifier = Modifier.focusRestorer { selectedDay },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
    ) {
        item(key = "watchlist") {
            val selected = state.scheduleWatchlistOnly
            ChipSurface(selected = selected, onClick = actions.onScheduleWatchlistToggle) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(if (selected) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
                        contentDescription = null,
                        tint = if (selected) Color.Unspecified else LocalContentColor.current,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.schedule_watchlist_only), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        items(state.scheduleDays, key = { it.toString() }) { day ->
            val count = state.scheduleEntries.count { it.date == day.toString() && (!state.scheduleWatchlistOnly || it.is_watchlisted) }
            val selected = day == state.selectedScheduleDay
            ChipSurface(
                selected = selected,
                onClick = { actions.onScheduleDay(day) },
                modifier = if (selected) Modifier.focusRequester(selectedDay) else Modifier
            ) {
                Text(
                    if (count > 0) "${scheduleDayLabel(day)} · $count" else scheduleDayLabel(day),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun ChipSurface(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.touchClick(onClick = onClick),
        shape = SelectableSurfaceDefaults.shape(RoundedCornerShape(50)),
        scale = SelectableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = BljadflixColors.SurfaceElevated,
            contentColor = BljadflixColors.TextSecondary,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedContentColor = MaterialTheme.colorScheme.onPrimary,
            focusedContainerColor = BljadflixColors.TextPrimary,
            focusedContentColor = BljadflixColors.Background,
            focusedSelectedContainerColor = BljadflixColors.TextPrimary,
            focusedSelectedContentColor = BljadflixColors.Background
        )
    ) {
        content()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ScheduleGrid(entries: List<CalendarEntry>, layout: GridLayout, onExitLeft: () -> Boolean, actions: MainActions) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.posterColumns),
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(layout.spacing),
        verticalArrangement = Arrangement.spacedBy(layout.spacing + 4.dp)
    ) {
        itemsIndexed(entries, key = { _, e -> "${e.source}:${e.title}:${e.season}:${e.episode}" }) { index, entry ->
            ScheduleCard(
                entry = entry,
                onClick = { actions.onScheduleClick(entry) },
                modifier = Modifier.onPreviewKeyEvent {
                    index % layout.posterColumns == 0 && it.isKeyDown(Key.DirectionLeft) && onExitLeft()
                }
            )
        }
    }
}

@Composable
private fun ScheduleCard(entry: CalendarEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    StandardCardContainer(
        modifier = modifier,
        imageCard = { interactionSource ->
            Card(
                onClick = onClick,
                interactionSource = interactionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .touchClick(onClick = onClick),
                shape = CardDefaults.shape(shape),
                scale = CardDefaults.scale(focusedScale = 1.08f),
                border = CardDefaults.border(
                    focusedBorder = Border(BorderStroke(3.dp, BljadflixColors.TextPrimary), shape = shape)
                ),
                colors = CardDefaults.colors(containerColor = BljadflixColors.SurfaceElevated)
            ) {
                Box(Modifier.fillMaxSize()) {
                    CoverImage(entry.cover_url, entry.source, entry.content_id ?: -1, entry.title, Modifier.fillMaxSize())
                    Text(
                        if (entry.released) stringResource(R.string.schedule_available) else entry.time,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (entry.released) BljadflixColors.Background else BljadflixColors.TextPrimary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .background(
                                if (entry.released) BljadflixColors.Success else BljadflixColors.Background.copy(alpha = 0.85f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    if (entry.is_watchlisted) {
                        Icon(
                            painterResource(R.drawable.ic_star_filled),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .background(BljadflixColors.Background.copy(alpha = 0.85f), RoundedCornerShape(50))
                                .padding(6.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        },
        title = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = BljadflixColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    stringResource(R.string.schedule_episode, entry.season, entry.episode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BljadflixColors.TextSecondary,
                    maxLines = 1
                )
                if (entry.languages.isNotEmpty()) {
                    Text(
                        entry.languages.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = BljadflixColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun MovieGrid(
    state: MainUiState,
    layout: GridLayout,
    gridState: LazyGridState,
    firstResultFocus: FocusRequester,
    onExitLeft: () -> Boolean,
    actions: MainActions
) {
    val onLoadMore by rememberUpdatedState(actions.onLoadMore)
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (last, total) ->
                if (total > 0 && last >= total - layout.posterColumns * 3) onLoadMore()
            }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.posterColumns),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(layout.spacing),
        verticalArrangement = Arrangement.spacedBy(layout.spacing + 4.dp)
    ) {
        itemsIndexed(state.movies, key = { _, movie -> "${movie.source}:${movie.id}" }) { index, movie ->
            PosterCard(
                movie = movie,
                onClick = { actions.onMovieClick(movie) },
                modifier = Modifier
                    .then(if (index == 0) Modifier.focusRequester(firstResultFocus) else Modifier)
                    .onPreviewKeyEvent {
                        index % layout.posterColumns == 0 && it.isKeyDown(Key.DirectionLeft) && onExitLeft()
                    }
            )
        }
        if (state.isEndOfList && state.movies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.main_end_of_list),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BljadflixColors.TextMuted,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        } else if (state.isLoading && state.movies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator(size = 32.dp)
                }
            }
        }
    }
}

@Composable
private fun PosterCard(movie: Movie, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StandardCardContainer(
        modifier = modifier,
        imageCard = { interactionSource ->
            Card(
                onClick = onClick,
                interactionSource = interactionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .touchClick(onClick = onClick),
                shape = CardDefaults.shape(RoundedCornerShape(12.dp)),
                scale = CardDefaults.scale(focusedScale = 1.08f),
                border = CardDefaults.border(
                    focusedBorder = Border(BorderStroke(3.dp, BljadflixColors.TextPrimary), shape = RoundedCornerShape(12.dp))
                ),
                colors = CardDefaults.colors(containerColor = BljadflixColors.SurfaceElevated)
            ) {
                CoverImage(
                    coverUrl = movie.cover_url,
                    source = movie.source,
                    contentId = movie.id,
                    contentDescription = movie.title,
                    modifier = Modifier.fillMaxSize()
                )
            }
        },
        title = {
            Text(
                movie.title,
                style = MaterialTheme.typography.titleSmall,
                color = BljadflixColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )
        }
    )
}

@Composable
private fun SkeletonGrid(layout: GridLayout) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.posterColumns),
        userScrollEnabled = false,
        contentPadding = PaddingValues(top = 8.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(layout.spacing),
        verticalArrangement = Arrangement.spacedBy(layout.spacing + 4.dp)
    ) {
        items(layout.posterColumns * 3) {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BljadflixColors.SurfaceElevated)
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(BljadflixColors.SurfaceElevated)
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ContinueWatchingList(items: List<ContinueWatchingItem>, layout: GridLayout, onExitLeft: () -> Boolean, actions: MainActions) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.continueColumns),
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(layout.spacing),
        verticalArrangement = Arrangement.spacedBy(layout.spacing + 4.dp)
    ) {
        itemsIndexed(items, key = { _, item -> "${item.source}:${item.id}:${item.episode_id}" }) { index, item ->
            ContinueWatchingCard(
                item = item,
                onClick = { actions.onContinueClick(item) },
                onOptions = { actions.onContinueOptions(item) },
                modifier = Modifier.onPreviewKeyEvent {
                    index % layout.continueColumns == 0 && it.isKeyDown(Key.DirectionLeft) && onExitLeft()
                }
            )
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    onClick: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val progress = if (item.duration_seconds > 0) item.progress_seconds / item.duration_seconds else 0f
    val remainingMinutes = if (item.duration_seconds > item.progress_seconds) {
        ceil((item.duration_seconds - item.progress_seconds) / 60f).toInt().coerceAtLeast(1)
    } else {
        null
    }
    StandardCardContainer(
        modifier = modifier.onPreviewKeyEvent {
            if (it.isKeyDown(Key.Menu)) {
                onOptions()
                true
            } else {
                false
            }
        },
        imageCard = { interactionSource ->
            Card(
                onClick = onClick,
                onLongClick = onOptions,
                interactionSource = interactionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .touchClick(onLongClick = onOptions, onClick = onClick),
                shape = CardDefaults.shape(shape),
                scale = CardDefaults.scale(focusedScale = 1.06f),
                border = CardDefaults.border(
                    focusedBorder = Border(BorderStroke(3.dp, BljadflixColors.TextPrimary), shape = shape)
                ),
                colors = CardDefaults.colors(containerColor = BljadflixColors.SurfaceElevated)
            ) {
                Box(Modifier.fillMaxSize()) {
                    CoverImage(item.cover_url, item.source, item.id, item.title, Modifier.fillMaxSize())
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B0D14))))
                    )
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = BljadflixColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp, end = 14.dp, bottom = 18.dp)
                    )
                    LinearProgress(
                        progress = progress,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        height = 5.dp,
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                }
            }
        },
        title = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val episodeTitle = item.episode_title?.takeIf { it.isNotBlank() && !GENERIC_EPISODE_TITLE.matches(it.trim()) }?.let { " · $it" }.orEmpty()
                Text(
                    stringResource(R.string.main_continue_episode, item.season_number, item.episode_number, episodeTitle),
                    style = MaterialTheme.typography.titleSmall,
                    color = BljadflixColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (remainingMinutes != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.episode_remaining, remainingMinutes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BljadflixColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    )
}

private fun androidx.compose.ui.input.key.KeyEvent.isKeyDown(target: Key): Boolean =
    key == target && type == KeyEventType.KeyDown
