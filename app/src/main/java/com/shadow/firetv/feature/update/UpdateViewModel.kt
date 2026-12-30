package com.shadow.firetv.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shadow.firetv.BuildConfig
import com.shadow.firetv.core.data.MovieRepository
import com.shadow.firetv.core.data.MovieRepositoryImpl
import com.shadow.firetv.core.model.MainAppVersion
import com.shadow.firetv.core.network.RetrofitClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UpdateUiState(
    val available: MainAppVersion? = null,
    val isDownloading: Boolean = false,
    val progress: Int = 0,
    val error: String? = null
)

sealed interface UpdateEvent {
    data class Install(val apk: File) : UpdateEvent
}

class UpdateViewModel(
    private val repository: MovieRepository,
    private val installedVersionCode: Int,
    private val apkFile: File
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UpdateEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<UpdateEvent> = _events.asSharedFlow()

    private var dismissedVersionCode = installedVersionCode
    private var downloadedVersionCode: Int? = null
    private var isChecking = false
    private var downloadJob: Job? = null

    fun checkForUpdate(force: Boolean = false) {
        if (force) dismissedVersionCode = installedVersionCode
        if (isChecking || _uiState.value.isDownloading) return
        isChecking = true
        viewModelScope.launch {
            repository.getAppVersion().onSuccess { info ->
                val update = info.mainApp
                if (update.versionCode > dismissedVersionCode) {
                    _uiState.update { it.copy(available = update) }
                } else if (update.versionCode <= installedVersionCode) {
                    apkFile.delete()
                }
            }
            isChecking = false
        }
    }

    fun startUpdate() {
        val update = _uiState.value.available ?: return
        if (_uiState.value.isDownloading) return
        if (downloadedVersionCode == update.versionCode && apkFile.exists()) {
            _events.tryEmit(UpdateEvent.Install(apkFile))
            return
        }
        _uiState.update { it.copy(isDownloading = true, progress = 0, error = null) }
        downloadJob = viewModelScope.launch {
            repository.downloadFile((update.downloadUrl ?: DEFAULT_DOWNLOAD_URL).removePrefix("/"), apkFile) { progress ->
                _uiState.update { it.copy(progress = progress) }
            }.onSuccess {
                downloadedVersionCode = update.versionCode
                _uiState.update { it.copy(isDownloading = false, progress = 100) }
                _events.tryEmit(UpdateEvent.Install(it))
            }.onFailure { e ->
                _uiState.update { it.copy(isDownloading = false, error = e.message ?: "Unbekannter Fehler") }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(isDownloading = false, progress = 0) }
    }

    fun onInstallFailed(message: String) {
        downloadedVersionCode = null
        apkFile.delete()
        _uiState.update { it.copy(error = message) }
    }

    fun dismissUpdate() {
        cancelDownload()
        _uiState.value.available?.let { dismissedVersionCode = it.versionCode }
        _uiState.value = UpdateUiState()
    }

    class Factory(
        private val apkFile: File,
        private val repository: MovieRepository = MovieRepositoryImpl(RetrofitClient.instance),
        private val installedVersionCode: Int = BuildConfig.VERSION_CODE
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UpdateViewModel(repository, installedVersionCode, apkFile) as T
        }
    }

    companion object {
        private const val DEFAULT_DOWNLOAD_URL = "app/download/main"
    }
}
