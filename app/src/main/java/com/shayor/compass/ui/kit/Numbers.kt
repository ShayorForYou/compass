package com.shayor.compass.ui.kit

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.abs
import kotlin.math.floor

/**
 * Numbers that change many times a second are drawn from glyphs measured once, on fixed-width slots. No text is laid
 * out and nothing recomposes while they run, and digits never push each other sideways.
 */
private class Glyphs(measurer: TextMeasurer, style: TextStyle) {
    private fun measure(m: TextMeasurer, s: String, style: TextStyle) = m.measure(s, style, softWrap = false, maxLines = 1)
    val digits = Array(10) { measure(measurer, it.toString(), style) }
    val degree = measure(measurer, "°", style)
    val minus = measure(measurer, "−", style)
    val point = measure(measurer, ".", style)
    val slot = digits.maxOf { it.size.width }.toFloat()
    val height = digits[0].size.height.toFloat()
}

private fun CacheDrawScope.glyphs(measurer: TextMeasurer, style: TextStyle) = Glyphs(measurer, style)

@Composable
private fun Modifier.lineHeightOf(style: TextStyle): Modifier =
    height(with(LocalDensity.current) { (style.fontSize.toPx() * style.lineHeight.value).toDp() })

private fun DrawScope.glyph(g: TextLayoutResult, x: Float, y: Float, color: Color, alpha: Float = 1f) {
    if (alpha > 0f) drawText(g, color, Offset(x, y), alpha)
}

/**
 * Whole degrees on rolling wheels. [value] runs continuously through [0, 360); between two whole numbers only the
 * digits that differ roll, so 59 to 60 turns two wheels and 63 to 64 one.
 */
@Composable
fun RollingDegrees(value: () -> Float, spoken: () -> String, modifier: Modifier = Modifier) {
    val style = Type.Hero
    val measurer = rememberTextMeasurer(cacheSize = 0)
    Spacer(
        modifier
            .lineHeightOf(style)
            .graphicsLayer()
            .clearAndSetSemantics { contentDescription = spoken() }
            .drawWithCache {
                val g = glyphs(measurer, style)
                val top = (size.height - g.height) / 2f
                val travel = g.height * 0.34f
                onDrawBehind {
                    val v = value()
                    val whole = floor(v)
                    val t = v - whole
                    val from = whole.toInt().mod(360)
                    val to = (from + 1) % 360
                    val fromCount = digitCount(from)
                    val toCount = digitCount(to)
                    val count = fromCount + (toCount - fromCount) * t
                    val right = (size.width + g.slot * count) / 2f
                    val ink = Tone.Ink
                    var a = from
                    var b = to
                    for (place in 0 until maxOf(fromCount, toCount)) {
                        val x = right - g.slot * (place + 1)
                        val leaving = if (place < fromCount) a % 10 else -1
                        val coming = if (place < toCount) b % 10 else -1
                        if (leaving == coming || t == 0f) {
                            if (leaving >= 0) centred(g, leaving, x, top, ink, 1f)
                        } else {
                            if (leaving >= 0) centred(g, leaving, x, top - travel * t, ink, 1f - t * 1.7f)
                            if (coming >= 0) centred(g, coming, x, top + travel * (1f - t), ink, 1f - (1f - t) * 1.7f)
                        }
                        a /= 10
                        b /= 10
                    }
                    glyph(g.degree, right, top, Tone.GoldLine)
                }
            },
    )
}

private fun digitCount(n: Int) = if (n >= 100) 3 else if (n >= 10) 2 else 1

private fun DrawScope.centred(g: Glyphs, digit: Int, x: Float, y: Float, color: Color, alpha: Float) {
    val d = g.digits[digit]
    glyph(d, x + (g.slot - d.size.width) / 2f, y, color, alpha)
}

/** An angle with one decimal, e.g. "−4.6°". [tenths] is ten times the angle. */
@Composable
fun AngleReading(tenths: () -> Int, style: TextStyle, modifier: Modifier = Modifier, centred: Boolean = false) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    Spacer(
        modifier
            .lineHeightOf(style)
            .graphicsLayer()
            .clearAndSetSemantics {
                val v = tenths()
                contentDescription = "${if (v < 0) "minus " else ""}${abs(v) / 10}.${abs(v) % 10} degrees"
            }
            .drawWithCache {
                val g = glyphs(measurer, style)
                val top = (size.height - g.height) / 2f
                onDrawBehind {
                    val v = tenths()
                    val n = abs(v)
                    val wide = n >= 100
                    val ink = Tone.Ink
                    val number = g.slot * (if (wide) 3 else 2) + g.point.size.width
                    // Centred by the digits alone, so the degree sign hangs outside like in the heading.
                    val right = if (centred) (size.width + number) / 2f else size.width - g.degree.size.width
                    var x = right - g.slot
                    centred(g, n % 10, x, top, ink, 1f)
                    x -= g.point.size.width
                    glyph(g.point, x, top, ink)
                    x -= g.slot
                    centred(g, n / 10 % 10, x, top, ink, 1f)
                    if (wide) {
                        x -= g.slot
                        centred(g, n / 100, x, top, ink, 1f)
                    }
                    if (v < 0) glyph(g.minus, x - g.minus.size.width, top, ink)
                    glyph(g.degree, right, top, if (centred) Tone.GoldLine else ink)
                }
            },
    )
}
