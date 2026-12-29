package com.studytracker.app.domain.logic

/**
 * Pure Kotlin representation of a system usage event so screen-time calculations
 * can be rigorously unit tested without Android framework dependencies.
 */
data class RawUsageEvent(
    val packageName: String,
    val className: String?,
    val timestampMs: Long,
    val eventType: EventType
) {
    enum class EventType {
        ACTIVITY_RESUMED,
        ACTIVITY_PAUSED,
        ACTIVITY_STOPPED,
        SCREEN_NON_INTERACTIVE,
        KEYGUARD_SHOWN,
        KEYGUARD_HIDDEN,
        DEVICE_SHUTDOWN,
        DEVICE_STARTUP
    }
}

data class ComputedAppUsage(
    val packageName: String,
    val foregroundMillis: Long,
    val launchCount: Int
)

data class ComputedDayUsage(
    val totalForegroundMillis: Long,
    val unlockCount: Int,
    val totalLaunches: Int,
    val perApp: Map<String, ComputedAppUsage>
)

/**
 * Accurate single-foreground session calculator that prevents double counting
 * from overlapping activity transitions, multi-activity apps, or screen-off periods.
 */
object UsageSessionCalculator {

    private const val MAX_SINGLE_SESSION_MS = 6L * 60L * 60L * 1000L // 6h safety cap if a stop event was missed

    fun calculateDayUsage(
        events: List<RawUsageEvent>,
        dayStartMs: Long,
        dayEndMs: Long,
        excludedPackages: Set<String> = emptySet(),
        nowMs: Long = dayEndMs
    ): ComputedDayUsage {
        val effectiveEnd = minOf(dayEndMs, nowMs).coerceAtLeast(dayStartMs)
        if (events.isEmpty()) {
            return ComputedDayUsage(0L, 0, 0, emptyMap())
        }

        val sorted = events.sortedBy { it.timestampMs }
        val durationByPkg = HashMap<String, Long>()
        val launchesByPkg = HashMap<String, Int>()
        var unlockCount = 0

        var activePkg: String? = null
        var activeStartMs: Long = 0L
        val activeClasses = HashSet<String>()
        var screenOff = false

        fun flushActive(endTimestamp: Long) {
            val pkg = activePkg ?: return
            val clampedStart = maxOf(activeStartMs, dayStartMs)
            val clampedEnd = minOf(endTimestamp, effectiveEnd)
            val rawDelta = clampedEnd - clampedStart
            if (rawDelta > 0L && pkg !in excludedPackages) {
                val safeDelta = rawDelta.coerceAtMost(MAX_SINGLE_SESSION_MS)
                durationByPkg[pkg] = (durationByPkg[pkg] ?: 0L) + safeDelta
            }
            activePkg = null
            activeStartMs = 0L
            activeClasses.clear()
        }

        for (event in sorted) {
            val ts = event.timestampMs
            if (ts > effectiveEnd) break

            when (event.eventType) {
                RawUsageEvent.EventType.SCREEN_NON_INTERACTIVE,
                RawUsageEvent.EventType.KEYGUARD_SHOWN,
                RawUsageEvent.EventType.DEVICE_SHUTDOWN,
                RawUsageEvent.EventType.DEVICE_STARTUP -> {
                    flushActive(ts)
                    screenOff = event.eventType != RawUsageEvent.EventType.DEVICE_STARTUP
                }

                RawUsageEvent.EventType.KEYGUARD_HIDDEN -> {
                    screenOff = false
                    if (ts in dayStartMs..effectiveEnd) {
                        unlockCount++
                    }
                }

                RawUsageEvent.EventType.ACTIVITY_RESUMED -> {
                    val pkg = event.packageName
                    if (pkg.isBlank()) continue
                    val clsKey = event.className.orEmpty()
                    if (activePkg == pkg) {
                        // Switching activities within the same app: keep counting seamlessly without extra launch.
                        activeClasses.add(clsKey)
                        continue
                    }
                    // Close previous foreground package first so overlapping transitions never double count.
                    flushActive(ts)
                    screenOff = false
                    activePkg = pkg
                    activeStartMs = ts
                    activeClasses.clear()
                    activeClasses.add(clsKey)
                    if (ts in dayStartMs..effectiveEnd && pkg !in excludedPackages) {
                        launchesByPkg[pkg] = (launchesByPkg[pkg] ?: 0) + 1
                    }
                }

                RawUsageEvent.EventType.ACTIVITY_PAUSED,
                RawUsageEvent.EventType.ACTIVITY_STOPPED -> {
                    // Only close the session when the paused/stopped event matches the active package
                    // and no other activity of that same package remains resumed.
                    if (activePkg == event.packageName) {
                        val clsKey = event.className.orEmpty()
                        if (clsKey.isNotEmpty() && activeClasses.contains(clsKey)) {
                            activeClasses.remove(clsKey)
                        } else if (clsKey.isEmpty() || activeClasses.size <= 1) {
                            activeClasses.clear()
                        }
                        if (activeClasses.isEmpty()) {
                            flushActive(ts)
                        }
                    }
                }
            }
        }

        // If an app is still in the foreground at effectiveEnd and screen isn't off, count up to effectiveEnd.
        if (!screenOff && activePkg != null) {
            val maxOpenEnd = minOf(effectiveEnd, activeStartMs + MAX_SINGLE_SESSION_MS)
            flushActive(maxOpenEnd)
        }

        val perApp = HashMap<String, ComputedAppUsage>()
        var totalDuration = 0L
        var totalLaunches = 0
        val allPkgs = (durationByPkg.keys + launchesByPkg.keys).filter { it !in excludedPackages }
        for (pkg in allPkgs) {
            val dur = durationByPkg[pkg] ?: 0L
            val launches = launchesByPkg[pkg] ?: 0
            if (dur > 0L || launches > 0) {
                perApp[pkg] = ComputedAppUsage(pkg, dur, launches)
                totalDuration += dur
                totalLaunches += launches
            }
        }

        return ComputedDayUsage(
            totalForegroundMillis = totalDuration,
            unlockCount = unlockCount,
            totalLaunches = totalLaunches,
            perApp = perApp
        )
    }
}
