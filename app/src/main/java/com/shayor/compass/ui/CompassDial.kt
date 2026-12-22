package com.shayor.compass.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.shayor.compass.ui.kit.Shapes
import com.shayor.compass.ui.kit.Tone
import com.shayor.compass.ui.kit.Type
import com.shayor.compass.ui.kit.glass
import com.shayor.compass.ui.kit.painted
import com.shayor.compass.ui.kit.tile
import kotlin.math.abs

private val LABELS = arrayOf("N", "30", "60", "E", "120", "150", "S", "210", "240", "W", "300", "330")

/**
 * Glass disc with a turning ring. The ring's ticks and labels are drawn once into an offscreen texture and the texture
 * is rotated, so a heading change costs one layer transform and one short arc.
 */
@Composable
fun CompassDial(live: LiveReadings, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    Box(modifier.glass(Shapes.Disc), Alignment.Center) {
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = -live.heading
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val r = size.minDimension / 2
                    val tickR = r * 0.935f
                    val labelR = r * 0.72f
                    val cardinal = Type.Cardinal.copy(fontSize = (r * 0.108f).toSp())
                    val number = Type.Meta.copy(fontSize = (r * 0.074f).toSp())
                    val layouts = Array(LABELS.size) { measurer.measure(LABELS[it], if (it % 3 == 0) cardinal else number) }
                    val badge = r * 0.155f
                    val badgeShape = Path().apply { addOutline(Shapes.Chip.createOutline(Size(badge, badge), layoutDirection, this@drawWithCache)) }
                    val hair = 1.dp.toPx()
                    onDrawBehind {
                        val ink = Tone.Ink
                        val muted = Tone.Muted
                        // 2° minor and 10° major ticks.
                        for (deg in 0 until 360 step 2) {
                            val major = deg % 10 == 0
                            rotate(deg.toFloat()) {
                                drawLine(
                                    if (major) ink else muted,
                                    Offset(center.x, center.y - tickR),
                                    Offset(center.x, center.y - tickR + r * (if (major) 0.063f else 0.038f)),
                                    if (major) hair * 1.4f else hair, StrokeCap.Round, alpha = if (major) 1f else 0.5f,
                                )
                            }
                        }
                        for (i in LABELS.indices) rotate(i * 30f) {
                            val l = layouts[i]
                            if (i == 0) translate(center.x - badge / 2, center.y - labelR - badge / 2) { drawPath(badgeShape, Tone.Gold) }
                            drawText(
                                l, if (i == 0) Tone.OnGold else if (i % 3 == 0) ink else muted,
                                Offset(center.x - l.size.width / 2f, center.y - labelR - l.size.height / 2f),
                            )
                        }
                    }
                },
        )
        // How far, and which way, north is: a gold arc from the marker to N.
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawWithCache {
                    val inset = 5.dp.toPx()
                    val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    onDrawBehind {
                        val toNorth = shortestDelta(live.heading, 0f)
                        // Facing south the arc changes sides; it fades out and in there instead of jumping.
                        val alpha = ((180f - abs(toNorth)) / 14f).coerceIn(0f, 1f)
                        drawArc(
                            Tone.GoldLine, -90f, toNorth, false,
                            Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), alpha, stroke,
                        )
                    }
                },
        )
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val r = size.minDimension / 2
            drawCircle(Tone.Muted, r * 0.53f, style = Stroke(1.dp.toPx()), alpha = 0.22f)
            drawLine(Tone.Ink, Offset(center.x, r * 0.03f), Offset(center.x, r * 0.185f), 3.dp.toPx(), StrokeCap.Round)
        })
        // Lights up behind the needle as it comes to face north.
        Spacer(
            Modifier
                .fillMaxSize(0.72f)
                .graphicsLayer { alpha = (1f - abs(shortestDelta(live.heading, 0f)) / 9f).coerceIn(0f, 1f) }
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            0.45f to Tone.Gold.copy(alpha = 0.75f), 0.7f to Tone.Gold.copy(alpha = 0.25f), 1f to Tone.Gold.copy(alpha = 0f),
                        ),
                    )
                },
        )
        Needle(Modifier.fillMaxSize(0.367f).tile(Shapes.Disc, lift = 14.dp))
    }
}

/** The fixed arrow, one half in ink and one in gold. */
@Composable
private fun Needle(modifier: Modifier) {
    Spacer(modifier.drawWithCache {
        val u = size.width / 116f
        fun wing(side: Float) = Path().apply {
            moveTo(58 * u, 27 * u)
            lineTo((58 + 22 * side) * u, 85 * u)
            lineTo(58 * u, 74 * u)
            close()
        }
        val left = wing(-1f)
        val right = wing(1f)
        val soften = Stroke(3.5f * u, join = StrokeJoin.Round)
        painted(0) {
            drawPath(left, Tone.Ink, style = Fill)
            drawPath(left, Tone.Ink, style = soften)
            drawPath(right, Tone.Gold, style = Fill)
            drawPath(right, Tone.Gold, style = soften)
        }
    })
}
