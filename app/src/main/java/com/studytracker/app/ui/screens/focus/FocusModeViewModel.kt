package com.studytracker.app.ui.screens.focus

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.data.system.InstalledApp
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.di.AppContainer
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.FocusSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FocusModeUiState(
    val selectedDurationMinutes: Int = 60,
    val selectedAllowedPackages: List<String> = emptyList(),
    val allowEarlyCancel: Boolean = false,
    val installedApps: List<InstalledApp> = emptyList(),
    val usageAccessGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val activeSession: FocusSession? = null,
    val remainingMillis: Long = 0L,
    val progress: Float = 0f,
    val showAppPicker: Boolean = false,
    val showEndConfirmDialog: Boolean = false
)

class FocusModeViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(FocusModeUiState())
    val uiState: StateFlow<FocusModeUiState> = _uiState.asStateFlow()

    init {
        loadInitial()
        observeSession()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            val prefs = container.preferences.getPreferences()
            val apps = container.installedApps.getInstalledApps()
            val validSaved = prefs.lastAllowedPackages
                .filter { pkg -> apps.any { it.packageName == pkg } }
                .take(4)

            _uiState.value = _uiState.value.copy(
                selectedDurationMinutes = prefs.lastSelectedFocusMinutes.takeIf { it in listOf(30, 60, 90) } ?: 60,
                selectedAllowedPackages = validSaved,
                allowEarlyCancel = prefs.lastFocusAllowEarlyCancel,
                installedApps = apps,
                usageAccessGranted = PermissionChecker.hasUsageStatsPermission(container.appContext),
                overlayPermissionGranted = PermissionChecker.canDrawOverlays(container.appContext)
            )
            container.focusModeRepository.reconcileActiveSession()
        }
    }

    private fun observeSession() {
        viewModelScope.launch {
            container.focusModeRepository.activeSessionFlow.collectLatest { active ->
                if (active == null || !active.isActive) {
                    _uiState.value = _uiState.value.copy(
                        activeSession = null,
                        remainingMillis = 0L,
                        progress = 0f,
                        showEndConfirmDialog = false
                    )
                    return@collectLatest
                }
                while (isActive) {
                    val nowEl = SystemClock.elapsedRealtime()
                    val nowW = System.currentTimeMillis()
                    val boot = BootCountProvider.currentBootCount(container.appContext)
                    val rem = TimerEngine.remainingFocusMillis(active, nowEl, nowW, boot)
                    val prog = TimerEngine.focusProgress(active, nowEl, nowW, boot)
                    if (rem <= 0L) {
                        container.focusModeRepository.reconcileActiveSession()
                        break
                    } else {
                        _uiState.value = _uiState.value.copy(
                            activeSession = active,
                            remainingMillis = rem,
                            progress = prog
                        )
                    }
                    delay(1000L)
                }
            }
        }
    }

    fun refreshStatus() {
        _uiState.value = _uiState.value.copy(
            usageAccessGranted = PermissionChecker.hasUsageStatsPermission(container.appContext),
            overlayPermissionGranted = PermissionChecker.canDrawOverlays(container.appContext)
        )
        viewModelScope.launch {
            container.focusModeRepository.reconcileActiveSession()
        }
    }

    fun selectDuration(minutes: Int) {
        _uiState.value = _uiState.value.copy(selectedDurationMinutes = minutes)
    }

    fun setAllowEarlyCancel(allow: Boolean) {
        _uiState.value = _uiState.value.copy(allowEarlyCancel = allow)
    }

    fun toggleAllowedPackage(packageName: String) {
        val current = _uiState.value.selectedAllowedPackages.toMutableList()
        if (packageName in current) {
            current.remove(packageName)
        } else if (current.size < 4) {
            current.add(packageName)
        }
        _uiState.value = _uiState.value.copy(selectedAllowedPackages = current)
    }

    fun setShowAppPicker(show: Boolean) {
        _uiState.value = _uiState.value.copy(showAppPicker = show)
    }

    fun setShowEndConfirm(show: Boolean) {
        if (show && _uiState.value.activeSession?.allowEarlyCancel != true) return
        _uiState.value = _uiState.value.copy(showEndConfirmDialog = show)
    }

    fun startSession() {
        val state = _uiState.value
        viewModelScope.launch {
            container.focusModeRepository.startFocusSession(
                durationMinutes = state.selectedDurationMinutes,
                allowedPackages = state.selectedAllowedPackages,
                allowEarlyCancel = state.allowEarlyCancel
            )
        }
    }

    fun endSessionEarly() {
        if (_uiState.value.activeSession?.allowEarlyCancel != true) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(showEndConfirmDialog = false)
            container.focusModeRepository.endFocusSession(completedNaturally = false)
        }
    }

    fun launchAllowedApp(packageName: String) {
        container.installedApps.launchApp(packageName)
    }

    fun getAppName(packageName: String): String =
        _uiState.value.installedApps.firstOrNull { it.packageName == packageName }?.appName
            ?: container.installedApps.getAppName(packageName)

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FocusModeViewModel(container) as T
    }
}
