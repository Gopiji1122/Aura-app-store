package com.studytracker.app.ui.screens.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.di.AppContainer
import com.studytracker.app.domain.model.AppCategory
import com.studytracker.app.domain.model.AppUsageInfo
import com.studytracker.app.domain.model.PermissionStatus
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.service.StudyTimerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppControlUiState(
    val apps: List<AppUsageInfo> = emptyList(),
    val filteredApps: List<AppUsageInfo> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: AppCategory? = null, // null = All Apps
    val permissionStatus: PermissionStatus = PermissionStatus(false, false, false, false),
    val editingApp: AppUsageInfo? = null,
    val showAppPickerSheet: Boolean = false
)

class AppControlViewModel(private val container: AppContainer) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<AppCategory?>(null)
    private val permissionStatus = MutableStateFlow(PermissionChecker.getStatus(container.appContext))
    private val editingApp = MutableStateFlow<AppUsageInfo?>(null)
    private val showAppPicker = MutableStateFlow(false)
    private val appsRefreshTick = MutableStateFlow(0)

    val uiState: StateFlow<AppControlUiState> = combine(
        combine(
            container.appControlRepository.observeAppsWithRules(),
            appsRefreshTick
        ) { apps, _ -> apps },
        searchQuery,
        selectedCategory,
        permissionStatus,
        editingApp,
        showAppPicker
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val apps = args[0] as List<AppUsageInfo>
        val query = args[1] as String
        val cat = args[2] as AppCategory?
        val perms = args[3] as PermissionStatus
        val editing = args[4] as AppUsageInfo?
        val picker = args[5] as Boolean

        val filtered = apps.filter { app ->
            val matchesCat = cat == null || app.category == cat
            val matchesQuery = query.isBlank() ||
                app.appName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }

        AppControlUiState(
            apps = apps,
            filteredApps = filtered,
            searchQuery = query,
            selectedCategory = cat,
            permissionStatus = perms,
            editingApp = editing,
            showAppPickerSheet = picker
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppControlUiState(
            permissionStatus = PermissionChecker.getStatus(container.appContext)
        )
    )

    fun refreshPermissionsAndUsage() {
        permissionStatus.value = PermissionChecker.getStatus(container.appContext)
        viewModelScope.launch {
            if (permissionStatus.value.usageAccessGranted) {
                container.usageRepository.syncTodayOnly(evaluateAlerts = true)
            }
            container.installedApps.getInstalledApps(forceRefresh = true)
            StudyTimerService.syncServiceState(container.appContext)
            appsRefreshTick.value += 1
        }
    }

    fun onSearchChange(q: String) {
        searchQuery.value = q
    }

    fun onCategorySelected(category: AppCategory?) {
        selectedCategory.value = category
    }

    fun openEditor(app: AppUsageInfo) {
        editingApp.value = app
        showAppPicker.value = false
    }

    fun closeEditor() {
        editingApp.value = null
    }

    fun openAppPicker() {
        showAppPicker.value = true
    }

    fun closeAppPicker() {
        showAppPicker.value = false
    }

    fun saveRule(
        app: AppUsageInfo,
        category: AppCategory,
        limitMinutes: Int?,
        mode: RestrictionMode,
        warn80: Boolean,
        warn90: Boolean
    ) {
        viewModelScope.launch {
            container.appControlRepository.saveAppRule(
                packageName = app.packageName,
                appName = app.appName,
                category = category,
                dailyLimitMinutes = limitMinutes,
                restrictionMode = mode,
                warnAt80 = warn80,
                warnAt90 = warn90
            )
            StudyTimerService.syncServiceState(container.appContext)
            editingApp.value = null
        }
    }

    fun removeLimit(app: AppUsageInfo) {
        viewModelScope.launch {
            container.appControlRepository.removeAppLimit(app.packageName)
            StudyTimerService.syncServiceState(container.appContext)
            editingApp.value = null
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AppControlViewModel(container) as T
    }
}
