package com.deeptanil.textgrabber.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {

    val Copy: ImageVector by lazy {
        icon("Copy") {
            // Back sheet
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16f, 4f)
                horizontalLineTo(8f)
                curveTo(6.9f, 4f, 6f, 4.9f, 6f, 6f)
                verticalLineTo(14f)
            }
            // Front sheet
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 8f)
                horizontalLineTo(18f)
                curveTo(19.1f, 8f, 20f, 8.9f, 20f, 10f)
                verticalLineTo(19f)
                curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
                horizontalLineTo(9f)
                curveTo(7.9f, 21f, 7f, 20.1f, 7f, 19f)
                verticalLineTo(10f)
                curveTo(7f, 8.9f, 7.9f, 8f, 9f, 8f)
                close()
            }
        }
    }

    val SelectAll: ImageVector by lazy {
        icon("SelectAll") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8f); verticalLineTo(5f); curveTo(4f, 4.4f, 4.4f, 4f, 5f, 4f); horizontalLineTo(8f)
                moveTo(16f, 4f); horizontalLineTo(19f); curveTo(19.6f, 4f, 20f, 4.4f, 20f, 5f); verticalLineTo(8f)
                moveTo(4f, 16f); verticalLineTo(19f); curveTo(4f, 19.6f, 4.4f, 20f, 5f, 20f); horizontalLineTo(8f)
                moveTo(16f, 20f); horizontalLineTo(19f); curveTo(19.6f, 20f, 20f, 19.6f, 20f, 19f); verticalLineTo(16f)
                moveTo(8f, 9f); horizontalLineTo(16f)
                moveTo(8f, 12f); horizontalLineTo(16f)
                moveTo(8f, 15f); horizontalLineTo(13f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 18f)
                arcTo(7f, 7f, 0f, true, true, 11f, 4f)
                arcTo(7f, 7f, 0f, true, true, 11f, 18f)
                close()
                moveTo(16.2f, 16.2f)
                lineTo(20f, 20f)
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        icon("Sparkle") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(14.2f, 9.8f)
                lineTo(21f, 12f)
                lineTo(14.2f, 14.2f)
                lineTo(12f, 21f)
                lineTo(9.8f, 14.2f)
                lineTo(3f, 12f)
                lineTo(9.8f, 9.8f)
                close()
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 8f); arcTo(2.5f, 2.5f, 0f, true, true, 18f, 3f); arcTo(2.5f, 2.5f, 0f, true, true, 18f, 8f); close()
                moveTo(6f, 14.5f); arcTo(2.5f, 2.5f, 0f, true, true, 6f, 9.5f); arcTo(2.5f, 2.5f, 0f, true, true, 6f, 14.5f); close()
                moveTo(18f, 21f); arcTo(2.5f, 2.5f, 0f, true, true, 18f, 16f); arcTo(2.5f, 2.5f, 0f, true, true, 18f, 21f); close()
                moveTo(8.2f, 10.8f); lineTo(15.8f, 6.7f)
                moveTo(8.2f, 13.2f); lineTo(15.8f, 17.3f)
            }
        }
    }

    val Link: ImageVector by lazy {
        icon("Link") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10f, 13f)
                curveTo(10.8f, 13.8f, 12.1f, 14f, 13.1f, 13.4f)
                lineTo(17.1f, 9.4f)
                curveTo(18.5f, 8f, 18.5f, 5.7f, 17.1f, 4.3f)
                curveTo(15.7f, 2.9f, 13.4f, 2.9f, 12f, 4.3f)
                lineTo(10.5f, 5.8f)
                moveTo(14f, 11f)
                curveTo(13.2f, 10.2f, 11.9f, 10f, 10.9f, 10.6f)
                lineTo(6.9f, 14.6f)
                curveTo(5.5f, 16f, 5.5f, 18.3f, 6.9f, 19.7f)
                curveTo(8.3f, 21.1f, 10.6f, 21.1f, 12f, 19.7f)
                lineTo(13.5f, 18.2f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        icon("Phone") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 16.5f)
                verticalLineTo(19f)
                curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
                curveTo(10.3f, 20.5f, 3.5f, 13.7f, 3f, 6f)
                curveTo(3f, 4.9f, 3.9f, 4f, 5f, 4f)
                horizontalLineTo(7.5f)
                curveTo(8f, 4f, 8.5f, 4.4f, 8.6f, 4.9f)
                lineTo(9.4f, 8.2f)
                curveTo(9.5f, 8.7f, 9.3f, 9.2f, 8.9f, 9.5f)
                lineTo(7.2f, 10.8f)
                curveTo(8.6f, 13.5f, 10.5f, 15.4f, 13.2f, 16.8f)
                lineTo(14.5f, 15.1f)
                curveTo(14.8f, 14.7f, 15.3f, 14.5f, 15.8f, 14.6f)
                lineTo(19.1f, 15.4f)
                curveTo(19.6f, 15.5f, 20f, 16f, 20f, 16.5f)
                close()
            }
        }
    }

    val Email: ImageVector by lazy {
        icon("Email") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                curveTo(20.6f, 6f, 21f, 6.4f, 21f, 7f)
                verticalLineTo(17f)
                curveTo(21f, 17.6f, 20.6f, 18f, 20f, 18f)
                horizontalLineTo(4f)
                curveTo(3.4f, 18f, 3f, 17.6f, 3f, 17f)
                verticalLineTo(7f)
                curveTo(3f, 6.4f, 3.4f, 6f, 4f, 6f)
                close()
                moveTo(3.5f, 7f)
                lineTo(12f, 13f)
                lineTo(20.5f, 7f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 11f)
                curveTo(19.5f, 6.9f, 16.1f, 4f, 12f, 4f)
                curveTo(8.5f, 4f, 5.5f, 6.2f, 4.4f, 9.4f)
                moveTo(4f, 13f)
                curveTo(4.5f, 17.1f, 7.9f, 20f, 12f, 20f)
                curveTo(15.5f, 20f, 18.5f, 17.8f, 19.6f, 14.6f)
                moveTo(17f, 11f); horizontalLineTo(20.5f); verticalLineTo(7.5f)
                moveTo(7f, 13f); horizontalLineTo(3.5f); verticalLineTo(16.5f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f); verticalLineTo(15f)
                moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
                moveTo(5f, 19f); horizontalLineTo(19f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(19f, 6f)
                verticalLineTo(11.5f)
                curveTo(19f, 15.9f, 16f, 19.6f, 12f, 21f)
                curveTo(8f, 19.6f, 5f, 15.9f, 5f, 11.5f)
                verticalLineTo(6f)
                close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f); horizontalLineTo(14f)
                moveTo(18f, 7f); horizontalLineTo(20f)
                moveTo(16f, 5f); verticalLineTo(9f)
                moveTo(4f, 12f); horizontalLineTo(7f)
                moveTo(11f, 12f); horizontalLineTo(20f)
                moveTo(9f, 10f); verticalLineTo(14f)
                moveTo(4f, 17f); horizontalLineTo(13f)
                moveTo(17f, 17f); horizontalLineTo(20f)
                moveTo(15f, 15f); verticalLineTo(19f)
            }
        }
    }

    val Battery: ImageVector by lazy {
        icon("Battery") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8f)
                horizontalLineTo(18f)
                curveTo(18.6f, 8f, 19f, 8.4f, 19f, 9f)
                verticalLineTo(15f)
                curveTo(19f, 15.6f, 18.6f, 16f, 18f, 16f)
                horizontalLineTo(4f)
                curveTo(3.4f, 16f, 3f, 15.6f, 3f, 15f)
                verticalLineTo(9f)
                curveTo(3f, 8.4f, 3.4f, 8f, 4f, 8f)
                close()
                moveTo(21f, 10.5f); verticalLineTo(13.5f)
            }
        }
    }

    val Notification: ImageVector by lazy {
        icon("Notification") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 16f)
                verticalLineTo(10f)
                curveTo(6f, 6.7f, 8.7f, 4f, 12f, 4f)
                curveTo(15.3f, 4f, 18f, 6.7f, 18f, 10f)
                verticalLineTo(16f)
                lineTo(20f, 18f)
                horizontalLineTo(4f)
                close()
                moveTo(10f, 18f); curveTo(10f, 19.1f, 10.9f, 20f, 12f, 20f); curveTo(13.1f, 20f, 14f, 19.1f, 14f, 18f)
            }
        }
    }

    val Assistant: ImageVector by lazy {
        icon("Assistant") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, true, true, 12f, 20f)
                arcTo(8f, 8f, 0f, true, true, 12f, 4f)
                close()
                moveTo(12f, 9f); verticalLineTo(15f)
                moveTo(9f, 12f); horizontalLineTo(15f)
            }
        }
    }

    val TextLines: ImageVector by lazy {
        icon("TextLines") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(17f)
                moveTo(4f, 17f); horizontalLineTo(13f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        icon("ArrowRight") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12f); horizontalLineTo(19f)
                moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
            }
        }
    }

    private inline fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
