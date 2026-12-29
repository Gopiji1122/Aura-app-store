package com.studytracker.app.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.studytracker.app.domain.model.ActiveTimerSnapshot
import com.studytracker.app.domain.model.AppLanguage
import com.studytracker.app.domain.model.StudySessionType
import com.studytracker.app.domain.model.ThemeMode
import com.studytracker.app.domain.model.TimerPhase
import com.studytracker.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.studyDataStore: DataStore<Preferences> by preferencesDataStore(name = "study_tracker_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val DAILY_SCREEN_LIMIT_MIN = intPreferencesKey("daily_screen_limit_min")
        val WARN_80 = booleanPreferencesKey("warn_80")
        val WARN_90 = booleanPreferencesKey("warn_90")
        val WARN_100 = booleanPreferencesKey("warn_100")
        val RESTRICT_GLOBAL_LIMIT = booleanPreferencesKey("restrict_global_limit")
        val DAILY_RESET_HOUR = intPreferencesKey("daily_reset_hour")
        val DEFAULT_STUDY_MIN = intPreferencesKey("default_study_min")
        val POMO_WORK_MIN = intPreferencesKey("pomo_work_min")
        val POMO_BREAK_MIN = intPreferencesKey("pomo_break_min")
        val DAILY_STUDY_GOAL_MIN = intPreferencesKey("daily_study_goal_min")
        val WEEKLY_STUDY_GOAL_MIN = intPreferencesKey("weekly_study_goal_min")
        val BREAK_REMINDERS = booleanPreferencesKey("break_reminders")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LAST_FOCUS_MINUTES = intPreferencesKey("last_focus_minutes")
        val LAST_ALLOWED_PACKAGES = stringSetPreferencesKey("last_allowed_packages")
        val LAST_FOCUS_ALLOW_EARLY_CANCEL = booleanPreferencesKey("last_focus_allow_early_cancel")

        // Active timer persistence keys
        val TIMER_ACTIVE = booleanPreferencesKey("timer_active")
        val TIMER_PAUSED = booleanPreferencesKey("timer_paused")
        val TIMER_TYPE = stringPreferencesKey("timer_type")
        val TIMER_PHASE = stringPreferencesKey("timer_phase")
        val TIMER_SUBJECT_ID = longPreferencesKey("timer_subject_id")
        val TIMER_START_WALL = longPreferencesKey("timer_start_wall")
        val TIMER_SEG_ELAPSED = longPreferencesKey("timer_seg_elapsed")
        val TIMER_SEG_WALL = longPreferencesKey("timer_seg_wall")
        val TIMER_ACCUMULATED_MS = longPreferencesKey("timer_accumulated_ms")
        val TIMER_TARGET_MS = longPreferencesKey("timer_target_ms")
        val TIMER_WORK_MS = longPreferencesKey("timer_work_ms")
        val TIMER_BREAK_MS = longPreferencesKey("timer_break_ms")
        val TIMER_BOOT_COUNT = intPreferencesKey("timer_boot_count")
    }

    private val dataFlow: Flow<Preferences> = context.studyDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }

    val preferencesFlow: Flow<UserPreferences> = dataFlow.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            language = AppLanguage.fromTag(prefs[Keys.LANGUAGE]),
            dailyScreenLimitMinutes = (prefs[Keys.DAILY_SCREEN_LIMIT_MIN] ?: 300).coerceIn(30, 1440),
            warnAt80 = prefs[Keys.WARN_80] ?: true,
            warnAt90 = prefs[Keys.WARN_90] ?: true,
            warnAt100 = prefs[Keys.WARN_100] ?: true,
            restrictAtGlobalLimit = prefs[Keys.RESTRICT_GLOBAL_LIMIT] ?: false,
            dailyResetHour = (prefs[Keys.DAILY_RESET_HOUR] ?: 0).coerceIn(0, 6),
            defaultStudyDurationMinutes = (prefs[Keys.DEFAULT_STUDY_MIN] ?: 25).coerceIn(5, 240),
            pomodoroWorkMinutes = (prefs[Keys.POMO_WORK_MIN] ?: 25).coerceIn(5, 180),
            pomodoroBreakMinutes = (prefs[Keys.POMO_BREAK_MIN] ?: 5).coerceIn(1, 60),
            dailyStudyGoalMinutes = (prefs[Keys.DAILY_STUDY_GOAL_MIN] ?: 180).coerceIn(15, 960),
            weeklyStudyGoalMinutes = (prefs[Keys.WEEKLY_STUDY_GOAL_MIN] ?: 1260).coerceIn(60, 6720),
            breakRemindersEnabled = prefs[Keys.BREAK_REMINDERS] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            lastSelectedFocusMinutes = (prefs[Keys.LAST_FOCUS_MINUTES] ?: 60).coerceIn(15, 180),
            lastAllowedPackages = prefs[Keys.LAST_ALLOWED_PACKAGES] ?: emptySet(),
            lastFocusAllowEarlyCancel = prefs[Keys.LAST_FOCUS_ALLOW_EARLY_CANCEL] ?: false
        )
    }

    val activeTimerFlow: Flow<ActiveTimerSnapshot> = dataFlow.map { prefs ->
        val rawSubj = prefs[Keys.TIMER_SUBJECT_ID] ?: -1L
        ActiveTimerSnapshot(
            isActive = prefs[Keys.TIMER_ACTIVE] ?: false,
            isPaused = prefs[Keys.TIMER_PAUSED] ?: false,
            sessionType = StudySessionType.fromKey(prefs[Keys.TIMER_TYPE]),
            phase = TimerPhase.fromKey(prefs[Keys.TIMER_PHASE]),
            subjectId = if (rawSubj >= 0L) rawSubj else null,
            startWallClockMs = prefs[Keys.TIMER_START_WALL] ?: 0L,
            segmentStartElapsedMs = prefs[Keys.TIMER_SEG_ELAPSED] ?: 0L,
            segmentStartWallMs = prefs[Keys.TIMER_SEG_WALL] ?: 0L,
            accumulatedActiveMs = prefs[Keys.TIMER_ACCUMULATED_MS] ?: 0L,
            targetDurationMs = prefs[Keys.TIMER_TARGET_MS] ?: (25L * 60_000L),
            workDurationMs = prefs[Keys.TIMER_WORK_MS] ?: (25L * 60_000L),
            breakDurationMs = prefs[Keys.TIMER_BREAK_MS] ?: (5L * 60_000L),
            bootCountAtStart = prefs[Keys.TIMER_BOOT_COUNT] ?: -1
        )
    }

    suspend fun getPreferences(): UserPreferences = preferencesFlow.first()
    suspend fun getActiveTimer(): ActiveTimerSnapshot = activeTimerFlow.first()

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.studyDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studyDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.studyDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun updateScreenTimeSettings(
        dailyLimitMinutes: Int? = null,
        warnAt80: Boolean? = null,
        warnAt90: Boolean? = null,
        warnAt100: Boolean? = null,
        restrictAtGlobalLimit: Boolean? = null,
        dailyResetHour: Int? = null
    ) {
        context.studyDataStore.edit { prefs ->
            dailyLimitMinutes?.let { prefs[Keys.DAILY_SCREEN_LIMIT_MIN] = it.coerceIn(30, 1440) }
            warnAt80?.let { prefs[Keys.WARN_80] = it }
            warnAt90?.let { prefs[Keys.WARN_90] = it }
            warnAt100?.let { prefs[Keys.WARN_100] = it }
            restrictAtGlobalLimit?.let { prefs[Keys.RESTRICT_GLOBAL_LIMIT] = it }
            dailyResetHour?.let { prefs[Keys.DAILY_RESET_HOUR] = it.coerceIn(0, 6) }
        }
    }

    suspend fun updateStudySettings(
        defaultStudyMinutes: Int? = null,
        pomodoroWorkMinutes: Int? = null,
        pomodoroBreakMinutes: Int? = null,
        dailyStudyGoalMinutes: Int? = null,
        weeklyStudyGoalMinutes: Int? = null,
        breakRemindersEnabled: Boolean? = null,
        notificationsEnabled: Boolean? = null
    ) {
        context.studyDataStore.edit { prefs ->
            defaultStudyMinutes?.let { prefs[Keys.DEFAULT_STUDY_MIN] = it.coerceIn(5, 240) }
            pomodoroWorkMinutes?.let { prefs[Keys.POMO_WORK_MIN] = it.coerceIn(5, 180) }
            pomodoroBreakMinutes?.let { prefs[Keys.POMO_BREAK_MIN] = it.coerceIn(1, 60) }
            dailyStudyGoalMinutes?.let { prefs[Keys.DAILY_STUDY_GOAL_MIN] = it.coerceIn(15, 960) }
            weeklyStudyGoalMinutes?.let { prefs[Keys.WEEKLY_STUDY_GOAL_MIN] = it.coerceIn(60, 6720) }
            breakRemindersEnabled?.let { prefs[Keys.BREAK_REMINDERS] = it }
            notificationsEnabled?.let { prefs[Keys.NOTIFICATIONS_ENABLED] = it }
        }
    }

    suspend fun updateFocusSelection(
        minutes: Int,
        allowedPackages: Set<String>,
        allowEarlyCancel: Boolean
    ) {
        context.studyDataStore.edit { prefs ->
            prefs[Keys.LAST_FOCUS_MINUTES] = minutes.coerceIn(15, 180)
            prefs[Keys.LAST_ALLOWED_PACKAGES] = allowedPackages.take(4).toSet()
            prefs[Keys.LAST_FOCUS_ALLOW_EARLY_CANCEL] = allowEarlyCancel
        }
    }

    suspend fun saveActiveTimer(snapshot: ActiveTimerSnapshot) {
        context.studyDataStore.edit { prefs ->
            prefs[Keys.TIMER_ACTIVE] = snapshot.isActive
            prefs[Keys.TIMER_PAUSED] = snapshot.isPaused
            prefs[Keys.TIMER_TYPE] = snapshot.sessionType.key
            prefs[Keys.TIMER_PHASE] = snapshot.phase.key
            prefs[Keys.TIMER_SUBJECT_ID] = snapshot.subjectId ?: -1L
            prefs[Keys.TIMER_START_WALL] = snapshot.startWallClockMs
            prefs[Keys.TIMER_SEG_ELAPSED] = snapshot.segmentStartElapsedMs
            prefs[Keys.TIMER_SEG_WALL] = snapshot.segmentStartWallMs
            prefs[Keys.TIMER_ACCUMULATED_MS] = snapshot.accumulatedActiveMs
            prefs[Keys.TIMER_TARGET_MS] = snapshot.targetDurationMs
            prefs[Keys.TIMER_WORK_MS] = snapshot.workDurationMs
            prefs[Keys.TIMER_BREAK_MS] = snapshot.breakDurationMs
            prefs[Keys.TIMER_BOOT_COUNT] = snapshot.bootCountAtStart
        }
    }

    suspend fun clearActiveTimer() {
        context.studyDataStore.edit { prefs ->
            prefs[Keys.TIMER_ACTIVE] = false
            prefs[Keys.TIMER_PAUSED] = false
            prefs[Keys.TIMER_ACCUMULATED_MS] = 0L
            prefs[Keys.TIMER_START_WALL] = 0L
            prefs[Keys.TIMER_SEG_ELAPSED] = 0L
            prefs[Keys.TIMER_SEG_WALL] = 0L
        }
    }
}
