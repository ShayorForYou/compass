package com.shayor.compass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.shayor.compass.ui.kit.AngleReading
import com.shayor.compass.ui.kit.GoldChip
import com.shayor.compass.ui.kit.Label
import com.shayor.compass.ui.kit.Motion
import com.shayor.compass.ui.kit.Shapes
import com.shayor.compass.ui.kit.Tone
import com.shayor.compass.ui.kit.TopBar
import com.shayor.compass.ui.kit.Type
import com.shayor.compass.ui.kit.enter
import com.shayor.compass.ui.kit.glass
import com.shayor.compass.ui.kit.rememberIntro
import com.shayor.compass.ui.kit.tile
import kotlin.math.asin
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_TILT = 20.0
private val REACH = sin(Math.toRadians(MAX_TILT)).toFloat()

private fun tenths(v: Float) = (Math.toDegrees(asin(v.coerceIn(-1f, 1f).toDouble())) * 10).roundToInt()

/** Full-screen surface level. The bubble floats to the highest point; everything moves as layers or in draw. */
@Composable
fun LevelScreen(live: LiveReadings, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val intro = rememberIntro()
    val total = remember { derivedStateOf { tenths(hypot(live.tiltX, live.tiltY)) } }
    var level by remember { mutableStateOf(total.value < 5) }
    // Level below 0.5°, and no longer above 0.7°, so it never flickers in between.
    LaunchedEffect(total) { snapshotFlow { total.value }.collect { level = it < if (level) 8 else 5 } }
    val gold = animateFloatAsState(if (level) 1f else 0f, Motion.soft(), label = "level")

    Column(modifier.padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(14.dp)) {
        TopBar("Surface level", onBack, { live.heading }, Modifier.enter(intro, 0))
        Column(
            Modifier.weight(1f).fillMaxWidth().enter(intro, 1).glass(Shapes.Panel).padding(top = 24.dp, start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GoldChip(if (level) "Level" else "Tilted", up = level)
            Spacer(Modifier.height(4.dp))
            AngleReading({ total.value }, Type.Hero, Modifier.fillMaxWidth(), centred = true)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                Disc(live, gold, Modifier.size(minOf(maxWidth, maxHeight, 420.dp)))
            }
        }
        Row(Modifier.fillMaxWidth().enter(intro, 2), Arrangement.spacedBy(8.dp)) {
            Axis("Pitch", { live.tiltY }, Modifier.weight(1f))
            Axis("Roll", { live.tiltX }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Disc(live: LiveReadings, gold: State<Float>, modifier: Modifier) {
    Box(modifier.glass(Shapes.Disc), Alignment.Center) {
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val r = size.minDimension / 2
            val hair = 1.dp.toPx()
            val target = r * 0.205f
            // Where the middle of the bubble sits at 5, 10 and 15 degrees.
            for (deg in 5..15 step 5) {
                val ring = travel(r) * sin(Math.toRadians(deg.toDouble())).toFloat() / REACH
                if (ring > target) drawCircle(Tone.Muted, ring, style = Stroke(hair), alpha = 0.38f)
            }
            for (way in arrayOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f))) {
                drawLine(Tone.Muted, center + way * (target + 5.dp.toPx()), center + way * (r * 0.92f), hair, alpha = 0.45f)
            }
            drawCircle(Tone.Ink, target, style = Stroke(hair * 1.5f))
        })
        // Closes around the disc once the surface is level.
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val t = gold.value.coerceIn(0f, 1f)
            if (t > 0f) {
                val inset = 1.5.dp.toPx()
                drawArc(
                    Tone.GoldLine, -90f - 180f * t, 360f * t, false, Offset(inset, inset),
                    Size(size.width - inset * 2, size.height - inset * 2), alpha = (t * 4).coerceAtMost(1f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        })
        Box(
            Modifier
                .fillMaxSize(BUBBLE)
                .graphicsLayer {
                    val r = size.width / BUBBLE / 2
                    val x = live.tiltX / REACH
                    val y = -live.tiltY / REACH
                    val reach = travel(r) / maxOf(1f, hypot(x, y))
                    translationX = x * reach
                    translationY = y * reach
                }
                .tile(Shapes.Disc, lift = 18.dp) { lerp(Tone.Ink, Tone.GoldLine, gold.value.coerceIn(0f, 1f)) }
                .drawBehind {
                    drawCircle(Color.White, size.width * 0.11f, Offset(size.width * 0.36f, size.height * 0.33f), alpha = 0.55f)
                },
        )
    }
}

/** Bubble diameter as a part of the disc's. */
private const val BUBBLE = 0.155f

private fun travel(radius: Float) = radius * (1f - BUBBLE - 0.03f)

@Composable
private fun Axis(name: String, value: () -> Float, modifier: Modifier) {
    Column(modifier.glass(Shapes.Card).padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Label(name, style = Type.Small) { Tone.Muted }
            val shown = remember { derivedStateOf { tenths(value()) } }
            AngleReading({ shown.value }, Type.Large, Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().height(14.dp), Alignment.Center) {
            Spacer(Modifier.fillMaxSize().drawBehind {
                val h = 6.dp.toPx()
                drawRoundRect(Tone.Track, Offset(0f, center.y - h / 2), Size(size.width, h), CornerRadius(h / 2))
                drawLine(Tone.Muted, Offset(center.x, 0f), Offset(center.x, size.height), 1.5.dp.toPx())
            })
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = (value() / REACH).coerceIn(-1f, 1f) * (size.width - size.height) / 2 }
                    .drawBehind { drawCircle(Tone.GoldLine, size.height / 2) },
            )
        }
    }
}
