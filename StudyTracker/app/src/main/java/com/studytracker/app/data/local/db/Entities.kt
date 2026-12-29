package com.studytracker.app.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "daily_usage_summaries")
data class DailyUsageSummaryEntity(
    @PrimaryKey
    val dateKey: String, // YYYY-MM-DD in logical local calendar day
    val totalScreenMillis: Long,
    val unlockCount: Int,
    val launchCount: Int,
    val lastSyncedMs: Long
)

@Entity(
    tableName = "app_usage_records",
    primaryKeys = ["dateKey", "packageName"],
    indices = [Index("dateKey"), Index("packageName")]
)
data class AppUsageRecordEntity(
    val dateKey: String,
    val packageName: String,
    val appName: String,
    val usageMillis: Long,
    val launchCount: Int
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val categoryKey: String,
    val dailyLimitMinutes: Int?, // null = no limit, only custom category stored
    val restrictionModeKey: String, // "warning" | "strict"
    val warnAt80: Boolean = true,
    val warnAt90: Boolean = true,
    val updatedAtMs: Long
)

@Entity(
    tableName = "subjects",
    indices = [Index(value = ["name"], unique = true)]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val colorHex: Long,
    val dailyGoalMinutes: Int,
    val weeklyGoalMinutes: Int,
    val createdAtMs: Long
)

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("dateKey"), Index(value = ["startTimeMs", "sessionTypeKey"], unique = true)]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val subjectId: Long?,
    val subjectNameSnapshot: String?,
    val dateKey: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationSeconds: Long,
    val sessionTypeKey: String,
    val completed: Boolean
)

@Entity(
    tableName = "focus_sessions",
    indices = [Index("dateKey"), Index("isActive")]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateKey: String,
    val startWallClockMs: Long,
    val endWallClockMs: Long,
    val startElapsedMs: Long,
    val endElapsedMs: Long,
    val durationMinutes: Int,
    val allowedPackagesCsv: String,
    val isActive: Boolean,
    val completed: Boolean,
    val bootCountAtStart: Int,
    val allowEarlyCancel: Boolean = false
)

@Entity(
    tableName = "blocked_attempts",
    indices = [Index("dateKey"), Index("packageName")]
)
data class BlockedAttemptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateKey: String,
    val packageName: String,
    val reasonKey: String,
    val timestampMs: Long
)

@Entity(
    tableName = "notification_logs",
    primaryKeys = ["dateKey", "dedupeKey"]
)
data class NotificationLogEntity(
    val dateKey: String,
    val dedupeKey: String, // e.g., "global_80", "app_com.youtube_90", "study_goal_100"
    val sentAtMs: Long
)
