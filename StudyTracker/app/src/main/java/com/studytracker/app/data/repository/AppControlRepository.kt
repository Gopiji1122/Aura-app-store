package com.studytracker.app.data.repository

import com.studytracker.app.data.local.db.AppRuleEntity
import com.studytracker.app.data.local.db.BlockedAttemptEntity
import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.data.system.InstalledAppsProvider
import com.studytracker.app.domain.model.AppCategory
import com.studytracker.app.domain.model.AppUsageInfo
import com.studytracker.app.domain.model.BlockReason
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class AppControlRepository(
    private val db: StudyTrackerDatabase,
    private val prefs: UserPreferencesStore,
    private val installedApps: InstalledAppsProvider
) {

    fun observeAppsWithRules(): Flow<List<AppUsageInfo>> {
        return prefs.preferencesFlow
            .map { TimeFormatters.todayDateKey(it.dailyResetHour) }
            .flatMapLatest { todayKey ->
                combine(
                    db.appRuleDao().observeAllRules(),
                    db.usageDao().observeAppUsageForDay(todayKey)
                ) { rules, usageList ->
                    val apps = installedApps.getInstalledApps()
                    val ruleMap = rules.associateBy { it.packageName }
                    val usageMap = usageList.associateBy { it.packageName }

                    apps.map { inst ->
                        val rule = ruleMap[inst.packageName]
                        val usage = usageMap[inst.packageName]
                        AppUsageInfo(
                            packageName = inst.packageName,
                            appName = inst.appName,
                            category = rule?.let { AppCategory.fromKey(it.categoryKey) }
                                ?: inst.suggestedCategory,
                            usageMillis = usage?.usageMillis ?: 0L,
                            launchCount = usage?.launchCount ?: 0,
                            dailyLimitMinutes = rule?.dailyLimitMinutes,
                            restrictionMode = rule?.let { RestrictionMode.fromKey(it.restrictionModeKey) }
                                ?: RestrictionMode.WARNING_ONLY,
                            warnAt80 = rule?.warnAt80 ?: true,
                            warnAt90 = rule?.warnAt90 ?: true,
                            isEssential = inst.isEssential
                        )
                    }.sortedWith(
                        compareByDescending<AppUsageInfo> { (it.dailyLimitMinutes ?: 0) > 0 }
                            .thenByDescending { it.usageMillis }
                            .thenBy { it.appName.lowercase() }
                    )
                }
            }
            .flowOn(Dispatchers.IO)
    }

    suspend fun saveAppRule(
        packageName: String,
        appName: String,
        category: AppCategory,
        dailyLimitMinutes: Int?,
        restrictionMode: RestrictionMode,
        warnAt80: Boolean,
        warnAt90: Boolean
    ) = withContext(Dispatchers.IO) {
        db.appRuleDao().upsertRule(
            AppRuleEntity(
                packageName = packageName,
                appName = appName,
                categoryKey = category.key,
                dailyLimitMinutes = dailyLimitMinutes?.coerceIn(1, 1440),
                restrictionModeKey = restrictionMode.key,
                warnAt80 = warnAt80,
                warnAt90 = warnAt90,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeAppLimit(packageName: String) = withContext(Dispatchers.IO) {
        val existing = db.appRuleDao().getRule(packageName) ?: return@withContext
        db.appRuleDao().deleteRule(existing.packageName)
    }

    suspend fun getRuleForPackage(packageName: String): AppRuleEntity? = withContext(Dispatchers.IO) {
        db.appRuleDao().getRule(packageName)
    }

    suspend fun recordBlockedAttempt(packageName: String, reason: BlockReason) =
        withContext(Dispatchers.IO) {
            val resetHour = prefs.getPreferences().dailyResetHour
            val dateKey = TimeFormatters.todayDateKey(resetHour)
            db.blockedAttemptDao().insert(
                BlockedAttemptEntity(
                    dateKey = dateKey,
                    packageName = packageName,
                    reasonKey = reason.key,
                    timestampMs = System.currentTimeMillis()
                )
            )
        }

    fun observeBlockedCountToday(resetHour: Int): Flow<Int> =
        db.blockedAttemptDao().observeCountForDay(TimeFormatters.todayDateKey(resetHour))
}
