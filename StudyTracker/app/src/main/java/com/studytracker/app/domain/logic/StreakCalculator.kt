package com.studytracker.app.domain.logic

import java.time.LocalDate

object StreakCalculator {
    /**
     * Computes consecutive study streak ending today (or yesterday if today has no study yet).
     * Requires at least [minMinutesPerDay] minutes studied on a day to count.
     */
    fun calculateStreakDays(
        minutesByDate: Map<LocalDate, Int>,
        today: LocalDate,
        minMinutesPerDay: Int = 1
    ): Int {
        val todayMinutes = minutesByDate[today] ?: 0
        var cursor = if (todayMinutes >= minMinutesPerDay) today else today.minusDays(1)
        var streak = 0
        while ((minutesByDate[cursor] ?: 0) >= minMinutesPerDay) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun calculateActiveDaysInWindow(
        minutesByDate: Map<LocalDate, Int>,
        endDate: LocalDate,
        days: Int,
        minMinutesPerDay: Int = 1
    ): Int {
        if (days <= 0) return 0
        var count = 0
        for (i in 0 until days) {
            val d = endDate.minusDays(i.toLong())
            if ((minutesByDate[d] ?: 0) >= minMinutesPerDay) {
                count++
            }
        }
        return count
    }
}
