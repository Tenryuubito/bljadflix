package com.shadow.firetv.feature.main

import android.app.Application
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import com.shadow.firetv.R
import com.shadow.firetv.core.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class IntroViewModel(application: Application) : AndroidViewModel(application) {

    private val _splashVisible = MutableStateFlow(true)
    val splashVisible: StateFlow<Boolean> = _splashVisible.asStateFlow()

    var isAnimationDone = false
        private set
    private var isAudioDone = !AppSettings.getInstance(application).isIntroEnabled()
    private var isDataLoaded = false
    private var player: MediaPlayer? = null

    init {
        if (!isAudioDone) playIntro()
    }

    fun onAnimationDone() {
        isAnimationDone = true
        hideWhenReady()
    }

    fun onDataLoaded() {
        isDataLoaded = true
        hideWhenReady()
    }

    fun skip() {
        releasePlayer()
        isAudioDone = true
        isAnimationDone = true
        hideWhenReady()
    }

    private fun playIntro() {
        val created = runCatching { MediaPlayer.create(getApplication(), R.raw.bljadflix_intro) }.getOrNull()
        if (created == null) {
            isAudioDone = true
            return
        }
        player = created
        created.setOnCompletionListener { onAudioFinished() }
        created.setOnErrorListener { _, _, _ ->
            onAudioFinished()
            true
        }
        runCatching { created.start() }.onFailure { onAudioFinished() }
    }

    private fun onAudioFinished() {
        releasePlayer()
        isAudioDone = true
        hideWhenReady()
    }

    private fun releasePlayer() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
    }

    private fun hideWhenReady() {
        if (isAnimationDone && isAudioDone && isDataLoaded) _splashVisible.value = false
    }

    override fun onCleared() {
        releasePlayer()
    }
}
