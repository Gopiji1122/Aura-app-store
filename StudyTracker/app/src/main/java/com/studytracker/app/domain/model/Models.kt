package com.studytracker.app.domain.model

enum class ThemeMode(val key: String) {
    DARK_AMOLED("dark_amoled"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK_AMOLED
    }
}

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    HINDI("hi");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: ENGLISH
    }
}

enum class AppCategory(val key: String) {
    SOCIAL("social"),
    ENTERTAINMENT("entertainment"),
    GAMES("games"),
    EDUCATION("education"),
    PRODUCTIVITY("productivity"),
    OTHER("other");

    companion object {
        fun fromKey(key: String?): AppCategory =
            entries.firstOrNull { it.key == key } ?: OTHER
    }
}

enum class RestrictionMode(val key: String) {
    WARNING_ONLY("warning"),
    STRICT("strict");

    companion object {
        fun fromKey(key: String?): RestrictionMode =
            entries.firstOrNull { it.key == key } ?: WARNING_ONLY
    }
}

enum class StudySessionType(val key: String) {
    STOPWATCH("stopwatch"),
    COUNTDOWN("countdown"),
    POMODORO("pomodoro"),
    FOCUS_MODE("focus_mode");

    companion object {
        fun fromKey(key: String?): StudySessionType =
            entries.firstOrNull { it.key == key } ?: STOPWATCH
    }
}

enum class TimerPhase(val key: String) {
    STUDY("study"),
    BREAK("break");

    companion object {
        fun fromKey(key: String?): TimerPhase =
            entries.firstOrNull { it.key == key } ?: STUDY
    }
}

enum class DateRangeFilter {
    TODAY,
    DAYS_7,
    DAYS_30,
    CUSTOM
}

enum class BlockReason(val key: String) {
    STUDY_MODE("study_mode"),
    APP_LIMIT("app_limit"),
    GLOBAL_LIMIT("global_limit");

    companion object {
        fun fromKey(key: String?): BlockReason =
            entries.firstOrNull { it.key == key } ?: STUDY_MODE
    }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK_AMOLED,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val dailyScreenLimitMinutes: Int = 300, // 5 hours default
    val warnAt80: Boolean = true,
    val warnAt90: Boolean = true,
    val warnAt100: Boolean = true,
    val restrictAtGlobalLimit: Boolean = false,
    val dailyResetHour: Int = 0, // 0 = midnight local time
    val defaultStudyDurationMinutes: Int = 25,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val dailyStudyGoalMinutes: Int = 180, // 3 hours default
    val weeklyStudyGoalMinutes: Int = 1260, // 21 hours default
    val breakRemindersEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val lastSelectedFocusMinutes: Int = 60,
    val lastAllowedPackages: Set<String> = emptySet(),
    val lastFocusAllowEarlyCancel: Boolean = false
)

data class ActiveTimerSnapshot(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val sessionType: StudySessionType = StudySessionType.POMODORO,
    val phase: TimerPhase = TimerPhase.STUDY,
    val subjectId: Long? = null,
    val startWallClockMs: Long = 0L,
    val segmentStartElapsedMs: Long = 0L,
    val segmentStartWallMs: Long = 0L,
    val accumulatedActiveMs: Long = 0L,
    val targetDurationMs: Long = 25L * 60_000L,
    val workDurationMs: Long = 25L * 60_000L,
    val breakDurationMs: Long = 5L * 60_000L,
    val bootCountAtStart: Int = -1
)

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val usageMillis: Long,
    val launchCount: Int,
    val dailyLimitMinutes: Int?,
    val restrictionMode: RestrictionMode,
    val warnAt80: Boolean,
    val warnAt90: Boolean,
    val isEssential: Boolean = false
) {
    val usageMinutes: Int get() = (usageMillis / 60_000L).toInt()
    val limitMillis: Long? get() = dailyLimitMinutes?.let { it * 60_000L }
    val remainingMillis: Long?
        get() = limitMillis?.let { (it - usageMillis).coerceAtLeast(0L) }
    val percentUsed: Int
        get() {
            val lim = limitMillis ?: return 0
            if (lim <= 0L) return 0
            return ((usageMillis * 100L) / lim).toInt().coerceAtLeast(0)
        }
    val isLimitReached: Boolean
        get() = limitMillis?.let { usageMillis >= it } ?: false
}

data class DailyUsageSummary(
    val dateKey: String,
    val totalScreenMillis: Long,
    val unlockCount: Int,
    val launchCount: Int,
    val topApps: List<AppUsageInfo>
)

data class Subject(
    val id: Long = 0L,
    val name: String,
    val colorHex: Long = 0xFFFF8A32,
    val dailyGoalMinutes: Int = 60,
    val weeklyGoalMinutes: Int = 420,
    val todayMinutes: Int = 0,
    val totalMinutes: Int = 0
)

data class StudySession(
    val id: Long = 0L,
    val subjectId: Long?,
    val subjectName: String?,
    val dateKey: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationSeconds: Long,
    val sessionType: StudySessionType,
    val completed: Boolean
)

data class FocusSession(
    val id: Long = 0L,
    val dateKey: String,
    val startWallClockMs: Long,
    val endWallClockMs: Long,
    val startElapsedMs: Long,
    val endElapsedMs: Long,
    val durationMinutes: Int,
    val allowedPackages: List<String>,
    val isActive: Boolean,
    val completed: Boolean,
    val bootCountAtStart: Int = -1,
    val allowEarlyCancel: Boolean = false
)

data class PermissionStatus(
    val usageAccessGranted: Boolean,
    val overlayPermissionGranted: Boolean,
    val notificationsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean
)

data class FocusScoreBreakdown(
    val totalScore: Int,
    val goalPoints: Int,
    val screenDisciplinePoints: Int,
    val consistencyPoints: Int,
    val studyGoalPercent: Int,
    val activeStudyDaysLast7: Int
)

data class DayChartPoint(
    val dateKey: String,
    val label: String,
    val valueMinutes: Int
)

data class SubjectReportItem(
    val subjectId: Long?,
    val subjectName: String,
    val colorHex: Long,
    val totalMinutes: Int,
    val sessionCount: Int,
    val sharePercent: Int
)

data class DashboardData(
    val permissionStatus: PermissionStatus,
    val todayScreenMillis: Long,
    val yesterdayScreenMillis: Long,
    val dailyScreenLimitMinutes: Int,
    val unlockCount: Int,
    val todayStudyMinutes: Int,
    val dailyStudyGoalMinutes: Int,
    val completedSessionsToday: Int,
    val blockedAttemptsToday: Int,
    val streakDays: Int,
    val focusScore: FocusScoreBreakdown,
    val topApps: List<AppUsageInfo>,
    val activeFocusSession: FocusSession?,
    val focusRemainingMillis: Long
)

data class ReportsData(
    val range: DateRangeFilter,
    val startDateKey: String,
    val endDateKey: String,
    val totalScreenMillis: Long,
    val previousScreenMillis: Long,
    val avgDailyScreenMinutes: Int,
    val totalStudyMinutes: Int,
    val previousStudyMinutes: Int,
    val avgDailyStudyMinutes: Int,
    val completedSessionsCount: Int,
    val totalUnlocks: Int,
    val totalLaunches: Int,
    val streakDays: Int,
    val consistencyPercent: Int,
    val studyGoalCompletionPercent: Int,
    val focusScore: FocusScoreBreakdown,
    val screenChart: List<DayChartPoint>,
    val studyChart: List<DayChartPoint>,
    val mostUsedApps: List<AppUsageInfo>,
    val subjectBreakdown: List<SubjectReportItem>,
    val blockedAttemptsCount: Int
)
