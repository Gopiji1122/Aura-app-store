package com.studytracker.app.data.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import com.studytracker.app.domain.logic.ComputedAppUsage
import com.studytracker.app.domain.logic.ComputedDayUsage
import com.studytracker.app.domain.logic.RawUsageEvent
import com.studytracker.app.domain.logic.UsageSessionCalculator
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries Android UsageStatsManager via granular UsageEvents so durations match
 * actual foreground sessions with zero overlap double counting.
 */
class UsageStatsCollector(private val context: Context) {

    suspend fun collectForDate(
        dateKey: String,
        resetHour: Int,
        nowMs: Long = System.currentTimeMillis()
    ): ComputedDayUsage = withContext(Dispatchers.IO) {
        if (!PermissionChecker.hasUsageStatsPermission(context)) {
            return@withContext ComputedDayUsage(0L, 0, 0, emptyMap())
        }
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext ComputedDayUsage(0L, 0, 0, emptyMap())

        val (dayStart, dayEnd) = TimeFormatters.dayBoundsMillis(dateKey, resetHour)
        if (dayStart > nowMs) {
            return@withContext ComputedDayUsage(0L, 0, 0, emptyMap())
        }
        val effectiveEnd = minOf(dayEnd, nowMs)
        // Look back 4 hours so apps already open at midnight/reset hour are attributed accurately.
        val queryStart = dayStart - (4L * 60L * 60L * 1000L)

        val excluded = EssentialPackages.getScreenTimeExcludedPackages(context)
        val rawEvents = ArrayList<RawUsageEvent>(512)

        runCatching {
            val events = usageStatsManager.queryEvents(queryStart, effectiveEnd)
            val event = UsageEvents.Event()
            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(event)
                val mapped = mapEventType(event.eventType) ?: continue
                rawEvents.add(
                    RawUsageEvent(
                        packageName = event.packageName ?: "",
                        className = event.className,
                        timestampMs = event.timeStamp,
                        eventType = mapped
                    )
                )
            }
        }

        val computed = UsageSessionCalculator.calculateDayUsage(
            events = rawEvents,
            dayStartMs = dayStart,
            dayEndMs = dayEnd,
            excludedPackages = excluded,
            nowMs = effectiveEnd
        )

        if (computed.totalForegroundMillis > 0L || rawEvents.isNotEmpty()) {
            computed
        } else {
            // Safe fallback ONLY when OEM returns zero raw events for the day window.
            fallbackAggregate(usageStatsManager, dayStart, effectiveEnd, excluded)
        }
    }

    private fun mapEventType(eventType: Int): RawUsageEvent.EventType? {
        return when {
            eventType == UsageEvents.Event.ACTIVITY_RESUMED ->
                RawUsageEvent.EventType.ACTIVITY_RESUMED
            eventType == UsageEvents.Event.ACTIVITY_PAUSED ->
                RawUsageEvent.EventType.ACTIVITY_PAUSED
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                eventType == UsageEvents.Event.ACTIVITY_STOPPED ->
                RawUsageEvent.EventType.ACTIVITY_STOPPED
            eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ->
                RawUsageEvent.EventType.SCREEN_NON_INTERACTIVE
            eventType == UsageEvents.Event.KEYGUARD_SHOWN ->
                RawUsageEvent.EventType.KEYGUARD_SHOWN
            eventType == UsageEvents.Event.KEYGUARD_HIDDEN ->
                RawUsageEvent.EventType.KEYGUARD_HIDDEN
            eventType == UsageEvents.Event.DEVICE_SHUTDOWN ->
                RawUsageEvent.EventType.DEVICE_SHUTDOWN
            eventType == UsageEvents.Event.DEVICE_STARTUP ->
                RawUsageEvent.EventType.DEVICE_STARTUP
            else -> null
        }
    }

    private fun fallbackAggregate(
        manager: UsageStatsManager,
        dayStart: Long,
        dayEnd: Long,
        excluded: Set<String>
    ): ComputedDayUsage {
        val map = runCatching {
            manager.queryAndAggregateUsageStats(dayStart, dayEnd)
        }.getOrDefault(emptyMap())
        val perApp = HashMap<String, ComputedAppUsage>()
        var total = 0L
        val maxWindow = (dayEnd - dayStart).coerceAtLeast(0L)
        for ((pkg, stats) in map) {
            if (pkg in excluded) continue
            val fg = stats.totalTimeInForeground.coerceIn(0L, maxWindow)
            if (fg > 0L) {
                perApp[pkg] = ComputedAppUsage(pkg, fg, 0)
                total += fg
            }
        }
        return ComputedDayUsage(
            totalForegroundMillis = total.coerceAtMost(maxWindow),
            unlockCount = 0,
            totalLaunches = 0,
            perApp = perApp
        )
    }
}
