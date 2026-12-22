package com.shayor.compass.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.cos
import kotlin.math.sin

private const val RAD = (Math.PI / 180).toFloat()

/**
 * The light behind every screen. It lives outside navigation and stays exactly where it is when screens change. The
 * gold light stands where north is and circles the screen as the phone turns; the others never move.
 *
 * The still lights are kept as one picture, so a turning phone costs the GPU a single copy and the gold light rather
 * than four full-screen gradients. The gold light is recorded once and then only moved as a layer.
 */
@Composable
fun Backdrop(heading: () -> Float) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val base = Brush.verticalGradient(Tone.Base)
                onDrawBehind { drawRect(base) }
            },
    ) {
        Light(0.52f, { Tone.GlowBlue }) { Offset(0.05f, 0.34f) }
        Light(0.40f, { Tone.GlowWhite }) { Offset(0.55f, 0.72f) }
    }
    Light(0.38f, { Tone.GlowGold }) {
        val a = -heading() * RAD
        Offset(0.5f + 0.55f * sin(a), 0.5f - 0.39f * cos(a))
    }
}

@Composable
private fun Light(reach: Float, color: () -> Color, position: () -> Offset) {
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = position()
                translationX = p.x * size.width
                translationY = p.y * size.height
            }
            .drawBehind {
                val c = color()
                val radius = size.maxDimension * reach
                drawCircle(
                    Brush.radialGradient(
                        0f to c, 0.45f to c.copy(alpha = c.alpha * 0.5f), 1f to c.copy(alpha = 0f),
                        center = Offset.Zero, radius = radius,
                    ),
                    radius, Offset.Zero,
                )
            },
    )
}
