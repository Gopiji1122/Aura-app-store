package com.studytracker.app.ui.screens.study

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.di.AppContainer
import com.studytracker.app.domain.logic.StreakCalculator
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.ActiveTimerSnapshot
import com.studytracker.app.domain.model.StudySession
import com.studytracker.app.domain.model.StudySessionType
import com.studytracker.app.domain.model.Subject
import com.studytracker.app.domain.model.TimerPhase
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class StudyUiState(
    val selectedTab: Int = 0, // 0=Timer, 1=Subjects, 2=Goals
    val selectedMode: StudySessionType = StudySessionType.POMODORO,
    val selectedSubjectId: Long? = null,
    val countdownMinutes: Int = 30,
    val pomoWorkMinutes: Int = 25,
    val pomoBreakMinutes: Int = 5,
    val timerSnapshot: ActiveTimerSnapshot = ActiveTimerSnapshot(),
    val displayedMillis: Long = 25L * 60_000L,
    val timerProgress: Float = 0f,
    val todayStudyMinutes: Int = 0,
    val weekStudyMinutes: Int = 0,
    val dailyGoalMinutes: Int = 180,
    val weeklyGoalMinutes: Int = 1260,
    val completedSessionsToday: Int = 0,
    val streakDays: Int = 0,
    val breakRemindersEnabled: Boolean = true,
    val subjects: List<Subject> = emptyList(),
    val recentSessions: List<StudySession> = emptyList(),
    val sessionSavedEvent: Boolean = false,
    val duplicateSubjectError: Boolean = false
)

class StudyViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(StudyUiState())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    init {
        observeData()
        observeActiveTicker()
    }

    private fun observeData() {
        viewModelScope.launch {
            val prefs = container.preferences.getPreferences()
            _uiState.value = _uiState.value.copy(
                countdownMinutes = prefs.defaultStudyDurationMinutes,
                pomoWorkMinutes = prefs.pomodoroWorkMinutes,
                pomoBreakMinutes = prefs.pomodoroBreakMinutes,
                dailyGoalMinutes = prefs.dailyStudyGoalMinutes,
                weeklyGoalMinutes = prefs.weeklyStudyGoalMinutes,
                breakRemindersEnabled = prefs.breakRemindersEnabled,
                displayedMillis = prefs.pomodoroWorkMinutes * 60_000L
            )
            container.studyRepository.checkAndHandleExpiredTimer()
        }

        viewModelScope.launch {
            container.preferences.preferencesFlow.collect { prefs ->
                _uiState.value = _uiState.value.copy(
                    dailyGoalMinutes = prefs.dailyStudyGoalMinutes,
                    weeklyGoalMinutes = prefs.weeklyStudyGoalMinutes,
                    breakRemindersEnabled = prefs.breakRemindersEnabled
                )
            }
        }

        viewModelScope.launch {
            container.studyRepository.observeSubjectsWithProgress().collect { list ->
                _uiState.value = _uiState.value.copy(subjects = list)
            }
        }

        viewModelScope.launch {
            container.studyRepository.observeRecentSessions(30).collect { sessions ->
                _uiState.value = _uiState.value.copy(recentSessions = sessions)
                refreshSummaryStats()
            }
        }
    }

    fun refreshSummaryStats() {
        viewModelScope.launch {
            val prefs = container.preferences.getPreferences()
            val resetHour = prefs.dailyResetHour
            val todayKey = TimeFormatters.todayDateKey(resetHour)
            val todayDate = TimeFormatters.parseDateKey(todayKey)
            val minutesByDate = container.studyRepository.getMinutesByDateLastDays(365, resetHour)
            val todayMin = minutesByDate[todayDate] ?: 0
            var weekMin = 0
            for (i in 0..6) {
                weekMin += minutesByDate[todayDate.minusDays(i.toLong())] ?: 0
            }
            val streak = StreakCalculator.calculateStreakDays(minutesByDate, todayDate)
            val completedToday = container.studyRepository.observeCompletedSessionsToday(resetHour).first()
            _uiState.value = _uiState.value.copy(
                todayStudyMinutes = todayMin,
                weekStudyMinutes = weekMin,
                streakDays = streak,
                completedSessionsToday = completedToday
            )
        }
    }

    private fun observeActiveTicker() {
        viewModelScope.launch {
            container.studyRepository.activeTimerFlow.collectLatest { snap ->
                val mode = if (snap.isActive) snap.sessionType else _uiState.value.selectedMode
                val subj = if (snap.isActive) snap.subjectId else _uiState.value.selectedSubjectId
                _uiState.value = _uiState.value.copy(
                    timerSnapshot = snap,
                    selectedMode = mode,
                    selectedSubjectId = subj
                )
                updateDisplayedTime(snap)
                if (!snap.isActive || snap.isPaused) return@collectLatest

                while (isActive) {
                    delay(500L)
                    updateDisplayedTime(snap)
                    if (snap.targetDurationMs > 0L) {
                        val rem = TimerEngine.remainingTimerMillis(
                            snap,
                            SystemClock.elapsedRealtime(),
                            System.currentTimeMillis(),
                            BootCountProvider.currentBootCount(container.appContext)
                        )
                        if (rem <= 0L) {
                            val saved = container.studyRepository.stopAndSaveTimer(completedNaturally = true)
                            if (saved) _uiState.value = _uiState.value.copy(sessionSavedEvent = true)
                            break
                        }
                    }
                }
            }
        }
    }

    private fun updateDisplayedTime(snap: ActiveTimerSnapshot) {
        val state = _uiState.value
        if (!snap.isActive) {
            val idleMs = when (state.selectedMode) {
                StudySessionType.STOPWATCH -> 0L
                StudySessionType.COUNTDOWN -> state.countdownMinutes * 60_000L
                StudySessionType.POMODORO -> state.pomoWorkMinutes * 60_000L
                StudySessionType.FOCUS_MODE -> state.countdownMinutes * 60_000L
            }
            _uiState.value = state.copy(displayedMillis = idleMs, timerProgress = 0f)
            return
        }
        val nowEl = SystemClock.elapsedRealtime()
        val nowW = System.currentTimeMillis()
        val boot = BootCountProvider.currentBootCount(container.appContext)
        if (snap.sessionType == StudySessionType.STOPWATCH) {
            val elapsed = TimerEngine.elapsedStudyMillis(snap, nowEl, nowW, boot)
            val prog = ((elapsed % 3_600_000L).toFloat() / 3_600_000f)
            _uiState.value = state.copy(displayedMillis = elapsed, timerProgress = prog)
        } else {
            val rem = TimerEngine.remainingTimerMillis(snap, nowEl, nowW, boot)
            val target = snap.targetDurationMs.coerceAtLeast(1L)
            val prog = ((target - rem).toFloat() / target.toFloat()).coerceIn(0f, 1f)
            _uiState.value = state.copy(displayedMillis = rem, timerProgress = prog)
        }
    }

    fun selectTab(index: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = index)
    }

    fun selectMode(mode: StudySessionType) {
        if (_uiState.value.timerSnapshot.isActive) return
        _uiState.value = _uiState.value.copy(selectedMode = mode)
        updateDisplayedTime(_uiState.value.timerSnapshot)
    }

    fun selectSubject(subjectId: Long?) {
        _uiState.value = _uiState.value.copy(selectedSubjectId = subjectId)
    }

    fun setCountdownMinutes(minutes: Int) {
        if (_uiState.value.timerSnapshot.isActive) return
        val safe = minutes.coerceIn(1, 240)
        _uiState.value = _uiState.value.copy(countdownMinutes = safe)
        updateDisplayedTime(_uiState.value.timerSnapshot)
    }

    fun setPomodoroIntervals(workMinutes: Int, breakMinutes: Int) {
        if (_uiState.value.timerSnapshot.isActive) return
        val w = workMinutes.coerceIn(5, 180)
        val b = breakMinutes.coerceIn(1, 60)
        _uiState.value = _uiState.value.copy(pomoWorkMinutes = w, pomoBreakMinutes = b)
        updateDisplayedTime(_uiState.value.timerSnapshot)
        viewModelScope.launch {
            container.preferences.updateStudySettings(pomodoroWorkMinutes = w, pomodoroBreakMinutes = b)
        }
    }

    fun startOrToggleTimer() {
        val state = _uiState.value
        val snap = state.timerSnapshot
        viewModelScope.launch {
            when {
                !snap.isActive -> {
                    container.studyRepository.startTimer(
                        sessionType = state.selectedMode,
                        subjectId = state.selectedSubjectId,
                        countdownMinutes = state.countdownMinutes,
                        pomodoroWorkMinutes = state.pomoWorkMinutes,
                        pomodoroBreakMinutes = state.pomoBreakMinutes
                    )
                }
                snap.isPaused -> container.studyRepository.resumeTimer()
                else -> container.studyRepository.pauseTimer()
            }
        }
    }

    fun stopAndSave() {
        viewModelScope.launch {
            val saved = container.studyRepository.stopAndSaveTimer(completedNaturally = false)
            if (saved) _uiState.value = _uiState.value.copy(sessionSavedEvent = true)
        }
    }

    fun resetTimer() {
        viewModelScope.launch {
            container.studyRepository.resetTimer()
        }
    }

    fun consumeSavedEvent() {
        _uiState.value = _uiState.value.copy(sessionSavedEvent = false)
    }

    fun consumeDuplicateError() {
        _uiState.value = _uiState.value.copy(duplicateSubjectError = false)
    }

    fun addSubject(name: String, colorHex: Long, dailyGoalMinutes: Int) {
        viewModelScope.launch {
            val result = container.studyRepository.addSubject(name, colorHex, dailyGoalMinutes)
            if (result.isFailure) {
                _uiState.value = _uiState.value.copy(duplicateSubjectError = true)
            }
        }
    }

    fun updateSubject(subject: Subject) {
        viewModelScope.launch {
            val result = container.studyRepository.updateSubject(subject)
            if (result.isFailure) {
                _uiState.value = _uiState.value.copy(duplicateSubjectError = true)
            }
        }
    }

    fun deleteSubject(subjectId: Long) {
        viewModelScope.launch {
            if (_uiState.value.selectedSubjectId == subjectId) {
                _uiState.value = _uiState.value.copy(selectedSubjectId = null)
            }
            container.studyRepository.deleteSubject(subjectId)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            container.studyRepository.deleteSession(sessionId)
        }
    }

    fun updateGoals(dailyGoalMin: Int, weeklyGoalMin: Int, breakReminders: Boolean) {
        viewModelScope.launch {
            container.preferences.updateStudySettings(
                dailyStudyGoalMinutes = dailyGoalMin,
                weeklyStudyGoalMinutes = weeklyGoalMin,
                breakRemindersEnabled = breakReminders
            )
        }
    }

    fun isBreakPhase(): Boolean =
        _uiState.value.timerSnapshot.isActive && _uiState.value.timerSnapshot.phase == TimerPhase.BREAK

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = StudyViewModel(container) as T
    }
}
