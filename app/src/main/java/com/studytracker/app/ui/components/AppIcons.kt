package com.studytracker.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight custom minimalist line & filled icons matching the Study Tracker aesthetic.
 * Eliminates the multi-megabyte material-icons-extended dependency.
 */
object AppIcons {

    private fun lineIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    val GraduationCap: ImageVector by lazy {
        lineIcon("GraduationCap") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3f)
                lineTo(1.5f, 8.2f)
                lineTo(12f, 13.4f)
                lineTo(22.5f, 8.2f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(5.5f, 11.4f)
                lineTo(5.5f, 16f)
                curveTo(5.5f, 18.2f, 8.4f, 19.8f, 12f, 19.8f)
                curveTo(15.6f, 19.8f, 18.5f, 18.2f, 18.5f, 16f)
                lineTo(18.5f, 11.4f)
                lineTo(12f, 14.6f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(21f, 9f)
                lineTo(21f, 15.5f)
            }
        }
    }

    val Home: ImageVector by lazy {
        lineIcon("Home") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 10.5f)
                lineTo(12f, 3f)
                lineTo(21f, 10.5f)
                moveTo(5.5f, 9.5f)
                lineTo(5.5f, 20f)
                lineTo(18.5f, 20f)
                lineTo(18.5f, 9.5f)
                moveTo(9.5f, 20f)
                lineTo(9.5f, 14f)
                lineTo(14.5f, 14f)
                lineTo(14.5f, 20f)
            }
        }
    }

    val AppsGrid: ImageVector by lazy {
        lineIcon("AppsGrid") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
                moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
                moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
            }
        }
    }

    val BarChart: ImageVector by lazy {
        lineIcon("BarChart") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 20f); lineTo(20f, 20f)
                moveTo(7f, 20f); lineTo(7f, 12f)
                moveTo(12f, 20f); lineTo(12f, 6f)
                moveTo(17f, 20f); lineTo(17f, 10f)
            }
        }
    }

    val SettingsGear: ImageVector by lazy {
        lineIcon("SettingsGear") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 8.8f)
                arcTo(3.2f, 3.2f, 0f, true, true, 11.99f, 8.8f)
                moveTo(19.4f, 15f)
                lineTo(20.9f, 16.2f)
                lineTo(19.2f, 19.1f)
                lineTo(17.3f, 18.4f)
                curveTo(16.6f, 18.9f, 15.8f, 19.4f, 15f, 19.7f)
                lineTo(14.6f, 21.7f)
                lineTo(11.4f, 21.7f)
                lineTo(11f, 19.7f)
                curveTo(10.2f, 19.4f, 9.4f, 18.9f, 8.7f, 18.4f)
                lineTo(6.8f, 19.1f)
                lineTo(5.1f, 16.2f)
                lineTo(6.6f, 15f)
                curveTo(6.5f, 14.1f, 6.5f, 13.1f, 6.6f, 12.2f)
                lineTo(5.1f, 11f)
                lineTo(6.8f, 8.1f)
                lineTo(8.7f, 8.8f)
                curveTo(9.4f, 8.3f, 10.2f, 7.8f, 11f, 7.5f)
                lineTo(11.4f, 5.5f)
                lineTo(14.6f, 5.5f)
                lineTo(15f, 7.5f)
                curveTo(15.8f, 7.8f, 16.6f, 8.3f, 17.3f, 8.8f)
                lineTo(19.2f, 8.1f)
                lineTo(20.9f, 11f)
                lineTo(19.4f, 12.2f)
                curveTo(19.5f, 13.1f, 19.5f, 14.1f, 19.4f, 15f)
                close()
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        lineIcon("ArrowBack") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 12f); lineTo(5f, 12f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        lineIcon("ChevronRight") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val Search: ImageVector by lazy {
        lineIcon("Search") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(11f, 4f)
                arcTo(7f, 7f, 0f, true, true, 10.99f, 4f)
                moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        lineIcon("Refresh") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 12f)
                arcTo(8f, 8f, 0f, true, true, 17.6f, 6.3f)
                moveTo(20f, 4f); lineTo(20f, 8.5f); lineTo(15.5f, 8.5f)
            }
        }
    }

    val Play: ImageVector by lazy {
        lineIcon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        lineIcon("Pause") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 5f); lineTo(10.5f, 5f); lineTo(10.5f, 19f); lineTo(7f, 19f); close()
                moveTo(13.5f, 5f); lineTo(17f, 5f); lineTo(17f, 19f); lineTo(13.5f, 19f); close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        lineIcon("Stop") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(6f, 18f); close()
            }
        }
    }

    val Plus: ImageVector by lazy {
        lineIcon("Plus") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val Check: ImageVector by lazy {
        lineIcon("Check") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f); lineTo(9.8f, 17.2f); lineTo(19f, 7f)
            }
        }
    }

    val Close: ImageVector by lazy {
        lineIcon("Close") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val ShieldLock: ImageVector by lazy {
        lineIcon("ShieldLock") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2.2f)
                lineTo(4.2f, 5.5f)
                lineTo(4.2f, 11.4f)
                curveTo(4.2f, 16.5f, 7.6f, 20.8f, 12f, 22f)
                curveTo(16.4f, 20.8f, 19.8f, 16.5f, 19.8f, 11.4f)
                lineTo(19.8f, 5.5f)
                close()
                // Inner keyhole cutout
                moveTo(9.5f, 11.5f)
                lineTo(9.5f, 15.5f)
                lineTo(14.5f, 15.5f)
                lineTo(14.5f, 11.5f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f
            ) {
                moveTo(10.3f, 11.5f)
                lineTo(10.3f, 10f)
                arcTo(1.7f, 1.7f, 0f, true, true, 13.7f, 10f)
                lineTo(13.7f, 11.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        lineIcon("Lock") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 11f); lineTo(18f, 11f); lineTo(18f, 20f); lineTo(6f, 20f); close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(8.5f, 11f)
                lineTo(8.5f, 8f)
                arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 8f)
                lineTo(15.5f, 11f)
            }
        }
    }

    val Flame: ImageVector by lazy {
        lineIcon("Flame") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12.8f, 2.5f)
                curveTo(13.1f, 5.8f, 10f, 7.6f, 10f, 10.6f)
                curveTo(10f, 11.8f, 10.9f, 12.6f, 11.9f, 12.6f)
                curveTo(13.1f, 12.6f, 13.8f, 11.5f, 13.9f, 10.3f)
                curveTo(16.1f, 11.7f, 17.5f, 14.1f, 17.5f, 16.4f)
                curveTo(17.5f, 19.6f, 15f, 22f, 12f, 22f)
                curveTo(8.8f, 22f, 6.5f, 19.5f, 6.5f, 16.3f)
                curveTo(6.5f, 12.1f, 9.8f, 8.7f, 10.2f, 4.9f)
                close()
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        lineIcon("BookOpen") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2.5f, 5.5f)
                curveTo(5.5f, 4.5f, 9f, 5f, 12f, 7f)
                curveTo(15f, 5f, 18.5f, 4.5f, 21.5f, 5.5f)
                lineTo(21.5f, 18.5f)
                curveTo(18.5f, 17.5f, 15f, 18f, 12f, 20f)
                curveTo(9f, 18f, 5.5f, 17.5f, 2.5f, 18.5f)
                close()
                moveTo(12f, 7f); lineTo(12f, 20f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        lineIcon("Clock") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(12f, 7.5f); lineTo(12f, 12.2f); lineTo(15.2f, 14.2f)
            }
        }
    }

    val Stopwatch: ImageVector by lazy {
        lineIcon("Stopwatch") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(9.5f, 2.5f); lineTo(14.5f, 2.5f)
                moveTo(12f, 2.5f); lineTo(12f, 5.5f)
                moveTo(12f, 5.5f)
                arcTo(7.5f, 7.5f, 0f, true, true, 11.99f, 5.5f)
                moveTo(12f, 9.5f); lineTo(12f, 13f); lineTo(14.8f, 14.8f)
            }
        }
    }

    val TimerRing: ImageVector by lazy {
        lineIcon("TimerRing") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, true, true, 11.99f, 4f)
                moveTo(12f, 8f); lineTo(12f, 12f); lineTo(9f, 14f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        lineIcon("Bell") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 16f)
                lineTo(6f, 11f)
                arcTo(6f, 6f, 0f, true, true, 18f, 11f)
                lineTo(18f, 16f)
                lineTo(20f, 18f)
                lineTo(4f, 18f)
                close()
                moveTo(10f, 18f)
                arcTo(2f, 2f, 0f, false, false, 14f, 18f)
            }
        }
    }

    val Info: ImageVector by lazy {
        lineIcon("Info") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(12f, 11f); lineTo(12f, 16f)
                moveTo(12f, 7.8f); lineTo(12f, 8f)
            }
        }
    }

    val Trophy: ImageVector by lazy {
        lineIcon("Trophy") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 4f); lineTo(17f, 4f); lineTo(17f, 10f)
                curveTo(17f, 13f, 14.8f, 15.2f, 12f, 15.2f)
                curveTo(9.2f, 15.2f, 7f, 13f, 7f, 10f)
                close()
                moveTo(11f, 15f); lineTo(13f, 15f); lineTo(13f, 18f); lineTo(16f, 18f)
                lineTo(16f, 20f); lineTo(8f, 20f); lineTo(8f, 18f); lineTo(11f, 18f); close()
            }
        }
    }

    val Database: ImageVector by lazy {
        lineIcon("Database") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4.5f, 6.5f)
                curveTo(4.5f, 4.8f, 7.8f, 3.5f, 12f, 3.5f)
                curveTo(16.2f, 3.5f, 19.5f, 4.8f, 19.5f, 6.5f)
                curveTo(19.5f, 8.2f, 16.2f, 9.5f, 12f, 9.5f)
                curveTo(7.8f, 9.5f, 4.5f, 8.2f, 4.5f, 6.5f)
                moveTo(4.5f, 6.5f); lineTo(4.5f, 17.5f)
                curveTo(4.5f, 19.2f, 7.8f, 20.5f, 12f, 20.5f)
                curveTo(16.2f, 20.5f, 19.5f, 19.2f, 19.5f, 17.5f)
                lineTo(19.5f, 6.5f)
                moveTo(4.5f, 12f)
                curveTo(4.5f, 13.7f, 7.8f, 15f, 12f, 15f)
                curveTo(16.2f, 15f, 19.5f, 13.7f, 19.5f, 12f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        lineIcon("Edit") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 20f); lineTo(8f, 19f); lineTo(19f, 8f); lineTo(16f, 5f); lineTo(5f, 16f); close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        lineIcon("Trash") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
                moveTo(6.5f, 7f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 7f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        lineIcon("Phone") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.2f, 4f); lineTo(9.4f, 4f); lineTo(10.8f, 8f); lineTo(8.6f, 9.6f)
                curveTo(9.8f, 12.2f, 11.8f, 14.2f, 14.4f, 15.4f)
                lineTo(16f, 13.2f); lineTo(20f, 14.6f); lineTo(20f, 17.8f)
                curveTo(20f, 19.1f, 18.9f, 20f, 17.6f, 20f)
                curveTo(10.2f, 19.7f, 4.3f, 13.8f, 4f, 6.4f)
                curveTo(4f, 5.1f, 4.9f, 4f, 6.2f, 4f)
                close()
            }
        }
    }

    val TrendUp: ImageVector by lazy {
        lineIcon("TrendUp") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 17f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(21f, 7f)
                moveTo(15f, 7f); lineTo(21f, 7f); lineTo(21f, 13f)
            }
        }
    }
}
