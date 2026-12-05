package com.ratiod.portalprobe.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

class LucideIconData(val name: String, val paths: List<String>) {
    val parsed: List<Path> by lazy { paths.map { PathParser().parsePathString(it).toPath() } }
}

/**
 * Draws a Lucide icon exactly like lucide-react: a 24x24 viewBox, round caps
 * and joins, stroke width in viewBox units (so it scales with [size]).
 */
@Composable
fun LucideIcon(
    icon: LucideIconData,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    strokeWidth: Float = 2f,
    fill: Color = Color.Transparent,
) {
    val paths = remember(icon) { icon.parsed }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            paths.forEach { p ->
                if (fill.alpha > 0f) drawPath(p, fill, style = Fill)
                drawPath(p, tint, style = stroke)
            }
        }
    }
}
