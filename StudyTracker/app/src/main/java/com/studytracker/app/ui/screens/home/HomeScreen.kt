package com.studytracker.app.ui.screens.home

import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.studytracker.app.R
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIconImage
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.CircularProgressRing
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.OrangeLinearProgressBar
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.StatusBadge
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters
import java.time.LocalTime
import kotlin.math.abs

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenFocusMode: () -> Unit,
    onOpenReports: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val data = state.data
    val colors = StudyTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh(syncUsage = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hour = LocalTime.now().hour
    val greeting = when {
        hour < 12 -> stringResource(R.string.greeting_morning)
        hour < 17 -> stringResource(R.string.greeting_afternoon)
        else -> stringResource(R.string.greeting_evening)
    }

    val limitMillis = (data.dailyScreenLimitMinutes.coerceAtLeast(1)) * 60_000L
    val usedPct = ((data.todayScreenMillis * 100L) / limitMillis).toInt()
    val ringProgress = (data.todayScreenMillis.toFloat() / limitMillis.toFloat()).coerceIn(0f, 1f)
    val remainingMillis = limitMillis - data.todayScreenMillis

    val (badgeText, badgeColor, badgeBg) = when {
        usedPct >= 100 -> Triple(stringResource(R.string.status_limit_reached), colors.danger, colors.dangerBg)
        usedPct >= 80 -> Triple(stringResource(R.string.status_warning), colors.warning, colors.warningBg)
        else -> Triple(stringResource(R.string.status_on_track), colors.success, colors.successBg)
    }

    val diffYesterday = data.todayScreenMillis - data.yesterdayScreenMillis
    val yesterdayLabel = when {
        data.yesterdayScreenMillis <= 0L -> null
        abs(diffYesterday) < 60_000L -> stringResource(R.string.home_vs_yesterday_same)
        diffYesterday < 0L -> stringResource(R.string.home_vs_yesterday_less, TimeFormatters.formatDurationCompact(abs(diffYesterday)))
        else -> stringResource(R.string.home_vs_yesterday_more, TimeFormatters.formatDurationCompact(diffYesterday))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.25f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // Top App Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AppIcons.GraduationCap,
                    contentDescription = null,
                    tint = colors.orangePrimary,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (state.isRefreshing) {
                    CircularProgressIndicator(
                        color = colors.orangePrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(18.dp)
                    )
                } else {
                    IconButton(onClick = { viewModel.refresh(syncUsage = true) }) {
                        Icon(
                            imageVector = AppIcons.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = AppIcons.SettingsGear,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            // Greeting
            Column {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.greeting_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            // Permission Banner if Usage Access is missing
            if (!data.permissionStatus.usageAccessGranted) {
                PremiumCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = colors.orangePrimary.copy(alpha = 0.6f),
                    backgroundColor = colors.orangeGlowTint.copy(alpha = 0.25f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.home_no_usage_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.home_no_usage_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        OrangeGradientButton(
                            text = stringResource(R.string.home_grant_access),
                            onClick = { PermissionChecker.openUsageAccessSettings(context) },
                            height = 42.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Hero Screen-Time Overview Card
            PremiumCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.home_today_screen_time),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        StatusBadge(
                            text = badgeText,
                            textColor = badgeColor,
                            backgroundColor = badgeBg
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = TimeFormatters.formatDurationPadded(data.todayScreenMillis),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = 36.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.height(12.dp))
                            OrangeLinearProgressBar(
                                progress = ringProgress,
                                height = 8.dp,
                                highlightDanger = true
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        CircularProgressRing(
                            progress = ringProgress,
                            size = 78.dp,
                            strokeWidth = 9.dp,
                            gradientColors = when {
                                usedPct >= 100 -> listOf(colors.danger, Color(0xFFFF8C7A))
                                usedPct >= 80 -> listOf(colors.warning, colors.orangeBright)
                                else -> listOf(Color(0xFFC4E03A), colors.success)
                            }
                        ) {
                            Text(
                                text = "${usedPct.coerceAtMost(999)}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.home_daily_limit_format,
                                TimeFormatters.formatMinutesCompact(data.dailyScreenLimitMinutes)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = if (remainingMillis >= 0L) {
                                stringResource(R.string.home_left_format, TimeFormatters.formatDurationCompact(remainingMillis))
                            } else {
                                stringResource(R.string.home_over_format, TimeFormatters.formatDurationCompact(abs(remainingMillis)))
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (remainingMillis >= 0L) colors.textPrimary else colors.danger
                        )
                    }
                    if (yesterdayLabel != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = yesterdayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (diffYesterday <= 0L) colors.success else colors.warning
                        )
                    }
                }
            }

            // Study Overview & Focus Streak 2-column Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PremiumCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.BookOpen,
                            contentDescription = null,
                            tint = colors.orangeBright,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.home_study_time),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = TimeFormatters.formatMinutesPadded(data.todayStudyMinutes),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_study_goal_format,
                                    TimeFormatters.formatMinutesCompact(data.dailyStudyGoalMinutes)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }

                PremiumCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.Flame,
                            contentDescription = null,
                            tint = colors.orangePrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.home_focus_streak),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = if (data.streakDays == 1) {
                                    stringResource(R.string.home_day_singular)
                                } else {
                                    stringResource(R.string.home_days_format, data.streakDays)
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_study_goal_format,
                                    "${data.focusScore.studyGoalPercent}%"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }

            // Top Apps Today
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_top_apps),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${stringResource(R.string.see_all)} >",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.orangeBright,
                        modifier = Modifier.clickable(onClick = onOpenAllApps)
                    )
                }

                if (data.topApps.isEmpty()) {
                    PremiumCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.home_empty_apps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    val maxAppMs = data.topApps.maxOfOrNull { it.usageMillis }?.coerceAtLeast(1L) ?: 1L
                    PremiumCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            data.topApps.forEach { app ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconImage(
                                        packageName = app.packageName,
                                        fallbackLabel = app.appName,
                                        size = 36.dp
                                    )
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
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = TimeFormatters.formatDurationCompact(app.usageMillis),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                color = colors.textSecondary
                                            )
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        OrangeLinearProgressBar(
                                            progress = (app.usageMillis.toFloat() / maxAppMs.toFloat()),
                                            height = 6.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Prominent Focus Mode Orange Gradient CTA Card (matches reference mockup)
            val isFocusActive = data.activeFocusSession != null && data.focusRemainingMillis > 0L
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(colors.orangePrimary, colors.orangeBright, colors.amberSoft)
                        )
                    )
                    .clickable(onClick = onOpenFocusMode)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.home_focus_mode_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF150A02)
                        )
                        Text(
                            text = if (isFocusActive) {
                                stringResource(
                                    R.string.home_focus_mode_active_format,
                                    TimeFormatters.formatCountdownFull(data.focusRemainingMillis)
                                )
                            } else {
                                stringResource(R.string.home_focus_mode_ready)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFF2B1606)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1A0E04),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFocusActive) AppIcons.Lock else AppIcons.Play,
                                contentDescription = null,
                                tint = colors.amberSoft,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Daily Productivity Summary Card
            PremiumCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenReports,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.home_daily_summary),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${stringResource(R.string.nav_reports)} >",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.orangeBright
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryStat(
                            value = data.completedSessionsToday.toString(),
                            label = stringResource(R.string.home_sessions_done),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            value = data.blockedAttemptsToday.toString(),
                            label = stringResource(R.string.home_blocked_attempts),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            value = data.unlockCount.toString(),
                            label = stringResource(R.string.home_unlocks),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            value = "${data.focusScore.totalScore}",
                            label = stringResource(R.string.home_focus_score),
                            accent = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SummaryStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    val colors = StudyTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (accent) colors.orangeBright else colors.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
