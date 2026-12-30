package com.shadow.firetv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.shadow.firetv.R
import com.shadow.firetv.core.source.StreamingSource
import com.shadow.firetv.core.ui.components.LoadingIndicator
import com.shadow.firetv.core.ui.components.TvActionButton
import com.shadow.firetv.core.ui.components.isCompactWidth
import com.shadow.firetv.core.ui.components.isTouchUi
import com.shadow.firetv.core.ui.components.touchClick
import com.shadow.firetv.core.ui.theme.BljadflixColors
import com.shadow.firetv.core.ui.theme.ScreenBackground

data class SettingsActions(
    val onSourceSelected: (StreamingSource) -> Unit,
    val onToggleIntro: () -> Unit,
    val onTriggerIndexer: () -> Unit,
    val onSync: () -> Unit,
    val onClearCache: () -> Unit,
    val onCheckUpdate: () -> Unit,
    val onLogout: () -> Unit
)

@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions) {
    val firstFocus = remember { FocusRequester() }
    val touch = isTouchUi()
    val compact = isCompactWidth()
    LaunchedEffect(Unit) { if (!touch) runCatching { firstFocus.requestFocus() } }

    ScreenBackground {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 16.dp else 48.dp, vertical = if (compact) 16.dp else 32.dp)
        ) {
            Text(stringResource(R.string.title_settings), style = MaterialTheme.typography.headlineMedium, color = BljadflixColors.TextPrimary)
            Spacer(Modifier.height(if (compact) 16.dp else 24.dp))
            if (compact) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SettingsCards(state, actions, firstFocus, Modifier.fillMaxWidth(), scrollable = false)
                }
            } else {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SettingsCards(state, actions, firstFocus, Modifier.weight(1f), scrollable = true)
                }
            }
        }
    }
}

@Composable
private fun SettingsCards(
    state: SettingsUiState,
    actions: SettingsActions,
    firstFocus: FocusRequester,
    cardModifier: Modifier,
    scrollable: Boolean
) {
    SettingsCard(stringResource(R.string.settings_source_label), cardModifier, scrollable) {
        StreamingSource.values().forEach { source ->
            val selected = source == state.selectedSource
            SettingsRow(
                onClick = { actions.onSourceSelected(source) },
                highlighted = selected,
                modifier = if (selected) Modifier.focusRequester(firstFocus) else Modifier
            ) { contentColor ->
                Column(Modifier.weight(1f)) {
                    Text(source.displayName, style = MaterialTheme.typography.titleMedium, color = contentColor)
                    Text(source.category, style = MaterialTheme.typography.bodyMedium, color = contentColor.copy(alpha = 0.7f))
                }
                if (selected) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp))
                }
            }
        }
    }

    SettingsCard(stringResource(R.string.settings_section_playback), cardModifier, scrollable) {
        SettingsRow(onClick = actions.onToggleIntro) { contentColor ->
            Text(
                stringResource(R.string.settings_intro),
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            Toggle(state.isIntroEnabled)
        }
        TvActionButton(
            text = stringResource(R.string.btn_sync_data),
            onClick = actions.onSync,
            enabled = !state.isSyncing,
            icon = painterResource(R.drawable.ic_sync),
            modifier = Modifier.fillMaxWidth(),
            trailing = busyIndicator(state.isSyncing)
        )
        StatusText(state.syncStatusMessage)
        TvActionButton(
            text = stringResource(R.string.btn_trigger_indexer),
            onClick = actions.onTriggerIndexer,
            enabled = !state.isIndexing,
            icon = painterResource(R.drawable.ic_sync),
            modifier = Modifier.fillMaxWidth(),
            trailing = busyIndicator(state.isIndexing)
        )
        StatusText(state.indexingStatusMessage)
        TvActionButton(
            text = stringResource(R.string.btn_clear_cache),
            onClick = actions.onClearCache,
            icon = painterResource(R.drawable.ic_trash),
            modifier = Modifier.fillMaxWidth()
        )
    }

    SettingsCard(stringResource(R.string.settings_section_account), cardModifier, scrollable) {
        Row(Modifier.fillMaxWidth()) {
            InfoItem(stringResource(R.string.settings_username), state.username, Modifier.weight(1f))
            InfoItem(stringResource(R.string.settings_version), state.appVersion, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            InfoItem(stringResource(R.string.settings_device_id), state.deviceId, Modifier.weight(1f))
            InfoItem(stringResource(R.string.settings_user_id), if (state.userId != -1) "#${state.userId}" else "-", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        TvActionButton(
            text = stringResource(R.string.btn_check_update),
            onClick = actions.onCheckUpdate,
            enabled = !state.isCheckingUpdate,
            icon = painterResource(R.drawable.ic_sync),
            modifier = Modifier.fillMaxWidth(),
            trailing = busyIndicator(state.isCheckingUpdate)
        )
        TvActionButton(
            text = stringResource(R.string.btn_logout),
            onClick = actions.onLogout,
            icon = painterResource(R.drawable.ic_logout),
            iconTint = BljadflixColors.Error,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun busyIndicator(busy: Boolean): (@Composable () -> Unit)? =
    if (busy) {
        { LoadingIndicator(size = 18.dp, color = BljadflixColors.TextPrimary) }
    } else {
        null
    }

@Composable
private fun SettingsCard(title: String, modifier: Modifier, scrollable: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .background(BljadflixColors.Surface, RoundedCornerShape(20.dp))
            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = BljadflixColors.TextPrimary)
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun SettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable RowScope.(Color) -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .touchClick(onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (highlighted) BljadflixColors.SurfaceFocused else BljadflixColors.SurfaceElevated,
            contentColor = BljadflixColors.TextPrimary,
            focusedContainerColor = BljadflixColors.TextPrimary,
            focusedContentColor = BljadflixColors.Background
        )
    ) {
        val contentColor = LocalContentColor.current
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content(contentColor)
        }
    }
}

@Composable
private fun Toggle(checked: Boolean) {
    Box(
        Modifier
            .width(48.dp)
            .height(28.dp)
            .background(if (checked) MaterialTheme.colorScheme.primary else BljadflixColors.Border, RoundedCornerShape(14.dp))
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .size(22.dp)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
private fun StatusText(message: String?) {
    if (message != null) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = BljadflixColors.TextSecondary)
    }
}

@Composable
private fun InfoItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 4.dp, horizontal = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = BljadflixColors.TextMuted)
        Text(value, style = MaterialTheme.typography.titleSmall, color = BljadflixColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
