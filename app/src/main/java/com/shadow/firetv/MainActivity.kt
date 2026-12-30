package com.shadow.firetv

import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.shadow.firetv.core.model.ContinueWatchingItem
import com.shadow.firetv.core.model.Movie
import com.shadow.firetv.core.settings.AppSettings
import com.shadow.firetv.core.ui.components.DialogAction
import com.shadow.firetv.core.ui.components.TvDialog
import com.shadow.firetv.core.ui.theme.BljadflixTheme
import com.shadow.firetv.feature.auth.LoginActivity
import com.shadow.firetv.feature.main.MainActions
import com.shadow.firetv.feature.main.MainEvent
import com.shadow.firetv.feature.main.MainScreen
import com.shadow.firetv.feature.main.MainViewModel
import com.shadow.firetv.feature.main.SplashOverlay
import com.shadow.firetv.feature.settings.SettingsActivity
import com.shadow.firetv.feature.update.UpdateEvent
import com.shadow.firetv.feature.update.UpdateUiState
import com.shadow.firetv.feature.update.UpdateViewModel
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory() }
    private val updateViewModel: UpdateViewModel by viewModels {
        UpdateViewModel.Factory(File(File(cacheDir, "updates"), "bljadflix-update.apk"))
    }

    private var isSplashAnimDone = false
    private var isIntroAudioDone = false
    private var isInitialDataLoaded = false
    private var mediaPlayer: MediaPlayer? = null
    private val isSplashVisible = mutableStateOf(true)
    private val optionsItem = mutableStateOf<ContinueWatchingItem?>(null)
    private var awaitingInstallPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (AppSettings.getInstance(this).isIntroEnabled()) {
            playIntro()
        } else {
            isIntroAudioDone = true
        }

        val actions = MainActions(
            onSidebarSelect = viewModel::selectSidebarIndex,
            onSearchChange = viewModel::onSearchQueryChanged,
            onOpenSettings = viewModel::openSettings,
            onMovieClick = ::openSeries,
            onContinueClick = ::openPlayer,
            onContinueOptions = { optionsItem.value = it },
            onScheduleDay = viewModel::selectScheduleDay,
            onScheduleWatchlistToggle = viewModel::toggleScheduleWatchlistOnly,
            onScheduleClick = { viewModel.openScheduleEntry(it, ::openSeries) },
            onLoadMore = { viewModel.loadContentBottom() },
            onRetry = viewModel::retry
        )

        setContent {
            BljadflixTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val update by updateViewModel.uiState.collectAsStateWithLifecycle()
                val splashVisible by isSplashVisible
                val options by optionsItem

                LaunchedEffect(state.isInitializing) {
                    if (!state.isInitializing) {
                        isInitialDataLoaded = true
                        checkSplashAndHide()
                    }
                }

                Box {
                    MainScreen(state = state, isSplashVisible = splashVisible, actions = actions)
                    AnimatedVisibility(visible = splashVisible, exit = fadeOut(tween(400))) {
                        SplashOverlay(
                            progressPercent = state.initProgressPercent,
                            statusText = state.initStepDescription,
                            onAnimationDone = {
                                isSplashAnimDone = true
                                checkSplashAndHide()
                            }
                        )
                    }
                }

                options?.let { item -> ContinueWatchingOptionsDialog(item) }
                if (update.available != null && !splashVisible && options == null) {
                    UpdateDialog(update)
                }
            }
        }

        observeEvents()
    }

    @androidx.compose.runtime.Composable
    private fun ContinueWatchingOptionsDialog(item: ContinueWatchingItem) {
        val close = { optionsItem.value = null }
        TvDialog(
            title = item.title,
            onDismiss = close,
            actions = listOf(
                DialogAction(stringResource(R.string.continue_option_play, item.season_number, item.episode_number), isPrimary = true) {
                    close()
                    openPlayer(item)
                },
                DialogAction(stringResource(R.string.continue_option_series)) {
                    close()
                    openSeries(item)
                },
                DialogAction(stringResource(R.string.continue_option_remove)) {
                    close()
                    viewModel.hideContinueWatching(item)
                },
                DialogAction(stringResource(R.string.dialog_cancel), onClick = close)
            )
        )
    }

    @androidx.compose.runtime.Composable
    private fun UpdateDialog(state: UpdateUiState) {
        val update = state.available ?: return
        if (state.isDownloading) {
            TvDialog(
                title = stringResource(R.string.update_dialog_title),
                message = stringResource(R.string.update_downloading, update.versionName, state.progress),
                onDismiss = updateViewModel::cancelDownload,
                actions = listOf(DialogAction(stringResource(R.string.dialog_cancel), onClick = updateViewModel::cancelDownload))
            )
            return
        }
        val changelog = update.changelog?.takeIf { it.isNotBlank() }
        val message = buildString {
            append(stringResource(R.string.update_dialog_message, update.versionName, BuildConfig.VERSION_NAME))
            if (changelog != null) {
                append("\n\n")
                append(changelog)
            }
            state.error?.let {
                append("\n\n")
                append(stringResource(R.string.update_failed, it))
            }
        }
        TvDialog(
            title = stringResource(R.string.update_dialog_title),
            message = message,
            onDismiss = updateViewModel::dismissUpdate,
            actions = listOf(
                DialogAction(stringResource(R.string.update_dialog_install), isPrimary = true, onClick = updateViewModel::startUpdate),
                DialogAction(stringResource(R.string.update_dialog_later), onClick = updateViewModel::dismissUpdate)
            )
        )
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                updateViewModel.events.collect { event ->
                    when (event) {
                        is UpdateEvent.Install -> installApk(event.apk)
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is MainEvent.ShowToast -> Toast.makeText(this@MainActivity, event.message, Toast.LENGTH_SHORT).show()
                        is MainEvent.NavigateToLogin -> {
                            val intent = Intent(this@MainActivity, LoginActivity::class.java).apply {
                                if (!event.message.isNullOrEmpty()) putExtra("KICKOUT_MESSAGE", event.message)
                            }
                            startActivity(intent)
                            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                            finish()
                        }
                        is MainEvent.NavigateToSettings -> {
                            startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_CHECK_UPDATE, false)) {
            intent.removeExtra(EXTRA_CHECK_UPDATE)
            updateViewModel.checkForUpdate(force = true)
        }
    }

    override fun onResume() {
        super.onResume()
        if (awaitingInstallPermission) {
            awaitingInstallPermission = false
            if (packageManager.canRequestPackageInstalls()) updateViewModel.startUpdate()
        }
        viewModel.checkAuthStatus()
        viewModel.refreshState()
        viewModel.refreshOnResume()
        updateViewModel.checkForUpdate()
    }

    private fun openSeries(movie: Movie) {
        openSeries(movie.id, movie.title, movie.description, movie.genre, movie.cover_url, movie.source)
    }

    private fun openSeries(item: ContinueWatchingItem) {
        openSeries(item.id, item.title, item.description, item.genre, item.cover_url, item.source)
    }

    private fun openSeries(id: Int, title: String, description: String?, genre: String?, coverUrl: String?, source: String?) {
        val intent = Intent(this, SeriesDetailActivity::class.java).apply {
            putExtra("CONTENT_ID", id)
            putExtra("TITLE", title)
            putExtra("DESCRIPTION", description)
            putExtra("GENRE", genre)
            putExtra("COVER_URL", coverUrl)
            putExtra("SOURCE", source)
        }
        startActivity(intent)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun openPlayer(item: ContinueWatchingItem) {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra("EPISODE_ID", item.episode_id)
            putExtra("CONTENT_ID", item.id)
            putExtra("SOURCE", item.source)
            putExtra("TITLE", item.title)
        }
        startActivity(intent)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun installApk(apk: File) {
        if (packageManager.getPackageArchiveInfo(apk.path, 0) == null) {
            updateViewModel.onInstallFailed(getString(R.string.update_corrupt))
            return
        }
        if (!packageManager.canRequestPackageInstalls()) {
            openUnknownSourcesSettings()
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            updateViewModel.onInstallFailed(e.localizedMessage ?: getString(R.string.update_install_error))
        }
    }

    private fun openUnknownSourcesSettings() {
        val opened = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        ).any { intent ->
            try {
                startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
        if (!opened) {
            updateViewModel.onInstallFailed(getString(R.string.update_permission_missing))
            return
        }
        awaitingInstallPermission = true
        Toast.makeText(this, R.string.update_permission_hint, Toast.LENGTH_LONG).show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSplashVisible.value && event.keyCode != KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) skipIntro()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun playIntro() {
        try {
            val player = MediaPlayer.create(this, R.raw.bljadflix_intro)
            if (player == null) {
                isIntroAudioDone = true
                return
            }
            mediaPlayer = player
            player.setOnCompletionListener { mp -> onIntroFinished(mp) }
            player.setOnErrorListener { mp, _, _ ->
                onIntroFinished(mp)
                true
            }
            player.start()
        } catch (_: Exception) {
            isIntroAudioDone = true
        }
    }

    private fun onIntroFinished(mp: MediaPlayer) {
        mp.release()
        if (mediaPlayer === mp) mediaPlayer = null
        isIntroAudioDone = true
        checkSplashAndHide()
    }

    private fun skipIntro() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        isIntroAudioDone = true
        isSplashAnimDone = true
        checkSplashAndHide()
    }

    private fun checkSplashAndHide() {
        if (isSplashAnimDone && isIntroAudioDone && isInitialDataLoaded) isSplashVisible.value = false
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_CHECK_UPDATE = "CHECK_UPDATE"
    }
}
