package com.studytracker.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytracker.app.StudyTrackerApp
import com.studytracker.app.ui.theme.StudyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Subtle warm orange ambient wave glow backdrop matching the Study Tracker luxury AMOLED aesthetic.
 * Uses pure Canvas gradients (zero expensive RenderEffect blur).
 */
@Composable
fun AmbientWaveBackdrop(
    modifier: Modifier = Modifier,
    topGlowAlpha: Float = 0.24f,
    showBottomWave: Boolean = false
) {
    val colors = StudyTheme.colors
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = colors.background)
        if (!colors.isDark) return@Canvas

        val w = size.width
        val h = size.height

        // Subtle top-right amber/orange ambient glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.orangePrimary.copy(alpha = topGlowAlpha),
                    Color(0xFF4F2408).copy(alpha = topGlowAlpha * 0.6f),
                    Color.Transparent
                ),
                center = Offset(w * 0.88f, h * 0.08f),
                radius = w * 0.78f
            ),
            center = Offset(w * 0.88f, h * 0.08f),
            radius = w * 0.78f
        )

        // Flowing translucent wave ribbon near top
        val topWave = Path().apply {
            moveTo(0f, h * 0.14f)
            cubicTo(w * 0.28f, h * 0.06f, w * 0.56f, h * 0.22f, w, h * 0.10f)
            lineTo(w, h * 0.18f)
            cubicTo(w * 0.58f, h * 0.28f, w * 0.26f, h * 0.12f, 0f, h * 0.21f)
            close()
        }
        drawPath(
            path = topWave,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    colors.orangePrimary.copy(alpha = topGlowAlpha * 0.55f),
                    colors.amberSoft.copy(alpha = topGlowAlpha * 0.35f)
                )
            )
        )

        if (showBottomWave) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.orangePrimary.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.2f, h * 0.92f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.2f, h * 0.92f),
                radius = w * 0.85f
            )
            val bottomWave = Path().apply {
                moveTo(0f, h * 0.86f)
                cubicTo(w * 0.35f, h * 0.78f, w * 0.65f, h * 0.96f, w, h * 0.82f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = bottomWave,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.orangePrimary.copy(alpha = 0.18f),
                        Color(0xFF3A1A06).copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    startY = h * 0.78f,
                    endY = h
                )
            )
        }
    }
}

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = StudyTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val bg = backgroundColor ?: colors.card
    val border = borderColor ?: colors.cardBorder.copy(alpha = if (colors.isDark) 0.75f else 0.9f)

    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (colors.isDark) 0.dp else 2.dp
    ) {
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun OrangeGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 54.dp
) {
    val colors = StudyTheme.colors
    val shape = RoundedCornerShape(height / 2)
    val brush = if (enabled) {
        Brush.horizontalGradient(
            listOf(colors.orangePrimary, colors.orangeBright, colors.amberSoft)
        )
    } else {
        Brush.horizontalGradient(
            listOf(colors.trackBackground, colors.trackBackground)
        )
    }
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color(0xFF150A02) else colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) Color(0xFF150A02) else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OrangeLinearProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp,
    trackColor: Color? = null,
    highlightDanger: Boolean = false
) {
    val colors = StudyTheme.colors
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 350),
        label = "linearProgress"
    )
    val brush = when {
        highlightDanger && clamped >= 1f ->
            Brush.horizontalGradient(listOf(colors.danger, Color(0xFFFF8C7A)))
        else ->
            Brush.horizontalGradient(listOf(colors.orangeDeep, colors.orangePrimary, colors.amberSoft))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(trackColor ?: colors.trackBackground)
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(RoundedCornerShape(height / 2))
                    .background(brush)
            )
        }
    }
}

@Composable
fun CircularProgressRing(
    progress: Float,
    size: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    trackColor: Color? = null,
    gradientColors: List<Color>? = null,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val colors = StudyTheme.colors
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 400),
        label = "ringProgress"
    )
    val arcColors = gradientColors ?: listOf(colors.orangePrimary, colors.orangeBright, colors.amberSoft)
    val bgTrack = trackColor ?: colors.trackBackground

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = bgTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.002f) {
                drawArc(
                    brush = Brush.sweepGradient(colors = arcColors + arcColors.first()),
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

@Composable
fun OrangeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0
) {
    val colors = StudyTheme.colors
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = colors.amberSoft,
            activeTrackColor = colors.orangePrimary,
            inactiveTrackColor = colors.trackBackground,
            activeTickColor = colors.orangeBright,
            inactiveTickColor = colors.cardBorder
        )
    )
}

@Composable
fun SegmentedPillTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StudyTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.secondaryBackground)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(24.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { idx, title ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(listOf(colors.orangePrimary, colors.orangeBright))
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) Color(0xFF150A02) else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    fallbackLabel: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = StudyTheme.colors
    var bitmap by remember(packageName) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(packageName) {
        val app = context.applicationContext as? StudyTrackerApp ?: return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            app.container.installedApps.getAppIconBitmap(packageName, 96)
        }
    }

    val shape = RoundedCornerShape(size * 0.26f)
    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap.asImageBitmap(),
            contentDescription = fallbackLabel,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(colors.cardElevated)
                .border(1.dp, colors.cardBorder, shape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackLabel.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.orangeBright
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = StudyTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.orangeGlowTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.orangePrimary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            OrangeGradientButton(
                text = actionText,
                onClick = onAction,
                height = 44.dp,
                modifier = Modifier.width(190.dp)
            )
        }
    }
}

@Composable
fun ShieldLockGlowEmblem(
    icon: ImageVector = AppIcons.ShieldLock,
    size: Dp = 110.dp,
    modifier: Modifier = Modifier
) {
    val colors = StudyTheme.colors
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.orangePrimary.copy(alpha = 0.30f), Color.Transparent),
                    center = center,
                    radius = r
                ),
                radius = r,
                center = center
            )
            drawCircle(
                color = colors.orangePrimary.copy(alpha = 0.25f),
                radius = r * 0.78f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = colors.orangeBright.copy(alpha = 0.45f),
                radius = r * 0.56f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(colors.orangePrimary, colors.orangeDeep)
                ),
                radius = r * 0.42f,
                center = center
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF150A02),
            modifier = Modifier.size(size * 0.30f)
        )
    }
}
