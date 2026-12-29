package com.studytracker.app.ui.screens.home

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.di.AppContainer
import com.studytracker.app.domain.logic.FocusScoreCalculator
import com.studytracker.app.domain.logic.StreakCalculator
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.DashboardData
import com.studytracker.app.domain.model.FocusScoreBreakdown
import com.studytracker.app.domain.model.PermissionStatus
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val data: DashboardData = DashboardData(
        permissionStatus = PermissionStatus(false, false, false, false),
        todayScreenMillis = 0L,
        yesterdayScreenMillis = 0L,
        dailyScreenLimitMinutes = 300,
        unlockCount = 0,
        todayStudyMinutes = 0,
        dailyStudyGoalMinutes = 180,
        completedSessionsToday = 0,
        blockedAttemptsToday = 0,
        streakDays = 0,
        focusScore = FocusScoreBreakdown(0, 0, 0, 0, 0, 0),
        topApps = emptyList(),
        activeFocusSession = null,
        focusRemainingMillis = 0L
    )
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refresh(syncUsage = true)
        observeActiveFocusTicker()
    }

    fun refresh(syncUsage: Boolean = true) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = !_uiState.value.isLoading)
            val perms = PermissionChecker.getStatus(container.appContext)
            if (syncUsage && perms.usageAccessGranted) {
                container.usageRepository.syncTodayAndRecentDays(daysBack = 2, evaluateAlerts = true)
            }
            val prefs = container.preferences.getPreferences()
            val resetHour = prefs.dailyResetHour
            val todayKey = TimeFormatters.todayDateKey(resetHour)
            val todayDate = TimeFormatters.parseDateKey(todayKey)

            val todaySummary = container.usageRepository.getTodaySummary(resetHour)
            val yesterdaySummary = container.usageRepository.getYesterdaySummary(resetHour)
            val topApps = container.usageRepository.getTopAppsForToday(resetHour, limit = 4)

            val todayStudySec = container.database.studySessionDao().getTotalStudySecondsForDay(todayKey)
            val todayStudyMin = (todayStudySec / 60L).toInt()
            val completedToday = container.studyRepository.observeCompletedSessionsToday(resetHour).first()
            val blockedToday = container.appControlRepository.observeBlockedCountToday(resetHour).first()

            val minutesByDate = container.studyRepository.getMinutesByDateLastDays(365, resetHour)
            val streak = StreakCalculator.calculateStreakDays(minutesByDate, todayDate)
            val activeLast7 = StreakCalculator.calculateActiveDaysInWindow(minutesByDate, todayDate, 7)

            val screenMinutes = ((todaySummary?.totalScreenMillis ?: 0L) / 60_000L).toInt()
            val focusScore = FocusScoreCalculator.calculate(
                studyMinutes = todayStudyMin,
                dailyStudyGoalMinutes = prefs.dailyStudyGoalMinutes,
                screenMinutes = screenMinutes,
                dailyScreenLimitMinutes = prefs.dailyScreenLimitMinutes,
                activeStudyDaysLast7 = activeLast7
            )

            val activeFocus = container.focusModeRepository.getActiveSession()
            val focusRem = TimerEngine.remainingFocusMillis(
                activeFocus,
                SystemClock.elapsedRealtime(),
                System.currentTimeMillis(),
                BootCountProvider.currentBootCount(container.appContext)
            )
            if (activeFocus != null && focusRem <= 0L) {
                container.focusModeRepository.reconcileActiveSession()
            }

            _uiState.value = HomeUiState(
                isLoading = false,
                isRefreshing = false,
                data = DashboardData(
                    permissionStatus = perms,
                    todayScreenMillis = todaySummary?.totalScreenMillis ?: 0L,
                    yesterdayScreenMillis = yesterdaySummary?.totalScreenMillis ?: 0L,
                    dailyScreenLimitMinutes = prefs.dailyScreenLimitMinutes,
                    unlockCount = todaySummary?.unlockCount ?: 0,
                    todayStudyMinutes = todayStudyMin,
                    dailyStudyGoalMinutes = prefs.dailyStudyGoalMinutes,
                    completedSessionsToday = completedToday,
                    blockedAttemptsToday = blockedToday,
                    streakDays = streak,
                    focusScore = focusScore,
                    topApps = topApps,
                    activeFocusSession = if (focusRem > 0L) activeFocus else null,
                    focusRemainingMillis = focusRem
                )
            )
        }
    }

    private fun observeActiveFocusTicker() {
        viewModelScope.launch {
            container.focusModeRepository.activeSessionFlow.collectLatest { active ->
                if (active == null || !active.isActive) {
                    _uiState.value = _uiState.value.copy(
                        data = _uiState.value.data.copy(
                            activeFocusSession = null,
                            focusRemainingMillis = 0L
                        )
                    )
                    return@collectLatest
                }
                while (isActive) {
                    val rem = TimerEngine.remainingFocusMillis(
                        active,
                        SystemClock.elapsedRealtime(),
                        System.currentTimeMillis(),
                        BootCountProvider.currentBootCount(container.appContext)
                    )
                    if (rem <= 0L) {
                        container.focusModeRepository.reconcileActiveSession()
                        refresh(syncUsage = false)
                        break
                    } else {
                        _uiState.value = _uiState.value.copy(
                            data = _uiState.value.data.copy(
                                activeFocusSession = active,
                                focusRemainingMillis = rem
                            )
                        )
                    }
                    delay(1000L)
                }
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(container) as T
    }
}
