package com.studytracker.app.ui.screens.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.di.AppContainer
import com.studytracker.app.domain.model.DateRangeFilter
import com.studytracker.app.domain.model.FocusScoreBreakdown
import com.studytracker.app.domain.model.ReportsData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ReportsUiState(
    val selectedTab: Int = 0, // 0=Screen Time, 1=Study, 2=Insights
    val selectedRange: DateRangeFilter = DateRangeFilter.DAYS_7,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val showDateRangePicker: Boolean = false,
    val isLoading: Boolean = true,
    val data: ReportsData = ReportsData(
        range = DateRangeFilter.DAYS_7,
        startDateKey = "",
        endDateKey = "",
        totalScreenMillis = 0L,
        previousScreenMillis = 0L,
        avgDailyScreenMinutes = 0,
        totalStudyMinutes = 0,
        previousStudyMinutes = 0,
        avgDailyStudyMinutes = 0,
        completedSessionsCount = 0,
        totalUnlocks = 0,
        totalLaunches = 0,
        streakDays = 0,
        consistencyPercent = 0,
        studyGoalCompletionPercent = 0,
        focusScore = FocusScoreBreakdown(0, 0, 0, 0, 0, 0),
        screenChart = emptyList(),
        studyChart = emptyList(),
        mostUsedApps = emptyList(),
        subjectBreakdown = emptyList(),
        blockedAttemptsCount = 0
    )
)

class ReportsViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    init {
        load(DateRangeFilter.DAYS_7, shouldSync = true)
    }

    fun selectTab(tab: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = tab)
    }

    fun selectRange(range: DateRangeFilter) {
        if (range == DateRangeFilter.CUSTOM) {
            _uiState.value = _uiState.value.copy(showDateRangePicker = true)
            return
        }
        load(range, shouldSync = false)
    }

    fun applyCustomRange(startMs: Long?, endMs: Long?) {
        _uiState.value = _uiState.value.copy(showDateRangePicker = false)
        if (startMs == null || endMs == null) return
        val zone = ZoneId.systemDefault()
        val s = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
        val e = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDate()
        load(DateRangeFilter.CUSTOM, s, e, shouldSync = false)
    }

    fun dismissDatePicker() {
        _uiState.value = _uiState.value.copy(showDateRangePicker = false)
    }

    fun refresh() {
        val state = _uiState.value
        load(state.selectedRange, state.customStart, state.customEnd, shouldSync = true)
    }

    private fun load(
        range: DateRangeFilter,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null,
        shouldSync: Boolean = false
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                selectedRange = range,
                customStart = customStart,
                customEnd = customEnd
            )
            if (shouldSync && PermissionChecker.hasUsageStatsPermission(container.appContext)) {
                container.usageRepository.syncTodayAndRecentDays(daysBack = 6, evaluateAlerts = false)
            }
            val loaded = container.reportsRepository.loadReports(range, customStart, customEnd)
            _uiState.value = _uiState.value.copy(isLoading = false, data = loaded)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ReportsViewModel(container) as T
    }
}
