package com.studytracker.app.data.repository

import android.content.Context
import com.studytracker.app.data.local.db.AppUsageRecordEntity
import com.studytracker.app.data.local.db.DailyUsageSummaryEntity
import com.studytracker.app.data.local.db.NotificationLogEntity
import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.data.system.InstalledAppsProvider
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.data.system.UsageStatsCollector
import com.studytracker.app.domain.model.AppCategory
import com.studytracker.app.domain.model.AppUsageInfo
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.domain.notification.NotificationHelper
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class UsageRepository(
    private val context: Context,
    private val db: StudyTrackerDatabase,
    private val prefs: UserPreferencesStore,
    private val collector: UsageStatsCollector,
    private val installedApps: InstalledAppsProvider,
    private val notifications: NotificationHelper
) {
    private val syncMutex = Mutex()

    suspend fun syncTodayAndRecentDays(daysBack: Int = 6, evaluateAlerts: Boolean = true) =
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                if (!PermissionChecker.hasUsageStatsPermission(context)) return@withLock
                val currentPrefs = prefs.getPreferences()
                val resetHour = currentPrefs.dailyResetHour
                val todayKey = TimeFormatters.todayDateKey(resetHour)
                val todayDate = TimeFormatters.parseDateKey(todayKey)
                val nowMs = System.currentTimeMillis()

                // Sync only today and recent missing/stale days (avoids heavy redundant writes)
                for (offset in 0..daysBack) {
                    val dateKey = TimeFormatters.dateKeyFor(todayDate.minusDays(offset.toLong()))
                    if (offset >= 2) {
                        val existing = db.usageDao().getDailySummary(dateKey)
                        if (existing != null && existing.lastSyncedMs > 0L && existing.totalScreenMillis > 0L) {
                            continue
                        }
                    }
                    syncSingleDayLocked(dateKey, resetHour, nowMs)
                }

                // Prune old notification dedupe logs older than 14 days
                val pruneKey = TimeFormatters.dateKeyFor(todayDate.minusDays(14))
                db.notificationLogDao().pruneOlderThan(pruneKey)

                if (evaluateAlerts && currentPrefs.notificationsEnabled) {
                    evaluateUsageThresholds(todayKey, currentPrefs)
                }
            }
        }

    suspend fun syncTodayOnly(evaluateAlerts: Boolean = true): DailyUsageSummaryEntity? =
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                if (!PermissionChecker.hasUsageStatsPermission(context)) return@withLock null
                val currentPrefs = prefs.getPreferences()
                val todayKey = TimeFormatters.todayDateKey(currentPrefs.dailyResetHour)
                val summary = syncSingleDayLocked(todayKey, currentPrefs.dailyResetHour, System.currentTimeMillis())
                if (evaluateAlerts && currentPrefs.notificationsEnabled) {
                    evaluateUsageThresholds(todayKey, currentPrefs)
                }
                summary
            }
        }

    private suspend fun syncSingleDayLocked(
        dateKey: String,
        resetHour: Int,
        nowMs: Long
    ): DailyUsageSummaryEntity {
        val computed = collector.collectForDate(dateKey, resetHour, nowMs)
        val summary = DailyUsageSummaryEntity(
            dateKey = dateKey,
            totalScreenMillis = computed.totalForegroundMillis,
            unlockCount = computed.unlockCount,
            launchCount = computed.totalLaunches,
            lastSyncedMs = nowMs
        )
        db.usageDao().upsertDailySummary(summary)

        val records = computed.perApp.values.map { usage ->
            AppUsageRecordEntity(
                dateKey = dateKey,
                packageName = usage.packageName,
                appName = installedApps.getAppName(usage.packageName),
                usageMillis = usage.foregroundMillis,
                launchCount = usage.launchCount
            )
        }
        if (records.isNotEmpty()) {
            db.usageDao().upsertAppUsageRecords(records)
        }
        return summary
    }

    private suspend fun evaluateUsageThresholds(
        todayKey: String,
        currentPrefs: com.studytracker.app.domain.model.UserPreferences
    ) {
        val summary = db.usageDao().getDailySummary(todayKey) ?: return
        val limitMin = currentPrefs.dailyScreenLimitMinutes
        if (limitMin > 0) {
            val pct = ((summary.totalScreenMillis * 100L) / (limitMin * 60_000L)).toInt()
            val thresholds = listOfNotNull(
                100.takeIf { currentPrefs.warnAt100 && pct >= 100 },
                90.takeIf { currentPrefs.warnAt90 && pct >= 90 && pct < 100 },
                80.takeIf { currentPrefs.warnAt80 && pct >= 80 && pct < 90 }
            )
            thresholds.firstOrNull()?.let { th ->
                val dedupeKey = "global_$th"
                if (!db.notificationLogDao().exists(todayKey, dedupeKey)) {
                    notifications.showGlobalLimitWarning(th, summary.totalScreenMillis, limitMin)
                    db.notificationLogDao().insert(
                        NotificationLogEntity(todayKey, dedupeKey, System.currentTimeMillis())
                    )
                }
            }
        }

        // Individual app threshold alerts
        val rules = db.appRuleDao().getAllRules().filter { (it.dailyLimitMinutes ?: 0) > 0 }
        if (rules.isEmpty()) return
        val todayUsageMap = db.usageDao().getAppUsageForDay(todayKey).associateBy { it.packageName }

        for (rule in rules) {
            val lim = rule.dailyLimitMinutes ?: continue
            val usageMs = todayUsageMap[rule.packageName]?.usageMillis ?: continue
            val pct = ((usageMs * 100L) / (lim * 60_000L)).toInt()
            val threshold = when {
                pct >= 100 -> 100
                rule.warnAt90 && pct >= 90 -> 90
                rule.warnAt80 && pct >= 80 -> 80
                else -> null
            } ?: continue
            val dedupeKey = "app_${rule.packageName}_$threshold"
            if (!db.notificationLogDao().exists(todayKey, dedupeKey)) {
                notifications.showAppLimitWarning(rule.packageName, rule.appName, threshold, usageMs, lim)
                db.notificationLogDao().insert(
                    NotificationLogEntity(todayKey, dedupeKey, System.currentTimeMillis())
                )
            }
        }
    }

    suspend fun getTodaySummary(resetHour: Int): DailyUsageSummaryEntity? = withContext(Dispatchers.IO) {
        db.usageDao().getDailySummary(TimeFormatters.todayDateKey(resetHour))
    }

    suspend fun getYesterdaySummary(resetHour: Int): DailyUsageSummaryEntity? = withContext(Dispatchers.IO) {
        val today = TimeFormatters.parseDateKey(TimeFormatters.todayDateKey(resetHour))
        db.usageDao().getDailySummary(TimeFormatters.dateKeyFor(today.minusDays(1)))
    }

    suspend fun getTopAppsForToday(resetHour: Int, limit: Int = 5): List<AppUsageInfo> =
        withContext(Dispatchers.IO) {
            val todayKey = TimeFormatters.todayDateKey(resetHour)
            val usage = db.usageDao().getAppUsageForDay(todayKey)
            val rules = db.appRuleDao().getAllRules().associateBy { it.packageName }
            val installedMap = installedApps.getInstalledApps().associateBy { it.packageName }
            usage
                .filter { it.packageName != context.packageName && it.usageMillis > 0L }
                .take(limit)
                .map { rec ->
                    val rule = rules[rec.packageName]
                    val inst = installedMap[rec.packageName]
                    AppUsageInfo(
                        packageName = rec.packageName,
                        appName = inst?.appName ?: rec.appName,
                        category = rule?.let { AppCategory.fromKey(it.categoryKey) }
                            ?: inst?.suggestedCategory ?: AppCategory.OTHER,
                        usageMillis = rec.usageMillis,
                        launchCount = rec.launchCount,
                        dailyLimitMinutes = rule?.dailyLimitMinutes,
                        restrictionMode = rule?.let { RestrictionMode.fromKey(it.restrictionModeKey) }
                            ?: RestrictionMode.WARNING_ONLY,
                        warnAt80 = rule?.warnAt80 ?: true,
                        warnAt90 = rule?.warnAt90 ?: true,
                        isEssential = inst?.isEssential ?: false
                    )
                }
        }

    suspend fun getPackageUsageToday(packageName: String, resetHour: Int): Long =
        withContext(Dispatchers.IO) {
            val todayKey = TimeFormatters.todayDateKey(resetHour)
            db.usageDao().getAppUsageForPackage(todayKey, packageName)?.usageMillis ?: 0L
        }
}
