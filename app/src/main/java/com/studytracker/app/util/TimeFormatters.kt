package com.studytracker.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatters {
    private val dateKeyFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun todayDateKey(
        resetHour: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val zoned = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val localDate = if (resetHour in 1..12 && zoned.hour < resetHour) {
            zoned.toLocalDate().minusDays(1)
        } else {
            zoned.toLocalDate()
        }
        return localDate.format(dateKeyFormatter)
    }

    fun dateKeyFor(date: LocalDate): String = date.format(dateKeyFormatter)

    fun parseDateKey(dateKey: String): LocalDate =
        runCatching { LocalDate.parse(dateKey, dateKeyFormatter) }.getOrElse { LocalDate.now() }

    /**
     * Returns [startEpochMs, endEpochMs) for the specified logical calendar day honoring custom resetHour.
     */
    fun dayBoundsMillis(
        dateKey: String,
        resetHour: Int = 0,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val date = parseDateKey(dateKey)
        val safeHour = resetHour.coerceIn(0, 12)
        val start = date.atTime(LocalTime.of(safeHour, 0)).atZone(zoneId).toInstant().toEpochMilli()
        val end = date.plusDays(1).atTime(LocalTime.of(safeHour, 0)).atZone(zoneId).toInstant().toEpochMilli()
        return start to end
    }

    fun formatDurationPadded(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return String.format(Locale.US, "%02dh %02dm", hours, minutes)
    }

    fun formatDurationCompact(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatMinutesCompact(minutes: Int): String =
        formatDurationCompact(minutes.coerceAtLeast(0) * 60_000L)

    fun formatMinutesPadded(minutes: Int): String =
        formatDurationPadded(minutes.coerceAtLeast(0) * 60_000L)

    fun formatCountdown(millis: Long): String {
        val totalSeconds = ((millis.coerceAtLeast(0L) + 999L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatCountdownFull(millis: Long): String {
        val totalSeconds = ((millis.coerceAtLeast(0L) + 999L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatStopwatch(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    // Build locale-sensitive formatters on demand so runtime English <-> Hindi switches apply immediately.
    fun formatClockTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault()))

    fun formatShortDay(dateKey: String): String =
        parseDateKey(dateKey)
            .format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))

    fun formatMonthDay(dateKey: String): String =
        parseDateKey(dateKey)
            .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
}
