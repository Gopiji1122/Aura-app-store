package com.studytracker.app.ui.screens.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.studytracker.app.R
import com.studytracker.app.domain.model.DateRangeFilter
import com.studytracker.app.domain.model.ReportsData
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIconImage
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.DonutComparisonChart
import com.studytracker.app.ui.components.DonutSegment
import com.studytracker.app.ui.components.EmptyStateView
import com.studytracker.app.ui.components.OrangeBarChart
import com.studytracker.app.ui.components.OrangeLinearProgressBar
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.SegmentedPillTabs
import com.studytracker.app.ui.components.StatusBadge
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters
import kotlin.math.abs

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val colors = StudyTheme.colors
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.20f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AppIcons.BarChart,
                    contentDescription = null,
                    tint = colors.orangePrimary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.reports_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Segmented Tabs: Screen Time | Study | Insights
            SegmentedPillTabs(
                tabs = listOf(
                    stringResource(R.string.reports_tab_screen),
                    stringResource(R.string.reports_tab_study),
                    stringResource(R.string.reports_tab_insights)
                ),
                selectedIndex = state.selectedTab,
                onSelect = viewModel::selectTab
            )

            // Date Range Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RangePill(stringResource(R.string.range_today), state.selectedRange == DateRangeFilter.TODAY, { viewModel.selectRange(DateRangeFilter.TODAY) }, Modifier.weight(1f))
                RangePill(stringResource(R.string.range_7d), state.selectedRange == DateRangeFilter.DAYS_7, { viewModel.selectRange(DateRangeFilter.DAYS_7) }, Modifier.weight(1f))
                RangePill(stringResource(R.string.range_30d), state.selectedRange == DateRangeFilter.DAYS_30, { viewModel.selectRange(DateRangeFilter.DAYS_30) }, Modifier.weight(1f))
                RangePill(stringResource(R.string.range_custom), state.selectedRange == DateRangeFilter.CUSTOM, { viewModel.selectRange(DateRangeFilter.CUSTOM) }, Modifier.weight(1f))
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = colors.orangePrimary,
                    trackColor = colors.trackBackground
                )
            }

            when (state.selectedTab) {
                0 -> ScreenTimeReportsTab(state.data)
                1 -> StudyReportsTab(state.data)
                2 -> InsightsReportsTab(state.data)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (state.showDateRangePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { viewModel.dismissDatePicker() },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.applyCustomRange(
                            pickerState.selectedStartDateMillis,
                            pickerState.selectedEndDateMillis
                        )
                    }
                ) { Text(stringResource(R.string.apply), color = colors.orangeBright) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDatePicker() }) {
                    Text(stringResource(R.string.cancel), color = colors.textSecondary)
                }
            }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ScreenTimeReportsTab(data: ReportsData) {
    val colors = StudyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Screen Time Trend Bar Chart Card
        PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.reports_weekly_screen_time),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    StatusBadge(
                        text = TimeFormatters.formatMinutesCompact(data.avgDailyScreenMinutes),
                        textColor = colors.amberSoft,
                        backgroundColor = colors.orangeGlowTint
                    )
                }
                if (data.screenChart.all { it.valueMinutes == 0 }) {
                    EmptyStateView(
                        icon = AppIcons.Clock,
                        title = stringResource(R.string.reports_no_data),
                        description = stringResource(R.string.home_no_usage_desc)
                    )
                } else {
                    OrangeBarChart(points = data.screenChart, height = 165.dp)
                }
            }
        }

        // Key Totals Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniStatCard(
                label = stringResource(R.string.reports_total),
                value = TimeFormatters.formatDurationCompact(data.totalScreenMillis),
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                label = stringResource(R.string.reports_daily_average),
                value = TimeFormatters.formatMinutesCompact(data.avgDailyScreenMinutes),
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                label = stringResource(R.string.reports_unlocks),
                value = "${data.totalUnlocks}",
                modifier = Modifier.weight(1f)
            )
        }

        // Study vs Screen Donut Card
        val screenMinTotal = (data.totalScreenMillis / 60_000L).toFloat()
        val studyMinTotal = data.totalStudyMinutes.toFloat()
        val rawCombined = screenMinTotal + studyMinTotal
        val studySharePct = if (rawCombined > 0f) ((studyMinTotal / rawCombined) * 100f).toInt() else 0
        val screenSharePct = if (rawCombined > 0f) 100 - studySharePct else 0

        PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.reports_study_vs_screen),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    DonutComparisonChart(
                        segments = listOf(
                            DonutSegment("Study", studyMinTotal, colors.orangePrimary),
                            DonutSegment("Screen", screenMinTotal, colors.trackBackground)
                        ),
                        centerText = "$studySharePct%",
                        size = 102.dp,
                        strokeWidth = 14.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        LegendRow(colors.orangePrimary, stringResource(R.string.nav_study), "$studySharePct% (${TimeFormatters.formatMinutesCompact(data.totalStudyMinutes)})")
                        LegendRow(colors.textMuted, stringResource(R.string.reports_tab_screen), "$screenSharePct% (${TimeFormatters.formatDurationCompact(data.totalScreenMillis)})")
                    }
                }
            }
        }

        // Most Used Apps
        Text(
            text = stringResource(R.string.reports_most_used_apps),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary
        )
        if (data.mostUsedApps.isEmpty()) {
            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reports_no_data), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            val maxMs = data.mostUsedApps.maxOfOrNull { it.usageMillis }?.coerceAtLeast(1L) ?: 1L
            PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    data.mostUsedApps.forEach { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconImage(app.packageName, app.appName, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = TimeFormatters.formatDurationCompact(app.usageMillis),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                OrangeLinearProgressBar(
                                    progress = app.usageMillis.toFloat() / maxMs.toFloat(),
                                    height = 6.dp
                                )
                                if (app.launchCount > 0) {
                                    Text(
                                        text = stringResource(R.string.reports_launches_format, app.launchCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyReportsTab(data: ReportsData) {
    val colors = StudyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.reports_study_trend),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    StatusBadge(
                        text = TimeFormatters.formatMinutesCompact(data.totalStudyMinutes),
                        textColor = colors.amberSoft,
                        backgroundColor = colors.orangeGlowTint
                    )
                }
                if (data.studyChart.all { it.valueMinutes == 0 }) {
                    EmptyStateView(
                        icon = AppIcons.BookOpen,
                        title = stringResource(R.string.reports_no_data),
                        description = stringResource(R.string.study_no_sessions)
                    )
                } else {
                    OrangeBarChart(
                        points = data.studyChart,
                        height = 165.dp,
                        barColors = listOf(colors.success, Color(0xFF21A16D))
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStatCard(
                label = stringResource(R.string.home_sessions_done),
                value = "${data.completedSessionsCount}",
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                label = stringResource(R.string.home_focus_streak),
                value = "${data.streakDays}d",
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                label = stringResource(R.string.reports_consistency),
                value = "${data.consistencyPercent}%",
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = stringResource(R.string.reports_subject_breakdown),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary
        )
        if (data.subjectBreakdown.isEmpty()) {
            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.study_no_sessions), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    data.subjectBreakdown.forEach { subj ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(subj.colorHex))
                                    )
                                    Text(subj.subjectName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                }
                                Text(
                                    text = "${TimeFormatters.formatMinutesCompact(subj.totalMinutes)} (${subj.sharePercent}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            OrangeLinearProgressBar(progress = subj.sharePercent / 100f, height = 6.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightsReportsTab(data: ReportsData) {
    val colors = StudyTheme.colors
    val score = data.focusScore

    val screenDiffMs = data.totalScreenMillis - data.previousScreenMillis
    val studyDiffMin = data.totalStudyMinutes - data.previousStudyMinutes

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Transparent Focus Score Card
        PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.reports_focus_score_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.reports_score_formula),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    DonutComparisonChart(
                        segments = listOf(
                            DonutSegment("Score", score.totalScore.toFloat(), colors.orangePrimary),
                            DonutSegment("Rest", (100 - score.totalScore).coerceAtLeast(0).toFloat(), colors.trackBackground)
                        ),
                        centerText = "${score.totalScore}",
                        size = 86.dp,
                        strokeWidth = 10.dp
                    )
                }
                ScoreRow(stringResource(R.string.reports_score_goal), score.goalPoints, 45)
                ScoreRow(stringResource(R.string.reports_score_screen), score.screenDisciplinePoints, 35)
                ScoreRow(stringResource(R.string.reports_score_consistency), score.consistencyPoints, 20)
            }
        }

        // Period comparison cards
        PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.reports_improvement),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.reports_tab_study), color = colors.textSecondary)
                    Text(
                        text = if (studyDiffMin >= 0) "+${TimeFormatters.formatMinutesCompact(studyDiffMin)}" else "-${TimeFormatters.formatMinutesCompact(abs(studyDiffMin))}",
                        color = if (studyDiffMin >= 0) colors.success else colors.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.reports_tab_screen), color = colors.textSecondary)
                    Text(
                        text = if (screenDiffMs <= 0L) "-${TimeFormatters.formatDurationCompact(abs(screenDiffMs))}" else "+${TimeFormatters.formatDurationCompact(screenDiffMs)}",
                        color = if (screenDiffMs <= 0L) colors.success else colors.warning,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.home_blocked_attempts), color = colors.textSecondary)
                    Text("${data.blockedAttemptsCount}", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.reports_goal_completion), color = colors.textSecondary)
                    Text("${data.studyGoalCompletionPercent}%", color = colors.orangeBright, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ScoreRow(label: String, points: Int, maxPoints: Int) {
    val colors = StudyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Text("$points / $maxPoints", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
        }
        OrangeLinearProgressBar(progress = points.toFloat() / maxPoints.toFloat(), height = 6.dp)
    }
}

@Composable
private fun LegendRow(color: Color, label: String, value: String) {
    val colors = StudyTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
            Text(value, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
    }
}

@Composable
private fun MiniStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = StudyTheme.colors
    PremiumCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = colors.textPrimary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RangePill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = StudyTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.orangeGlowTint else colors.card)
            .border(1.dp, if (selected) colors.orangePrimary else colors.cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) colors.amberSoft else colors.textSecondary,
            maxLines = 1
        )
    }
}
