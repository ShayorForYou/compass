package com.shayor.compass.ui

import android.hardware.SensorManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shayor.compass.ui.kit.InkButton
import com.shayor.compass.ui.kit.Label
import com.shayor.compass.ui.kit.Motion
import com.shayor.compass.ui.kit.PILL
import com.shayor.compass.ui.kit.Reading
import com.shayor.compass.ui.kit.Shapes
import com.shayor.compass.ui.kit.Tone
import com.shayor.compass.ui.kit.TopBar
import com.shayor.compass.ui.kit.Type
import com.shayor.compass.ui.kit.enter
import com.shayor.compass.ui.kit.glass
import com.shayor.compass.ui.kit.rememberIntro
import com.shayor.compass.ui.kit.tile
import com.shayor.compass.ui.kit.tracedBy
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Calibration guide. Android calibrates the magnetometer itself as the phone moves; this screen shows how, watches the
 * reported accuracy, and finishes on its own once accuracy improves to HIGH while it is open.
 */
@Composable
fun CalibrationScreen(
    readouts: Readouts, live: LiveReadings, hapticsEnabled: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier,
) {
    val intro = rememberIntro()
    val state = readouts.accuracy
    val high = state.level == SensorManager.SENSOR_STATUS_ACCURACY_HIGH
    val view = LocalView.current
    val finish by rememberUpdatedState(onDone)

    // Only auto-finish on an improvement seen while open – if it was already HIGH, let the user close it.
    var sawImprovable by remember { mutableStateOf(!high) }
    LaunchedEffect(high) { if (!high) sawImprovable = true }
    val calibrated = sawImprovable && high
    LaunchedEffect(calibrated) {
        if (calibrated) {
            if (hapticsEnabled) {
                view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                    else HapticFeedbackConstants.VIRTUAL_KEY
                )
            }
            delay(1700)
            finish()
        }
    }
    val progress = animateFloatAsState(
        when {
            high -> 1f
            state.isPoor -> 0.2f
            else -> 0.62f
        },
        tween(1100, easing = Motion.Out), label = "progress",
    )
    val alert by animateFloatAsState(if (state.isPoor) 1f else 0f, tween(400), label = "alert")

    Column(modifier.padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(14.dp)) {
        TopBar("Calibrate compass", onDone, { live.heading }, Modifier.enter(intro, 0))
        Box(Modifier.weight(1f).fillMaxWidth().enter(intro, 1)) {
            AnimatedContent(
                calibrated,
                Modifier.padding(bottom = PILL / 2).fillMaxSize().glass(Shapes.Panel).tracedBy(progress, Shapes.Panel).padding(20.dp),
                transitionSpec = { fadeIn(tween(260, 80)) togetherWith fadeOut(tween(160)) },
                contentAlignment = Alignment.Center, label = "calibration",
            ) { done ->
                Column(Modifier.fillMaxSize(), Arrangement.spacedBy(28.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    if (done) {
                        Success()
                        Label("Compass calibrated", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Type.Large)
                    } else {
                        FigureEight(Modifier.weight(1f, fill = false).widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1.7f))
                        Label(
                            if (state.interference) {
                                "The magnetic field here doesn't match Earth's. Move away from metal, magnets and " +
                                    "electronics (or remove a magnetic case), then calibrate again."
                            } else {
                                "Move your phone in a figure-8 a few times, tilting as you go. " +
                                    "Keep clear of magnets, metal and electronics."
                            },
                            Modifier.widthIn(max = 300.dp), align = TextAlign.Center, maxLines = 9,
                        )
                    }
                }
            }
            AccuracyReadout(state, Modifier.align(Alignment.BottomCenter)) { alert }
        }
        Row(Modifier.fillMaxWidth().enter(intro, 2), Arrangement.spacedBy(8.dp)) {
            Reading("Field here", Modifier.weight(1f)) {
                Label(if (state.fieldUt > 0f) "${state.fieldUt.roundToInt()} µT" else "—", style = Type.Large)
            }
            if (!state.expectedUt.isNaN()) Reading("Expected", Modifier.weight(1f)) {
                Label("${state.expectedUt.roundToInt()} µT", style = Type.Large)
            }
        }
        InkButton("Done", Modifier.enter(intro, 3), onClick = onDone)
    }
}

/** A tile that springs in, then a check mark that draws itself. */
@Composable
private fun Success() {
    val pop = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.55f, 300f)) }
    LaunchedEffect(Unit) {
        delay(170)
        tick.animateTo(1f, tween(460, easing = Motion.InOut))
    }
    Spacer(
        Modifier
            .size(104.dp)
            .graphicsLayer {
                val t = pop.value
                scaleX = 0.5f + 0.5f * t
                scaleY = scaleX
                rotationZ = -30f * (1f - t)
                alpha = t.coerceIn(0f, 1f)
            }
            .tile(Shapes.Panel, lift = 20.dp) { Tone.Ink }
            .drawWithCache {
                val u = size.width / 104f
                val a = Offset(36 * u, 53 * u)
                val b = Offset(47 * u, 64 * u)
                val c = Offset(68 * u, 40 * u)
                val first = (b - a).getDistance()
                val second = (c - b).getDistance()
                onDrawBehind {
                    val way = tick.value * (first + second)
                    if (way > 0f) {
                        val w = 5 * u
                        drawLine(Tone.Gold, a, a + (b - a) * (way / first).coerceAtMost(1f), w, StrokeCap.Round)
                        if (way > first) drawLine(Tone.Gold, b, b + (c - b) * ((way - first) / second), w, StrokeCap.Round)
                    }
                }
            },
    )
}

/** A phone gliding along a lemniscate, leaving a fading gold trail. Lives only while the guide is on screen. */
@Composable
private fun FigureEight(modifier: Modifier) {
    val progress = rememberInfiniteTransition(label = "figure8")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "t")
    Box(modifier, Alignment.Center) {
        // The track and trail share the curve; the phone is a layer of its own, so its shadow is rendered once.
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawWithCache {
            val a = reach(size)
            val path = Path().apply {
                for (i in 0 until 120) {
                    val p = center(size) + curve(i / 120f, a)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            val dash = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx())))
            onDrawBehind {
                drawPath(path, Tone.Muted, alpha = 0.7f, style = dash)
                for (k in 14 downTo 1) {
                    val fade = 1f - k / 15f
                    drawCircle(Tone.GoldLine, 5.dp.toPx() * (0.35f + 0.65f * fade), center + curve(progress.value - k * 0.011f, a), alpha = 0.55f * fade)
                }
            }
        })
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val a = reach(size)
                    val p = curve(progress.value, a)
                    val ahead = curve(progress.value + 0.002f, a)
                    translationX = p.x
                    translationY = p.y
                    rotationZ = Math.toDegrees(atan2(ahead.y - p.y, kotlin.math.abs(ahead.x - p.x)).toDouble()).toFloat() * 0.4f
                }
                .drawWithCache {
                    val phone = Size(30.dp.toPx(), 52.dp.toPx())
                    val at = center(size) - Offset(phone.width / 2, phone.height / 2)
                    val rim = 3.dp.toPx()
                    onDrawBehind {
                        drawRoundRect(Tone.Ink, at, phone, CornerRadius(9.dp.toPx()))
                        drawRoundRect(
                            Tone.Gold, at + Offset(rim, rim), Size(phone.width - rim * 2, phone.height - rim * 2), CornerRadius(6.dp.toPx()),
                        )
                    }
                },
        )
    }
}

private fun center(size: Size) = Offset(size.width / 2, size.height / 2)

private fun reach(size: Size) = min(size.width * 0.44f, size.height * 0.9f)

private fun curve(t: Float, a: Float): Offset {
    val theta = t * 2f * PI.toFloat()
    val s = sin(theta)
    val d = 1f + s * s
    return Offset(a * cos(theta) / d, a * 1.25f * s * cos(theta) / d)
}
