package com.studytracker.app.ui.screens.apps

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.studytracker.app.R
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.domain.model.AppCategory
import com.studytracker.app.domain.model.AppUsageInfo
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIconImage
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.EmptyStateView
import com.studytracker.app.ui.components.OrangeLinearProgressBar
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.StatusBadge
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters

@Composable
fun AppControlScreen(
    viewModel: AppControlViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val colors = StudyTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var searchExpanded by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndUsage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.20f)

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.apps_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) viewModel.onSearchChange("")
                }) {
                    Icon(
                        imageVector = if (searchExpanded) AppIcons.Close else AppIcons.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (searchExpanded) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchChange,
                    placeholder = { Text(stringResource(R.string.apps_search_hint), color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.orangePrimary,
                        unfocusedBorderColor = colors.cardBorder,
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 10.dp)
                )
            }

            // Category Filter Chips (All Apps, Social, Entertainment, Games, Education, Productivity, Other)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill(
                    label = stringResource(R.string.cat_all),
                    selected = state.selectedCategory == null,
                    onClick = { viewModel.onCategorySelected(null) }
                )
                AppCategory.entries.forEach { cat ->
                    FilterChipPill(
                        label = categoryLabel(cat),
                        selected = state.selectedCategory == cat,
                        onClick = { viewModel.onCategorySelected(cat) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Permission recovery banners if needed
            if (!state.permissionStatus.usageAccessGranted) {
                InlineActionBanner(
                    text = stringResource(R.string.apps_usage_banner),
                    actionText = stringResource(R.string.home_grant_access),
                    onClick = { PermissionChecker.openUsageAccessSettings(context) },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )
            } else if (!state.permissionStatus.overlayPermissionGranted) {
                InlineActionBanner(
                    text = stringResource(R.string.apps_overlay_banner),
                    actionText = stringResource(R.string.home_grant_access),
                    onClick = { PermissionChecker.openOverlaySettings(context) },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )
            }

            if (state.filteredApps.isEmpty()) {
                EmptyStateView(
                    icon = AppIcons.AppsGrid,
                    title = stringResource(R.string.apps_empty_filter),
                    description = stringResource(R.string.apps_add_limit_desc),
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.filteredApps, key = { it.packageName }) { app ->
                        AppControlRowCard(
                            app = app,
                            onClick = { viewModel.openEditor(app) }
                        )
                    }

                    // Bottom "+ Add App Limit" card matching reference mockup
                    item(key = "add_limit_cta") {
                        PremiumCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 16.dp),
                            borderColor = colors.orangePrimary.copy(alpha = 0.45f),
                            onClick = { viewModel.openAppPicker() },
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "+ ${stringResource(R.string.apps_add_limit)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.orangeBright
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.apps_add_limit_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.editingApp?.let { app ->
        AppRuleBottomSheet(
            app = app,
            onDismiss = { viewModel.closeEditor() },
            onSave = { cat, lim, mode, w80, w90 ->
                viewModel.saveRule(app, cat, lim, mode, w80, w90)
            },
            onRemoveLimit = { viewModel.removeLimit(app) }
        )
    }

    if (state.showAppPickerSheet) {
        QuickAppPickerSheet(
            apps = state.apps.filter { !it.isEssential },
            onDismiss = { viewModel.closeAppPicker() },
            onPick = { viewModel.openEditor(it) }
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = StudyTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) colors.orangePrimary else colors.card)
            .border(
                1.dp,
                if (selected) colors.orangePrimary else colors.cardBorder,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color(0xFF150A02) else colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun InlineActionBanner(
    text: String,
    actionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StudyTheme.colors
    PremiumCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = colors.warning.copy(alpha = 0.5f),
        backgroundColor = colors.warningBg,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AppIcons.Info,
                contentDescription = null,
                tint = colors.warning,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.orangeBright
            )
        }
    }
}

@Composable
private fun AppControlRowCard(
    app: AppUsageInfo,
    onClick: () -> Unit
) {
    val colors = StudyTheme.colors
    val limitMin = app.dailyLimitMinutes
    val hasLimit = limitMin != null && limitMin > 0
    val progress = if (hasLimit && limitMin != null) {
        (app.usageMillis.toFloat() / (limitMin * 60_000f)).coerceIn(0f, 1f)
    } else 0f

    PremiumCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = app.packageName,
                fallbackLabel = app.appName,
                size = 44.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    if (limitMin != null && limitMin > 0) {
                        StatusBadge(
                            text = stringResource(R.string.apps_limit_badge_format, limitMin),
                            textColor = if (app.isLimitReached) colors.danger else colors.textPrimary,
                            backgroundColor = if (app.isLimitReached) colors.dangerBg else colors.cardElevated
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.apps_no_limit),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.apps_today_usage_format,
                            TimeFormatters.formatDurationCompact(app.usageMillis)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasLimit) {
                        Spacer(Modifier.width(8.dp))
                        val modeLabel = if (app.restrictionMode == RestrictionMode.STRICT) {
                            stringResource(R.string.apps_blocked_badge)
                        } else {
                            stringResource(R.string.apps_warning_badge)
                        }
                        Text(
                            text = "${stringResource(R.string.apps_remaining_format, TimeFormatters.formatDurationCompact(app.remainingMillis ?: 0L))} • $modeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (app.isLimitReached) colors.danger else colors.orangeBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                if (hasLimit) {
                    Spacer(Modifier.height(6.dp))
                    OrangeLinearProgressBar(
                        progress = progress,
                        height = 6.dp,
                        highlightDanger = true
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAppPickerSheet(
    apps: List<AppUsageInfo>,
    onDismiss: () -> Unit,
    onPick: (AppUsageInfo) -> Unit
) {
    val colors = StudyTheme.colors
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        apps.filter { query.isBlank() || it.appName.contains(query, ignoreCase = true) }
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
            Text(
                text = stringResource(R.string.apps_add_limit),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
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
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .clickable { onPick(app) }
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
                        Text(
                            text = TimeFormatters.formatDurationCompact(app.usageMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
