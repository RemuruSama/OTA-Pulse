package com.abhinav.otapulse.feature.settings.ui

import android.content.Context
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abhinav.otapulse.core.network.AppUpdateDownloader
import com.abhinav.otapulse.core.network.AppUpdateSecurity
import com.abhinav.otapulse.feature.settings.CheckAppUpdateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Inject

data class AppUpdateUiState(
    val version: String = "",
    val url: String = "",
    val changelog: String = "",
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val downloadedFile: File? = null,
    val downloadError: String? = null,
    val noNewerUpdateToast: Boolean = false
)

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val checkAppUpdateUseCase: CheckAppUpdateUseCase,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private var initialized = false

    fun initialize(versionArg: String, urlArg: String, changelogArg: String) {
        if (initialized) return
        initialized = true
        _uiState.update {
            it.copy(
                version = versionArg,
                url = urlArg,
                changelog = changelogArg
            )
        }
    }

    fun checkForUpdate(currentVersion: String) {
        if (_uiState.value.isChecking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true) }
            val info = checkAppUpdateUseCase(currentVersion).getOrNull()
            _uiState.update {
                if (info != null) {
                    it.copy(
                        isChecking = false,
                        version = info.version,
                        url = info.downloadUrl,
                        changelog = info.changelog
                    )
                } else {
                    it.copy(
                        isChecking = false,
                        noNewerUpdateToast = true
                    )
                }
            }
        }
    }

    fun consumeNoNewerUpdateToast() {
        _uiState.update { it.copy(noNewerUpdateToast = false) }
    }

    fun startDownload() {
        val state = _uiState.value
        if (state.isDownloading) return

        val url = state.url
        val version = state.version
        if (!AppUpdateSecurity.isTrustedUpdateUrl(url)) {
            _uiState.update { it.copy(downloadError = "Untrusted update download URL") }
            return
        }
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (downloadsDir == null) {
            _uiState.update { it.copy(downloadError = "Downloads directory unavailable") }
            return
        }
        val fileName = AppUpdateSecurity.sanitizeApkFileName(version)
        val targetFile = File(downloadsDir, fileName)
        if (!targetFile.canonicalPath.startsWith(downloadsDir.canonicalPath + File.separator)) {
            _uiState.update { it.copy(downloadError = "Invalid download target path") }
            return
        }

        _uiState.update { it.copy(isDownloading = true, downloadError = null, downloadProgress = 0) }
        viewModelScope.launch {
            AppUpdateDownloader.downloadApk(url, targetFile, okHttpClient)
                .collect { downloadState ->
                    when (downloadState) {
                        is AppUpdateDownloader.DownloadState.Downloading -> {
                            _uiState.update { it.copy(downloadProgress = downloadState.progress) }
                        }
                        is AppUpdateDownloader.DownloadState.Success -> {
                            _uiState.update {
                                it.copy(
                                    isDownloading = false,
                                    downloadedFile = downloadState.file
                                )
                            }
                        }
                        is AppUpdateDownloader.DownloadState.Error -> {
                            _uiState.update {
                                it.copy(
                                    isDownloading = false,
                                    downloadError = downloadState.exception.message ?: "Download failed"
                                )
                            }
                        }
                        else -> Unit
                    }
                }
        }
    }
}
