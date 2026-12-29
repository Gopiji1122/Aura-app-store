package com.studytracker.app.data.repository

import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.data.system.InstalledAppsProvider
import com.studytracker.app.domain.logic.FocusScoreCalculator
import com.studytracker.app.domain.logic.StreakCalculator
import com.studytracker.app.domain.model.AppCategory
import com.studytracker.app.domain.model.AppUsageInfo
import com.studytracker.app.domain.model.DateRangeFilter
import com.studytracker.app.domain.model.DayChartPoint
import com.studytracker.app.domain.model.ReportsData
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.domain.model.SubjectReportItem
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

class ReportsRepository(
    private val db: StudyTrackerDatabase,
    private val prefs: UserPreferencesStore,
    private val installedApps: InstalledAppsProvider
) {

    suspend fun loadReports(
        range: DateRangeFilter,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null
    ): ReportsData = withContext(Dispatchers.IO) {
        val currentPrefs = prefs.getPreferences()
        val today = TimeFormatters.parseDateKey(TimeFormatters.todayDateKey(currentPrefs.dailyResetHour))

        val (startDate, endDate) = when (range) {
            DateRangeFilter.TODAY -> today to today
            DateRangeFilter.DAYS_7 -> today.minusDays(6) to today
            DateRangeFilter.DAYS_30 -> today.minusDays(29) to today
            DateRangeFilter.CUSTOM -> {
                val s = customStart ?: today.minusDays(6)
                val e = customEnd ?: today
                if (s.isAfter(e)) e to s else s to e
            }
        }

        val daysCount = (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).coerceAtLeast(1)
        val prevEnd = startDate.minusDays(1)
        val prevStart = prevEnd.minusDays((daysCount - 1).toLong())

        val startKey = TimeFormatters.dateKeyFor(startDate)
        val endKey = TimeFormatters.dateKeyFor(endDate)
        val prevStartKey = TimeFormatters.dateKeyFor(prevStart)
        val prevEndKey = TimeFormatters.dateKeyFor(prevEnd)

        val summaries = db.usageDao().getDailySummariesInRange(startKey, endKey).associateBy { it.dateKey }
        val prevSummaries = db.usageDao().getDailySummariesInRange(prevStartKey, prevEndKey)
        val sessions = db.studySessionDao().getSessionsInRange(startKey, endKey)
        val prevSessions = db.studySessionDao().getSessionsInRange(prevStartKey, prevEndKey)
        val appUsageRaw = db.usageDao().getAppUsageInRange(startKey, endKey)
        val rules = db.appRuleDao().getAllRules().associateBy { it.packageName }
        val subjects = db.subjectDao().getAllSubjects().associateBy { it.id }
        val installedMap = installedApps.getInstalledApps().associateBy { it.packageName }
        val blockedAttempts = db.blockedAttemptDao().getCountInRange(startKey, endKey)

        // Build chart points day-by-day so gaps show accurately as 0
        val studySecondsByDate = HashMap<String, Long>()
        for (s in sessions) {
            studySecondsByDate[s.dateKey] = (studySecondsByDate[s.dateKey] ?: 0L) + s.durationSeconds
        }

        val screenChart = ArrayList<DayChartPoint>(daysCount)
        val studyChart = ArrayList<DayChartPoint>(daysCount)
        var totalScreenMillis = 0L
        var totalUnlocks = 0
        var totalLaunches = 0
        var activeDaysInRange = 0

        for (i in 0 until daysCount) {
            val d = startDate.plusDays(i.toLong())
            val key = TimeFormatters.dateKeyFor(d)
            val label = when {
                daysCount <= 7 -> TimeFormatters.formatShortDay(key)
                else -> d.dayOfMonth.toString()
            }
            val sum = summaries[key]
            val dayScreenMs = sum?.totalScreenMillis ?: 0L
            totalScreenMillis += dayScreenMs
            totalUnlocks += sum?.unlockCount ?: 0
            totalLaunches += sum?.launchCount ?: 0

            val dayStudyMin = ((studySecondsByDate[key] ?: 0L) / 60L).toInt()
            if (dayStudyMin >= 1) activeDaysInRange++

            screenChart.add(DayChartPoint(key, label, (dayScreenMs / 60_000L).toInt()))
            studyChart.add(DayChartPoint(key, label, dayStudyMin))
        }

        val previousScreenMillis = prevSummaries.sumOf { it.totalScreenMillis }
        val totalStudyMinutes = (sessions.sumOf { it.durationSeconds } / 60L).toInt()
        val previousStudyMinutes = (prevSessions.sumOf { it.durationSeconds } / 60L).toInt()
        val avgScreenMin = ((totalScreenMillis / 60_000L).toDouble() / daysCount).roundToInt()
        val avgStudyMin = (totalStudyMinutes.toDouble() / daysCount).roundToInt()

        // Aggregate app usage across date range
        val appAggMs = HashMap<String, Long>()
        val appAggLaunches = HashMap<String, Int>()
        val appAggNames = HashMap<String, String>()
        for (rec in appUsageRaw) {
            appAggMs[rec.packageName] = (appAggMs[rec.packageName] ?: 0L) + rec.usageMillis
            appAggLaunches[rec.packageName] = (appAggLaunches[rec.packageName] ?: 0) + rec.launchCount
            appAggNames.putIfAbsent(rec.packageName, rec.appName)
        }

        val mostUsedApps = appAggMs.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .take(10)
            .map { (pkg, ms) ->
                val rule = rules[pkg]
                val inst = installedMap[pkg]
                AppUsageInfo(
                    packageName = pkg,
                    appName = inst?.appName ?: appAggNames[pkg] ?: pkg,
                    category = rule?.let { AppCategory.fromKey(it.categoryKey) }
                        ?: inst?.suggestedCategory ?: AppCategory.OTHER,
                    usageMillis = ms,
                    launchCount = appAggLaunches[pkg] ?: 0,
                    dailyLimitMinutes = rule?.dailyLimitMinutes,
                    restrictionMode = rule?.let { RestrictionMode.fromKey(it.restrictionModeKey) }
                        ?: RestrictionMode.WARNING_ONLY,
                    warnAt80 = rule?.warnAt80 ?: true,
                    warnAt90 = rule?.warnAt90 ?: true
                )
            }

        // Subject breakdown
        val subjSecMap = HashMap<Long?, Long>()
        val subjCountMap = HashMap<Long?, Int>()
        val subjFallbackName = HashMap<Long?, String>()
        for (s in sessions) {
            subjSecMap[s.subjectId] = (subjSecMap[s.subjectId] ?: 0L) + s.durationSeconds
            subjCountMap[s.subjectId] = (subjCountMap[s.subjectId] ?: 0) + 1
            val name = s.subjectId?.let { subjects[it]?.name } ?: s.subjectNameSnapshot ?: "General Study"
            subjFallbackName[s.subjectId] = name
        }
        val palette = listOf(0xFFFF8A32L, 0xFFFFC46BL, 0xFF32C98AL, 0xFF5DA9E9L, 0xFFE87EA1L, 0xFFA685E2L)
        val totalSubjSec = subjSecMap.values.sum().coerceAtLeast(1L)
        val subjectBreakdown = subjSecMap.entries
            .sortedByDescending { it.value }
            .mapIndexed { idx, (sid, sec) ->
                SubjectReportItem(
                    subjectId = sid,
                    subjectName = subjFallbackName[sid] ?: "General Study",
                    colorHex = sid?.let { subjects[it]?.colorHex } ?: palette[idx % palette.size],
                    totalMinutes = (sec / 60L).toInt(),
                    sessionCount = subjCountMap[sid] ?: 0,
                    sharePercent = ((sec * 100L) / totalSubjSec).toInt()
                )
            }

        // Streak & Focus Score (always anchored to last 7 days + today for transparent consistency metric)
        val yearStartKey = TimeFormatters.dateKeyFor(today.minusDays(365))
        val allRecentSessions = db.studySessionDao().getSessionsInRange(yearStartKey, TimeFormatters.dateKeyFor(today))
        val minutesByDate = HashMap<LocalDate, Long>()
        for (s in allRecentSessions) {
            val d = TimeFormatters.parseDateKey(s.dateKey)
            minutesByDate[d] = (minutesByDate[d] ?: 0L) + s.durationSeconds
        }
        val minsMapInt = minutesByDate.mapValues { (it.value / 60L).toInt() }
        val streak = StreakCalculator.calculateStreakDays(minsMapInt, today)
        val activeLast7 = StreakCalculator.calculateActiveDaysInWindow(minsMapInt, today, 7)

        val goalTargetTotal = currentPrefs.dailyStudyGoalMinutes * daysCount
        val studyGoalCompletionPct = if (goalTargetTotal > 0) {
            ((totalStudyMinutes * 100.0) / goalTargetTotal).roundToInt().coerceIn(0, 100)
        } else 0

        val focusScore = FocusScoreCalculator.calculate(
            studyMinutes = avgStudyMin,
            dailyStudyGoalMinutes = currentPrefs.dailyStudyGoalMinutes,
            screenMinutes = avgScreenMin,
            dailyScreenLimitMinutes = currentPrefs.dailyScreenLimitMinutes,
            activeStudyDaysLast7 = activeLast7
        )

        ReportsData(
            range = range,
            startDateKey = startKey,
            endDateKey = endKey,
            totalScreenMillis = totalScreenMillis,
            previousScreenMillis = previousScreenMillis,
            avgDailyScreenMinutes = avgScreenMin,
            totalStudyMinutes = totalStudyMinutes,
            previousStudyMinutes = previousStudyMinutes,
            avgDailyStudyMinutes = avgStudyMin,
            completedSessionsCount = sessions.count { it.completed },
            totalUnlocks = totalUnlocks,
            totalLaunches = totalLaunches,
            streakDays = streak,
            consistencyPercent = ((activeDaysInRange * 100.0) / daysCount).roundToInt(),
            studyGoalCompletionPercent = studyGoalCompletionPct,
            focusScore = focusScore,
            screenChart = screenChart,
            studyChart = studyChart,
            mostUsedApps = mostUsedApps,
            subjectBreakdown = subjectBreakdown,
            blockedAttemptsCount = blockedAttempts
        )
    }
}
