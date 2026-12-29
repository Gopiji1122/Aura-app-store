package com.studytracker.app.util

import com.studytracker.app.data.backup.BackupAppRule
import com.studytracker.app.data.backup.BackupStudySession
import com.studytracker.app.data.backup.BackupValidator
import com.studytracker.app.data.backup.StudyTrackerBackup
import com.studytracker.app.domain.logic.FocusEnforcementEngine
import com.studytracker.app.domain.logic.RawUsageEvent
import com.studytracker.app.domain.logic.UsageSessionCalculator
import com.studytracker.app.domain.model.BlockReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class AuditEdgeCasesTest {

    @Test
    fun resetHourRollsLogicalDayBackBeforeResetHour() {
        val zone = ZoneOffset.UTC
        val twoAmMs = LocalDateTime.of(2026, 12, 26, 2, 30).toInstant(zone).toEpochMilli()
        val fiveAmMs = LocalDateTime.of(2026, 12, 26, 5, 0).toInstant(zone).toEpochMilli()

        assertEquals("2026-12-25", TimeFormatters.todayDateKey(resetHour = 4, nowMs = twoAmMs, zoneId = zone))
        assertEquals("2026-12-26", TimeFormatters.todayDateKey(resetHour = 4, nowMs = fiveAmMs, zoneId = zone))

        val (start, end) = TimeFormatters.dayBoundsMillis("2026-12-26", resetHour = 4, zoneId = zone)
        assertEquals(24L * 60L * 60L * 1000L, end - start)
    }

    @Test
    fun formatsDurationsAndCountdownsAccurately() {
        assertEquals("03h 24m", TimeFormatters.formatDurationPadded((3 * 60 + 24) * 60_000L))
        assertEquals("1h 36m", TimeFormatters.formatDurationCompact((60 + 36) * 60_000L))
        assertEquals("01:29:45", TimeFormatters.formatCountdownFull((89 * 60 + 45) * 1000L))
        assertEquals("25:00", TimeFormatters.formatCountdown(25 * 60_000L))
        assertEquals(LocalDate.of(2026, 12, 26), TimeFormatters.parseDateKey("2026-12-26"))
    }

    @Test
    fun shutdownEventClosesActiveSessionWithoutOvercounting() {
        val start = 1_700_000_000_000L
        val m = 60_000L
        val events = listOf(
            RawUsageEvent("com.game", "Play", start + 5 * m, RawUsageEvent.EventType.ACTIVITY_RESUMED),
            RawUsageEvent("android", null, start + 15 * m, RawUsageEvent.EventType.DEVICE_SHUTDOWN)
        )
        val result = UsageSessionCalculator.calculateDayUsage(events, start, start + 120 * m)
        assertEquals(10 * m, result.totalForegroundMillis)
    }

    @Test
    fun emptyEventsReturnZeroSummary() {
        val res = UsageSessionCalculator.calculateDayUsage(emptyList(), 0L, 60_000L)
        assertEquals(0L, res.totalForegroundMillis)
        assertEquals(0, res.unlockCount)
        assertEquals(0, res.totalLaunches)
    }

    @Test
    fun globalLimitBlocksOnlyWhenRestrictionSettingEnabled() {
        val engine = FocusEnforcementEngine()
        val essential = setOf("com.android.settings")
        val noRestrict = engine.evaluate(
            "com.youtube", "com.studytracker.app", essential,
            false, 0L, emptySet(), null,
            isGlobalLimitReached = true, restrictAtGlobalLimit = false, nowElapsedMs = 1_000L
        )
        assertFalse(noRestrict.shouldBlock)

        val restricted = engine.evaluate(
            "com.youtube", "com.studytracker.app", essential,
            false, 0L, emptySet(), null,
            isGlobalLimitReached = true, restrictAtGlobalLimit = true, nowElapsedMs = 2_000L
        )
        assertTrue(restricted.shouldBlock)
        assertEquals(BlockReason.GLOBAL_LIMIT, restricted.reason)
    }

    @Test
    fun blockedAttemptLogIsDebouncedPerPackage() {
        val engine = FocusEnforcementEngine(logDebounceWindowMs = 3_000L)
        assertTrue(engine.shouldRecordBlockedAttempt("com.ig", 10_000L))
        assertFalse(engine.shouldRecordBlockedAttempt("com.ig", 11_500L))
        assertTrue(engine.shouldRecordBlockedAttempt("com.other", 11_600L))
        assertTrue(engine.shouldRecordBlockedAttempt("com.ig", 13_100L))
    }

    @Test
    fun backupValidatorRejectsUnsupportedSchemaAndReversedTimestamps() {
        val badSchema = StudyTrackerBackup(schemaVersion = 99, exportedAtMs = 1000L)
        assertTrue(BackupValidator.validate(badSchema) is BackupValidator.ValidationResult.Invalid)

        val badOrder = StudyTrackerBackup(
            schemaVersion = 1,
            exportedAtMs = 1000L,
            studySessions = listOf(BackupStudySession("Math", "2026-12-26", 5000L, 4000L, 60L, "countdown", true))
        )
        assertTrue(BackupValidator.validate(badOrder) is BackupValidator.ValidationResult.Invalid)

        val blankPkg = StudyTrackerBackup(
            schemaVersion = 1,
            exportedAtMs = 1000L,
            appRules = listOf(BackupAppRule("", "Empty", "other", 15, "strict", true, true, 1000L))
        )
        assertTrue(BackupValidator.validate(blankPkg) is BackupValidator.ValidationResult.Invalid)
    }
}
