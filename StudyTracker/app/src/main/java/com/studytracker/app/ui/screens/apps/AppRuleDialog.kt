package com.studytracker.app.ui.screens.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studytracker.app.R
import com.studytracker.app.domain.model.AppCategory
import com.studytracker.app.domain.model.AppUsageInfo
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.ui.components.AppIconImage
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.OrangeSlider
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRuleBottomSheet(
    app: AppUsageInfo,
    onDismiss: () -> Unit,
    onSave: (category: AppCategory, limitMinutes: Int?, mode: RestrictionMode, warn80: Boolean, warn90: Boolean) -> Unit,
    onRemoveLimit: () -> Unit
) {
    val colors = StudyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val limitEnabled = true
    var limitMinutes by remember(app) { mutableIntStateOf((app.dailyLimitMinutes ?: 30).coerceIn(5, 240)) }
    var mode by remember(app) { mutableStateOf(app.restrictionMode) }
    var category by remember(app) { mutableStateOf(app.category) }
    var warn80 by remember(app) { mutableStateOf(app.warnAt80) }
    var warn90 by remember(app) { mutableStateOf(app.warnAt90) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.secondaryBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconImage(app.packageName, app.appName, size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = stringResource(
                            R.string.apps_today_usage_format,
                            TimeFormatters.formatDurationCompact(app.usageMillis)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            if (app.isEssential) {
                Text(
                    text = stringResource(R.string.focus_max_four_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warning
                )
            }

            // Daily Limit Slider + Quick presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.rule_daily_limit),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.rule_minutes_format, limitMinutes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.orangeBright,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                OrangeSlider(
                    value = limitMinutes.toFloat(),
                    onValueChange = { limitMinutes = (it / 5f).roundToInt() * 5 },
                    valueRange = 5f..240f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 60, 120).forEach { preset ->
                        val selected = limitMinutes == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.orangeGlowTint else colors.card)
                                .border(
                                    1.dp,
                                    if (selected) colors.orangePrimary else colors.cardBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { limitMinutes = preset }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${preset}m",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.orangeBright else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Restriction Mode Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.rule_mode),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeChoiceCard(
                        title = stringResource(R.string.rule_mode_warning),
                        desc = stringResource(R.string.rule_mode_warning_desc),
                        selected = mode == RestrictionMode.WARNING_ONLY,
                        onClick = { mode = RestrictionMode.WARNING_ONLY },
                        modifier = Modifier.weight(1f)
                    )
                    ModeChoiceCard(
                        title = stringResource(R.string.rule_mode_strict),
                        desc = stringResource(R.string.rule_mode_strict_desc),
                        selected = mode == RestrictionMode.STRICT,
                        enabled = !app.isEssential,
                        onClick = { if (!app.isEssential) mode = RestrictionMode.STRICT },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Alert Toggles
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.rule_warn_80), color = colors.textPrimary)
                    Switch(
                        checked = warn80,
                        onCheckedChange = { warn80 = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.orangePrimary)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.rule_warn_90), color = colors.textPrimary)
                    Switch(
                        checked = warn90,
                        onCheckedChange = { warn90 = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.orangePrimary)
                    )
                }
            }

            // Manual Category Override
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.rule_category),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppCategory.entries.forEach { cat ->
                        val selected = category == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) colors.orangePrimary else colors.card)
                                .border(
                                    1.dp,
                                    if (selected) colors.orangePrimary else colors.cardBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = categoryLabel(cat),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color(0xFF150A02) else colors.textSecondary
                            )
                        }
                    }
                }
            }

            OrangeGradientButton(
                text = stringResource(R.string.rule_save),
                onClick = {
                    onSave(
                        category,
                        if (limitEnabled) limitMinutes else null,
                        if (app.isEssential) RestrictionMode.WARNING_ONLY else mode,
                        warn80,
                        warn90
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (app.dailyLimitMinutes != null) {
                    TextButton(onClick = onRemoveLimit) {
                        Text(
                            text = stringResource(R.string.rule_remove),
                            color = colors.danger
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.rule_cancel),
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeChoiceCard(
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = StudyTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.orangeGlowTint else colors.card)
            .border(
                width = 1.dp,
                color = if (selected) colors.orangePrimary else colors.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (!enabled) colors.textMuted else if (selected) colors.amberSoft else colors.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

@Composable
fun categoryLabel(category: AppCategory): String = when (category) {
    AppCategory.SOCIAL -> stringResource(R.string.cat_social)
    AppCategory.ENTERTAINMENT -> stringResource(R.string.cat_entertainment)
    AppCategory.GAMES -> stringResource(R.string.cat_games)
    AppCategory.EDUCATION -> stringResource(R.string.cat_education)
    AppCategory.PRODUCTIVITY -> stringResource(R.string.cat_productivity)
    AppCategory.OTHER -> stringResource(R.string.cat_other)
}
