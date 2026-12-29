package com.studytracker.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytracker.app.domain.model.DayChartPoint
import com.studytracker.app.ui.theme.StudyTheme
import kotlin.math.ceil

/**
 * Rounded vertical orange gradient bar chart with Y-axis ticks and readable labels.
 */
@Composable
fun OrangeBarChart(
    points: List<DayChartPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 175.dp,
    barColors: List<Color>? = null,
    unitSuffix: String = "h"
) {
    val colors = StudyTheme.colors
    if (points.isEmpty()) return

    val maxValMinutes = points.maxOfOrNull { it.valueMinutes }?.coerceAtLeast(60) ?: 60
    val topAxisHours = ceil(maxValMinutes / 60.0).toInt().coerceAtLeast(2)
    val maxScaleMinutes = topAxisHours * 60f
    val gradient = barColors ?: listOf(colors.amberSoft, colors.orangePrimary, colors.orangeDeep)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            verticalAlignment = Alignment.Bottom
        ) {
            // Y-axis ticks
            Column(
                modifier = Modifier
                    .height(height)
                    .width(28.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "${topAxisHours}$unitSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Text(
                    text = "${topAxisHours / 2}$unitSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Text(
                    text = "0$unitSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
            Spacer(Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
            ) {
                val count = points.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * if (count <= 7) 0.48f else 0.62f).coerceIn(4.dp.toPx(), 24.dp.toPx())

                // Subtle horizontal guide lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(
                        color = colors.cardBorder.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.valueMinutes.toFloat() / maxScaleMinutes).coerceIn(0f, 1f)
                    val barH = if (pt.valueMinutes > 0) maxOf(6.dp.toPx(), ratio * size.height) else 3.dp.toPx()
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barH
                    val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

                    if (pt.valueMinutes > 0) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = gradient,
                                startY = top,
                                endY = size.height
                            ),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = radius
                        )
                    } else {
                        drawRoundRect(
                            color = colors.trackBackground,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = radius
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-axis labels (thin out automatically for 30-day charts so labels never collide)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .let { it },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(36.dp))
            val step = when {
                points.size <= 7 -> 1
                points.size <= 15 -> 2
                else -> 5
            }
            points.forEachIndexed { idx, pt ->
                val show = idx % step == 0 || idx == points.lastIndex
                Text(
                    text = if (show) pt.label else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

data class DonutSegment(
    val label: String,
    val value: Float,
    val color: Color
)

@Composable
fun DonutComparisonChart(
    segments: List<DonutSegment>,
    centerText: String,
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
    strokeWidth: Dp = 14.dp
) {
    val colors = StudyTheme.colors
    val total = segments.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = colors.trackBackground,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )

            var startAngle = -90f
            segments.forEach { seg ->
                val sweep = (seg.value / total) * 360f
                if (sweep > 0.5f) {
                    drawArc(
                        color = seg.color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }
        Text(
            text = centerText,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary
        )
    }
}
