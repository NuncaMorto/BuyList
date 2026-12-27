package com.buylist.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Self-contained 24.dp Material Rounded vector icon pack.
 * Eliminates the ~42 MB `material-icons-extended` dependency while keeping crisp rounded geometry.
 */
object BuyListIcons {

    private inline fun roundedIcon(
        name: String,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }.build()

    val QueueList: ImageVector by lazy {
        roundedIcon("QueueList") {
            // Priority numbered-style rounded list
            moveTo(3f, 6f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6f, 6f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 6f)
            close()
            moveTo(3f, 12f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6f, 12f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
            close()
            moveTo(3f, 18f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6f, 18f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 18f)
            close()
            // Top bar
            moveTo(9f, 5f)
            horizontalLineTo(20f)
            arcTo(1f, 1f, 0f, false, true, 20f, 7f)
            horizontalLineTo(9f)
            arcTo(1f, 1f, 0f, false, true, 9f, 5f)
            close()
            // Middle bar
            moveTo(9f, 11f)
            horizontalLineTo(20f)
            arcTo(1f, 1f, 0f, false, true, 20f, 13f)
            horizontalLineTo(9f)
            arcTo(1f, 1f, 0f, false, true, 9f, 11f)
            close()
            // Bottom bar
            moveTo(9f, 17f)
            horizontalLineTo(16f)
            arcTo(1f, 1f, 0f, false, true, 16f, 19f)
            horizontalLineTo(9f)
            arcTo(1f, 1f, 0f, false, true, 9f, 17f)
            close()
        }
    }

    val RecurringCycle: ImageVector by lazy {
        roundedIcon("RecurringCycle") {
            moveTo(12f, 6f)
            verticalLineTo(7.79f)
            curveTo(12f, 8.24f, 12.54f, 8.46f, 12.85f, 8.14f)
            lineTo(15.64f, 5.35f)
            curveTo(15.84f, 5.15f, 15.84f, 4.84f, 15.64f, 4.64f)
            lineTo(12.85f, 1.85f)
            curveTo(12.54f, 1.54f, 12f, 1.76f, 12f, 2.21f)
            verticalLineTo(4f)
            curveTo(7.58f, 4f, 4f, 7.58f, 4f, 12f)
            curveTo(4f, 13.04f, 4.2f, 14.04f, 4.57f, 14.95f)
            curveTo(4.84f, 15.62f, 5.7f, 15.8f, 6.21f, 15.29f)
            curveTo(6.48f, 15.02f, 6.59f, 14.61f, 6.44f, 14.25f)
            curveTo(6.15f, 13.56f, 6f, 12.79f, 6f, 12f)
            curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
            close()
            moveTo(17.79f, 8.71f)
            curveTo(17.52f, 8.98f, 17.41f, 9.4f, 17.56f, 9.75f)
            curveTo(17.84f, 10.45f, 18f, 11.21f, 18f, 12f)
            curveTo(18f, 15.31f, 15.31f, 18f, 12f, 18f)
            verticalLineTo(16.21f)
            curveTo(12f, 15.76f, 11.46f, 15.54f, 11.15f, 15.86f)
            lineTo(8.36f, 18.65f)
            curveTo(8.16f, 18.85f, 8.16f, 19.16f, 8.36f, 19.36f)
            lineTo(11.15f, 22.15f)
            curveTo(11.46f, 22.46f, 12f, 22.24f, 12f, 21.79f)
            verticalLineTo(20f)
            curveTo(16.42f, 20f, 20f, 16.42f, 20f, 12f)
            curveTo(20f, 10.96f, 19.8f, 9.96f, 19.43f, 9.05f)
            curveTo(19.16f, 8.38f, 18.3f, 8.2f, 17.79f, 8.71f)
            close()
        }
    }

    val Add: ImageVector by lazy {
        roundedIcon("Add") {
            moveTo(18f, 13f)
            horizontalLineTo(13f)
            verticalLineTo(18f)
            curveTo(13f, 18.55f, 12.55f, 19f, 12f, 19f)
            curveTo(11.45f, 19f, 11f, 18.55f, 11f, 18f)
            verticalLineTo(13f)
            horizontalLineTo(6f)
            curveTo(5.45f, 13f, 5f, 12.55f, 5f, 12f)
            curveTo(5f, 11.45f, 5.45f, 11f, 6f, 11f)
            horizontalLineTo(11f)
            verticalLineTo(6f)
            curveTo(11f, 5.45f, 11.45f, 5f, 12f, 5f)
            curveTo(12.55f, 5f, 13f, 5.45f, 13f, 6f)
            verticalLineTo(11f)
            horizontalLineTo(18f)
            curveTo(18.55f, 11f, 19f, 11.45f, 19f, 12f)
            curveTo(19f, 12.55f, 18.55f, 13f, 18f, 13f)
            close()
        }
    }

    val Search: ImageVector by lazy {
        roundedIcon("Search") {
            moveTo(15.5f, 14f)
            horizontalLineTo(14.71f)
            lineTo(14.43f, 13.73f)
            curveTo(15.63f, 12.33f, 16.25f, 10.42f, 15.91f, 8.39f)
            curveTo(15.44f, 5.61f, 13.12f, 3.39f, 10.32f, 3.05f)
            curveTo(6.09f, 2.53f, 2.53f, 6.09f, 3.05f, 10.32f)
            curveTo(3.39f, 13.12f, 5.61f, 15.44f, 8.39f, 15.91f)
            curveTo(10.42f, 16.25f, 12.33f, 15.63f, 13.73f, 14.43f)
            lineTo(14f, 14.71f)
            verticalLineTo(15.5f)
            lineTo(18.25f, 19.75f)
            curveTo(18.66f, 20.16f, 19.33f, 20.16f, 19.74f, 19.75f)
            curveTo(20.15f, 19.34f, 20.15f, 18.67f, 19.74f, 18.26f)
            lineTo(15.5f, 14f)
            close()
            moveTo(9.5f, 14f)
            curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f)
            curveTo(5f, 7.01f, 7.01f, 5f, 9.5f, 5f)
            curveTo(11.99f, 5f, 14f, 7.01f, 14f, 9.5f)
            curveTo(14f, 11.99f, 11.99f, 14f, 9.5f, 14f)
            close()
        }
    }

    val ContentPaste: ImageVector by lazy {
        roundedIcon("ContentPaste") {
            moveTo(19f, 2f)
            horizontalLineTo(14.82f)
            curveTo(14.4f, 0.84f, 13.3f, 0f, 12f, 0f)
            curveTo(10.7f, 0f, 9.6f, 0.84f, 9.18f, 2f)
            horizontalLineTo(5f)
            curveTo(3.9f, 2f, 3f, 2.9f, 3f, 4f)
            verticalLineTo(20f)
            curveTo(3f, 21.1f, 3.9f, 22f, 5f, 22f)
            horizontalLineTo(19f)
            curveTo(20.1f, 22f, 21f, 21.1f, 21f, 20f)
            verticalLineTo(4f)
            curveTo(21f, 2.9f, 20.1f, 2f, 19f, 2f)
            close()
            moveTo(12f, 2f)
            curveTo(12.55f, 2f, 13f, 2.45f, 13f, 3f)
            curveTo(13f, 3.55f, 12.55f, 4f, 12f, 4f)
            curveTo(11.45f, 4f, 11f, 3.55f, 11f, 3f)
            curveTo(11f, 2.45f, 11.45f, 2f, 12f, 2f)
            close()
            moveTo(18f, 20f)
            horizontalLineTo(6f)
            curveTo(5.45f, 20f, 5f, 19.55f, 5f, 19f)
            verticalLineTo(5f)
            curveTo(5f, 4.45f, 5.45f, 4f, 6f, 4f)
            horizontalLineTo(7f)
            verticalLineTo(6f)
            curveTo(7f, 6.55f, 7.45f, 7f, 8f, 7f)
            horizontalLineTo(16f)
            curveTo(16.55f, 7f, 17f, 6.55f, 17f, 6f)
            verticalLineTo(4f)
            horizontalLineTo(18f)
            curveTo(18.55f, 4f, 19f, 4.45f, 19f, 5f)
            verticalLineTo(19f)
            curveTo(19f, 19.55f, 18.55f, 20f, 18f, 20f)
            close()
        }
    }

    val Link: ImageVector by lazy {
        roundedIcon("Link") {
            moveTo(17f, 7f)
            horizontalLineTo(14f)
            curveTo(13.45f, 7f, 13f, 7.45f, 13f, 8f)
            curveTo(13f, 8.55f, 13.45f, 9f, 14f, 9f)
            horizontalLineTo(17f)
            curveTo(18.65f, 9f, 20f, 10.35f, 20f, 12f)
            curveTo(20f, 13.65f, 18.65f, 15f, 17f, 15f)
            horizontalLineTo(14f)
            curveTo(13.45f, 15f, 13f, 15.45f, 13f, 16f)
            curveTo(13f, 16.55f, 13.45f, 17f, 14f, 17f)
            horizontalLineTo(17f)
            curveTo(19.76f, 17f, 22f, 14.76f, 22f, 12f)
            curveTo(22f, 9.24f, 19.76f, 7f, 17f, 7f)
            close()
            moveTo(8f, 12f)
            curveTo(8f, 12.55f, 8.45f, 13f, 9f, 13f)
            horizontalLineTo(15f)
            curveTo(15.55f, 13f, 16f, 12.55f, 16f, 12f)
            curveTo(16f, 11.45f, 15.55f, 11f, 15f, 11f)
            horizontalLineTo(9f)
            curveTo(8.45f, 11f, 8f, 11.45f, 8f, 12f)
            close()
            moveTo(10f, 15f)
            horizontalLineTo(7f)
            curveTo(5.35f, 15f, 4f, 13.65f, 4f, 12f)
            curveTo(4f, 10.35f, 5.35f, 9f, 7f, 9f)
            horizontalLineTo(10f)
            curveTo(10.55f, 9f, 11f, 8.55f, 11f, 8f)
            curveTo(11f, 7.45f, 10.55f, 7f, 10f, 7f)
            horizontalLineTo(7f)
            curveTo(4.24f, 7f, 2f, 9.24f, 2f, 12f)
            curveTo(2f, 14.76f, 4.24f, 17f, 7f, 17f)
            horizontalLineTo(10f)
            curveTo(10.55f, 17f, 11f, 16.55f, 11f, 16f)
            curveTo(11f, 15.45f, 10.55f, 15f, 10f, 15f)
            close()
        }
    }

    val OpenExternal: ImageVector by lazy {
        roundedIcon("OpenExternal") {
            moveTo(18f, 19f)
            horizontalLineTo(6f)
            curveTo(5.45f, 19f, 5f, 18.55f, 5f, 18f)
            verticalLineTo(6f)
            curveTo(5f, 5.45f, 5.45f, 5f, 6f, 5f)
            horizontalLineTo(11f)
            curveTo(11.55f, 5f, 12f, 4.55f, 12f, 4f)
            curveTo(12f, 3.45f, 11.55f, 3f, 11f, 3f)
            horizontalLineTo(5f)
            curveTo(3.89f, 3f, 3f, 3.9f, 3f, 5f)
            verticalLineTo(19f)
            curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
            horizontalLineTo(19f)
            curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
            verticalLineTo(13f)
            curveTo(21f, 12.45f, 20.55f, 12f, 20f, 12f)
            curveTo(19.45f, 12f, 19f, 12.45f, 19f, 13f)
            verticalLineTo(18f)
            curveTo(19f, 18.55f, 18.55f, 19f, 18f, 19f)
            close()
            moveTo(14f, 4f)
            curveTo(14f, 4.55f, 14.45f, 5f, 15f, 5f)
            horizontalLineTo(17.59f)
            lineTo(8.46f, 14.13f)
            curveTo(8.07f, 14.52f, 8.07f, 15.15f, 8.46f, 15.54f)
            curveTo(8.85f, 15.93f, 9.48f, 15.93f, 9.87f, 15.54f)
            lineTo(19f, 6.41f)
            verticalLineTo(9f)
            curveTo(19f, 9.55f, 19.45f, 10f, 20f, 10f)
            curveTo(20.55f, 10f, 21f, 9.55f, 21f, 9f)
            verticalLineTo(4f)
            curveTo(21f, 3.45f, 20.55f, 3f, 20f, 3f)
            horizontalLineTo(15f)
            curveTo(14.45f, 3f, 14f, 3.45f, 14f, 4f)
            close()
        }
    }

    val Check: ImageVector by lazy {
        roundedIcon("Check") {
            moveTo(9f, 16.17f)
            lineTo(5.53f, 12.7f)
            curveTo(5.14f, 12.31f, 4.51f, 12.31f, 4.12f, 12.7f)
            curveTo(3.73f, 13.09f, 3.73f, 13.72f, 4.12f, 14.11f)
            lineTo(8.3f, 18.29f)
            curveTo(8.69f, 18.68f, 9.32f, 18.68f, 9.71f, 18.29f)
            lineTo(20.29f, 7.71f)
            curveTo(20.68f, 7.32f, 20.68f, 6.69f, 20.29f, 6.3f)
            curveTo(19.9f, 5.91f, 19.27f, 5.91f, 18.88f, 6.3f)
            lineTo(9f, 16.17f)
            close()
        }
    }

    val Edit: ImageVector by lazy {
        roundedIcon("Edit") {
            moveTo(3f, 17.46f)
            verticalLineTo(20.5f)
            curveTo(3f, 20.78f, 3.22f, 21f, 3.5f, 21f)
            horizontalLineTo(6.54f)
            curveTo(6.67f, 21f, 6.8f, 20.95f, 6.89f, 20.85f)
            lineTo(17.81f, 9.94f)
            lineTo(14.06f, 6.19f)
            lineTo(3.15f, 17.1f)
            curveTo(3.05f, 17.2f, 3f, 17.32f, 3f, 17.46f)
            close()
            moveTo(20.71f, 7.04f)
            curveTo(21.1f, 6.65f, 21.1f, 6.02f, 20.71f, 5.63f)
            lineTo(18.37f, 3.29f)
            curveTo(17.98f, 2.9f, 17.35f, 2.9f, 16.96f, 3.29f)
            lineTo(15.13f, 5.12f)
            lineTo(18.88f, 8.87f)
            lineTo(20.71f, 7.04f)
            close()
        }
    }

    val Delete: ImageVector by lazy {
        roundedIcon("Delete") {
            moveTo(6f, 19f)
            curveTo(6f, 20.1f, 6.9f, 21f, 8f, 21f)
            horizontalLineTo(16f)
            curveTo(17.1f, 21f, 18f, 20.1f, 18f, 19f)
            verticalLineTo(9f)
            curveTo(18f, 7.9f, 17.1f, 7f, 16f, 7f)
            horizontalLineTo(8f)
            curveTo(6.9f, 7f, 6f, 7.9f, 6f, 9f)
            verticalLineTo(19f)
            close()
            moveTo(9f, 9f)
            horizontalLineTo(15f)
            curveTo(15.55f, 9f, 16f, 9.45f, 16f, 10f)
            verticalLineTo(18f)
            curveTo(16f, 18.55f, 15.55f, 19f, 15f, 19f)
            horizontalLineTo(9f)
            curveTo(8.45f, 19f, 8f, 18.55f, 8f, 18f)
            verticalLineTo(10f)
            curveTo(8f, 9.45f, 8.45f, 9f, 9f, 9f)
            close()
            moveTo(15.5f, 4f)
            lineTo(14.79f, 3.29f)
            curveTo(14.61f, 3.11f, 14.35f, 3f, 14.09f, 3f)
            horizontalLineTo(9.91f)
            curveTo(9.65f, 3f, 9.39f, 3.11f, 9.21f, 3.29f)
            lineTo(8.5f, 4f)
            horizontalLineTo(6f)
            curveTo(5.45f, 4f, 5f, 4.45f, 5f, 5f)
            curveTo(5f, 5.55f, 5.45f, 6f, 6f, 6f)
            horizontalLineTo(18f)
            curveTo(18.55f, 6f, 19f, 5.55f, 19f, 5f)
            curveTo(19f, 4.45f, 18.55f, 4f, 18f, 4f)
            horizontalLineTo(15.5f)
            close()
        }
    }

    val DragIndicator: ImageVector by lazy {
        roundedIcon("DragIndicator") {
            // 6 tactile dots (2 columns x 3 rows)
            val xs = floatArrayOf(9f, 15f)
            val ys = floatArrayOf(6f, 12f, 18f)
            for (x in xs) {
                for (y in ys) {
                    moveTo(x - 1.6f, y)
                    arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, x + 1.6f, y)
                    arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, x - 1.6f, y)
                    close()
                }
            }
        }
    }

    val FilterOff: ImageVector by lazy {
        roundedIcon("FilterOff") {
            moveTo(20.49f, 20.49f)
            lineTo(3.51f, 3.51f)
            curveTo(3.12f, 3.12f, 2.49f, 3.12f, 2.1f, 3.51f)
            curveTo(1.71f, 3.9f, 1.71f, 4.53f, 2.1f, 4.92f)
            lineTo(10f, 12.83f)
            verticalLineTo(19f)
            curveTo(10f, 19.55f, 10.45f, 20f, 11f, 20f)
            horizontalLineTo(13f)
            curveTo(13.55f, 20f, 14f, 19.55f, 14f, 19f)
            verticalLineTo(16.83f)
            lineTo(19.07f, 21.9f)
            curveTo(19.46f, 22.29f, 20.09f, 22.29f, 20.48f, 21.9f)
            curveTo(20.88f, 21.51f, 20.88f, 20.88f, 20.49f, 20.49f)
            close()
            moveTo(19.79f, 5.61f)
            curveTo(20.3f, 4.95f, 19.83f, 4f, 19f, 4f)
            horizontalLineTo(6.83f)
            lineTo(14.8f, 11.97f)
            lineTo(19.79f, 5.61f)
            close()
        }
    }

    val History: ImageVector by lazy {
        roundedIcon("History") {
            moveTo(13f, 3f)
            curveTo(8.03f, 3f, 4f, 7.03f, 4f, 12f)
            horizontalLineTo(2.21f)
            curveTo(1.76f, 12f, 1.54f, 12.54f, 1.85f, 12.85f)
            lineTo(4.64f, 15.65f)
            curveTo(4.84f, 15.85f, 5.15f, 15.85f, 5.35f, 15.65f)
            lineTo(8.14f, 12.85f)
            curveTo(8.46f, 12.54f, 8.23f, 12f, 7.79f, 12f)
            horizontalLineTo(6f)
            curveTo(6f, 8.13f, 9.13f, 5f, 13f, 5f)
            curveTo(16.87f, 5f, 20f, 8.13f, 20f, 12f)
            curveTo(20f, 15.87f, 16.87f, 19f, 13f, 19f)
            curveTo(11.38f, 19f, 9.9f, 18.45f, 8.71f, 17.52f)
            curveTo(8.32f, 17.21f, 7.76f, 17.24f, 7.41f, 17.59f)
            curveTo(6.99f, 18.01f, 7.03f, 18.71f, 7.49f, 19.08f)
            curveTo(9.01f, 20.28f, 10.92f, 21f, 13f, 21f)
            curveTo(17.97f, 21f, 22f, 16.97f, 22f, 12f)
            curveTo(22f, 7.03f, 17.97f, 3f, 13f, 3f)
            close()
            moveTo(12.75f, 8f)
            curveTo(12.34f, 8f, 12f, 8.34f, 12f, 8.75f)
            verticalLineTo(12.43f)
            curveTo(12f, 12.78f, 12.19f, 13.11f, 12.49f, 13.29f)
            lineTo(15.61f, 15.14f)
            curveTo(15.97f, 15.35f, 16.43f, 15.23f, 16.64f, 14.88f)
            curveTo(16.85f, 14.52f, 16.73f, 14.06f, 16.38f, 13.85f)
            lineTo(13.5f, 12.15f)
            verticalLineTo(8.75f)
            curveTo(13.5f, 8.34f, 13.16f, 8f, 12.75f, 8f)
            close()
        }
    }

    val Tag: ImageVector by lazy {
        roundedIcon("Tag") {
            moveTo(21.41f, 11.58f)
            lineTo(12.41f, 2.58f)
            curveTo(12.05f, 2.22f, 11.55f, 2f, 11f, 2f)
            horizontalLineTo(4f)
            curveTo(2.9f, 2f, 2f, 2.9f, 2f, 4f)
            verticalLineTo(11f)
            curveTo(2f, 11.55f, 2.22f, 12.05f, 2.59f, 12.42f)
            lineTo(11.59f, 21.42f)
            curveTo(12.37f, 22.2f, 13.64f, 22.2f, 14.42f, 21.42f)
            lineTo(21.42f, 14.42f)
            curveTo(22.19f, 13.63f, 22.19f, 12.36f, 21.41f, 11.58f)
            close()
            moveTo(6.5f, 8f)
            curveTo(5.67f, 8f, 5f, 7.33f, 5f, 6.5f)
            curveTo(5f, 5.67f, 5.67f, 5f, 6.5f, 5f)
            curveTo(7.33f, 5f, 8f, 5.67f, 8f, 6.5f)
            curveTo(8f, 7.33f, 7.33f, 8f, 6.5f, 8f)
            close()
        }
    }

    val Close: ImageVector by lazy {
        roundedIcon("Close") {
            moveTo(18.3f, 5.71f)
            curveTo(17.91f, 5.32f, 17.28f, 5.32f, 16.89f, 5.71f)
            lineTo(12f, 10.59f)
            lineTo(7.11f, 5.7f)
            curveTo(6.72f, 5.31f, 6.09f, 5.31f, 5.7f, 5.7f)
            curveTo(5.31f, 6.09f, 5.31f, 6.72f, 5.7f, 7.11f)
            lineTo(10.59f, 12f)
            lineTo(5.7f, 16.89f)
            curveTo(5.31f, 17.28f, 5.31f, 17.91f, 5.7f, 18.3f)
            curveTo(6.09f, 18.69f, 6.72f, 18.69f, 7.11f, 18.3f)
            lineTo(12f, 13.41f)
            lineTo(16.89f, 18.3f)
            curveTo(17.28f, 18.69f, 17.91f, 18.69f, 18.3f, 18.3f)
            curveTo(18.69f, 17.91f, 18.69f, 17.28f, 18.3f, 16.89f)
            lineTo(13.41f, 12f)
            lineTo(18.3f, 7.11f)
            curveTo(18.68f, 6.73f, 18.68f, 6.09f, 18.3f, 5.71f)
            close()
        }
    }

    val Info: ImageVector by lazy {
        roundedIcon("Info") {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            close()
            moveTo(12f, 17f)
            curveTo(11.45f, 17f, 11f, 16.55f, 11f, 16f)
            verticalLineTo(12f)
            curveTo(11f, 11.45f, 11.45f, 11f, 12f, 11f)
            curveTo(12.55f, 11f, 13f, 11.45f, 13f, 12f)
            verticalLineTo(16f)
            curveTo(13f, 16.55f, 12.55f, 17f, 12f, 17f)
            close()
            moveTo(13f, 9f)
            horizontalLineTo(11f)
            verticalLineTo(7f)
            horizontalLineTo(13f)
            verticalLineTo(9f)
            close()
        }
    }

    val ShoppingBag: ImageVector by lazy {
        roundedIcon("ShoppingBag") {
            moveTo(18f, 6f)
            horizontalLineTo(16f)
            curveTo(16f, 3.79f, 14.21f, 2f, 12f, 2f)
            curveTo(9.79f, 2f, 8f, 3.79f, 8f, 6f)
            horizontalLineTo(6f)
            curveTo(4.9f, 6f, 4f, 6.9f, 4f, 8f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(8f)
            curveTo(20f, 6.9f, 19.1f, 6f, 18f, 6f)
            close()
            moveTo(12f, 4f)
            curveTo(13.1f, 4f, 14f, 4.9f, 14f, 6f)
            horizontalLineTo(10f)
            curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f)
            close()
            moveTo(9f, 11f)
            curveTo(8.45f, 11f, 8f, 10.55f, 8f, 10f)
            verticalLineTo(8f)
            horizontalLineTo(10f)
            verticalLineTo(10f)
            curveTo(10f, 10.55f, 9.55f, 11f, 9f, 11f)
            close()
            moveTo(15f, 11f)
            curveTo(14.45f, 11f, 14f, 10.55f, 14f, 10f)
            verticalLineTo(8f)
            horizontalLineTo(16f)
            verticalLineTo(10f)
            curveTo(16f, 10.55f, 15.55f, 11f, 15f, 11f)
            close()
        }
    }

    val Replay: ImageVector by lazy {
        roundedIcon("Replay") {
            moveTo(12f, 5f)
            verticalLineTo(2.21f)
            curveTo(12f, 1.76f, 11.46f, 1.54f, 11.15f, 1.86f)
            lineTo(7.35f, 5.65f)
            curveTo(7.15f, 5.85f, 7.15f, 6.16f, 7.35f, 6.36f)
            lineTo(11.14f, 10.15f)
            curveTo(11.46f, 10.46f, 12f, 10.24f, 12f, 9.79f)
            verticalLineTo(7f)
            curveTo(15.73f, 7f, 18.68f, 10.42f, 17.86f, 14.3f)
            curveTo(17.39f, 16.57f, 15.57f, 18.39f, 13.3f, 18.86f)
            curveTo(9.42f, 19.68f, 6f, 16.73f, 6f, 13f)
            curveTo(6f, 12.45f, 5.55f, 12f, 5f, 12f)
            curveTo(4.45f, 12f, 4f, 12.45f, 4f, 13f)
            curveTo(4f, 17.75f, 8.13f, 21.56f, 12.99f, 20.94f)
            curveTo(16.65f, 20.47f, 19.56f, 17.48f, 19.95f, 13.81f)
            curveTo(20.46f, 9.01f, 16.7f, 5f, 12f, 5f)
            close()
        }
    }

    // --- Category Vector Icons ---

    val ShoppingCart: ImageVector by lazy {
        roundedIcon("ShoppingCart") {
            moveTo(7f, 18f)
            curveTo(5.9f, 18f, 5.01f, 18.9f, 5.01f, 20f)
            curveTo(5.01f, 21.1f, 5.9f, 22f, 7f, 22f)
            curveTo(8.1f, 22f, 9f, 21.1f, 9f, 20f)
            curveTo(9f, 18.9f, 8.1f, 18f, 7f, 18f)
            close()
            moveTo(17f, 18f)
            curveTo(15.9f, 18f, 15.01f, 18.9f, 15.01f, 20f)
            curveTo(15.01f, 21.1f, 15.9f, 22f, 17f, 22f)
            curveTo(18.1f, 22f, 19f, 21.1f, 19f, 20f)
            curveTo(19f, 18.9f, 18.1f, 18f, 17f, 18f)
            close()
            moveTo(15.55f, 13f)
            curveTo(16.3f, 13f, 16.96f, 12.59f, 17.3f, 11.97f)
            lineTo(20.88f, 5.48f)
            curveTo(21.25f, 4.82f, 20.77f, 4f, 20.01f, 4f)
            horizontalLineTo(5.21f)
            lineTo(4.54f, 2.57f)
            curveTo(4.38f, 2.22f, 4.02f, 2f, 3.64f, 2f)
            horizontalLineTo(2f)
            curveTo(1.45f, 2f, 1f, 2.45f, 1f, 3f)
            curveTo(1f, 3.55f, 1.45f, 4f, 2f, 4f)
            horizontalLineTo(3f)
            lineTo(6.6f, 11.59f)
            lineTo(5.25f, 14.03f)
            curveTo(4.52f, 15.37f, 5.48f, 17f, 7f, 17f)
            horizontalLineTo(18f)
            curveTo(18.55f, 17f, 19f, 16.55f, 19f, 16f)
            curveTo(19f, 15.45f, 18.55f, 15f, 18f, 15f)
            horizontalLineTo(7f)
            lineTo(8.1f, 13f)
            horizontalLineTo(15.55f)
            close()
        }
    }

    val Home: ImageVector by lazy {
        roundedIcon("Home") {
            moveTo(10f, 19f)
            verticalLineTo(14f)
            horizontalLineTo(14f)
            verticalLineTo(19f)
            curveTo(14f, 19.55f, 14.45f, 20f, 15f, 20f)
            horizontalLineTo(18f)
            curveTo(18.55f, 20f, 19f, 19.55f, 19f, 19f)
            verticalLineTo(12f)
            horizontalLineTo(20.7f)
            curveTo(21.16f, 12f, 21.38f, 11.43f, 21.03f, 11.13f)
            lineTo(12.67f, 3.6f)
            curveTo(12.29f, 3.26f, 11.71f, 3.26f, 11.33f, 3.6f)
            lineTo(2.97f, 11.13f)
            curveTo(2.63f, 11.43f, 2.84f, 12f, 3.3f, 12f)
            horizontalLineTo(5f)
            verticalLineTo(19f)
            curveTo(5f, 19.55f, 5.45f, 20f, 6f, 20f)
            horizontalLineTo(9f)
            curveTo(9.55f, 20f, 10f, 19.55f, 10f, 19f)
            close()
        }
    }

    val Devices: ImageVector by lazy {
        roundedIcon("Devices") {
            moveTo(4f, 7f)
            curveTo(4f, 6.45f, 4.45f, 6f, 5f, 6f)
            horizontalLineTo(21f)
            curveTo(21.55f, 6f, 22f, 5.55f, 22f, 5f)
            curveTo(22f, 4.45f, 21.55f, 4f, 21f, 4f)
            horizontalLineTo(4f)
            curveTo(2.9f, 4f, 2f, 4.9f, 2f, 6f)
            verticalLineTo(17f)
            horizontalLineTo(1.5f)
            curveTo(0.67f, 17f, 0f, 17.67f, 0f, 18.5f)
            curveTo(0f, 19.33f, 0.67f, 20f, 1.5f, 20f)
            horizontalLineTo(13f)
            curveTo(13.55f, 20f, 14f, 19.55f, 14f, 19f)
            verticalLineTo(17f)
            horizontalLineTo(4f)
            verticalLineTo(7f)
            close()
            moveTo(23f, 8f)
            horizontalLineTo(17f)
            curveTo(16.45f, 8f, 16f, 8.45f, 16f, 9f)
            verticalLineTo(19f)
            curveTo(16f, 19.55f, 16.45f, 20f, 17f, 20f)
            horizontalLineTo(23f)
            curveTo(23.55f, 20f, 24f, 19.55f, 24f, 19f)
            verticalLineTo(9f)
            curveTo(24f, 8.45f, 23.55f, 8f, 23f, 8f)
            close()
            moveTo(22f, 17f)
            horizontalLineTo(18f)
            verticalLineTo(10f)
            horizontalLineTo(22f)
            verticalLineTo(17f)
            close()
        }
    }

    val Checkroom: ImageVector by lazy {
        roundedIcon("Checkroom") {
            moveTo(21.6f, 18.2f)
            lineTo(13f, 11.75f)
            verticalLineTo(10.9f)
            curveTo(14.76f, 10.45f, 16f, 8.86f, 16f, 7f)
            curveTo(16f, 4.79f, 14.21f, 3f, 12f, 3f)
            curveTo(9.79f, 3f, 8f, 4.79f, 8f, 7f)
            curveTo(8f, 7.55f, 8.45f, 8f, 9f, 8f)
            curveTo(9.55f, 8f, 10f, 7.55f, 10f, 7f)
            curveTo(10f, 5.9f, 10.9f, 5f, 12f, 5f)
            curveTo(13.1f, 5f, 14f, 5.9f, 14f, 7f)
            curveTo(14f, 8.1f, 13.1f, 9f, 12f, 9f)
            curveTo(11.45f, 9f, 11f, 9.45f, 11f, 10f)
            verticalLineTo(11.75f)
            lineTo(2.4f, 18.2f)
            curveTo(1.63f, 18.78f, 2.04f, 20f, 3f, 20f)
            horizontalLineTo(21f)
            curveTo(21.96f, 20f, 22.37f, 18.78f, 21.6f, 18.2f)
            close()
            moveTo(6f, 18f)
            lineTo(12f, 13.5f)
            lineTo(18f, 18f)
            horizontalLineTo(6f)
            close()
        }
    }

    val MedicalServices: ImageVector by lazy {
        roundedIcon("MedicalServices") {
            moveTo(20f, 6f)
            horizontalLineTo(16f)
            verticalLineTo(4f)
            curveTo(16f, 2.9f, 15.1f, 2f, 14f, 2f)
            horizontalLineTo(10f)
            curveTo(8.9f, 2f, 8f, 2.9f, 8f, 4f)
            verticalLineTo(6f)
            horizontalLineTo(4f)
            curveTo(2.9f, 6f, 2f, 6.9f, 2f, 8f)
            verticalLineTo(20f)
            curveTo(2f, 21.1f, 2.9f, 22f, 4f, 22f)
            horizontalLineTo(20f)
            curveTo(21.1f, 22f, 22f, 21.1f, 22f, 20f)
            verticalLineTo(8f)
            curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
            close()
            moveTo(10f, 4f)
            horizontalLineTo(14f)
            verticalLineTo(6f)
            horizontalLineTo(10f)
            verticalLineTo(4f)
            close()
            moveTo(15f, 15f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            curveTo(13f, 17.55f, 12.55f, 18f, 12f, 18f)
            curveTo(11.45f, 18f, 11f, 17.55f, 11f, 17f)
            verticalLineTo(15f)
            horizontalLineTo(9f)
            curveTo(8.45f, 15f, 8f, 14.55f, 8f, 14f)
            curveTo(8f, 13.45f, 8.45f, 13f, 9f, 13f)
            horizontalLineTo(11f)
            verticalLineTo(11f)
            curveTo(11f, 10.45f, 11.45f, 10f, 12f, 10f)
            curveTo(12.55f, 10f, 13f, 10.45f, 13f, 11f)
            verticalLineTo(13f)
            horizontalLineTo(15f)
            curveTo(15.55f, 13f, 16f, 13.45f, 16f, 14f)
            curveTo(16f, 14.55f, 15.55f, 15f, 15f, 15f)
            close()
        }
    }

    val FitnessCenter: ImageVector by lazy {
        roundedIcon("FitnessCenter") {
            moveTo(20.57f, 14.86f)
            lineTo(22f, 13.43f)
            lineTo(20.57f, 12f)
            lineTo(17f, 15.57f)
            lineTo(8.43f, 7f)
            lineTo(12f, 3.43f)
            lineTo(10.57f, 2f)
            lineTo(9.14f, 3.43f)
            lineTo(7.71f, 2f)
            lineTo(5.57f, 4.14f)
            lineTo(4.14f, 2.71f)
            lineTo(2.71f, 4.14f)
            lineTo(4.14f, 5.57f)
            lineTo(2f, 7.71f)
            lineTo(3.43f, 9.14f)
            lineTo(2f, 10.57f)
            lineTo(3.43f, 12f)
            lineTo(7f, 8.43f)
            lineTo(15.57f, 17f)
            lineTo(12f, 20.57f)
            lineTo(13.43f, 22f)
            lineTo(14.86f, 20.57f)
            lineTo(16.29f, 22f)
            lineTo(18.43f, 19.86f)
            lineTo(19.86f, 21.29f)
            lineTo(21.29f, 19.86f)
            lineTo(19.86f, 18.43f)
            lineTo(22f, 16.29f)
            lineTo(20.57f, 14.86f)
            close()
        }
    }

    val SportsEsports: ImageVector by lazy {
        roundedIcon("SportsEsports") {
            moveTo(21.58f, 16.09f)
            lineTo(20.49f, 8.46f)
            curveTo(20.21f, 6.47f, 18.51f, 5f, 16.5f, 5f)
            horizontalLineTo(7.5f)
            curveTo(5.49f, 5f, 3.79f, 6.47f, 3.51f, 8.46f)
            lineTo(2.42f, 16.09f)
            curveTo(2.14f, 18.06f, 3.67f, 19.8f, 5.65f, 19.8f)
            curveTo(6.62f, 19.8f, 7.54f, 19.38f, 8.17f, 18.65f)
            lineTo(9.6f, 17f)
            horizontalLineTo(14.4f)
            lineTo(15.83f, 18.65f)
            curveTo(16.46f, 19.38f, 17.38f, 19.8f, 18.35f, 19.8f)
            curveTo(20.33f, 19.8f, 21.86f, 18.06f, 21.58f, 16.09f)
            close()
            moveTo(10f, 12f)
            horizontalLineTo(9f)
            verticalLineTo(13f)
            curveTo(9f, 13.55f, 8.55f, 14f, 8f, 14f)
            curveTo(7.45f, 14f, 7f, 13.55f, 7f, 13f)
            verticalLineTo(12f)
            horizontalLineTo(6f)
            curveTo(5.45f, 12f, 5f, 11.55f, 5f, 11f)
            curveTo(5f, 10.45f, 5.45f, 10f, 6f, 10f)
            horizontalLineTo(7f)
            verticalLineTo(9f)
            curveTo(7f, 8.45f, 7.45f, 8f, 8f, 8f)
            curveTo(8.55f, 8f, 9f, 8.45f, 9f, 9f)
            verticalLineTo(10f)
            horizontalLineTo(10f)
            curveTo(10.55f, 10f, 11f, 10.45f, 11f, 11f)
            curveTo(11f, 11.55f, 10.55f, 12f, 10f, 12f)
            close()
            moveTo(15.5f, 13f)
            curveTo(14.67f, 13f, 14f, 12.33f, 14f, 11.5f)
            curveTo(14f, 10.67f, 14.67f, 10f, 15.5f, 10f)
            curveTo(16.33f, 10f, 17f, 10.67f, 17f, 11.5f)
            curveTo(17f, 12.33f, 16.33f, 13f, 15.5f, 13f)
            close()
            moveTo(17.5f, 10f)
            curveTo(16.67f, 10f, 16f, 9.33f, 16f, 8.5f)
            curveTo(16f, 7.67f, 16.67f, 7f, 17.5f, 7f)
            curveTo(18.33f, 7f, 19f, 7.67f, 19f, 8.5f)
            curveTo(19f, 9.33f, 18.33f, 10f, 17.5f, 10f)
            close()
        }
    }

    val Palette: ImageVector by lazy {
        roundedIcon("Palette") {
            moveTo(12f, 2f)
            curveTo(6.49f, 2f, 2f, 6.49f, 2f, 12f)
            curveTo(2f, 17.51f, 6.49f, 22f, 12f, 22f)
            curveTo(13.38f, 22f, 14.5f, 20.88f, 14.5f, 19.5f)
            curveTo(14.5f, 18.89f, 14.27f, 18.32f, 13.89f, 17.89f)
            curveTo(13.53f, 17.48f, 13.31f, 16.95f, 13.31f, 16.36f)
            curveTo(13.31f, 15.06f, 14.37f, 14f, 15.67f, 14f)
            horizontalLineTo(17.5f)
            curveTo(20.26f, 14f, 22f, 11.76f, 22f, 9f)
            curveTo(22f, 5.13f, 17.52f, 2f, 12f, 2f)
            close()
            moveTo(6.5f, 12f)
            curveTo(5.67f, 12f, 5f, 11.33f, 5f, 10.5f)
            curveTo(5f, 9.67f, 5.67f, 9f, 6.5f, 9f)
            curveTo(7.33f, 9f, 8f, 9.67f, 8f, 10.5f)
            curveTo(8f, 11.33f, 7.33f, 12f, 6.5f, 12f)
            close()
            moveTo(9.5f, 8f)
            curveTo(8.67f, 8f, 8f, 7.33f, 8f, 6.5f)
            curveTo(8f, 5.67f, 8.67f, 5f, 9.5f, 5f)
            curveTo(10.33f, 5f, 11f, 5.67f, 11f, 6.5f)
            curveTo(11f, 7.33f, 10.33f, 8f, 9.5f, 8f)
            close()
            moveTo(14.5f, 8f)
            curveTo(13.67f, 8f, 13f, 7.33f, 13f, 6.5f)
            curveTo(13f, 5.67f, 13.67f, 5f, 14.5f, 5f)
            curveTo(15.33f, 5f, 16f, 5.67f, 16f, 6.5f)
            curveTo(16f, 7.33f, 15.33f, 8f, 14.5f, 8f)
            close()
            moveTo(17.5f, 11.5f)
            curveTo(16.67f, 11.5f, 16f, 10.83f, 16f, 10f)
            curveTo(16f, 9.17f, 16.67f, 8.5f, 17.5f, 8.5f)
            curveTo(18.33f, 8.5f, 19f, 9.17f, 19f, 10f)
            curveTo(19f, 10.83f, 18.33f, 11.5f, 17.5f, 11.5f)
            close()
        }
    }

    val Sparkle: ImageVector by lazy {
        roundedIcon("Sparkle") {
            moveTo(12f, 2f)
            lineTo(14.4f, 8.6f)
            lineTo(21f, 11f)
            lineTo(14.4f, 13.4f)
            lineTo(12f, 20f)
            lineTo(9.6f, 13.4f)
            lineTo(3f, 11f)
            lineTo(9.6f, 8.6f)
            close()
        }
    }

    val Star: ImageVector by lazy {
        roundedIcon("Star") {
            moveTo(12f, 17.27f)
            lineTo(16.15f, 19.78f)
            curveTo(16.91f, 20.24f, 17.84f, 19.56f, 17.64f, 18.7f)
            lineTo(16.54f, 13.98f)
            lineTo(20.21f, 10.8f)
            curveTo(20.88f, 10.22f, 20.52f, 9.12f, 19.64f, 9.05f)
            lineTo(14.81f, 8.64f)
            lineTo(12.92f, 4.18f)
            curveTo(12.58f, 3.37f, 11.42f, 3.37f, 11.08f, 4.18f)
            lineTo(9.19f, 8.63f)
            lineTo(4.36f, 9.04f)
            curveTo(3.48f, 9.11f, 3.12f, 10.21f, 3.79f, 10.79f)
            lineTo(7.46f, 13.97f)
            lineTo(6.36f, 18.69f)
            curveTo(6.16f, 19.55f, 7.09f, 20.23f, 7.85f, 19.77f)
            lineTo(12f, 17.27f)
            close()
        }
    }

    val Settings: ImageVector by lazy {
        roundedIcon("Settings") {
            moveTo(19.14f, 12.94f)
            curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
            curveTo(19.2f, 11.68f, 19.18f, 11.36f, 19.13f, 11.06f)
            lineTo(21.16f, 9.48f)
            curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
            lineTo(19.36f, 5.55f)
            curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
            lineTo(16.38f, 6.29f)
            curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
            lineTo(14.4f, 2.81f)
            curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
            horizontalLineTo(10.08f)
            curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
            lineTo(9.25f, 5.35f)
            curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
            lineTo(5.24f, 5.33f)
            curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
            lineTo(2.74f, 8.87f)
            curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
            lineTo(4.89f, 11.06f)
            curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12f)
            curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.87f, 12.94f)
            lineTo(2.84f, 14.52f)
            curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
            lineTo(4.64f, 18.45f)
            curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
            lineTo(7.62f, 17.71f)
            curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
            lineTo(9.6f, 21.19f)
            curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
            horizontalLineTo(13.92f)
            curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
            lineTo(14.75f, 18.65f)
            curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
            lineTo(18.76f, 18.67f)
            curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
            lineTo(21.27f, 15.13f)
            curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
            lineTo(19.14f, 12.94f)
            close()
            moveTo(12f, 15.6f)
            curveTo(10.02f, 15.6f, 8.4f, 13.98f, 8.4f, 12f)
            curveTo(8.4f, 10.02f, 10.02f, 8.4f, 12f, 8.4f)
            curveTo(13.98f, 8.4f, 15.6f, 10.02f, 15.6f, 12f)
            curveTo(15.6f, 13.98f, 13.98f, 15.6f, 12f, 15.6f)
            close()
        }
    }

    val Visibility: ImageVector by lazy {
        roundedIcon("Visibility") {
            moveTo(12f, 4.5f)
            curveTo(7f, 4.5f, 2.73f, 7.61f, 1f, 12f)
            curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
            curveTo(17f, 19.5f, 21.27f, 16.39f, 23f, 12f)
            curveTo(21.27f, 7.61f, 17f, 4.5f, 12f, 4.5f)
            close()
            moveTo(12f, 17f)
            curveTo(9.24f, 17f, 7f, 14.76f, 7f, 12f)
            curveTo(7f, 9.24f, 9.24f, 7f, 12f, 7f)
            curveTo(14.76f, 7f, 17f, 9.24f, 17f, 12f)
            curveTo(17f, 14.76f, 14.76f, 17f, 12f, 17f)
            close()
            moveTo(12f, 9f)
            curveTo(10.34f, 9f, 9f, 10.34f, 9f, 12f)
            curveTo(9f, 13.66f, 10.34f, 15f, 12f, 15f)
            curveTo(13.66f, 15f, 15f, 13.66f, 15f, 12f)
            curveTo(15f, 10.34f, 13.66f, 9f, 12f, 9f)
            close()
        }
    }

    val VisibilityOff: ImageVector by lazy {
        roundedIcon("VisibilityOff") {
            moveTo(12f, 7f)
            curveTo(14.76f, 7f, 17f, 9.24f, 17f, 12f)
            curveTo(17f, 12.65f, 16.87f, 13.26f, 16.64f, 13.83f)
            lineTo(19.56f, 16.75f)
            curveTo(21.07f, 15.49f, 22.26f, 13.86f, 22.99f, 12f)
            curveTo(21.26f, 7.61f, 16.99f, 4.5f, 11.99f, 4.5f)
            curveTo(10.59f, 4.5f, 9.25f, 4.75f, 8.01f, 5.2f)
            lineTo(10.17f, 7.36f)
            curveTo(10.74f, 7.13f, 11.35f, 7f, 12f, 7f)
            close()
            moveTo(2.71f, 3.16f)
            curveTo(2.32f, 3.55f, 2.32f, 4.18f, 2.71f, 4.57f)
            lineTo(4.68f, 6.54f)
            curveTo(3.06f, 7.83f, 1.77f, 9.53f, 1f, 12f)
            curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
            curveTo(13.55f, 19.5f, 15.03f, 19.2f, 16.38f, 18.66f)
            lineTo(19.43f, 21.71f)
            curveTo(19.82f, 22.1f, 20.45f, 22.1f, 20.84f, 21.71f)
            curveTo(21.23f, 21.32f, 21.23f, 20.69f, 20.84f, 20.3f)
            lineTo(4.12f, 3.16f)
            curveTo(3.73f, 2.77f, 3.1f, 2.77f, 2.71f, 3.16f)
            close()
            moveTo(12f, 17f)
            curveTo(9.24f, 17f, 7f, 14.76f, 7f, 12f)
            curveTo(7f, 11.18f, 7.2f, 10.41f, 7.55f, 9.73f)
            lineTo(9.08f, 11.26f)
            curveTo(9.03f, 11.5f, 9f, 11.75f, 9f, 12f)
            curveTo(9f, 13.66f, 10.34f, 15f, 12f, 15f)
            curveTo(12.25f, 15f, 12.5f, 14.97f, 12.74f, 14.92f)
            lineTo(14.27f, 16.45f)
            curveTo(13.59f, 16.8f, 12.82f, 17f, 12f, 17f)
            close()
        }
    }

    val ExpandMore: ImageVector by lazy {
        roundedIcon("ExpandMore") {
            moveTo(15.88f, 9.29f)
            lineTo(12f, 13.17f)
            lineTo(8.12f, 9.29f)
            curveTo(7.73f, 8.9f, 7.1f, 8.9f, 6.71f, 9.29f)
            curveTo(6.32f, 9.68f, 6.32f, 10.31f, 6.71f, 10.7f)
            lineTo(11.3f, 15.29f)
            curveTo(11.69f, 15.68f, 12.32f, 15.68f, 12.71f, 15.29f)
            lineTo(17.3f, 10.7f)
            curveTo(17.69f, 10.31f, 17.69f, 9.68f, 17.3f, 9.29f)
            curveTo(16.91f, 8.91f, 16.27f, 8.9f, 15.88f, 9.29f)
            close()
        }
    }

    val Remove: ImageVector by lazy {
        roundedIcon("Remove") {
            moveTo(18f, 13f)
            horizontalLineTo(6f)
            curveTo(5.45f, 13f, 5f, 12.55f, 5f, 12f)
            curveTo(5f, 11.45f, 5.45f, 11f, 6f, 11f)
            horizontalLineTo(18f)
            curveTo(18.55f, 11f, 19f, 11.45f, 19f, 12f)
            curveTo(19f, 12.55f, 18.55f, 13f, 18f, 13f)
            close()
        }
    }

    val SystemUpdate: ImageVector by lazy {
        roundedIcon("SystemUpdate") {
            moveTo(17f, 1.01f)
            lineTo(7f, 1f)
            curveTo(5.9f, 1f, 5f, 1.9f, 5f, 3f)
            verticalLineTo(21f)
            curveTo(5f, 22.1f, 5.9f, 23f, 7f, 23f)
            horizontalLineTo(17f)
            curveTo(18.1f, 23f, 19f, 22.1f, 19f, 21f)
            verticalLineTo(3f)
            curveTo(19f, 1.9f, 18.1f, 1.01f, 17f, 1.01f)
            close()
            moveTo(17f, 19f)
            horizontalLineTo(7f)
            verticalLineTo(5f)
            horizontalLineTo(17f)
            verticalLineTo(19f)
            close()
            moveTo(15.29f, 13f)
            horizontalLineTo(13f)
            verticalLineTo(9f)
            curveTo(13f, 8.45f, 12.55f, 8f, 12f, 8f)
            curveTo(11.45f, 8f, 11f, 8.45f, 11f, 9f)
            verticalLineTo(13f)
            horizontalLineTo(8.71f)
            curveTo(8.26f, 13f, 8.04f, 13.54f, 8.36f, 13.85f)
            lineTo(11.65f, 17.14f)
            curveTo(11.85f, 17.34f, 12.16f, 17.34f, 12.36f, 17.14f)
            lineTo(15.65f, 13.85f)
            curveTo(15.96f, 13.54f, 15.74f, 13f, 15.29f, 13f)
            close()
        }
    }

    val Pets: ImageVector by lazy {
        roundedIcon("Pets") {
            moveTo(4.5f, 9.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 9.5f, 9.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 4.5f, 9.5f)
            close()
            moveTo(9f, 5.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 14f, 5.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 9f, 5.5f)
            close()
            moveTo(14.5f, 9.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 19.5f, 9.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 14.5f, 9.5f)
            close()
            moveTo(17.34f, 14.86f)
            curveTo(16.47f, 13.84f, 15.74f, 12.97f, 14.86f, 11.95f)
            curveTo(14.4f, 11.41f, 13.81f, 11.07f, 13.12f, 10.96f)
            curveTo(12.37f, 10.84f, 11.63f, 10.84f, 10.88f, 10.96f)
            curveTo(10.19f, 11.07f, 9.6f, 11.41f, 9.14f, 11.95f)
            curveTo(8.26f, 12.97f, 7.53f, 13.84f, 6.66f, 14.86f)
            curveTo(5.35f, 16.17f, 3.73f, 17.63f, 4.04f, 19.74f)
            curveTo(4.33f, 20.76f, 5.06f, 21.77f, 6.37f, 22.05f)
            curveTo(7.1f, 22.2f, 9.43f, 21.61f, 11.91f, 21.61f)
            horizontalLineTo(12.09f)
            curveTo(14.57f, 21.61f, 16.9f, 22.2f, 17.63f, 22.05f)
            curveTo(18.94f, 21.77f, 19.67f, 20.76f, 19.96f, 19.74f)
            curveTo(20.27f, 17.63f, 18.65f, 16.17f, 17.34f, 14.86f)
            close()
        }
    }

    val DirectionsCar: ImageVector by lazy {
        roundedIcon("DirectionsCar") {
            moveTo(18.92f, 6.01f)
            curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f)
            horizontalLineTo(6.5f)
            curveTo(5.84f, 5f, 5.29f, 5.42f, 5.08f, 6.01f)
            lineTo(3f, 12f)
            verticalLineTo(20f)
            curveTo(3f, 20.55f, 3.45f, 21f, 4f, 21f)
            horizontalLineTo(5f)
            curveTo(5.55f, 21f, 6f, 20.55f, 6f, 20f)
            verticalLineTo(19f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            curveTo(18f, 20.55f, 18.45f, 21f, 19f, 21f)
            horizontalLineTo(20f)
            curveTo(20.55f, 21f, 21f, 20.55f, 21f, 20f)
            verticalLineTo(12f)
            lineTo(18.92f, 6.01f)
            close()
            moveTo(6.85f, 7f)
            horizontalLineTo(17.14f)
            lineTo(18.22f, 10.11f)
            horizontalLineTo(5.77f)
            lineTo(6.85f, 7f)
            close()
            moveTo(7.5f, 16f)
            curveTo(6.67f, 16f, 6f, 15.33f, 6f, 14.5f)
            curveTo(6f, 13.67f, 6.67f, 13f, 7.5f, 13f)
            curveTo(8.33f, 13f, 9f, 13.67f, 9f, 14.5f)
            curveTo(9f, 15.33f, 8.33f, 16f, 7.5f, 16f)
            close()
            moveTo(16.5f, 16f)
            curveTo(15.67f, 16f, 15f, 15.33f, 15f, 14.5f)
            curveTo(15f, 13.67f, 15.67f, 13f, 16.5f, 13f)
            curveTo(17.33f, 13f, 18f, 13.67f, 18f, 14.5f)
            curveTo(18f, 15.33f, 17.33f, 16f, 16.5f, 16f)
            close()
        }
    }

    val MenuBook: ImageVector by lazy {
        roundedIcon("MenuBook") {
            moveTo(21f, 5f)
            curveTo(19.89f, 4.65f, 18.67f, 4.5f, 17.5f, 4.5f)
            curveTo(15.55f, 4.5f, 13.45f, 4.9f, 12f, 6f)
            curveTo(10.55f, 4.9f, 8.45f, 4.5f, 6.5f, 4.5f)
            curveTo(4.55f, 4.5f, 2.45f, 4.9f, 1f, 6f)
            verticalLineTo(19.65f)
            curveTo(1f, 20.14f, 1.4f, 20.5f, 1.88f, 20.5f)
            curveTo(2.03f, 20.5f, 2.18f, 20.46f, 2.31f, 20.39f)
            curveTo(3.6f, 19.72f, 5.14f, 19.5f, 6.5f, 19.5f)
            curveTo(8.45f, 19.5f, 10.55f, 19.9f, 12f, 21f)
            curveTo(13.35f, 20.15f, 15.8f, 19.5f, 17.5f, 19.5f)
            curveTo(18.88f, 19.5f, 20.39f, 19.72f, 21.69f, 20.39f)
            curveTo(22.25f, 20.68f, 23f, 20.28f, 23f, 19.65f)
            verticalLineTo(6f)
            curveTo(22.4f, 5.55f, 21.75f, 5.25f, 21f, 5f)
            close()
            moveTo(21f, 18.5f)
            curveTo(19.9f, 18.15f, 18.7f, 18f, 17.5f, 18f)
            curveTo(15.8f, 18f, 13.35f, 18.65f, 12f, 19.5f)
            verticalLineTo(8f)
            curveTo(13.35f, 7.15f, 15.8f, 6.5f, 17.5f, 6.5f)
            curveTo(18.7f, 6.5f, 19.9f, 6.65f, 21f, 7f)
            verticalLineTo(18.5f)
            close()
        }
    }

    val LocalCafe: ImageVector by lazy {
        roundedIcon("LocalCafe") {
            moveTo(20f, 3f)
            horizontalLineTo(4f)
            verticalLineTo(13f)
            curveTo(4f, 15.21f, 5.79f, 17f, 8f, 17f)
            horizontalLineTo(14f)
            curveTo(16.21f, 17f, 18f, 15.21f, 18f, 13f)
            verticalLineTo(10f)
            horizontalLineTo(20f)
            curveTo(21.1f, 10f, 22f, 9.1f, 22f, 8f)
            verticalLineTo(5f)
            curveTo(22f, 3.9f, 21.1f, 3f, 20f, 3f)
            close()
            moveTo(20f, 8f)
            horizontalLineTo(18f)
            verticalLineTo(5f)
            horizontalLineTo(20f)
            verticalLineTo(8f)
            close()
            moveTo(3f, 21f)
            horizontalLineTo(19f)
            curveTo(19.55f, 21f, 20f, 20.55f, 20f, 20f)
            curveTo(20f, 19.45f, 19.55f, 19f, 19f, 19f)
            horizontalLineTo(3f)
            curveTo(2.45f, 19f, 2f, 19.45f, 2f, 20f)
            curveTo(2f, 20.55f, 2.45f, 21f, 3f, 21f)
            close()
        }
    }

    val Build: ImageVector by lazy {
        roundedIcon("Build") {
            moveTo(22.7f, 19f)
            lineTo(13.6f, 9.9f)
            curveTo(14.5f, 7.6f, 14f, 4.9f, 12.1f, 3f)
            curveTo(10.1f, 1f, 7.1f, 0.6f, 4.7f, 1.7f)
            lineTo(9f, 6f)
            lineTo(6f, 9f)
            lineTo(1.6f, 4.7f)
            curveTo(0.4f, 7.1f, 0.9f, 10.1f, 2.9f, 12.1f)
            curveTo(4.8f, 14f, 7.5f, 14.5f, 9.8f, 13.6f)
            lineTo(18.9f, 22.7f)
            curveTo(19.3f, 23.1f, 19.9f, 23.1f, 20.3f, 22.7f)
            lineTo(22.6f, 20.4f)
            curveTo(23.1f, 20f, 23.1f, 19.3f, 22.7f, 19f)
            close()
        }
    }

    val Archive: ImageVector by lazy {
        roundedIcon("Archive") {
            moveTo(20.54f, 5.23f)
            lineTo(19.15f, 3.55f)
            curveTo(18.88f, 3.21f, 18.47f, 3f, 18f, 3f)
            horizontalLineTo(6f)
            curveTo(5.53f, 3f, 5.12f, 3.21f, 4.84f, 3.55f)
            lineTo(3.46f, 5.23f)
            curveTo(3.17f, 5.57f, 3f, 6.02f, 3f, 6.5f)
            verticalLineTo(19f)
            curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
            horizontalLineTo(19f)
            curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
            verticalLineTo(6.5f)
            curveTo(21f, 6.02f, 20.83f, 5.57f, 20.54f, 5.23f)
            close()
            moveTo(12f, 17.5f)
            lineTo(6.5f, 12f)
            horizontalLineTo(10f)
            verticalLineTo(10f)
            horizontalLineTo(14f)
            verticalLineTo(12f)
            horizontalLineTo(17.5f)
            lineTo(12f, 17.5f)
            close()
            moveTo(5.12f, 5f)
            lineTo(5.93f, 4f)
            horizontalLineTo(17.93f)
            lineTo(18.87f, 5f)
            horizontalLineTo(5.12f)
            close()
        }
    }

    val OutOfStock: ImageVector by lazy {
        roundedIcon("OutOfStock") {
            moveTo(4.47f, 21f)
            horizontalLineTo(19.53f)
            curveTo(21.07f, 21f, 22.03f, 19.33f, 21.26f, 18f)
            lineTo(13.73f, 4.99f)
            curveTo(12.96f, 3.66f, 11.04f, 3.66f, 10.27f, 4.99f)
            lineTo(2.74f, 18f)
            curveTo(1.97f, 19.33f, 2.93f, 21f, 4.47f, 21f)
            close()
            moveTo(12f, 14f)
            curveTo(11.45f, 14f, 11f, 13.55f, 11f, 13f)
            verticalLineTo(11f)
            curveTo(11f, 10.45f, 11.45f, 10f, 12f, 10f)
            curveTo(12.55f, 10f, 13f, 10.45f, 13f, 11f)
            verticalLineTo(13f)
            curveTo(13f, 13.55f, 12.55f, 14f, 12f, 14f)
            close()
            moveTo(13f, 18f)
            horizontalLineTo(11f)
            verticalLineTo(16f)
            horizontalLineTo(13f)
            verticalLineTo(18f)
            close()
        }
    }

    data class CategoryIconOption(
        val key: String,
        val label: String,
    )

    val SelectableCategoryIcons: List<CategoryIconOption> = listOf(
        CategoryIconOption("tag", "Geral"),
        CategoryIconOption("shopping_cart", "Mercado"),
        CategoryIconOption("home", "Casa"),
        CategoryIconOption("devices", "Tech"),
        CategoryIconOption("checkroom", "Moda"),
        CategoryIconOption("medical_services", "Saúde"),
        CategoryIconOption("fitness_center", "Esporte"),
        CategoryIconOption("sports_esports", "Lazer"),
        CategoryIconOption("pets", "Pets"),
        CategoryIconOption("directions_car", "Auto"),
        CategoryIconOption("menu_book", "Estudos"),
        CategoryIconOption("local_cafe", "Café"),
        CategoryIconOption("build", "Ferramentas"),
    )

    val SelectableCategoryColors: List<String> = listOf(
        "#2E7D32",
        "#00897B",
        "#1565C0",
        "#5E35B1",
        "#8E24AA",
        "#C62828",
        "#EF6C00",
        "#AD1457",
        "#4E342E",
        "#455A64",
    )

    fun categoryIconFor(iconName: String): ImageVector = when (iconName.trim().lowercase()) {
        "shopping_cart" -> ShoppingCart
        "home" -> Home
        "devices" -> Devices
        "checkroom" -> Checkroom
        "medical_services" -> MedicalServices
        "fitness_center" -> FitnessCenter
        "sports_esports" -> SportsEsports
        "pets" -> Pets
        "directions_car" -> DirectionsCar
        "menu_book" -> MenuBook
        "local_cafe" -> LocalCafe
        "build" -> Build
        else -> Tag
    }
}
