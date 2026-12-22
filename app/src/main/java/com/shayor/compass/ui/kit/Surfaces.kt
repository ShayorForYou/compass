package com.shayor.compass.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.ceil

/**
 * Frosted panel: a translucent sheen with a bright rim that fades towards the lower right. It is painted once into a
 * texture, because the screen behind it moves and would otherwise have the outline rebuilt on every frame.
 */
fun Modifier.glass(shape: Shape, sheen: Float = 1f): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val end = Offset(size.width, size.height)
    val fill = whiteSheen(Tone.Glass, sheen, end)
    val rim = whiteSheen(Tone.Rim, 1f, end)
    val stroke = Stroke(1.dp.toPx())
    painted(ceil(stroke.width).toInt()) {
        drawPath(path, fill)
        drawPath(path, rim, style = stroke)
    }
}

/** Keeps what [block] draws as a texture, [margin] pixels larger than the element on every side. */
internal fun CacheDrawScope.painted(margin: Int, block: DrawScope.() -> Unit): DrawResult {
    val layer = obtainGraphicsLayer()
    layer.compositingStrategy = CompositingStrategy.Offscreen
    layer.topLeft = IntOffset(-margin, -margin)
    layer.record(size = IntSize(ceil(size.width).toInt() + margin * 2, ceil(size.height).toInt() + margin * 2)) {
        translate(margin.toFloat(), margin.toFloat(), block)
    }
    return onDrawBehind { drawLayer(layer) }
}

private fun whiteSheen(alphas: List<Float>, amount: Float, end: Offset) = Brush.linearGradient(
    0f to Color.White.copy(alpha = alphas[0] * amount),
    0.5f to Color.White.copy(alpha = alphas[1] * amount),
    1f to Color.White.copy(alpha = alphas[2] * amount),
    start = Offset.Zero, end = end,
)

/** Solid tile that sits above the glass. */
fun Modifier.tile(shape: Shape, lift: Dp = 10.dp, color: () -> Color = { Tone.Tile }): Modifier = this
    .dropShadow(shape) {
        radius = lift.toPx()
        offset = Offset(0f, lift.toPx() * 0.3f)
        this.color = Tone.Shade
        alpha = Tone.TileShadow
    }
    .fill(shape, color)

/** Flat fill whose colour is read while drawing, so colour animations skip recomposition. */
fun Modifier.fill(shape: Shape, color: () -> Color): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    onDrawBehind { drawPath(path, color()) }
}

/** Sinks the element while pressed and rings it on keyboard focus, purely in the draw phase. Replaces ripples. */
private class PressEffect(val shape: Shape, val depth: Float) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource, shape, depth)
    override fun equals(other: Any?) = other is PressEffect && other.shape == shape && other.depth == depth
    override fun hashCode() = shape.hashCode() * 31 + depth.hashCode()
}

private class PressNode(val source: InteractionSource, val shape: Shape, val depth: Float) : Modifier.Node(), DrawModifierNode {
    private val scale = Animatable(1f)
    private var focused by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            var sink: Job? = null
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> sink = launch { scale.animateTo(depth, tween(90)) }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val sinking = sink
                        // A quick tap still shows the whole press before springing back.
                        launch { sinking?.join(); scale.animateTo(1f, Motion.lively()) }
                    }
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val s = scale.value
        if (s == 1f) drawContent() else scale(s) { this@draw.drawContent() }
        if (focused) {
            val ring = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@draw)) }
            drawPath(ring, Tone.Ink, style = Stroke(1.5.dp.toPx()))
        }
    }
}

fun Modifier.pressable(
    shape: Shape,
    label: String? = null,
    role: Role = Role.Button,
    depth: Float = 0.965f,
    onClick: () -> Unit,
): Modifier = this
    .graphicsLayer() // keeps the press animation from redrawing anything around it
    .clickable(null, PressEffect(shape, depth), onClickLabel = label, role = role, onClick = onClick)

fun Modifier.switchable(shape: Shape, checked: Boolean, onChange: (Boolean) -> Unit): Modifier = this
    .graphicsLayer()
    .toggleable(checked, null, PressEffect(shape, 0.98f), role = Role.Switch, onValueChange = onChange)

/** Traces [progress] around the outline in gold, starting from the top centre. */
fun Modifier.tracedBy(progress: State<Float>, shape: Shape): Modifier = drawWithCache {
    val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val measure = PathMeasure().apply { setPath(outline, true) }
    val length = measure.length
    val start = size.width / 2 - 45.dp.toPx() // the path begins where the top-left corner ends
    val segment = Path()
    val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
    onDrawWithContent {
        drawContent()
        val p = progress.value.coerceIn(0f, 1f)
        if (p >= 1f) {
            drawPath(outline, Tone.GoldLine, style = stroke)
        } else if (p > 0f) {
            val stop = start + length * p
            segment.reset()
            measure.getSegment(start, stop.coerceAtMost(length), segment, true)
            if (stop > length) measure.getSegment(0f, stop - length, segment, true)
            drawPath(segment, Tone.GoldLine, style = stroke)
        }
    }
}

/** One clock per screen drives the staggered entrance of all its parts. */
@Stable
class Intro(played: Boolean) {
    internal val clock = Animatable(if (played) 1f else 0f)

    internal fun at(index: Int): Float {
        val now = clock.value
        if (now == 1f) return 1f
        return Motion.Out.transform(((now * TOTAL - index * STEP) / LENGTH).coerceIn(0f, 1f))
    }

    internal companion object {
        const val STEP = 65f
        const val LENGTH = 640f
        const val TOTAL = LENGTH + STEP * 6
    }
}

@Composable
fun rememberIntro(): Intro {
    var played by rememberSaveable { mutableStateOf(false) }
    val intro = remember { Intro(played) }
    LaunchedEffect(intro) {
        intro.clock.animateTo(1f, tween(Intro.TOTAL.toInt(), easing = LinearEasing))
        played = true
    }
    return intro
}

/** Rises and fades in as part of the screen's [intro]. Only layer properties change. */
fun Modifier.enter(intro: Intro, index: Int, rise: Dp = 22.dp, from: Float = 1f): Modifier = graphicsLayer {
    val t = intro.at(index)
    alpha = t
    translationY = (1f - t) * rise.toPx()
    scaleX = from + (1f - from) * t
    scaleY = scaleX
}
