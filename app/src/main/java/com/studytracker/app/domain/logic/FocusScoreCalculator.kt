package com.studytracker.app.domain.logic

import com.studytracker.app.domain.model.FocusScoreBreakdown
import kotlin.math.roundToInt

/**
 * Transparent Focus Score (0..100):
 * - Study Goal Completion: up to 45 pts
 * - Screen-Time Discipline: up to 35 pts (full pts within daily limit, linearly decays to 0 at 2x limit)
 * - 7-Day Study Consistency: up to 20 pts
 */
object FocusScoreCalculator {

    fun calculate(
        studyMinutes: Int,
        dailyStudyGoalMinutes: Int,
        screenMinutes: Int,
        dailyScreenLimitMinutes: Int,
        activeStudyDaysLast7: Int
    ): FocusScoreBreakdown {
        val safeStudyGoal = dailyStudyGoalMinutes.coerceAtLeast(1)
        val studyRatio = (studyMinutes.coerceAtLeast(0).toDouble() / safeStudyGoal).coerceIn(0.0, 1.0)
        val goalPoints = (studyRatio * 45.0).roundToInt()

        val safeScreenLimit = dailyScreenLimitMinutes.coerceAtLeast(1)
        val screenRatio = if (screenMinutes <= safeScreenLimit) {
            1.0
        } else {
            val excessRatio = (screenMinutes - safeScreenLimit).toDouble() / safeScreenLimit
            (1.0 - excessRatio).coerceIn(0.0, 1.0)
        }
        val screenDisciplinePoints = (screenRatio * 35.0).roundToInt()

        val clampedActiveDays = activeStudyDaysLast7.coerceIn(0, 7)
        val consistencyPoints = ((clampedActiveDays.toDouble() / 7.0) * 20.0).roundToInt()

        val total = (goalPoints + screenDisciplinePoints + consistencyPoints).coerceIn(0, 100)
        val goalPct = (studyRatio * 100.0).roundToInt()

        return FocusScoreBreakdown(
            totalScore = total,
            goalPoints = goalPoints,
            screenDisciplinePoints = screenDisciplinePoints,
            consistencyPoints = consistencyPoints,
            studyGoalPercent = goalPct,
            activeStudyDaysLast7 = clampedActiveDays
        )
    }
}
