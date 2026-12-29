package com.studytracker.app.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageSessionCalculatorTest {

    private val dayStart = 1_700_000_000_000L
    private val minute = 60_000L

    @Test
    fun preventsDoubleCountingOverlappingAppTransitions() {
        val events = listOf(
            RawUsageEvent("com.youtube", "Main", dayStart + 0 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            // Instagram resumes BEFORE YouTube emits PAUSED (common Android transition race)
            RawUsageEvent("com.instagram", "Feed", dayStart + 10 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("com.youtube", "Main", dayStart + 10 * minute + 500L, RawUsageEvent.EventType.ACTIVITY_PAUSED),
            RawUsageEvent("com.instagram", "Feed", dayStart + 25 * minute, RawUsageEvent.EventType.ACTIVITY_PAUSED)
        )

        val result = UsageSessionCalculator.calculateDayUsage(
            events = events,
            dayStartMs = dayStart,
            dayEndMs = dayStart + 60 * minute
        )

        assertEquals(10 * minute, result.perApp["com.youtube"]?.foregroundMillis)
        assertEquals(1, result.perApp["com.youtube"]?.launchCount)
        assertEquals(15 * minute, result.perApp["com.instagram"]?.foregroundMillis)
        assertEquals(1, result.perApp["com.instagram"]?.launchCount)
        assertEquals(25 * minute, result.totalForegroundMillis)
        assertEquals(2, result.totalLaunches)
    }

    @Test
    fun sameAppActivitySwitchesCountAsOneLaunchAndContinuousDuration() {
        val events = listOf(
            RawUsageEvent("com.chrome", "Tabs", dayStart + 0 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("com.chrome", "Reader", dayStart + 5 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("com.chrome", "Tabs", dayStart + 5 * minute + 200L, RawUsageEvent.EventType.ACTIVITY_PAUSED),
            RawUsageEvent("com.chrome", "Reader", dayStart + 12 * minute, RawUsageEvent.EventType.ACTIVITY_PAUSED)
        )

        val result = UsageSessionCalculator.calculateDayUsage(events, dayStart, dayStart + 60 * minute)

        assertEquals(12 * minute, result.perApp["com.chrome"]?.foregroundMillis)
        assertEquals(1, result.perApp["com.chrome"]?.launchCount)
    }

    @Test
    fun screenOffStopsCountingAndUnlocksAreCounted() {
        val events = listOf(
            RawUsageEvent("android", null, dayStart + 1 * minute, RawUsageEvent.EventType.KEYGUARD_HIDDEN),
            RawUsageEvent("com.app", "A", dayStart + 2 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("android", null, dayStart + 7 * minute, RawUsageEvent.EventType.SCREEN_NON_INTERACTIVE),
            RawUsageEvent("android", null, dayStart + 30 * minute, RawUsageEvent.EventType.KEYGUARD_HIDDEN),
            RawUsageEvent("com.app", "A", dayStart + 31 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("com.app", "A", dayStart + 36 * minute, RawUsageEvent.EventType.ACTIVITY_STOPPED)
        )

        val result = UsageSessionCalculator.calculateDayUsage(events, dayStart, dayStart + 60 * minute)

        assertEquals(10 * minute, result.perApp["com.app"]?.foregroundMillis)
        assertEquals(2, result.unlockCount)
        assertEquals(2, result.perApp["com.app"]?.launchCount)
    }

    @Test
    fun clampsSessionCrossingMidnightAndExcludesLauncher() {
        val events = listOf(
            RawUsageEvent("com.youtube", "Player", dayStart - 20 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("com.launcher", "Home", dayStart + 15 * minute, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("com.launcher", "Home", dayStart + 40 * minute, RawUsageEvent.EventType.ACTIVITY_PAUSED)
        )

        val result = UsageSessionCalculator.calculateDayUsage(
            events = events,
            dayStartMs = dayStart,
            dayEndMs = dayStart + 60 * minute,
            excludedPackages = setOf("com.launcher")
        )

        assertEquals(15 * minute, result.perApp["com.youtube"]?.foregroundMillis)
        assertNull(result.perApp["com.launcher"])
        assertEquals(15 * minute, result.totalForegroundMillis)
    }
}
