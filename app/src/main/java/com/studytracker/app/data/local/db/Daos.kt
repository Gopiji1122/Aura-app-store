package com.studytracker.app.data.local.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailySummary(summary: DailyUsageSummaryEntity)

    @Query("SELECT * FROM daily_usage_summaries WHERE dateKey = :dateKey")
    fun observeDailySummary(dateKey: String): Flow<DailyUsageSummaryEntity?>

    @Query("SELECT * FROM daily_usage_summaries WHERE dateKey = :dateKey")
    suspend fun getDailySummary(dateKey: String): DailyUsageSummaryEntity?

    @Query("SELECT * FROM daily_usage_summaries WHERE dateKey BETWEEN :startDate AND :endDate ORDER BY dateKey ASC")
    suspend fun getDailySummariesInRange(startDate: String, endDate: String): List<DailyUsageSummaryEntity>

    @Query("SELECT * FROM daily_usage_summaries ORDER BY dateKey ASC")
    suspend fun getAllDailySummaries(): List<DailyUsageSummaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppUsageRecords(records: List<AppUsageRecordEntity>)

    @Query("SELECT * FROM app_usage_records WHERE dateKey = :dateKey ORDER BY usageMillis DESC")
    fun observeAppUsageForDay(dateKey: String): Flow<List<AppUsageRecordEntity>>

    @Query("SELECT * FROM app_usage_records WHERE dateKey = :dateKey ORDER BY usageMillis DESC")
    suspend fun getAppUsageForDay(dateKey: String): List<AppUsageRecordEntity>

    @Query("SELECT * FROM app_usage_records WHERE dateKey = :dateKey AND packageName = :packageName")
    suspend fun getAppUsageForPackage(dateKey: String, packageName: String): AppUsageRecordEntity?

    @Query("SELECT * FROM app_usage_records WHERE dateKey BETWEEN :startDate AND :endDate")
    suspend fun getAppUsageInRange(startDate: String, endDate: String): List<AppUsageRecordEntity>

    @Query("SELECT * FROM app_usage_records ORDER BY dateKey ASC")
    suspend fun getAllAppUsageRecords(): List<AppUsageRecordEntity>

    @Query("DELETE FROM daily_usage_summaries")
    suspend fun clearSummaries()

    @Query("DELETE FROM app_usage_records")
    suspend fun clearAppUsage()
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllRules(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName")
    suspend fun getRule(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)

    @Query("DELETE FROM app_rules")
    suspend fun clearAll()
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY name COLLATE NOCASE ASC")
    fun observeAllSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubjectById(id: Long): SubjectEntity?

    @Query("SELECT * FROM subjects WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getSubjectByName(name: String): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Query("DELETE FROM subjects")
    suspend fun clearAll()
}

@Dao
interface StudySessionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Query("SELECT * FROM study_sessions WHERE dateKey = :dateKey ORDER BY startTimeMs DESC")
    fun observeSessionsForDay(dateKey: String): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY startTimeMs DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE dateKey BETWEEN :startDate AND :endDate ORDER BY startTimeMs ASC")
    suspend fun getSessionsInRange(startDate: String, endDate: String): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions ORDER BY startTimeMs ASC")
    suspend fun getAllSessions(): List<StudySessionEntity>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE dateKey = :dateKey")
    fun observeTotalStudySecondsForDay(dateKey: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE dateKey = :dateKey")
    suspend fun getTotalStudySecondsForDay(dateKey: String): Long

    @Query("SELECT COUNT(*) FROM study_sessions WHERE dateKey = :dateKey AND completed = 1")
    fun observeCompletedCountForDay(dateKey: String): Flow<Int>

    @Query("DELETE FROM study_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("DELETE FROM study_sessions")
    suspend fun clearAll()
}

@Dao
interface FocusSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Query("SELECT * FROM focus_sessions WHERE isActive = 1 ORDER BY startWallClockMs DESC LIMIT 1")
    fun observeActiveSession(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE isActive = 1 ORDER BY startWallClockMs DESC LIMIT 1")
    suspend fun getActiveSession(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions ORDER BY startWallClockMs ASC")
    suspend fun getAll(): List<FocusSessionEntity>

    @Query("UPDATE focus_sessions SET isActive = 0, completed = :completed WHERE id = :id")
    suspend fun finishSession(id: Long, completed: Boolean)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface BlockedAttemptDao {
    @Insert
    suspend fun insert(attempt: BlockedAttemptEntity): Long

    @Query("SELECT COUNT(*) FROM blocked_attempts WHERE dateKey = :dateKey")
    fun observeCountForDay(dateKey: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM blocked_attempts WHERE dateKey BETWEEN :startDate AND :endDate")
    suspend fun getCountInRange(startDate: String, endDate: String): Int

    @Query("DELETE FROM blocked_attempts")
    suspend fun clearAll()
}

@Dao
interface NotificationLogDao {
    @Query("SELECT EXISTS(SELECT 1 FROM notification_logs WHERE dateKey = :dateKey AND dedupeKey = :dedupeKey)")
    suspend fun exists(dateKey: String, dedupeKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(log: NotificationLogEntity)

    @Query("DELETE FROM notification_logs WHERE dateKey < :olderThanDateKey")
    suspend fun pruneOlderThan(olderThanDateKey: String)

    @Query("DELETE FROM notification_logs")
    suspend fun clearAll()
}
