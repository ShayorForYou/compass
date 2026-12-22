package com.shayor.compass.ui.kit

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Line icons on a 24x24 grid. */
object Line {
    const val Tune = "M4 8H12.4M17.6 8H20M4 16H6.4M11.6 16H20M15 5.4a2.6 2.6 0 1 0 0 5.2a2.6 2.6 0 1 0 0-5.2M9 13.4a2.6 2.6 0 1 0 0 5.2a2.6 2.6 0 1 0 0-5.2"
    const val Back = "M14 6.5L8.5 12L14 17.5"
    const val Close = "M6.5 6.5L17.5 17.5M17.5 6.5L6.5 17.5"
    const val Chevron = "M10 6.5L15.5 12L10 17.5"
    const val North = "M12 3L17.5 20L12 16.5L6.5 20Z"
    const val Pulse = "M9 5H15V19H9ZM5.5 9V15M2.8 10.8V13.2M18.5 9V15M21.2 10.8V13.2"
    const val Wave = "M3 12c2.2-6 4.5-6 6.5 0s4.3 6 6.5 0s3.5-5 5-3"
    const val Screen = "M7 3.5H17V20.5H7ZM10.5 17.5H13.5"
    const val Eight = "M12 12C9.500 8.500 7.700 7.800 6.200 7.800a4.200 4.200 0 0 0 0 8.400c1.500 0 3.300-0.700 5.800-4.200s4.300-4.200 5.800-4.200a4.200 4.200 0 0 1 0 8.400c-1.500 0-3.300-0.700-5.800-4.200Z"
    const val Pin = "M12 21c-4.500-4.800-6.700-8.200-6.700-11.200a6.700 6.700 0 0 1 13.400 0c0 3-2.200 6.400-6.700 11.200ZM12 7.500a2.300 2.300 0 1 0 0 4.600a2.300 2.300 0 1 0 0-4.600"
}

@Composable
fun Glyph(icon: String, modifier: Modifier = Modifier, size: Dp = 20.dp, color: () -> Color = { Tone.Ink }) {
    Spacer(modifier.size(size).drawWithCache {
        val u = this.size.width / 24f
        val path = PathParser().parsePathString(icon).toPath().apply { transform(Matrix().apply { scale(u, u) }) }
        val stroke = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        onDrawBehind { drawPath(path, color(), style = stroke) }
    })
}

