package com.studytracker.app.domain.logic

import com.studytracker.app.data.backup.BackupAppRule
import com.studytracker.app.data.backup.BackupStudySession
import com.studytracker.app.data.backup.BackupSubject
import com.studytracker.app.data.backup.BackupValidator
import com.studytracker.app.data.backup.StudyTrackerBackup
import com.studytracker.app.domain.model.ActiveTimerSnapshot
import com.studytracker.app.domain.model.FocusSession
import com.studytracker.app.domain.model.StudySessionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerAndBackupTest {

    @Test
    fun monotonicTimerUsesElapsedRealtimeWhenSameBootAndFallsBackAfterReboot() {
        val snap = ActiveTimerSnapshot(
            isActive = true,
            isPaused = false,
            sessionType = StudySessionType.COUNTDOWN,
            segmentStartElapsedMs = 100_000L,
            segmentStartWallMs = 1_700_000_000_000L,
            accumulatedActiveMs = 60_000L,
            targetDurationMs = 300_000L,
            bootCountAtStart = 5
        )
        // Same boot: ignore manipulated wall clock
        val elapsedSameBoot = TimerEngine.elapsedStudyMillis(
            snap, nowElapsedMs = 160_000L, nowWallMs = 1_700_999_000_000L, currentBootCount = 5
        )
        assertEquals(120_000L, elapsedSameBoot)
        assertEquals(
            180_000L,
            TimerEngine.remainingTimerMillis(snap, 160_000L, 1_700_999_000_000L, 5)
        )

        // After reboot (bootCount changed): fall back safely to wall clock
        val elapsedAfterReboot = TimerEngine.elapsedStudyMillis(
            snap, nowElapsedMs = 10_000L, nowWallMs = 1_700_000_090_000L, currentBootCount = 6
        )
        assertEquals(150_000L, elapsedAfterReboot)
    }

    @Test
    fun focusSessionProgressAndExpiry() {
        val session = FocusSession(
            id = 1L,
            dateKey = "2026-12-26",
            startWallClockMs = 1_000L,
            endWallClockMs = 1_000L + 60 * 60_000L,
            startElapsedMs = 5_000L,
            endElapsedMs = 5_000L + 60 * 60_000L,
            durationMinutes = 60,
            allowedPackages = listOf("com.calc"),
            isActive = true,
            completed = false,
            bootCountAtStart = 3
        )
        val half = TimerEngine.focusProgress(session, 5_000L + 30 * 60_000L, 1_000L, 3)
        assertEquals(0.5f, half, 0.001f)

        val expired = TimerEngine.remainingFocusMillis(session, 5_000L + 65 * 60_000L, 1_000L, 3)
        assertEquals(0L, expired)
    }

    @Test
    fun earlyCancelToggleEnforcesStrictLockUntilExpiry() {
        val locked = FocusSession(
            id = 2L,
            dateKey = "2026-12-26",
            startWallClockMs = 1_000L,
            endWallClockMs = 1_000L + 60 * 60_000L,
            startElapsedMs = 5_000L,
            endElapsedMs = 5_000L + 60 * 60_000L,
            durationMinutes = 60,
            allowedPackages = emptyList(),
            isActive = true,
            completed = false,
            bootCountAtStart = 3,
            allowEarlyCancel = false
        )
        // Locked & running -> CANNOT end early
        org.junit.Assert.assertFalse(
            TimerEngine.canEndFocusSessionEarly(locked, 5_000L + 10 * 60_000L, 1_000L, 3)
        )
        // Locked & expired -> CAN end/complete
        assertTrue(
            TimerEngine.canEndFocusSessionEarly(locked, 5_000L + 60 * 60_000L, 1_000L, 3)
        )
        // Toggle ON -> CAN end early anytime
        val cancelable = locked.copy(allowEarlyCancel = true)
        assertTrue(
            TimerEngine.canEndFocusSessionEarly(cancelable, 5_000L + 5 * 60_000L, 1_000L, 3)
        )
    }

    @Test
    fun backupValidatorAcceptsValidAndRejectsBadPayloads() {
        val valid = StudyTrackerBackup(
            schemaVersion = 1,
            exportedAtMs = 1_700_000_000_000L,
            subjects = listOf(BackupSubject("Mathematics", 0xFFFF8A32, 60, 420, 1_700_000_000_000L)),
            studySessions = listOf(
                BackupStudySession("Mathematics", "2026-12-26", 1000L, 2000L, 1800L, "pomodoro", true)
            ),
            appRules = listOf(
                BackupAppRule("com.instagram.android", "Instagram", "social", 30, "strict", true, true, 1000L)
            )
        )
        assertTrue(BackupValidator.validate(valid) is BackupValidator.ValidationResult.Valid)

        val badDate = valid.copy(
            studySessions = listOf(
                BackupStudySession("Math", "26-12-2026", 1000L, 2000L, 1800L, "pomodoro", true)
            )
        )
        assertTrue(BackupValidator.validate(badDate) is BackupValidator.ValidationResult.Invalid)

        val badLimit = valid.copy(
            appRules = listOf(
                BackupAppRule("com.ig", "IG", "social", 9999, "strict", true, true, 1000L)
            )
        )
        assertTrue(BackupValidator.validate(badLimit) is BackupValidator.ValidationResult.Invalid)
    }
}
