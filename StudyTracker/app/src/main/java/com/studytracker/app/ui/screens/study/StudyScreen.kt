package com.studytracker.app.ui.screens.study

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.studytracker.app.R
import com.studytracker.app.domain.model.StudySessionType
import com.studytracker.app.domain.model.Subject
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.CircularProgressRing
import com.studytracker.app.ui.components.EmptyStateView
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.OrangeLinearProgressBar
import com.studytracker.app.ui.components.OrangeSlider
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.SegmentedPillTabs
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters
import kotlin.math.roundToInt

private val SubjectColors = listOf(
    0xFFFF8A32L,
    0xFFFFC46BL,
    0xFF32C98AL,
    0xFF5DA9E9L,
    0xFFE87EA1L,
    0xFFA685E2L
)

@Composable
fun StudyScreen(
    viewModel: StudyViewModel,
    onOpenFocusMode: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = StudyTheme.colors
    val context = LocalContext.current
    val savedMsg = stringResource(R.string.study_saved_toast)
    val dupMsg = stringResource(R.string.study_subject_duplicate_error)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<Subject?>(null) }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSummaryStats()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.sessionSavedEvent) {
        if (state.sessionSavedEvent) {
            Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
            viewModel.consumeSavedEvent()
        }
    }

    LaunchedEffect(state.duplicateSubjectError) {
        if (state.duplicateSubjectError) {
            Toast.makeText(context, dupMsg, Toast.LENGTH_SHORT).show()
            viewModel.consumeDuplicateError()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.22f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.study_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.orangeGlowTint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenFocusMode)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.ShieldLock,
                            contentDescription = null,
                            tint = colors.orangePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_focus_mode_title),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.amberSoft
                        )
                    }
                }
            }

            // Segmented Tabs: Timer | Subjects | Goals
            SegmentedPillTabs(
                tabs = listOf(
                    stringResource(R.string.study_tab_timer),
                    stringResource(R.string.study_tab_subjects),
                    stringResource(R.string.study_tab_goals)
                ),
                selectedIndex = state.selectedTab,
                onSelect = viewModel::selectTab
            )

            when (state.selectedTab) {
                0 -> TimerTabContent(
                    state = state,
                    viewModel = viewModel,
                    onSeeAllSubjects = { viewModel.selectTab(1) }
                )
                1 -> SubjectsTabContent(
                    state = state,
                    onAdd = {
                        editingSubject = null
                        showSubjectDialog = true
                    },
                    onEdit = {
                        editingSubject = it
                        showSubjectDialog = true
                    },
                    onDelete = { viewModel.deleteSubject(it.id) },
                    onDeleteSession = { viewModel.deleteSession(it) }
                )
                2 -> GoalsTabContent(
                    state = state,
                    onUpdateGoals = viewModel::updateGoals
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSubjectDialog) {
        SubjectEditDialog(
            initial = editingSubject,
            onDismiss = { showSubjectDialog = false },
            onSave = { name, colorHex, dailyGoal ->
                val cur = editingSubject
                if (cur == null) {
                    viewModel.addSubject(name, colorHex, dailyGoal)
                } else {
                    viewModel.updateSubject(
                        cur.copy(name = name, colorHex = colorHex, dailyGoalMinutes = dailyGoal)
                    )
                }
                showSubjectDialog = false
            }
        )
    }
}

@Composable
private fun TimerTabContent(
    state: StudyUiState,
    viewModel: StudyViewModel,
    onSeeAllSubjects: () -> Unit
) {
    val colors = StudyTheme.colors
    val snap = state.timerSnapshot
    val isBreak = viewModel.isBreakPhase()
    var showCustomPomo by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Circular Timer Dial with Play/Pause button on bottom edge matching mockup
        Box(contentAlignment = Alignment.Center) {
            CircularProgressRing(
                progress = state.timerProgress,
                size = 224.dp,
                strokeWidth = 11.dp,
                gradientColors = if (isBreak) {
                    listOf(colors.success, Color(0xFF7BE3B5))
                } else {
                    listOf(colors.orangePrimary, colors.orangeBright, colors.amberSoft)
                }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val timeLabel = if (state.selectedMode == StudySessionType.STOPWATCH) {
                        TimeFormatters.formatStopwatch(state.displayedMillis)
                    } else {
                        TimeFormatters.formatCountdown(state.displayedMillis)
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 38.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            !snap.isActive -> stringResource(R.string.study_tap_start)
                            snap.isPaused -> stringResource(R.string.study_paused)
                            isBreak -> stringResource(R.string.study_break_phase)
                            else -> stringResource(R.string.study_running)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isBreak) colors.success else colors.textSecondary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 14.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(colors.amberSoft, colors.orangePrimary))
                    )
                    .clickable { viewModel.startOrToggleTimer() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (snap.isActive && !snap.isPaused) AppIcons.Pause else AppIcons.Play,
                    contentDescription = null,
                    tint = Color(0xFF150A02),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Active timer Stop & Save / Reset controls
        if (snap.isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OrangeGradientButton(
                    text = stringResource(R.string.study_stop_save),
                    onClick = { viewModel.stopAndSave() },
                    height = 44.dp,
                    modifier = Modifier.weight(1f)
                )
                PremiumCard(
                    modifier = Modifier.weight(0.55f),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(vertical = 12.dp),
                    onClick = { viewModel.resetTimer() }
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.study_reset),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // 3 Mode Cards: Stopwatch | Countdown | Pomodoro
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModeTile(
                icon = AppIcons.Stopwatch,
                label = stringResource(R.string.study_mode_stopwatch),
                selected = state.selectedMode == StudySessionType.STOPWATCH,
                enabled = !snap.isActive,
                onClick = { viewModel.selectMode(StudySessionType.STOPWATCH) },
                modifier = Modifier.weight(1f)
            )
            ModeTile(
                icon = AppIcons.Clock,
                label = stringResource(R.string.study_mode_countdown),
                selected = state.selectedMode == StudySessionType.COUNTDOWN,
                enabled = !snap.isActive,
                onClick = { viewModel.selectMode(StudySessionType.COUNTDOWN) },
                modifier = Modifier.weight(1f)
            )
            ModeTile(
                icon = AppIcons.TimerRing,
                label = stringResource(R.string.study_mode_pomodoro),
                selected = state.selectedMode == StudySessionType.POMODORO,
                enabled = !snap.isActive,
                onClick = { viewModel.selectMode(StudySessionType.POMODORO) },
                modifier = Modifier.weight(1f)
            )
        }

        // Mode-specific duration presets when idle
        if (!snap.isActive && state.selectedMode == StudySessionType.COUNTDOWN) {
            PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.study_countdown_minutes), color = colors.textSecondary)
                        Text(
                            "${state.countdownMinutes} min",
                            color = colors.orangeBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OrangeSlider(
                        value = state.countdownMinutes.toFloat(),
                        onValueChange = { viewModel.setCountdownMinutes((it / 5f).roundToInt() * 5) },
                        valueRange = 5f..180f
                    )
                }
            }
        } else if (!snap.isActive && state.selectedMode == StudySessionType.POMODORO) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IntervalPill(
                    label = stringResource(R.string.study_pomo_25_5),
                    selected = state.pomoWorkMinutes == 25 && state.pomoBreakMinutes == 5,
                    onClick = { viewModel.setPomodoroIntervals(25, 5) },
                    modifier = Modifier.weight(1f)
                )
                IntervalPill(
                    label = stringResource(R.string.study_pomo_50_10),
                    selected = state.pomoWorkMinutes == 50 && state.pomoBreakMinutes == 10,
                    onClick = { viewModel.setPomodoroIntervals(50, 10) },
                    modifier = Modifier.weight(1f)
                )
                IntervalPill(
                    label = stringResource(R.string.study_pomo_custom),
                    selected = !(state.pomoWorkMinutes == 25 && state.pomoBreakMinutes == 5) &&
                        !(state.pomoWorkMinutes == 50 && state.pomoBreakMinutes == 10),
                    onClick = { showCustomPomo = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Subject selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SubjectChip(
                name = stringResource(R.string.study_no_subject),
                colorHex = 0xFF9A9DA5L,
                selected = state.selectedSubjectId == null,
                onClick = { viewModel.selectSubject(null) }
            )
            state.subjects.forEach { subj ->
                SubjectChip(
                    name = subj.name,
                    colorHex = subj.colorHex,
                    selected = state.selectedSubjectId == subj.id,
                    onClick = { viewModel.selectSubject(subj.id) }
                )
            }
        }

        // Today's Study progress card (matches reference mockup)
        val goalPct = if (state.dailyGoalMinutes > 0) {
            (state.todayStudyMinutes.toFloat() / state.dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
        } else 0f

        PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.study_today_study),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = TimeFormatters.formatMinutesCompact(state.todayStudyMinutes),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textPrimary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(
                                R.string.home_study_goal_format,
                                TimeFormatters.formatMinutesCompact(state.dailyGoalMinutes)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Icon(
                            imageVector = AppIcons.Trophy,
                            contentDescription = null,
                            tint = colors.amberSoft,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                OrangeLinearProgressBar(progress = goalPct, height = 8.dp)
            }
        }

        // Subject-wise Progress preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.study_subject_progress),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = "${stringResource(R.string.see_all)} >",
                style = MaterialTheme.typography.labelMedium,
                color = colors.orangeBright,
                modifier = Modifier.clickable(onClick = onSeeAllSubjects)
            )
        }

        if (state.subjects.isEmpty()) {
            PremiumCard(modifier = Modifier.fillMaxWidth(), onClick = onSeeAllSubjects) {
                Text(
                    text = stringResource(R.string.study_subjects_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        } else {
            PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.subjects.take(4).forEach { subj ->
                        val ratio = if (subj.dailyGoalMinutes > 0) {
                            (subj.todayMinutes.toFloat() / subj.dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = subj.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = TimeFormatters.formatMinutesCompact(subj.todayMinutes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            OrangeLinearProgressBar(progress = ratio, height = 6.dp)
                        }
                    }
                }
            }
        }
    }

    if (showCustomPomo) {
        var work by remember { mutableIntStateOf(state.pomoWorkMinutes) }
        var brk by remember { mutableIntStateOf(state.pomoBreakMinutes) }
        AlertDialog(
            onDismissRequest = { showCustomPomo = false },
            containerColor = colors.card,
            title = { Text(stringResource(R.string.study_pomo_custom), color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${stringResource(R.string.study_pomo_work_min)}: $work", color = colors.textPrimary)
                    OrangeSlider(
                        value = work.toFloat(),
                        onValueChange = { work = (it / 5f).roundToInt() * 5 },
                        valueRange = 5f..120f
                    )
                    Text("${stringResource(R.string.study_pomo_break_min)}: $brk", color = colors.textPrimary)
                    OrangeSlider(
                        value = brk.toFloat(),
                        onValueChange = { brk = it.roundToInt() },
                        valueRange = 1f..30f
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setPomodoroIntervals(work, brk)
                    showCustomPomo = false
                }) { Text(stringResource(R.string.apply), color = colors.orangeBright) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomPomo = false }) {
                    Text(stringResource(R.string.cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SubjectsTabContent(
    state: StudyUiState,
    onAdd: () -> Unit,
    onEdit: (Subject) -> Unit,
    onDelete: (Subject) -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    val colors = StudyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OrangeGradientButton(
            text = stringResource(R.string.study_add_subject),
            onClick = onAdd,
            icon = AppIcons.Plus,
            height = 46.dp,
            modifier = Modifier.fillMaxWidth()
        )
        if (state.subjects.isEmpty()) {
            EmptyStateView(
                icon = AppIcons.BookOpen,
                title = stringResource(R.string.study_tab_subjects),
                description = stringResource(R.string.study_subjects_empty)
            )
        } else {
            state.subjects.forEach { subj ->
                val ratio = if (subj.dailyGoalMinutes > 0) {
                    (subj.todayMinutes.toFloat() / subj.dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(subj.colorHex))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = subj.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = stringResource(
                                        R.string.study_subject_stats_format,
                                        TimeFormatters.formatMinutesCompact(subj.todayMinutes),
                                        TimeFormatters.formatMinutesCompact(subj.dailyGoalMinutes),
                                        TimeFormatters.formatMinutesCompact(subj.totalMinutes)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            IconButton(onClick = { onEdit(subj) }) {
                                Icon(AppIcons.Edit, contentDescription = stringResource(R.string.edit), tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(subj) }) {
                                Icon(AppIcons.Trash, contentDescription = stringResource(R.string.delete), tint = colors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        OrangeLinearProgressBar(progress = ratio, height = 6.dp)
                    }
                }
            }
        }

        // Recent Sessions list
        Text(
            text = stringResource(R.string.study_recent_sessions),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (state.recentSessions.isEmpty()) {
            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.study_no_sessions), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            state.recentSessions.take(10).forEach { sess ->
                PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sess.subjectName ?: stringResource(R.string.study_no_subject),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${TimeFormatters.formatMonthDay(sess.dateKey)} • ${TimeFormatters.formatClockTime(sess.startTimeMs)} • ${sess.sessionType.key}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        Text(
                            text = TimeFormatters.formatDurationCompact(sess.durationSeconds * 1000L),
                            style = MaterialTheme.typography.labelLarge.copy(color = colors.orangeBright)
                        )
                        IconButton(onClick = { onDeleteSession(sess.id) }) {
                            Icon(
                                AppIcons.Trash,
                                contentDescription = stringResource(R.string.delete),
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsTabContent(
    state: StudyUiState,
    onUpdateGoals: (Int, Int, Boolean) -> Unit
) {
    val colors = StudyTheme.colors
    var daily by remember(state.dailyGoalMinutes) { mutableIntStateOf(state.dailyGoalMinutes) }
    var weekly by remember(state.weeklyGoalMinutes) { mutableIntStateOf(state.weeklyGoalMinutes) }
    var breaks by remember(state.breakRemindersEnabled) { mutableStateOf(state.breakRemindersEnabled) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Summary 2-col row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PremiumCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text(stringResource(R.string.study_goals_completed), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text("${state.completedSessionsToday}", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                }
            }
            PremiumCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text(stringResource(R.string.study_goals_streak), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text("${state.streakDays}d", style = MaterialTheme.typography.headlineMedium, color = colors.orangeBright)
                }
            }
        }

        PremiumCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.study_goals_daily), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(TimeFormatters.formatMinutesCompact(daily), color = colors.orangeBright, fontWeight = FontWeight.Bold)
                }
                OrangeLinearProgressBar(
                    progress = (state.todayStudyMinutes.toFloat() / daily.coerceAtLeast(1)).coerceIn(0f, 1f),
                    height = 7.dp
                )
                OrangeSlider(
                    value = daily.toFloat(),
                    onValueChange = { daily = (it / 15f).roundToInt() * 15 },
                    valueRange = 30f..600f
                )
            }
        }

        PremiumCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.study_goals_weekly), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(TimeFormatters.formatMinutesCompact(weekly), color = colors.orangeBright, fontWeight = FontWeight.Bold)
                }
                OrangeLinearProgressBar(
                    progress = (state.weekStudyMinutes.toFloat() / weekly.coerceAtLeast(1)).coerceIn(0f, 1f),
                    height = 7.dp
                )
                OrangeSlider(
                    value = weekly.toFloat(),
                    onValueChange = { weekly = (it / 60f).roundToInt() * 60 },
                    valueRange = 180f..4200f
                )
            }
        }

        PremiumCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_goals_break_reminder), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.study_goals_break_desc), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Switch(
                    checked = breaks,
                    onCheckedChange = { breaks = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.orangePrimary)
                )
            }
        }

        OrangeGradientButton(
            text = stringResource(R.string.study_save),
            onClick = { onUpdateGoals(daily, weekly, breaks) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ModeTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StudyTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.orangeGlowTint else colors.card)
            .border(
                1.dp,
                if (selected) colors.orangePrimary else colors.cardBorder,
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.amberSoft else colors.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IntervalPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StudyTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.orangePrimary else colors.card)
            .border(
                1.dp,
                if (selected) colors.orangePrimary else colors.cardBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color(0xFF150A02) else colors.textSecondary
        )
    }
}

@Composable
private fun SubjectChip(
    name: String,
    colorHex: Long,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = StudyTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.orangeGlowTint else colors.card)
            .border(
                1.dp,
                if (selected) colors.orangePrimary else colors.cardBorder,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color(colorHex))
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.amberSoft else colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SubjectEditDialog(
    initial: Subject?,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: Long, dailyGoalMin: Int) -> Unit
) {
    val colors = StudyTheme.colors
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var colorHex by remember(initial) { mutableLongStateOf(initial?.colorHex ?: SubjectColors.first()) }
    var dailyGoal by remember(initial) { mutableIntStateOf(initial?.dailyGoalMinutes ?: 60) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                stringResource(if (initial == null) R.string.study_add_subject else R.string.study_edit_subject),
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.study_subject_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SubjectColors.forEach { hex ->
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                Column {
                    Text(
                        "${stringResource(R.string.study_subject_goal_daily)}: $dailyGoal",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    OrangeSlider(
                        value = dailyGoal.toFloat(),
                        onValueChange = { dailyGoal = (it / 15f).roundToInt() * 15 },
                        valueRange = 15f..360f
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onSave(name.trim(), colorHex, dailyGoal) }
            ) {
                Text(stringResource(R.string.study_save), color = colors.orangeBright)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = colors.textSecondary)
            }
        }
    )
}
