package com.studytracker.app.ui.screens.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.studytracker.app.BuildConfig
import com.studytracker.app.R
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.domain.model.AppLanguage
import com.studytracker.app.domain.model.ThemeMode
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.OrangeSlider
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.StatusBadge
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = StudyTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val exportSuccess = stringResource(R.string.settings_export_success)
    val exportFail = stringResource(R.string.settings_export_failed)
    val importInvalid = stringResource(R.string.settings_import_invalid)

    val jsonExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportJsonToUri(it, exportSuccess, exportFail) }
    }
    val csvExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { viewModel.exportCsvToUri(it, exportSuccess, exportFail) }
    }
    val jsonImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importJsonFromUri(it, importInvalid) }
    }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    LaunchedEffect(state.statusMessage, state.importResultCount) {
        val msg = state.statusMessage ?: state.importResultCount?.let {
            context.getString(R.string.settings_import_success_format, it)
        }
        if (msg != null) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.consumeMessage()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.22f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(AppIcons.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.textPrimary)
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
            }

            // Appearance Section (matches reference mockup cards)
            Text(
                text = stringResource(R.string.settings_appearance),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePreviewCard(
                    label = stringResource(R.string.theme_amoled),
                    mode = ThemeMode.DARK_AMOLED,
                    selected = state.prefs.themeMode == ThemeMode.DARK_AMOLED,
                    onClick = { viewModel.setThemeMode(ThemeMode.DARK_AMOLED) },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    label = stringResource(R.string.theme_light),
                    mode = ThemeMode.LIGHT,
                    selected = state.prefs.themeMode == ThemeMode.LIGHT,
                    onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    label = stringResource(R.string.theme_system),
                    mode = ThemeMode.SYSTEM,
                    selected = state.prefs.themeMode == ThemeMode.SYSTEM,
                    onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Language Switcher (English / हिंदी)
            Text(
                text = stringResource(R.string.settings_language),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.secondaryBackground)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(22.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    AppLanguage.ENGLISH to stringResource(R.string.lang_english),
                    AppLanguage.HINDI to stringResource(R.string.lang_hindi)
                ).forEach { (lang, label) ->
                    val selected = state.prefs.language == lang
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) Brush.horizontalGradient(listOf(colors.orangePrimary, colors.orangeBright))
                                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            )
                            .clickable { viewModel.setLanguage(lang) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) Color(0xFF150A02) else colors.textSecondary
                        )
                    }
                }
            }

            // Grouped Settings Rows
            PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsRow(
                        icon = AppIcons.Clock,
                        title = stringResource(R.string.settings_screen_time),
                        subtitle = TimeFormatters.formatMinutesCompact(state.prefs.dailyScreenLimitMinutes),
                        onClick = { viewModel.openSheet(SettingsSheet.SCREEN_TIME) }
                    )
                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = AppIcons.GraduationCap,
                        title = stringResource(R.string.settings_study),
                        subtitle = "${stringResource(R.string.home_study_goal_format, TimeFormatters.formatMinutesCompact(state.prefs.dailyStudyGoalMinutes))}",
                        onClick = { viewModel.openSheet(SettingsSheet.STUDY) }
                    )
                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = AppIcons.ShieldLock,
                        title = stringResource(R.string.settings_app_control),
                        subtitle = if (state.permissionStatus.overlayPermissionGranted && state.permissionStatus.usageAccessGranted) {
                            stringResource(R.string.status_enabled)
                        } else {
                            stringResource(R.string.status_missing)
                        },
                        onClick = { viewModel.openSheet(SettingsSheet.APP_CONTROL) }
                    )
                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = AppIcons.Bell,
                        title = stringResource(R.string.settings_notifications),
                        subtitle = when {
                            !state.permissionStatus.notificationsGranted -> stringResource(R.string.status_missing)
                            state.prefs.notificationsEnabled -> stringResource(R.string.status_enabled)
                            else -> stringResource(R.string.status_disabled)
                        },
                        onClick = { viewModel.openSheet(SettingsSheet.NOTIFICATIONS) }
                    )
                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = AppIcons.Database,
                        title = stringResource(R.string.settings_data),
                        subtitle = "JSON / CSV",
                        onClick = { viewModel.openSheet(SettingsSheet.DATA) }
                    )
                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = AppIcons.Info,
                        title = stringResource(R.string.settings_about),
                        subtitle = stringResource(R.string.settings_version_format, BuildConfig.VERSION_NAME),
                        onClick = { viewModel.openSheet(SettingsSheet.ABOUT) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    state.activeSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeSheet() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.secondaryBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (sheet) {
                    SettingsSheet.SCREEN_TIME -> ScreenTimeSheetContent(state, viewModel)
                    SettingsSheet.STUDY -> StudySheetContent(state, viewModel)
                    SettingsSheet.APP_CONTROL -> AppControlSheetContent(
                        state = state,
                        onOpenUsage = { PermissionChecker.openUsageAccessSettings(context) },
                        onOpenOverlay = { PermissionChecker.openOverlaySettings(context) },
                        onOpenBattery = { PermissionChecker.openBatteryOptimizationSettings(context) },
                        onOpenAppInfo = { PermissionChecker.openAppDetailsSettings(context) },
                        onRequestNotif = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionChecker.openNotificationSettings(context)
                            }
                        }
                    )
                    SettingsSheet.NOTIFICATIONS -> NotificationsSheetContent(
                        state = state,
                        viewModel = viewModel,
                        onOpenSystem = { PermissionChecker.openNotificationSettings(context) }
                    )
                    SettingsSheet.DATA -> DataSheetContent(
                        onExportJson = { jsonExportLauncher.launch("study_tracker_backup.json") },
                        onImportJson = { jsonImportLauncher.launch(arrayOf("application/json", "*/*")) },
                        onExportCsv = { csvExportLauncher.launch("study_tracker_reports.csv") },
                        onClearAll = { viewModel.setShowClearConfirm(true) }
                    )
                    SettingsSheet.ABOUT -> AboutSheetContent()
                }
            }
        }
    }

    if (state.showClearConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowClearConfirm(false) },
            containerColor = colors.card,
            title = { Text(stringResource(R.string.settings_reset_data), color = colors.textPrimary) },
            text = { Text(stringResource(R.string.settings_reset_data_confirm), color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAllData() }) {
                    Text(stringResource(R.string.delete), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowClearConfirm(false) }) {
                    Text(stringResource(R.string.cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StudyTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.orangeGlowTint.copy(alpha = 0.25f) else colors.card)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.orangePrimary else colors.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
            val previewBg = when (mode) {
                ThemeMode.DARK_AMOLED -> Color(0xFF090A0C)
                ThemeMode.LIGHT -> Color(0xFFF5F6F8)
                ThemeMode.SYSTEM -> Color(0xFF3E424D)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = previewBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                if (mode == ThemeMode.SYSTEM) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF0D0F13)))
                        Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFFF5F6F8)))
                    }
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.orangePrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AppIcons.Check, contentDescription = null, tint = Color(0xFF150A02), modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = StudyTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.orangePrimary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ScreenTimeSheetContent(state: SettingsUiState, viewModel: SettingsViewModel) {
    val colors = StudyTheme.colors
    val p = state.prefs
    Text(stringResource(R.string.settings_screen_time), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.settings_daily_limit), color = colors.textSecondary)
        Text(TimeFormatters.formatMinutesCompact(p.dailyScreenLimitMinutes), color = colors.orangeBright, fontWeight = FontWeight.Bold)
    }
    OrangeSlider(
        value = p.dailyScreenLimitMinutes.toFloat(),
        onValueChange = { viewModel.updateScreenTimeSettings(dailyLimitMinutes = (it / 15f).roundToInt() * 15) },
        valueRange = 60f..720f
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(180, 240, 300, 360).forEach { mins ->
            val sel = p.dailyScreenLimitMinutes == mins
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) colors.orangeGlowTint else colors.card)
                    .border(1.dp, if (sel) colors.orangePrimary else colors.cardBorder, RoundedCornerShape(12.dp))
                    .clickable { viewModel.updateScreenTimeSettings(dailyLimitMinutes = mins) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.settings_hours_format, mins / 60), color = if (sel) colors.amberSoft else colors.textSecondary)
            }
        }
    }
    ToggleRow(stringResource(R.string.settings_warn_80), p.warnAt80) { viewModel.updateScreenTimeSettings(warnAt80 = it) }
    ToggleRow(stringResource(R.string.settings_warn_90), p.warnAt90) { viewModel.updateScreenTimeSettings(warnAt90 = it) }
    ToggleRow(stringResource(R.string.settings_warn_100), p.warnAt100) { viewModel.updateScreenTimeSettings(warnAt100 = it) }
    ToggleRow(stringResource(R.string.settings_restrict_global), p.restrictAtGlobalLimit) {
        viewModel.updateScreenTimeSettings(restrictAtGlobalLimit = it)
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.settings_reset_hour), color = colors.textSecondary)
        Text(String.format(java.util.Locale.US, "%02d:00", p.dailyResetHour), color = colors.orangeBright, fontWeight = FontWeight.Bold)
    }
    OrangeSlider(
        value = p.dailyResetHour.toFloat(),
        onValueChange = { viewModel.updateScreenTimeSettings(dailyResetHour = it.roundToInt()) },
        valueRange = 0f..6f,
        steps = 5
    )
}

@Composable
private fun StudySheetContent(state: SettingsUiState, viewModel: SettingsViewModel) {
    val colors = StudyTheme.colors
    val p = state.prefs
    Text(stringResource(R.string.settings_study), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
    SliderSettingRow(stringResource(R.string.settings_default_study_min), "${p.defaultStudyDurationMinutes}m", p.defaultStudyDurationMinutes.toFloat(), 5f..120f) {
        viewModel.updateStudySettings(defaultStudyMinutes = (it / 5f).roundToInt() * 5)
    }
    SliderSettingRow(stringResource(R.string.study_pomo_work_min), "${p.pomodoroWorkMinutes}m", p.pomodoroWorkMinutes.toFloat(), 10f..90f) {
        viewModel.updateStudySettings(pomodoroWorkMinutes = (it / 5f).roundToInt() * 5)
    }
    SliderSettingRow(stringResource(R.string.study_pomo_break_min), "${p.pomodoroBreakMinutes}m", p.pomodoroBreakMinutes.toFloat(), 1f..30f) {
        viewModel.updateStudySettings(pomodoroBreakMinutes = it.roundToInt())
    }
    SliderSettingRow(stringResource(R.string.settings_daily_study_goal), TimeFormatters.formatMinutesCompact(p.dailyStudyGoalMinutes), p.dailyStudyGoalMinutes.toFloat(), 30f..600f) {
        viewModel.updateStudySettings(dailyStudyGoalMinutes = (it / 15f).roundToInt() * 15)
    }
    SliderSettingRow(stringResource(R.string.settings_weekly_study_goal), TimeFormatters.formatMinutesCompact(p.weeklyStudyGoalMinutes), p.weeklyStudyGoalMinutes.toFloat(), 180f..4200f) {
        viewModel.updateStudySettings(weeklyStudyGoalMinutes = (it / 60f).roundToInt() * 60)
    }
    ToggleRow(stringResource(R.string.study_goals_break_reminder), p.breakRemindersEnabled) {
        viewModel.updateStudySettings(breakRemindersEnabled = it)
    }
}

@Composable
private fun AppControlSheetContent(
    state: SettingsUiState,
    onOpenUsage: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRequestNotif: () -> Unit
) {
    val colors = StudyTheme.colors
    val ps = state.permissionStatus
    Text(stringResource(R.string.settings_app_control), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
    PermStatusRow(stringResource(R.string.settings_usage_access), ps.usageAccessGranted, onOpenUsage)
    PermStatusRow(stringResource(R.string.settings_overlay_perm), ps.overlayPermissionGranted, onOpenOverlay)
    PermStatusRow(stringResource(R.string.settings_notification_perm), ps.notificationsGranted, onRequestNotif)
    PermStatusRow(stringResource(R.string.settings_battery_opt), ps.ignoringBatteryOptimizations, onOpenBattery)
    PremiumCard(modifier = Modifier.fillMaxWidth(), backgroundColor = colors.successBg) {
        Text(
            text = stringResource(R.string.banking_safe_badge_desc),
            style = MaterialTheme.typography.bodySmall,
            color = colors.success
        )
    }
    PremiumCard(modifier = Modifier.fillMaxWidth(), backgroundColor = colors.orangeGlowTint.copy(alpha = 0.25f)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_battery_tip), style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
            TextButton(onClick = onOpenAppInfo) {
                Text(stringResource(R.string.settings_open_app_info), color = colors.orangeBright)
            }
        }
    }
}

@Composable
private fun NotificationsSheetContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenSystem: () -> Unit
) {
    val colors = StudyTheme.colors
    val p = state.prefs
    Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
    ToggleRow(stringResource(R.string.settings_notifications), p.notificationsEnabled) {
        viewModel.updateStudySettings(notificationsEnabled = it)
    }
    ToggleRow(stringResource(R.string.study_goals_break_reminder), p.breakRemindersEnabled) {
        viewModel.updateStudySettings(breakRemindersEnabled = it)
    }
    ToggleRow(stringResource(R.string.settings_warn_80), p.warnAt80) { viewModel.updateScreenTimeSettings(warnAt80 = it) }
    ToggleRow(stringResource(R.string.settings_warn_90), p.warnAt90) { viewModel.updateScreenTimeSettings(warnAt90 = it) }
    OrangeGradientButton(
        text = stringResource(R.string.settings_notification_perm),
        onClick = onOpenSystem,
        height = 46.dp,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DataSheetContent(
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onClearAll: () -> Unit
) {
    val colors = StudyTheme.colors
    Text(stringResource(R.string.settings_data), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
    OrangeGradientButton(stringResource(R.string.settings_export_json), onExportJson, height = 46.dp, modifier = Modifier.fillMaxWidth())
    PremiumCard(modifier = Modifier.fillMaxWidth(), onClick = onImportJson) {
        Text(stringResource(R.string.settings_import_json), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
    }
    PremiumCard(modifier = Modifier.fillMaxWidth(), onClick = onExportCsv) {
        Text(stringResource(R.string.settings_export_csv), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
    }
    TextButton(onClick = onClearAll) {
        Text(stringResource(R.string.settings_reset_data), color = colors.danger)
    }
}

@Composable
private fun AboutSheetContent() {
    val colors = StudyTheme.colors
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
    Text(stringResource(R.string.settings_version_format, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = colors.orangeBright)
    Text(stringResource(R.string.settings_privacy_note), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
    PremiumCard(modifier = Modifier.fillMaxWidth(), borderColor = colors.warning.copy(alpha = 0.5f)) {
        Text(stringResource(R.string.settings_limitations_note), style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = StudyTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.orangePrimary)
        )
    }
}

@Composable
private fun SliderSettingRow(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val colors = StudyTheme.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = colors.orangeBright)
        }
        OrangeSlider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun PermStatusRow(title: String, granted: Boolean, onClick: () -> Unit) {
    val colors = StudyTheme.colors
    PremiumCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            StatusBadge(
                text = stringResource(if (granted) R.string.status_granted else R.string.status_missing),
                textColor = if (granted) colors.success else colors.warning,
                backgroundColor = if (granted) colors.successBg else colors.warningBg
            )
        }
    }
}
