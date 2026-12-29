package com.studytracker.app.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun countsConsecutiveDaysIncludingToday() {
        val map = mapOf(
            today to 30,
            today.minusDays(1) to 45,
            today.minusDays(2) to 15,
            today.minusDays(4) to 60
        )
        assertEquals(3, StreakCalculator.calculateStreakDays(map, today))
    }

    @Test
    fun keepsStreakAliveIfTodayNotStartedYet() {
        val map = mapOf(
            today.minusDays(1) to 20,
            today.minusDays(2) to 20
        )
        assertEquals(2, StreakCalculator.calculateStreakDays(map, today))
    }

    @Test
    fun returnsZeroWhenGapExists() {
        val map = mapOf(today.minusDays(2) to 60)
        assertEquals(0, StreakCalculator.calculateStreakDays(map, today))
    }

    @Test
    fun countsActiveDaysInSevenDayWindow() {
        val map = mapOf(
            today to 10,
            today.minusDays(2) to 5,
            today.minusDays(6) to 2,
            today.minusDays(7) to 120 // outside window
        )
        assertEquals(3, StreakCalculator.calculateActiveDaysInWindow(map, today, 7))
    }
}

class FocusScoreCalculatorTest {

    @Test
    fun perfectScoreWhenGoalMetLimitRespectedAndDailyConsistency() {
        val breakdown = FocusScoreCalculator.calculate(
            studyMinutes = 180,
            dailyStudyGoalMinutes = 180,
            screenMinutes = 200,
            dailyScreenLimitMinutes = 300,
            activeStudyDaysLast7 = 7
        )
        assertEquals(100, breakdown.totalScore)
        assertEquals(45, breakdown.goalPoints)
        assertEquals(35, breakdown.screenDisciplinePoints)
        assertEquals(20, breakdown.consistencyPoints)
    }

    @Test
    fun decaysScreenDisciplineWhenOverLimit() {
        val breakdown = FocusScoreCalculator.calculate(
            studyMinutes = 0,
            dailyStudyGoalMinutes = 180,
            screenMinutes = 450, // 1.5x limit of 300
            dailyScreenLimitMinutes = 300,
            activeStudyDaysLast7 = 0
        )
        assertEquals(0, breakdown.goalPoints)
        assertEquals(18, breakdown.screenDisciplinePoints)
        assertEquals(0, breakdown.consistencyPoints)
        assertEquals(18, breakdown.totalScore)
    }

    @Test
    fun zeroDisciplineAtDoubleLimit() {
        val breakdown = FocusScoreCalculator.calculate(
            studyMinutes = 90,
            dailyStudyGoalMinutes = 180,
            screenMinutes = 600,
            dailyScreenLimitMinutes = 300,
            activeStudyDaysLast7 = 3
        )
        assertEquals(0, breakdown.screenDisciplinePoints)
        assertEquals(23, breakdown.goalPoints)
        assertEquals(9, breakdown.consistencyPoints)
    }
}
