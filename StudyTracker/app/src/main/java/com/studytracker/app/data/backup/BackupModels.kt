package com.studytracker.app.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class StudyTrackerBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appName: String = "Study Tracker",
    val exportedAtMs: Long,
    val preferences: BackupPreferences? = null,
    val subjects: List<BackupSubject> = emptyList(),
    val studySessions: List<BackupStudySession> = emptyList(),
    val appRules: List<BackupAppRule> = emptyList(),
    val dailySummaries: List<BackupDailySummary> = emptyList(),
    val appUsageRecords: List<BackupAppUsageRecord> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BackupPreferences(
    val themeMode: String = "dark_amoled",
    val language: String = "en",
    val dailyScreenLimitMinutes: Int = 300,
    val warnAt80: Boolean = true,
    val warnAt90: Boolean = true,
    val warnAt100: Boolean = true,
    val restrictAtGlobalLimit: Boolean = false,
    val dailyResetHour: Int = 0,
    val defaultStudyDurationMinutes: Int = 25,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val dailyStudyGoalMinutes: Int = 180,
    val weeklyStudyGoalMinutes: Int = 1260,
    val breakRemindersEnabled: Boolean = true
)

@Serializable
data class BackupSubject(
    val name: String,
    val colorHex: Long,
    val dailyGoalMinutes: Int,
    val weeklyGoalMinutes: Int,
    val createdAtMs: Long
)

@Serializable
data class BackupStudySession(
    val subjectName: String?,
    val dateKey: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationSeconds: Long,
    val sessionTypeKey: String,
    val completed: Boolean
)

@Serializable
data class BackupAppRule(
    val packageName: String,
    val appName: String,
    val categoryKey: String,
    val dailyLimitMinutes: Int?,
    val restrictionModeKey: String,
    val warnAt80: Boolean,
    val warnAt90: Boolean,
    val updatedAtMs: Long
)

@Serializable
data class BackupDailySummary(
    val dateKey: String,
    val totalScreenMillis: Long,
    val unlockCount: Int,
    val launchCount: Int
)

@Serializable
data class BackupAppUsageRecord(
    val dateKey: String,
    val packageName: String,
    val appName: String,
    val usageMillis: Long,
    val launchCount: Int
)

object BackupValidator {
    private val dateKeyRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

    sealed class ValidationResult {
        data class Valid(val backup: StudyTrackerBackup) : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }

    fun validate(backup: StudyTrackerBackup): ValidationResult {
        if (backup.schemaVersion < 1 || backup.schemaVersion > StudyTrackerBackup.CURRENT_SCHEMA_VERSION) {
            return ValidationResult.Invalid("Unsupported backup schema version: ${backup.schemaVersion}")
        }
        if (backup.exportedAtMs <= 0L) {
            return ValidationResult.Invalid("Invalid export timestamp.")
        }
        for (subject in backup.subjects) {
            if (subject.name.isBlank() || subject.name.length > 80) {
                return ValidationResult.Invalid("Invalid subject name.")
            }
            if (subject.dailyGoalMinutes !in 0..1440) {
                return ValidationResult.Invalid("Invalid subject goal minutes.")
            }
        }
        for (session in backup.studySessions) {
            if (!dateKeyRegex.matches(session.dateKey)) {
                return ValidationResult.Invalid("Invalid dateKey in study session.")
            }
            if (session.durationSeconds < 0L || session.durationSeconds > 86_400L) {
                return ValidationResult.Invalid("Invalid study session duration.")
            }
            if (session.startTimeMs <= 0L || session.endTimeMs < session.startTimeMs) {
                return ValidationResult.Invalid("Invalid study session timestamps.")
            }
        }
        for (rule in backup.appRules) {
            if (rule.packageName.isBlank() || rule.packageName.length > 200) {
                return ValidationResult.Invalid("Invalid package name in app rule.")
            }
            val lim = rule.dailyLimitMinutes
            if (lim != null && lim !in 1..1440) {
                return ValidationResult.Invalid("Invalid app daily limit.")
            }
        }
        for (summary in backup.dailySummaries) {
            if (!dateKeyRegex.matches(summary.dateKey) || summary.totalScreenMillis < 0L) {
                return ValidationResult.Invalid("Invalid daily summary record.")
            }
        }
        for (rec in backup.appUsageRecords) {
            if (!dateKeyRegex.matches(rec.dateKey) || rec.packageName.isBlank() || rec.usageMillis < 0L) {
                return ValidationResult.Invalid("Invalid app usage record.")
            }
        }
        return ValidationResult.Valid(backup)
    }
}
