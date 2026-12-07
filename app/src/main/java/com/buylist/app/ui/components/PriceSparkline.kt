package com.buylist.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.buylist.app.model.PriceSnapshot
import kotlin.math.roundToInt

fun computePriceDeltaPercent(snapshots: List<PriceSnapshot>): Int? {
    if (snapshots.size < 2) return null
    val first = snapshots.first().priceCents
    val latest = snapshots.last().priceCents
    if (first <= 0L || first == latest) return null
    return (((latest - first).toDouble() / first.toDouble()) * 100.0).roundToInt()
}

@Composable
fun PriceSparkline(
    snapshots: List<PriceSnapshot>,
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    height: Dp = 24.dp,
    positiveDropColor: Color = MaterialTheme.colorScheme.primary,
    negativeRiseColor: Color = MaterialTheme.colorScheme.error,
    neutralColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (snapshots.size < 2) return

    val first = snapshots.first().priceCents
    val last = snapshots.last().priceCents
    val lineColor = when {
        last < first -> positiveDropColor
        last > first -> negativeRiseColor
        else -> neutralColor
    }

    Canvas(
        modifier = modifier
            .width(width)
            .height(height),
    ) {
        val minVal = snapshots.minOf { it.priceCents }
        val maxVal = snapshots.maxOf { it.priceCents }
        val range = (maxVal - minVal).coerceAtLeast(1L)
        val padY = size.height * 0.14f
        val usableH = size.height - padY * 2f
        val stepX = size.width / (snapshots.size - 1).coerceAtLeast(1)

        val points = snapshots.mapIndexed { idx, snap ->
            val norm = (snap.priceCents - minVal).toFloat() / range.toFloat()
            val x = idx * stepX
            val y = size.height - padY - (norm * usableH)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.24f),
                    Color.Transparent,
                ),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawCircle(
            color = lineColor,
            radius = 2.8.dp.toPx(),
            center = points.last(),
        )
    }
}
