package com.shayor.compass.ui.kit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun IconButton(icon: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).pressable(Shapes.Tile, depth = 0.9f, onClick = onClick).glass(Shapes.Tile, 1.2f)
            .semantics { contentDescription = description },
        Alignment.Center,
    ) { Glyph(icon) }
}

/** The app's mark: a small needle that keeps pointing north. */
@Composable
fun Mark(heading: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).tile(Shapes.Tile) { Tone.Ink }, Alignment.Center) {
        Spacer(Modifier.size(26.dp).graphicsLayer { rotationZ = -heading() }.drawWithCache {
            val w = size.width
            fun half(tip: Float) = Path().apply { moveTo(w / 2, tip); lineTo(w * 0.71f, w / 2); lineTo(w * 0.29f, w / 2); close() }
            val north = half(w * 0.08f)
            val south = half(w * 0.92f)
            onDrawBehind {
                drawPath(north, Tone.Gold)
                drawPath(south, Tone.OnInk)
            }
        })
    }
}

/** Header of the screens that open over the compass. */
@Composable
fun TopBar(title: String, onBack: () -> Unit, heading: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(44.dp)) {
        IconButton(Line.Back, "Back", Modifier.align(Alignment.CenterStart), onBack)
        Label(title, Modifier.align(Alignment.Center).padding(horizontal = 56.dp).semantics { heading() }, Type.Title)
        Mark(heading, Modifier.align(Alignment.CenterEnd))
    }
}

val PILL = 30.dp

/** White pill that sits across the edge of a panel. */
@Composable
fun Pill(modifier: Modifier = Modifier, color: () -> Color = { Tone.Tile }, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.heightIn(min = PILL).tile(Shapes.Pill, color = color).padding(horizontal = 16.dp),
        Arrangement.spacedBy(5.dp), Alignment.CenterVertically, content,
    )
}

/** Glass panel with a titled pill sitting across its top edge. */
@Composable
fun TitledPanel(title: String, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier) {
        Box(Modifier.padding(top = PILL / 2).fillMaxWidth().glass(Shapes.Panel), content = content)
        Pill(Modifier.align(Alignment.TopCenter).semantics { heading() }) { Label(title, style = Type.Meta) }
    }
}

/** Text that rolls to its next value. [up] tells which way. */
@Composable
fun RollingLabel(text: String, style: TextStyle, modifier: Modifier = Modifier, up: Boolean = true, maxLines: Int = 1, color: () -> Color = { Tone.Ink }) {
    AnimatedContent(text, modifier, transitionSpec = {
        val way = if (up) 1 else -1
        (slideInVertically(tween(380, easing = Motion.Out)) { way * it / 2 } + fadeIn(tween(260, 60))) togetherWith
            (slideOutVertically(tween(220)) { -way * it / 2 } + fadeOut(tween(140))) using SizeTransform(clip = false)
    }, contentAlignment = Alignment.Center, label = "rolling") { Label(it, style = style, align = if (maxLines > 1) TextAlign.Center else TextAlign.Start, maxLines = maxLines, color = color) }
}

@Composable
fun GoldChip(text: String, modifier: Modifier = Modifier, up: Boolean = true) {
    Box(modifier.heightIn(min = 25.dp).fill(Shapes.Chip) { Tone.Gold }.padding(horizontal = 10.dp), Alignment.Center) {
        RollingLabel(text, Type.Small, up = up) { Tone.OnGold }
    }
}

/** Switch whose knob stretches in the direction it travels. The row around it handles the toggle. */
@Composable
fun Switch(checked: Boolean, modifier: Modifier = Modifier) {
    val target = if (checked) 1f else 0f
    val lead = animateFloatAsState(target, spring(0.78f, 620f), label = "lead")
    val trail = animateFloatAsState(target, spring(0.86f, 300f), label = "trail")
    Spacer(modifier.size(48.dp, 28.dp).graphicsLayer().drawBehind {
        val t = trail.value.coerceIn(0f, 1f)
        drawRoundRect(lerp(Tone.Track, Tone.Ink, t), cornerRadius = CornerRadius(size.height / 2))
        val inset = 3.dp.toPx()
        val knob = size.height - inset * 2
        val way = size.width - size.height
        val from = minOf(lead.value, trail.value) * way
        val to = maxOf(lead.value, trail.value) * way
        drawRoundRect(
            lerp(Tone.KnobOff, Tone.Gold, t), Offset(inset + from, inset), Size(knob + to - from, knob), CornerRadius(knob / 2),
        )
    })
}

/** Segmented control with a thumb that stretches in the direction it travels. */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int, Offset) -> Unit) {
    val lead = animateFloatAsState(selected.toFloat(), spring(0.8f, 520f), label = "lead")
    val trail = animateFloatAsState(selected.toFloat(), spring(0.9f, 230f), label = "trail")
    Box(modifier.height(48.dp).glass(Shapes.Pill, 1.1f).padding(4.dp)) {
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val cell = size.width / options.size
            val from = minOf(lead.value, trail.value) * cell
            val to = (maxOf(lead.value, trail.value) + 1f) * cell
            val round = CornerRadius(size.height / 2)
            val drop = 1.5.dp.toPx()
            drawRoundRect(Tone.Shade, Offset(from, drop), Size(to - from, size.height), round, alpha = 0.10f)
            drawRoundRect(Tone.Tile, Offset(from, 0f), Size(to - from, size.height), round)
        })
        Row {
            options.forEachIndexed { i, option ->
                val spot = remember { Spot() }
                val on by animateFloatAsState(if (i == selected) 1f else 0f, tween(260), label = "ink")
                Box(
                    Modifier.weight(1f).fillMaxHeight().spot(spot)
                        .pressable(Shapes.Pill, role = Role.RadioButton, depth = 0.95f) { onSelect(i, spot.center) }
                        .semantics { this.selected = i == selected },
                    Alignment.Center,
                ) { Label(option) { lerp(Tone.Muted, Tone.Ink, on) } }
            }
        }
    }
}

/** Three rising bars, like signal strength. [bars] may be mid-way while it animates. */
@Composable
fun Bars(bars: () -> Float, modifier: Modifier = Modifier, height: Dp = 11.dp) {
    Spacer(modifier.size(height * 1.18f, height).graphicsLayer().drawBehind {
        val now = bars()
        val on = Tone.grade(now)
        val w = size.width * 0.23f
        val step = (size.width - w) / 2
        for (i in 0..2) {
            val h = size.height * (0.45f + 0.275f * i)
            drawRoundRect(lerp(Tone.Track, on, (now - i).coerceIn(0f, 1f)), Offset(step * i, size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    })
}

/** Small glass card with a caption above its value. [note] judges the value and sits beside the caption. */
@Composable
fun Reading(caption: String, modifier: Modifier = Modifier, note: @Composable () -> Unit = {}, value: @Composable () -> Unit) {
    Column(
        modifier.heightIn(min = 56.dp).glass(Shapes.Row).padding(horizontal = 11.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { },
        Arrangement.Center,
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Label(caption, style = Type.Meta) { Tone.Muted }
            note()
        }
        value()
    }
}

/** Solid black action. */
@Composable
fun InkButton(text: String, modifier: Modifier = Modifier, icon: String? = null, height: Dp = 54.dp, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = height).pressable(Shapes.Pill, onClick = onClick).fill(Shapes.Pill) { Tone.Ink }.padding(horizontal = 18.dp, vertical = 6.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, size = 18.dp) { Tone.OnInk }
        Label(text, Modifier.weight(1f, fill = false), align = TextAlign.Center, maxLines = 2) { Tone.OnInk }
    }
}
