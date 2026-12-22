package com.shayor.compass.ui.kit

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shayor.compass.R

/** Every colour by its role. [glass], [rim] (white alphas) and [base] are gradients. */
private class Palette(
    val ink: Color, val onInk: Color, val muted: Color, val gold: Color, val goldLine: Color,
    val tile: Color, val track: Color, val shade: Color, val tileShadow: Float, val knobOff: Color,
    val glass: List<Float>, val rim: List<Float>, val base: List<Color>,
    val sheet: Color, val scrim: Color,
    val poor: Color, val fair: Color, val good: Color,
    val glowBlue: Color, val glowGold: Color, val glowWhite: Color,
)

private val Day = Palette(
    ink = Color(0xFF0B0B0D), onInk = Color.White, muted = Color(0xFF50565F), gold = Color(0xFFEDBE68), goldLine = Color(0xFFD9982A),
    tile = Color.White, track = Color(0x2B0B0B0D), shade = Color(0xFF3B4A5E), tileShadow = 0.14f, knobOff = Color.White,
    glass = listOf(0.52f, 0.34f, 0.24f), rim = listOf(0.95f, 0.45f, 0.75f),
    base = listOf(Color(0xFFD5DEE8), Color(0xFFE6E8EB), Color(0xFFDFDDD5)),
    sheet = Color(0xFFF3F5F8), scrim = Color(0x26141A24),
    poor = Color(0xFFB3362B), fair = Color(0xFF8F5E00), good = Color(0xFF1B7347),
    glowBlue = Color(0xFF9DBFE6), glowGold = Color(0xD9D3A02F), glowWhite = Color(0xE6FFFFFF),
)

/** The same room after dark: the lights stay where they are and are turned down. */
private val Night = Palette(
    ink = Color(0xFFF1F3F6), onInk = Color(0xFF11161E), muted = Color(0xFFA6AEBA), gold = Color(0xFFE5B65F), goldLine = Color(0xFFD79A30),
    tile = Color(0xFF29313C), track = Color(0x24FFFFFF), shade = Color.Black, tileShadow = 0.32f, knobOff = Color(0xFFA6AEBA),
    glass = listOf(0.115f, 0.075f, 0.05f), rim = listOf(0.26f, 0.09f, 0.17f),
    base = listOf(Color(0xFF0D131C), Color(0xFF12161D), Color(0xFF16140F)),
    sheet = Color(0xFF1A212B), scrim = Color(0x5C000000),
    poor = Color(0xFFFF8A7E), fair = Color(0xFFE5B65F), good = Color(0xFF6FD3A0),
    glowBlue = Color(0xCC274A78), glowGold = Color(0xA67A5310), glowWhite = Color(0x1F9FB4D0),
)

/** Colours are read while drawing, so a theme change redraws the app without recomposing or measuring it. */
object Tone {
    var dark by mutableStateOf(false)
    private val now get() = if (dark) Night else Day

    val Ink get() = now.ink
    /** Text and icons on top of [Ink]. */
    val OnInk get() = now.onInk
    val Muted get() = now.muted
    val Gold get() = now.gold
    /** Text and icons on top of [Gold], which stays light in both themes. */
    val OnGold = Color(0xFF0B0B0D)
    val GoldLine get() = now.goldLine
    val Tile get() = now.tile
    val Track get() = now.track
    val KnobOff get() = now.knobOff
    /** Red, amber, green for 1, 2 and 3 bars, blending in between. */
    fun grade(bars: Float) = if (bars < 2f) lerp(now.poor, now.fair, (bars - 1f).coerceAtLeast(0f)) else lerp(now.fair, now.good, (bars - 2f).coerceAtMost(1f))
    /** Popup, and the dimming behind it. */
    val Sheet get() = now.sheet
    val Scrim get() = now.scrim
    internal val Shade get() = now.shade
    internal val TileShadow get() = now.tileShadow
    internal val Glass get() = now.glass
    internal val Rim get() = now.rim
    internal val Base get() = now.base
    internal val GlowBlue get() = now.glowBlue
    internal val GlowGold get() = now.glowGold
    internal val GlowWhite get() = now.glowWhite
}

private val Outfit = FontFamily(Font(R.font.outfit_regular, FontWeight.Normal), Font(R.font.outfit_medium, FontWeight.Medium))

private fun type(size: Float, weight: FontWeight = FontWeight.Normal, tracking: Float = 0f, line: Float = 1.3f) = TextStyle(
    fontFamily = Outfit,
    fontSize = size.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
    lineHeight = line.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Sizes and weights only. Colour is added where the text is drawn, so it can follow the theme. */
object Type {
    val Hero = type(56f, tracking = -0.02f, line = 1.1f)
    val Figure = type(44f, tracking = -0.02f, line = 1.15f)
    val Big = type(24f)
    val Large = type(19f)
    val Title = type(16f)
    val Body = type(14.5f)
    val Small = type(13.5f)
    val Meta = type(12f)
    val Cardinal = type(18f, FontWeight.Medium)
}

object Motion {
    /** Fast start, long soft landing. Used for everything that enters. */
    val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val InOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    fun <T> soft() = spring<T>(dampingRatio = 0.86f, stiffness = 260f)
    fun <T> lively() = spring<T>(dampingRatio = 0.62f, stiffness = 420f)
}

/** Rounded rectangle whose curvature eases in, like the panels in modern device hardware. */
class Squircle(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val half = size.minDimension / 2
        val r = with(density) { radius.toPx() }.coerceAtMost(half)
        if (r <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        val e = (r * 1.5f).coerceAtMost(half).coerceAtLeast(r) // where the straight edge ends
        // Control distance chosen so the curve passes through the same diagonal point as a circular corner.
        val c = e * ((8f * 0.29289f * r / e - 1f) / 3f)
        val w = size.width
        val h = size.height
        return Outline.Generic(Path().apply {
            moveTo(e, 0f)
            lineTo(w - e, 0f); cubicTo(w - c, 0f, w, c, w, e)
            lineTo(w, h - e); cubicTo(w, h - c, w - c, h, w - e, h)
            lineTo(e, h); cubicTo(c, h, 0f, h - c, 0f, h - e)
            lineTo(0f, e); cubicTo(0f, c, c, 0f, e, 0f)
            close()
        })
    }

    override fun equals(other: Any?) = other is Squircle && other.radius == radius
    override fun hashCode() = radius.hashCode()
}

object Shapes {
    val Sheet = Squircle(34.dp)
    val Panel = Squircle(30.dp)
    val Card = Squircle(22.dp)
    val Row = Squircle(20.dp)
    val Tile = Squircle(14.dp)
    val Chip = Squircle(8.dp)
    val Pill = Squircle(100.dp)
    val Disc: Shape = CircleShape
}

/** Text whose colour is resolved while drawing. */
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.Body,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
    color: () -> Color = { Tone.Ink },
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (align == TextAlign.Start) style else style.copy(textAlign = align),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        color = { color() },
    )
}
