package com.shayor.compass.ui.kit

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.shayor.compass.data.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Lets the other theme spread over the app in a growing circle. The old look is kept as a picture on top and cut
 * away, so the app underneath is the real, moving one from the first frame. At rest this costs nothing.
 */
@Stable
class ThemeReveal internal constructor(private val window: Window?) {
    internal val spread = Animatable(0f)
    internal var before by mutableStateOf<ImageBitmap?>(null)
    internal var origin = Offset.Zero
    internal val hole = Path()
    private var pending by mutableStateOf<Request?>(null)

    private class Request(val dark: Boolean, val at: Offset, val apply: () -> Unit)

    /** Runs [apply], which must lead to a [dark] (or light) look, and spreads the change from [at]. */
    fun change(dark: Boolean, at: Offset, apply: () -> Unit) {
        // A tap during a running spread switches at once; the circle simply carries on over the newer look.
        if (dark == Tone.dark || pending != null) apply() else pending = Request(dark, at, apply)
    }

    @Composable
    internal fun Run() {
        val request = pending ?: return
        LaunchedEffect(request) {
            var applied = false
            try {
                val picture = window?.let { photograph(it) }
                spread.snapTo(0f)
                origin = request.at
                before = picture
                applied = true
                request.apply()
                if (picture != null) spread.animateTo(1f, tween(720, easing = Motion.InOut))
            } finally {
                if (!applied) request.apply()
                before = null
                pending = null
            }
        }
    }
}

@Composable
fun rememberThemeReveal(): ThemeReveal {
    val window = LocalActivity.current?.window
    return remember(window) { ThemeReveal(window) }
}

/**
 * What the window shows right now, or null where that isn't possible; then the theme simply switches. The copy and its
 * upload to the GPU happen off the main thread, so the dial keeps turning meanwhile.
 */
private suspend fun photograph(window: Window): ImageBitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    val view = window.peekDecorView() ?: return null
    if (view.width <= 0 || view.height <= 0) return null
    return withContext(Dispatchers.Default) {
        try {
            val copy = createBitmap(view.width, view.height)
            val done = suspendCancellableCoroutine { waiting ->
                PixelCopy.request(window, copy, { waiting.resume(it == PixelCopy.SUCCESS) }, Handler(Looper.getMainLooper()))
            }
            if (done) (copy.copy(Bitmap.Config.HARDWARE, false) ?: copy).asImageBitmap() else null
        } catch (_: IllegalArgumentException) {
            null // the window has no surface at the moment
        }
    }
}

@Composable
fun ThemeHost(reveal: ThemeReveal, content: @Composable () -> Unit) {
    reveal.Run()
    Box(
        Modifier.fillMaxSize().drawWithContent {
            drawContent()
            reveal.before?.let { picture ->
                val o = reveal.origin
                val reach = hypot(max(o.x, size.width - o.x), max(o.y, size.height - o.y))
                reveal.hole.reset()
                reveal.hole.addOval(Rect(o, reach * reveal.spread.value))
                clipPath(reveal.hole, ClipOp.Difference) { drawImage(picture) }
            }
        },
    ) { content() }
}

/** Remembers where an element is without causing any work when it moves. */
class Spot {
    internal var coordinates: LayoutCoordinates? = null
    val center: Offset get() = coordinates?.takeIf { it.isAttached }?.boundsInRoot()?.center ?: Offset.Zero
}

fun Modifier.spot(spot: Spot): Modifier = onGloballyPositioned { spot.coordinates = it }

/** Each tap moves on to the next theme: light, dark, automatic. A ring of light leaves the button as it changes. */
@Composable
fun ThemeButton(mode: ThemeMode, onNext: (Offset) -> Unit, modifier: Modifier = Modifier) {
    val spot = remember { Spot() }
    val ring = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(mode) }
    LaunchedEffect(mode) {
        if (mode == shown) return@LaunchedEffect
        shown = mode
        ring.snapTo(0f)
        ring.animateTo(1f, tween(900, easing = Motion.Out))
    }
    Box(
        modifier
            .size(44.dp)
            .spot(spot)
            .graphicsLayer()
            .drawWithCache {
                val edge = Path().apply { addOutline(Shapes.Tile.createOutline(size, layoutDirection, this@drawWithCache)) }
                onDrawBehind {
                    val t = ring.value
                    if (t < 1f) scale(1f + 0.5f * t) {
                        drawPath(edge, Tone.Gold, (1f - t) * 0.9f, Stroke(2.dp.toPx() * (1f - t * 0.6f)))
                    }
                }
            }
            .pressable(Shapes.Tile, "switch to ${mode.next.label.lowercase()}", depth = 0.9f) { onNext(spot.center) }
            .glass(Shapes.Tile, 1.2f)
            .semantics { contentDescription = "${mode.label} theme" },
        Alignment.Center,
    ) { ThemeGlyph(mode) }
}

/**
 * A sun whose rays pull in while a shadow slides across it and leaves a crescent. For automatic the sun grows and an A
 * is written inside it.
 */
@Composable
private fun ThemeGlyph(mode: ThemeMode) {
    val night = animateFloatAsState(if (mode == ThemeMode.DARK) 1f else 0f, Motion.soft(), label = "night")
    val automatic = animateFloatAsState(if (mode == ThemeMode.SYSTEM) 1f else 0f, Motion.soft(), label = "automatic")
    // Counts whole turns, so the rays always end where they started.
    val turn = animateFloatAsState(
        if (mode == ThemeMode.SYSTEM) 2 * Math.PI.toFloat() else 0f, tween(900, easing = Motion.Out), label = "turn",
    )
    val body = remember { Path() }
    val shadow = remember { Path() }
    Spacer(Modifier.size(20.dp).graphicsLayer().drawBehind {
        val color = Tone.Ink
        val u = size.width / 24f
        val v = night.value.coerceIn(0f, 1.2f)
        val auto = automatic.value.coerceIn(0f, 1f)
        val stroke = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round)
        val middle = Offset(12 * u, 12 * u)
        val radius = (4f + 3.6f * v + 2.9f * auto) * u
        // The bite comes in from the upper right and stops where the crescent looks best.
        val bite = middle + Offset(12f - 8f * v, -12f + 8f * v) * u
        body.reset(); body.addOval(Rect(middle, radius))
        shadow.reset(); shadow.addOval(Rect(bite, radius * 0.86f))
        clipPath(shadow, ClipOp.Difference) { drawPath(body, color, style = stroke) }
        clipPath(body) { drawPath(shadow, color, style = stroke) }
        // The letter is written like by hand: up the left leg, down the right one, then the bar.
        fun line(from: Offset, to: Offset, start: Float, end: Float) {
            val t = ((auto - start) / (end - start)).coerceIn(0f, 1f)
            if (t > 0f) drawLine(color, middle + from * u, middle + (from + (to - from) * t) * u, stroke.width, StrokeCap.Round)
        }
        line(Offset(-2.7f, 3.2f), Offset(0f, -3.6f), 0.3f, 0.6f)
        line(Offset(0f, -3.6f), Offset(2.7f, 3.2f), 0.6f, 0.85f)
        line(Offset(-1.7f, 1f), Offset(1.7f, 1f), 0.85f, 1f)
        val rays = (1f - v * 1.6f).coerceIn(0f, 1f)
        if (rays > 0f) for (i in 0 until 8) {
            val angle = i * Math.PI.toFloat() / 4 + v - turn.value
            val way = Offset(cos(angle), sin(angle))
            val from = 7f + 2.2f * auto
            drawLine(
                color, middle + way * (from * u), middle + way * ((from + (2.3f - 0.7f * auto) * rays) * u),
                stroke.width, StrokeCap.Round, alpha = rays,
            )
        }
    })
}
