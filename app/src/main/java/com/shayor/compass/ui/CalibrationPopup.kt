package com.shayor.compass.ui

import android.hardware.SensorManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.compass.ui.kit.Bars
import com.shayor.compass.ui.kit.IconButton
import com.shayor.compass.ui.kit.Label
import com.shayor.compass.ui.kit.Line
import com.shayor.compass.ui.kit.Motion
import com.shayor.compass.ui.kit.RollingLabel
import com.shayor.compass.ui.kit.Shapes
import com.shayor.compass.ui.kit.Tone
import com.shayor.compass.ui.kit.Type
import com.shayor.compass.ui.kit.glass
import com.shayor.compass.ui.kit.tile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Calibration guide that slides up over the running compass. Nothing of it is composed while it is closed, and opening
 * it only moves one layer.
 */
@Composable
fun CalibrationPopup(open: Boolean, readouts: Readouts, hapticsEnabled: Boolean, onClose: () -> Unit) {
    var mounted by remember { mutableStateOf(false) }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            mounted = true
            shown.animateTo(1f, Motion.soft())
        } else if (mounted) {
            shown.animateTo(0f, tween(260, easing = Motion.InOut))
            mounted = false
        }
    }
    if (!open && !mounted) return

    // How far a back swipe has pulled the popup down.
    val pull = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = open) { swipe ->
        try {
            swipe.collect { pull.snapTo(it.progress) }
            onClose()
        } catch (e: CancellationException) {
            scope.launch { pull.animateTo(0f, Motion.soft()) }
            throw e
        }
    }
    // A popup reopened while it was still sliding away starts from its full height again.
    LaunchedEffect(open) { if (open) pull.snapTo(0f) }

    Box(Modifier.fillMaxSize()) {
        Spacer(
            Modifier
                .fillMaxSize()
                .pointerInput(onClose) { detectTapGestures { onClose() } }
                .drawBehind { drawRect(Tone.Scrim, alpha = shown.value.coerceIn(0f, 1f) * (1f - 0.4f * pull.value)) },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    translationY = (1f - shown.value) * (size.height + 48.dp.toPx()) + pull.value * 72.dp.toPx()
                }
                .safeDrawingPadding()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp)
                .widthIn(max = 452.dp)
                .fillMaxWidth()
                .tile(Shapes.Sheet, lift = 24.dp) { Tone.Sheet }
                .glass(Shapes.Sheet, 0.4f)
                .pointerInput(Unit) { } // keeps touches from closing the popup
                .semantics { paneTitle = "Calibrate compass" }
                .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 22.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Label("Calibrate compass", Modifier.weight(1f).semantics { heading() }, Type.Title)
                IconButton(Line.Close, "Close", onClick = onClose)
            }
            Calibration(
                open, readouts.accuracy, hapticsEnabled, onClose,
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(end = 6.dp).fillMaxWidth().heightIn(min = 320.dp),
            )
        }
    }
}

private enum class Stage { Guide, Interference, Done }

/**
 * Android calibrates the magnetometer itself as the phone moves. This shows how, follows the reported accuracy, and
 * closes the popup once accuracy has improved to HIGH.
 */
@Composable
private fun Calibration(open: Boolean, state: AccuracyState, hapticsEnabled: Boolean, onClose: () -> Unit, modifier: Modifier) {
    val high = state.level == SensorManager.SENSOR_STATUS_ACCURACY_HIGH
    val view = LocalView.current
    val finish by rememberUpdatedState(onClose)

    // Only closes by itself on an improvement seen while open. If accuracy was already HIGH, the user closes it.
    var sawImprovable by remember { mutableStateOf(!high) }
    LaunchedEffect(high) { if (!high) sawImprovable = true }
    val calibrated = sawImprovable && high
    LaunchedEffect(calibrated, open) {
        if (calibrated && open) {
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

    Box(modifier, Alignment.Center) {
        AnimatedContent(
            when {
                calibrated -> Stage.Done
                state.interference -> Stage.Interference
                else -> Stage.Guide
            },
            transitionSpec = { fadeIn(tween(260, 80)) togetherWith fadeOut(tween(160)) using SizeTransform(clip = false) },
            contentAlignment = Alignment.Center, label = "calibration",
        ) { stage ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when (stage) {
                    Stage.Guide -> {
                        FigureEight(state.level, Modifier.widthIn(max = 290.dp).fillMaxWidth().aspectRatio(290f / 150f))
                        Spacer(Modifier.height(14.dp))
                        val known = state.level >= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                        Status(if (known) accuracyLabel(state.level) else "Not calibrated", headingErrorLabel(state.headingErrorDeg)?.let { "Heading accurate to $it" }, state.bars)
                        Advice("Move your phone in a figure\u00A08, tilting it as you go.", 220.dp)
                    }
                    Stage.Interference -> {
                        FieldGauge(state)
                        Spacer(Modifier.height(20.dp))
                        Status(accuracyLabel(state.level), "Magnetic interference nearby", state.bars)
                        Advice("Move away from metal, magnets and electronics, or take off a magnetic case.")
                    }
                    Stage.Done -> {
                        Success()
                        Spacer(Modifier.height(22.dp))
                        Status("Compass calibrated", headingErrorLabel(state.headingErrorDeg)?.let { "High accuracy, within $it" } ?: "High accuracy")
                    }
                }
            }
        }
    }
}

@Composable
private fun Status(text: String, detail: String?, bars: Int? = null) {
    val level = animateFloatAsState((bars ?: 3).toFloat(), tween(400), label = "bars")
    Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
        if (bars != null) Bars({ level.value }, height = 17.dp)
        RollingLabel(text, Type.Big, Modifier.weight(1f, fill = false), maxLines = 2) { if (bars == null) Tone.Ink else Tone.grade(level.value) }
    }
    if (detail != null) Label(detail, Modifier.padding(top = 2.dp), Type.Small, TextAlign.Center, maxLines = 2) { Tone.Muted }
}

@Composable
private fun Advice(text: String, width: Dp = 280.dp) =
    Label(text, Modifier.padding(top = 12.dp).widthIn(max = width), align = TextAlign.Center, maxLines = 6)

/** The measured field against what Earth's field should be here. */
@Composable
private fun FieldGauge(state: AccuracyState) {
    val expected = state.expectedUt
    val normal = if (expected.isNaN()) EARTH_MIN_UT..EARTH_MAX_UT else expected * (1f - FIELD_GAP_BAD)..expected * (1f + FIELD_GAP_BAD)
    val at = animateFloatAsState((state.fieldUt / GAUGE_MAX_UT).coerceIn(0f, 1f), Motion.soft(), label = "field")
    Label("Magnetic field", style = Type.Meta) { Tone.Muted }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Label("${state.fieldUt.roundToInt()} µT", Modifier.alignByBaseline(), Type.Figure)
        state.fieldGrade?.let { (word, bars) -> Label("Too ${word.lowercase()}", Modifier.alignByBaseline(), Type.Title) { Tone.grade(bars.toFloat()) } }
    }
    Spacer(Modifier.padding(top = 14.dp, bottom = 6.dp).widthIn(max = 280.dp).fillMaxWidth().height(22.dp).graphicsLayer().drawBehind {
        val knob = size.height / 2
        val bar = 8.dp.toPx()
        val top = (size.height - bar) / 2
        val round = CornerRadius(bar / 2)
        drawRoundRect(Tone.Track, Offset(0f, top), Size(size.width, bar), round)
        val from = normal.start / GAUGE_MAX_UT * size.width
        val to = normal.endInclusive / GAUGE_MAX_UT * size.width
        drawRoundRect(Tone.Gold, Offset(from, top), Size(to - from, bar), round)
        val center = Offset(knob + at.value * (size.width - knob * 2), size.height / 2)
        drawCircle(Tone.Sheet, knob, center)
        drawCircle(Tone.Ink, knob - 4.dp.toPx(), center)
    })
    Label(
        if (expected.isNaN()) "Normal is ${EARTH_MIN_UT.roundToInt()} to ${EARTH_MAX_UT.roundToInt()} µT" else "Normal here is about ${expected.roundToInt()} µT",
        style = Type.Meta, align = TextAlign.Center, maxLines = 2,
    ) { Tone.Muted }
}

private const val GAUGE_MAX_UT = 100f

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

/** A phone gliding along a figure 8 that fills with gold as accuracy improves. */
@Composable
private fun FigureEight(level: Int, modifier: Modifier) {
    val filled = animateFloatAsState(
        when (level) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> 1f
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> 0.62f
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> 0.28f
            else -> 0.08f
        },
        tween(1100, easing = Motion.Out), label = "filled",
    )
    val lap = rememberInfiniteTransition(label = "figure8")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "lap")
    Box(modifier) {
        // The track is redrawn only while it fills; the phone is a layer of its own that just moves.
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawWithCache {
            val reach = size.width / 2 - 22.dp.toPx()
            val middle = Offset(size.width / 2, size.height / 2)
            val track = Path().apply {
                for (i in 0 until 160) {
                    val p = middle + curve(i / 160f, reach)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            val measure = PathMeasure().apply { setPath(track, true) }
            val gold = Path()
            val stroke = Stroke(13.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                drawPath(track, Tone.Track, style = stroke)
                gold.reset()
                measure.getSegment(0f, measure.length * filled.value, gold, true)
                drawPath(gold, Tone.Gold, style = stroke)
            }
        })
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val reach = size.width / 2 - 22.dp.toPx()
                    val p = curve(lap.value, reach)
                    val ahead = curve(lap.value + 0.002f, reach)
                    translationX = p.x
                    translationY = p.y
                    rotationZ = Math.toDegrees(atan2(ahead.y - p.y, abs(ahead.x - p.x)).toDouble()).toFloat() * 0.3f
                }
                .drawBehind {
                    val phone = Size(30.dp.toPx(), 52.dp.toPx())
                    val at = Offset((size.width - phone.width) / 2, (size.height - phone.height) / 2)
                    val rim = 3.dp.toPx()
                    drawRoundRect(Tone.Ink, at, phone, CornerRadius(9.dp.toPx()))
                    drawRoundRect(Tone.Tile, at + Offset(rim, rim), Size(phone.width - rim * 2, phone.height - rim * 2), CornerRadius(6.dp.toPx()))
                },
        )
    }
}

/** Point on a figure 8 that starts and ends where its loops cross. */
private fun curve(t: Float, reach: Float): Offset {
    val angle = (t + 0.25f) * 2f * PI.toFloat()
    val s = sin(angle)
    val d = 1f + s * s
    return Offset(reach * cos(angle) / d, reach * 1.25f * s * cos(angle) / d)
}
