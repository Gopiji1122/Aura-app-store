package com.studytracker.app.domain.logic

import com.studytracker.app.domain.model.ActiveTimerSnapshot
import com.studytracker.app.domain.model.FocusSession
import com.studytracker.app.domain.model.StudySessionType

/**
 * Reliable monotonic deadline math with automatic wall-clock fallback after device reboot.
 * Never depends on WorkManager ticks for second-by-second accuracy.
 */
object TimerEngine {

    fun elapsedStudyMillis(
        snapshot: ActiveTimerSnapshot,
        nowElapsedMs: Long,
        nowWallMs: Long,
        currentBootCount: Int
    ): Long {
        if (!snapshot.isActive) return 0L
        if (snapshot.isPaused) return snapshot.accumulatedActiveMs.coerceAtLeast(0L)

        val sameBoot = snapshot.bootCountAtStart >= 0 &&
            currentBootCount >= 0 &&
            snapshot.bootCountAtStart == currentBootCount

        val runningDelta = if (sameBoot && nowElapsedMs >= snapshot.segmentStartElapsedMs) {
            nowElapsedMs - snapshot.segmentStartElapsedMs
        } else {
            // Reboot occurred or elapsedRealtime unavailable: safely fall back to wall clock.
            (nowWallMs - snapshot.segmentStartWallMs).coerceAtLeast(0L)
        }
        return (snapshot.accumulatedActiveMs + runningDelta).coerceAtLeast(0L)
    }

    fun remainingTimerMillis(
        snapshot: ActiveTimerSnapshot,
        nowElapsedMs: Long,
        nowWallMs: Long,
        currentBootCount: Int
    ): Long {
        if (snapshot.sessionType == StudySessionType.STOPWATCH) return 0L
        val elapsed = elapsedStudyMillis(snapshot, nowElapsedMs, nowWallMs, currentBootCount)
        return (snapshot.targetDurationMs - elapsed).coerceAtLeast(0L)
    }

    fun remainingFocusMillis(
        session: FocusSession?,
        nowElapsedMs: Long,
        nowWallMs: Long,
        currentBootCount: Int
    ): Long {
        if (session == null || !session.isActive) return 0L
        val sameBoot = session.bootCountAtStart >= 0 &&
            currentBootCount >= 0 &&
            session.bootCountAtStart == currentBootCount
        return if (sameBoot && session.endElapsedMs > 0L) {
            (session.endElapsedMs - nowElapsedMs).coerceAtLeast(0L)
        } else {
            (session.endWallClockMs - nowWallMs).coerceAtLeast(0L)
        }
    }

    fun focusProgress(
        session: FocusSession?,
        nowElapsedMs: Long,
        nowWallMs: Long,
        currentBootCount: Int
    ): Float {
        if (session == null || session.durationMinutes <= 0) return 0f
        val totalMs = session.durationMinutes * 60_000L
        val remaining = remainingFocusMillis(session, nowElapsedMs, nowWallMs, currentBootCount)
        return ((totalMs - remaining).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Returns true if the active focus session may be terminated manually before expiry.
     * Locked sessions (allowEarlyCancel = false) can only end once the remaining deadline hits 0.
     */
    fun canEndFocusSessionEarly(
        session: FocusSession?,
        nowElapsedMs: Long,
        nowWallMs: Long,
        currentBootCount: Int
    ): Boolean {
        if (session == null || !session.isActive) return true
        if (session.allowEarlyCancel) return true
        return remainingFocusMillis(session, nowElapsedMs, nowWallMs, currentBootCount) <= 0L
    }
}
