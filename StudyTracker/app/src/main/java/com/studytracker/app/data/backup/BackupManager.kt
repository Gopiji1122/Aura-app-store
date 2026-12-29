package com.studytracker.app.data.backup

import com.studytracker.app.data.local.db.AppRuleEntity
import com.studytracker.app.data.local.db.AppUsageRecordEntity
import com.studytracker.app.data.local.db.DailyUsageSummaryEntity
import com.studytracker.app.data.local.db.StudySessionEntity
import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.db.SubjectEntity
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.domain.model.AppLanguage
import com.studytracker.app.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed class ImportResult {
    data class Success(val importedCount: Int) : ImportResult()
    data class Failure(val reason: String) : ImportResult()
}

/**
 * Handles JSON backup/restore (non-destructive merge: never silently wipes existing data)
 * and CSV report generation.
 */
class BackupManager(
    private val db: StudyTrackerDatabase,
    private val prefs: UserPreferencesStore
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val currentPrefs = prefs.getPreferences()
        val subjects = db.subjectDao().getAllSubjects()
        val subjectMap = subjects.associateBy { it.id }
        val sessions = db.studySessionDao().getAllSessions()
        val rules = db.appRuleDao().getAllRules()
        val summaries = db.usageDao().getAllDailySummaries()
        val appUsage = db.usageDao().getAllAppUsageRecords()

        val payload = StudyTrackerBackup(
            exportedAtMs = System.currentTimeMillis(),
            preferences = BackupPreferences(
                themeMode = currentPrefs.themeMode.key,
                language = currentPrefs.language.tag,
                dailyScreenLimitMinutes = currentPrefs.dailyScreenLimitMinutes,
                warnAt80 = currentPrefs.warnAt80,
                warnAt90 = currentPrefs.warnAt90,
                warnAt100 = currentPrefs.warnAt100,
                restrictAtGlobalLimit = currentPrefs.restrictAtGlobalLimit,
                dailyResetHour = currentPrefs.dailyResetHour,
                defaultStudyDurationMinutes = currentPrefs.defaultStudyDurationMinutes,
                pomodoroWorkMinutes = currentPrefs.pomodoroWorkMinutes,
                pomodoroBreakMinutes = currentPrefs.pomodoroBreakMinutes,
                dailyStudyGoalMinutes = currentPrefs.dailyStudyGoalMinutes,
                weeklyStudyGoalMinutes = currentPrefs.weeklyStudyGoalMinutes,
                breakRemindersEnabled = currentPrefs.breakRemindersEnabled
            ),
            subjects = subjects.map {
                BackupSubject(
                    name = it.name,
                    colorHex = it.colorHex,
                    dailyGoalMinutes = it.dailyGoalMinutes,
                    weeklyGoalMinutes = it.weeklyGoalMinutes,
                    createdAtMs = it.createdAtMs
                )
            },
            studySessions = sessions.map {
                BackupStudySession(
                    subjectName = it.subjectId?.let { id -> subjectMap[id]?.name } ?: it.subjectNameSnapshot,
                    dateKey = it.dateKey,
                    startTimeMs = it.startTimeMs,
                    endTimeMs = it.endTimeMs,
                    durationSeconds = it.durationSeconds,
                    sessionTypeKey = it.sessionTypeKey,
                    completed = it.completed
                )
            },
            appRules = rules.map {
                BackupAppRule(
                    packageName = it.packageName,
                    appName = it.appName,
                    categoryKey = it.categoryKey,
                    dailyLimitMinutes = it.dailyLimitMinutes,
                    restrictionModeKey = it.restrictionModeKey,
                    warnAt80 = it.warnAt80,
                    warnAt90 = it.warnAt90,
                    updatedAtMs = it.updatedAtMs
                )
            },
            dailySummaries = summaries.map {
                BackupDailySummary(
                    dateKey = it.dateKey,
                    totalScreenMillis = it.totalScreenMillis,
                    unlockCount = it.unlockCount,
                    launchCount = it.launchCount
                )
            },
            appUsageRecords = appUsage.map {
                BackupAppUsageRecord(
                    dateKey = it.dateKey,
                    packageName = it.packageName,
                    appName = it.appName,
                    usageMillis = it.usageMillis,
                    launchCount = it.launchCount
                )
            }
        )
        json.encodeToString(payload)
    }

    /**
     * Validates and safely merges backup records without overwriting existing subjects or
     * duplicating study sessions. Existing daily summaries and rules are only added when missing.
     */
    suspend fun importJson(rawJson: String): ImportResult = withContext(Dispatchers.IO) {
        if (rawJson.length > 25_000_000) {
            return@withContext ImportResult.Failure("Backup file is too large.")
        }
        val decoded = runCatching {
            json.decodeFromString<StudyTrackerBackup>(rawJson)
        }.getOrElse {
            return@withContext ImportResult.Failure("Malformed JSON backup file.")
        }

        val validation = BackupValidator.validate(decoded)
        if (validation is BackupValidator.ValidationResult.Invalid) {
            return@withContext ImportResult.Failure(validation.reason)
        }
        val backup = (validation as BackupValidator.ValidationResult.Valid).backup

        var importedCount = 0

        // 1. Merge subjects (skip existing names)
        val subjectIdByName = HashMap<String, Long>()
        db.subjectDao().getAllSubjects().forEach { subjectIdByName[it.name.lowercase()] = it.id }

        for (subj in backup.subjects) {
            val trimmed = subj.name.trim()
            val key = trimmed.lowercase()
            if (key !in subjectIdByName) {
                val id = runCatching {
                    db.subjectDao().insertSubject(
                        SubjectEntity(
                            name = trimmed,
                            colorHex = subj.colorHex,
                            dailyGoalMinutes = subj.dailyGoalMinutes,
                            weeklyGoalMinutes = subj.weeklyGoalMinutes,
                            createdAtMs = subj.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    )
                }.getOrDefault(-1L)
                if (id > 0L) {
                    subjectIdByName[key] = id
                    importedCount++
                }
            }
        }

        // 2. Merge study sessions (unique constraint on startTimeMs + sessionType ignores duplicates)
        for (sess in backup.studySessions) {
            val subjId = sess.subjectName?.trim()?.lowercase()?.let { subjectIdByName[it] }
            val insertedId = db.studySessionDao().insertSession(
                StudySessionEntity(
                    subjectId = subjId,
                    subjectNameSnapshot = sess.subjectName,
                    dateKey = sess.dateKey,
                    startTimeMs = sess.startTimeMs,
                    endTimeMs = sess.endTimeMs,
                    durationSeconds = sess.durationSeconds,
                    sessionTypeKey = sess.sessionTypeKey,
                    completed = sess.completed
                )
            )
            if (insertedId > 0L) importedCount++
        }

        // 3. Merge app rules (keep existing rule if user already configured one)
        for (rule in backup.appRules) {
            val existing = db.appRuleDao().getRule(rule.packageName)
            if (existing == null) {
                db.appRuleDao().upsertRule(
                    AppRuleEntity(
                        packageName = rule.packageName,
                        appName = rule.appName,
                        categoryKey = rule.categoryKey,
                        dailyLimitMinutes = rule.dailyLimitMinutes,
                        restrictionModeKey = rule.restrictionModeKey,
                        warnAt80 = rule.warnAt80,
                        warnAt90 = rule.warnAt90,
                        updatedAtMs = rule.updatedAtMs
                    )
                )
                importedCount++
            }
        }

        // 4. Merge daily summaries only if dateKey doesn't already exist
        for (summary in backup.dailySummaries) {
            if (db.usageDao().getDailySummary(summary.dateKey) == null) {
                db.usageDao().upsertDailySummary(
                    DailyUsageSummaryEntity(
                        dateKey = summary.dateKey,
                        totalScreenMillis = summary.totalScreenMillis,
                        unlockCount = summary.unlockCount,
                        launchCount = summary.launchCount,
                        lastSyncedMs = System.currentTimeMillis()
                    )
                )
                importedCount++
            }
        }

        // 5. Merge app usage records only if missing for that date+package
        val newUsage = ArrayList<AppUsageRecordEntity>()
        for (rec in backup.appUsageRecords) {
            if (db.usageDao().getAppUsageForPackage(rec.dateKey, rec.packageName) == null) {
                newUsage.add(
                    AppUsageRecordEntity(
                        dateKey = rec.dateKey,
                        packageName = rec.packageName,
                        appName = rec.appName,
                        usageMillis = rec.usageMillis,
                        launchCount = rec.launchCount
                    )
                )
            }
        }
        if (newUsage.isNotEmpty()) {
            db.usageDao().upsertAppUsageRecords(newUsage)
            importedCount += newUsage.size
        }

        // Existing user preferences (theme, language, limits) are intentionally preserved on merge.
        ImportResult.Success(importedCount)
    }

    suspend fun exportCsv(): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("record_type,date,name_or_package,category_or_type,duration_minutes,count_or_completed")

        val summaries = db.usageDao().getAllDailySummaries()
        for (s in summaries) {
            val mins = s.totalScreenMillis / 60_000L
            sb.appendLine("screen_daily,${csvEscape(s.dateKey)},Total Screen Time,all,$mins,${s.unlockCount}")
        }

        val appUsage = db.usageDao().getAllAppUsageRecords()
        for (u in appUsage) {
            val mins = u.usageMillis / 60_000L
            sb.appendLine("app_usage,${csvEscape(u.dateKey)},${csvEscape(u.appName)},${csvEscape(u.packageName)},$mins,${u.launchCount}")
        }

        val sessions = db.studySessionDao().getAllSessions()
        for (sess in sessions) {
            val mins = sess.durationSeconds / 60L
            val label = sess.subjectNameSnapshot ?: "General Study"
            sb.appendLine("study_session,${csvEscape(sess.dateKey)},${csvEscape(label)},${csvEscape(sess.sessionTypeKey)},$mins,${sess.completed}")
        }

        sb.toString()
    }

    private fun csvEscape(value: String): String {
        val first = value.firstOrNull()
        val safe = if (first != null && first in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val clean = safe.replace("\"", "\"\"")
        return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) "\"$clean\"" else clean
    }
}
