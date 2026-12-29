package com.aura.music.ui.equalizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.aura.music.core.media.AudioEffectsManager
import com.aura.music.core.model.EqPreset
import com.aura.music.core.model.EqualizerCapabilities
import com.aura.music.core.model.EqualizerState
import com.aura.music.core.model.FormatUtils
import com.aura.music.core.theme.AuraTheme

@Composable
fun EqualizerScreen(
    state: EqualizerState,
    capabilities: EqualizerCapabilities,
    onBack: () -> Unit,
    onUpdateState: (EqualizerState) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onReset: () -> Unit
) {
    val colors = AuraTheme.colors
    var showPresets by remember { mutableStateOf(false) }

    val displayBands = remember(state.bandLevelsMb, capabilities.bandCount) {
        AudioEffectsManager.interpolateLevels(state.bandLevelsMb, capabilities.bandCount.coerceAtLeast(5))
    }
    val displayFreqs = remember(capabilities.centerFreqsHz, displayBands.size) {
        if (capabilities.centerFreqsHz.size == displayBands.size) capabilities.centerFreqsHz
        else listOf(60, 230, 910, 3600, 14000)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Header matching reference image
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary)
            }
            Text(
                "Equalizer",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = state.enabled,
                onCheckedChange = { onUpdateState(state.copy(enabled = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accentPrimary,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.elevatedSurface
                )
            )
        }

        // Accurate device capability notice
        val capText = buildString {
            append(if (state.useTenBandIfSupported && capabilities.tenBandSupported) "10-Band Mode" else "${capabilities.bandCount}-Band Hardware EQ")
            if (!capabilities.equalizerSupported) append(" • Start playback to bind device audio effects")
            if (capabilities.tenBandSupported) append(" • 10-band available")
        }
        Text(
            text = capText,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Preset dropdown pill matching reference image
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPresets = true },
                shape = RoundedCornerShape(14.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        state.preset.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Icon(Icons.Rounded.KeyboardArrowDown, "Presets", tint = colors.textSecondary)
                }
            }
            DropdownMenu(
                expanded = showPresets,
                onDismissRequest = { showPresets = false },
                containerColor = colors.elevatedSurface
            ) {
                EqPreset.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                preset.displayName,
                                color = if (preset == state.preset) colors.accentPrimary else colors.textPrimary,
                                fontWeight = if (preset == state.preset) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelectPreset(preset)
                            showPresets = false
                        }
                    )
                }
            }
        }

        if (capabilities.tenBandSupported) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Use 10-Band Equalizer", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Switch(
                    checked = state.useTenBandIfSupported,
                    onCheckedChange = { use10 ->
                        val nextCount = if (use10) 10 else 5
                        val interpolated = AudioEffectsManager.interpolateLevels(state.bandLevelsMb, nextCount)
                        onUpdateState(state.copy(useTenBandIfSupported = use10, bandLevelsMb = interpolated))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accentPrimary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Vertical EQ Sliders matching reference image
        val contentAlpha = if (state.enabled) 1f else 0.45f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(contentAlpha)
                .height(210.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            displayBands.forEachIndexed { idx, mbLevel ->
                val min = capabilities.minLevelMb.toFloat()
                val max = capabilities.maxLevelMb.toFloat().coerceAtLeast(min + 100f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${if (mbLevel > 0) "+" else ""}${mbLevel / 100}dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Slider(
                            value = mbLevel.toFloat().coerceIn(min, max),
                            onValueChange = { newVal ->
                                val nextBands = displayBands.toMutableList()
                                nextBands[idx] = newVal.toInt()
                                onUpdateState(state.copy(preset = EqPreset.CUSTOM, bandLevelsMb = nextBands))
                            },
                            valueRange = min..max,
                            enabled = state.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accentPrimary,
                                activeTrackColor = colors.accentPrimary,
                                inactiveTrackColor = colors.elevatedSurface
                            ),
                            modifier = Modifier
                                .graphicsLayer { rotationZ = -90f }
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(
                                        Constraints(
                                            minWidth = constraints.minHeight,
                                            maxWidth = constraints.maxHeight,
                                            minHeight = constraints.minWidth,
                                            maxHeight = constraints.maxWidth
                                        )
                                    )
                                    layout(placeable.height, placeable.width) {
                                        placeable.place(
                                            x = -(placeable.width - placeable.height) / 2,
                                            y = (placeable.width - placeable.height) / 2
                                        )
                                    }
                                }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FormatUtils.formatHz(displayFreqs.getOrElse(idx) { 1000 }),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Bass Boost & Virtualizer controls
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EffectToggleSlider(
                    title = "Bass Boost",
                    supported = capabilities.bassBoostSupported || !capabilities.equalizerSupported,
                    enabled = state.enabled && state.bassBoostEnabled,
                    masterEnabled = state.enabled,
                    strength = state.bassBoostStrength,
                    onToggle = { onUpdateState(state.copy(bassBoostEnabled = it)) },
                    onStrengthChange = { onUpdateState(state.copy(bassBoostStrength = it)) }
                )
                EffectToggleSlider(
                    title = "Virtualizer",
                    supported = capabilities.virtualizerSupported || !capabilities.equalizerSupported,
                    enabled = state.enabled && state.virtualizerEnabled,
                    masterEnabled = state.enabled,
                    strength = state.virtualizerStrength,
                    onToggle = { onUpdateState(state.copy(virtualizerEnabled = it)) },
                    onStrengthChange = { onUpdateState(state.copy(virtualizerStrength = it)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Accent frequency response curve reflecting live EQ band levels
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            val w = size.width
            val h = size.height
            val midY = h * 0.55f
            val points = displayBands.mapIndexed { idx, mb ->
                val x = if (displayBands.size > 1) w * idx / (displayBands.size - 1f) else w / 2f
                val norm = (mb.toFloat() / 1500f).coerceIn(-1f, 1f)
                val y = midY - norm * (h * 0.36f)
                androidx.compose.ui.geometry.Offset(x, y)
            }
            if (points.size >= 2) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            colors.accentPrimary.copy(alpha = if (state.enabled) 0.30f else 0.08f),
                            colors.screenBackground.copy(alpha = 0f)
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    color = colors.accentPrimary.copy(alpha = if (state.enabled) 1f else 0.35f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Outlined Reset button matching reference image
        OutlinedButton(
            onClick = onReset,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(180.dp)
                .height(48.dp),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Icon(Icons.Rounded.Refresh, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reset", color = colors.textPrimary)
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun EffectToggleSlider(
    title: String,
    supported: Boolean,
    enabled: Boolean,
    masterEnabled: Boolean,
    strength: Int,
    onToggle: (Boolean) -> Unit,
    onStrengthChange: (Int) -> Unit
) {
    val colors = AuraTheme.colors
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                if (!supported) {
                    Text("Not reported as supported on this hardware", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                enabled = masterEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accentPrimary,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.elevatedSurface
                )
            )
        }
        if (enabled) {
            Slider(
                value = strength.toFloat(),
                onValueChange = { onStrengthChange(it.toInt()) },
                valueRange = 0f..1000f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accentPrimary,
                    activeTrackColor = colors.accentPrimary,
                    inactiveTrackColor = colors.elevatedSurface
                )
            )
        }
    }
}
