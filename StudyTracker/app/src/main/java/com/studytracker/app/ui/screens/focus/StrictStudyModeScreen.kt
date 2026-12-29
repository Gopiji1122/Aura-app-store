package com.studytracker.app.ui.screens.focus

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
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
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.ShieldLockGlowEmblem
import com.studytracker.app.ui.theme.StudyTheme

@Composable
fun StrictStudyModeScreen(
    viewModel: FocusModeViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = StudyTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically show active full-screen focus timer while session is active
    if (state.activeSession != null) {
        FocusActiveScreen(viewModel = viewModel, onBack = onBack)
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.28f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = AppIcons.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.textPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.focus_setup_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
            }

            Spacer(Modifier.height(6.dp))
            ShieldLockGlowEmblem(icon = AppIcons.Lock, size = 108.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.focus_setup_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )

            Spacer(Modifier.height(22.dp))

            // Duration Selector: 30 / 60 / 90 min
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(30, 60, 90).forEach { minutes ->
                    val selected = state.selectedDurationMinutes == minutes
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(78.dp)
                            .clip(shape)
                            .background(
                                if (selected) {
                                    Brush.verticalGradient(listOf(colors.amberSoft, colors.orangePrimary))
                                } else {
                                    Brush.verticalGradient(listOf(colors.card, colors.card))
                                }
                            )
                            .border(
                                1.dp,
                                if (selected) colors.orangeBright else colors.cardBorder,
                                shape
                            )
                            .clickable { viewModel.selectDuration(minutes) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$minutes",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (selected) Color(0xFF150A02) else colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.focus_min_unit),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color(0xFF2E1706) else colors.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Allowed Apps (Max 4)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.focus_select_allowed),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.focus_selected_count_format, state.selectedAllowedPackages.size),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.orangeBright
                )
            }
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (slot in 0 until 4) {
                    val pkg = state.selectedAllowedPackages.getOrNull(slot)
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(94.dp)
                            .clip(shape)
                            .background(colors.card)
                            .border(
                                width = if (pkg != null) 1.5.dp else 1.dp,
                                color = if (pkg != null) colors.orangePrimary else colors.cardBorder,
                                shape = shape
                            )
                            .clickable {
                                if (pkg != null) viewModel.toggleAllowedPackage(pkg)
                                else viewModel.setShowAppPicker(true)
                            }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (pkg != null) {
                            val name = viewModel.getAppName(pkg)
                            AppIconImage(pkg, name, size = 38.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Icon(
                                imageVector = AppIcons.Plus,
                                contentDescription = stringResource(R.string.focus_pick_apps),
                                tint = colors.textMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.focus_max_four_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            // Warning Banner
            PremiumCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderColor = colors.orangePrimary.copy(alpha = 0.55f),
                backgroundColor = colors.orangeGlowTint.copy(alpha = 0.35f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Info,
                        contentDescription = null,
                        tint = colors.amberSoft,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.focus_warning_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
            }

            // Allow Early Cancellation Toggle (default OFF = strictly locked until timer finishes)
            Spacer(Modifier.height(12.dp))
            PremiumCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderColor = if (state.allowEarlyCancel) colors.cardBorder else colors.orangePrimary.copy(alpha = 0.55f),
                backgroundColor = if (state.allowEarlyCancel) colors.card else colors.orangeGlowTint.copy(alpha = 0.25f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Lock,
                        contentDescription = null,
                        tint = if (state.allowEarlyCancel) colors.textMuted else colors.orangePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.focus_allow_early_cancel),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(
                                if (state.allowEarlyCancel) R.string.focus_allow_early_cancel_on
                                else R.string.focus_allow_early_cancel_off
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = state.allowEarlyCancel,
                        onCheckedChange = { viewModel.setAllowEarlyCancel(it) },
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedTrackColor = colors.orangePrimary
                        )
                    )
                }
            }

            if (!state.usageAccessGranted) {
                Spacer(Modifier.height(10.dp))
                PremiumCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    borderColor = colors.warning.copy(alpha = 0.55f),
                    backgroundColor = colors.warningBg,
                    contentPadding = PaddingValues(12.dp),
                    onClick = { PermissionChecker.openUsageAccessSettings(context) }
                ) {
                    Text(
                        text = stringResource(R.string.apps_usage_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
            } else if (!state.overlayPermissionGranted) {
                Spacer(Modifier.height(10.dp))
                PremiumCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    borderColor = colors.warning.copy(alpha = 0.55f),
                    backgroundColor = colors.warningBg,
                    contentPadding = PaddingValues(12.dp),
                    onClick = { PermissionChecker.openOverlaySettings(context) }
                ) {
                    Text(
                        text = stringResource(R.string.focus_need_overlay),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
            } else {
                Spacer(Modifier.height(10.dp))
                PremiumCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    borderColor = colors.success.copy(alpha = 0.45f),
                    backgroundColor = colors.successBg,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.banking_safe_badge_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.success
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            OrangeGradientButton(
                text = "${stringResource(R.string.focus_start_button)} (${state.selectedDurationMinutes}m)",
                onClick = { viewModel.startSession() },
                icon = AppIcons.Play,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (state.showAppPicker) {
        AllowedAppPickerSheet(
            viewModel = viewModel,
            onDismiss = { viewModel.setShowAppPicker(false) }
        )
    }
}

@Composable
private fun AllowedAppPickerSheet(
    viewModel: FocusModeViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = StudyTheme.colors
    var query by remember { mutableStateOf("") }
    val apps = remember(state.installedApps, query) {
        state.installedApps.filter {
            !it.isEssential && (query.isBlank() || it.appName.contains(query, ignoreCase = true))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.secondaryBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.focus_select_allowed),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "${state.selectedAllowedPackages.size}/4",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.orangeBright
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.apps_search_hint), color = colors.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(apps, key = { it.packageName }) { app ->
                    val selected = app.packageName in state.selectedAllowedPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) colors.orangeGlowTint else colors.card)
                            .border(
                                1.dp,
                                if (selected) colors.orangePrimary else colors.cardBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { viewModel.toggleAllowedPackage(app.packageName) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(app.packageName, app.appName, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = null,
                                tint = colors.orangePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            OrangeGradientButton(
                text = stringResource(R.string.done),
                onClick = onDismiss,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
