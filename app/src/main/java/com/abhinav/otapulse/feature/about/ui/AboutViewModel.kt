package com.abhinav.otapulse.feature.about.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abhinav.otapulse.core.model.AppUpdateInfo
import com.abhinav.otapulse.core.network.UpdateInfo
import com.abhinav.otapulse.feature.settings.CheckAppUpdateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AboutUiState(
    val isCheckingUpdate: Boolean = false,
    val pendingUpdateInfo: UpdateInfo? = null,
    val navigateToUpdate: UpdateInfo? = null,
    val showUpToDateToast: Boolean = false
)

@HiltViewModel
class AboutViewModel @Inject constructor(
    private val checkAppUpdateUseCase: CheckAppUpdateUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AboutUiState())
    val uiState: StateFlow<AboutUiState> = _uiState.asStateFlow()

    private var hasCheckedSilently = false

    fun checkSilently(currentVersion: String) {
        if (hasCheckedSilently) return
        hasCheckedSilently = true
        viewModelScope.launch {
            val info = checkAppUpdateUseCase(currentVersion).getOrNull()?.toUpdateInfo()
            if (info != null) {
                _uiState.update { it.copy(pendingUpdateInfo = info) }
            }
        }
    }

    fun checkManually(currentVersion: String) {
        val current = _uiState.value
        if (current.pendingUpdateInfo != null) {
            _uiState.update { it.copy(navigateToUpdate = current.pendingUpdateInfo) }
            return
        }
        if (current.isCheckingUpdate) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            val info = checkAppUpdateUseCase(currentVersion).getOrNull()?.toUpdateInfo()
            _uiState.update {
                if (info != null) {
                    it.copy(
                        isCheckingUpdate = false,
                        pendingUpdateInfo = info,
                        navigateToUpdate = info
                    )
                } else {
                    it.copy(
                        isCheckingUpdate = false,
                        showUpToDateToast = true
                    )
                }
            }
        }
    }

    fun consumeNavigateToUpdate() {
        _uiState.update { it.copy(navigateToUpdate = null) }
    }

    fun consumeUpToDateToast() {
        _uiState.update { it.copy(showUpToDateToast = false) }
    }

    private fun AppUpdateInfo.toUpdateInfo(): UpdateInfo =
        UpdateInfo(version = version, downloadUrl = downloadUrl, changelog = changelog)
}
