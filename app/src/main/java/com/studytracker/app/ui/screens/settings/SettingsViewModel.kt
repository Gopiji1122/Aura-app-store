package com.studytracker.app.ui.screens.settings

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytracker.app.data.backup.ImportResult
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.di.AppContainer
import com.studytracker.app.domain.model.AppLanguage
import com.studytracker.app.domain.model.PermissionStatus
import com.studytracker.app.domain.model.ThemeMode
import com.studytracker.app.domain.model.UserPreferences
import com.studytracker.app.service.StudyTimerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SettingsSheet {
    SCREEN_TIME,
    STUDY,
    APP_CONTROL,
    NOTIFICATIONS,
    DATA,
    ABOUT
}

data class SettingsUiState(
    val prefs: UserPreferences = UserPreferences(),
    val permissionStatus: PermissionStatus = PermissionStatus(false, false, false, false),
    val activeSheet: SettingsSheet? = null,
    val statusMessage: String? = null,
    val importResultCount: Int? = null,
    val showClearConfirm: Boolean = false
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(permissionStatus = PermissionChecker.getStatus(container.appContext))
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.preferences.preferencesFlow.collect { prefs ->
                _uiState.value = _uiState.value.copy(prefs = prefs)
            }
        }
    }

    fun refreshPermissions() {
        _uiState.value = _uiState.value.copy(
            permissionStatus = PermissionChecker.getStatus(container.appContext)
        )
        viewModelScope.launch {
            StudyTimerService.syncServiceState(container.appContext)
        }
    }

    fun openSheet(sheet: SettingsSheet) {
        refreshPermissions()
        _uiState.value = _uiState.value.copy(activeSheet = sheet)
    }

    fun closeSheet() {
        _uiState.value = _uiState.value.copy(activeSheet = null)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.preferences.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferences.setLanguage(language)
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(language.tag)
            )
        }
    }

    fun updateScreenTimeSettings(
        dailyLimitMinutes: Int? = null,
        warnAt80: Boolean? = null,
        warnAt90: Boolean? = null,
        warnAt100: Boolean? = null,
        restrictAtGlobalLimit: Boolean? = null,
        dailyResetHour: Int? = null
    ) {
        viewModelScope.launch {
            container.preferences.updateScreenTimeSettings(
                dailyLimitMinutes,
                warnAt80,
                warnAt90,
                warnAt100,
                restrictAtGlobalLimit,
                dailyResetHour
            )
            StudyTimerService.syncServiceState(container.appContext)
        }
    }

    fun updateStudySettings(
        defaultStudyMinutes: Int? = null,
        pomodoroWorkMinutes: Int? = null,
        pomodoroBreakMinutes: Int? = null,
        dailyStudyGoalMinutes: Int? = null,
        weeklyStudyGoalMinutes: Int? = null,
        breakRemindersEnabled: Boolean? = null,
        notificationsEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            container.preferences.updateStudySettings(
                defaultStudyMinutes,
                pomodoroWorkMinutes,
                pomodoroBreakMinutes,
                dailyStudyGoalMinutes,
                weeklyStudyGoalMinutes,
                breakRemindersEnabled,
                notificationsEnabled
            )
        }
    }

    fun exportJsonToUri(uri: Uri, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            val ok = runCatching {
                val payload = container.backupManager.exportJson()
                withContext(Dispatchers.IO) {
                    container.appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
            }.isSuccess
            _uiState.value = _uiState.value.copy(statusMessage = if (ok) successMsg else failMsg)
        }
    }

    fun exportCsvToUri(uri: Uri, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            val ok = runCatching {
                val csv = container.backupManager.exportCsv()
                withContext(Dispatchers.IO) {
                    container.appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
            }.isSuccess
            _uiState.value = _uiState.value.copy(statusMessage = if (ok) successMsg else failMsg)
        }
    }

    fun importJsonFromUri(uri: Uri, invalidMsg: String) {
        viewModelScope.launch {
            val raw = runCatching {
                withContext(Dispatchers.IO) {
                    container.appContext.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
            }.getOrNull()

            if (raw.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(statusMessage = invalidMsg)
                return@launch
            }
            when (val res = container.backupManager.importJson(raw)) {
                is ImportResult.Success -> {
                    _uiState.value = _uiState.value.copy(importResultCount = res.importedCount)
                }
                is ImportResult.Failure -> {
                    _uiState.value = _uiState.value.copy(statusMessage = "$invalidMsg (${res.reason})")
                }
            }
        }
    }

    fun consumeMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null, importResultCount = null)
    }

    fun setShowClearConfirm(show: Boolean) {
        _uiState.value = _uiState.value.copy(showClearConfirm = show)
    }

    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            if (container.focusModeRepository.hasLockedActiveSession()) {
                _uiState.value = _uiState.value.copy(
                    showClearConfirm = false,
                    statusMessage = container.appContext.getString(
                        com.studytracker.app.R.string.settings_clear_blocked_by_focus
                    )
                )
                return@launch
            }
            container.database.studySessionDao().clearAll()
            container.database.subjectDao().clearAll()
            container.database.appRuleDao().clearAll()
            container.database.usageDao().clearAppUsage()
            container.database.usageDao().clearSummaries()
            container.database.focusSessionDao().clearAll()
            container.database.blockedAttemptDao().clearAll()
            container.database.notificationLogDao().clearAll()
            container.preferences.clearActiveTimer()
            _uiState.value = _uiState.value.copy(showClearConfirm = false, activeSheet = null)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
