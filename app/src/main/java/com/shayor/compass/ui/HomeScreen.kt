package com.shayor.compass.ui

import android.location.Location
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.shayor.compass.data.ThemeMode
import com.shayor.compass.location.LocationTracker
import com.shayor.compass.sensor.AltitudeReading
import com.shayor.compass.sensor.CompassEngine
import com.shayor.compass.ui.kit.GoldChip
import com.shayor.compass.ui.kit.Glyph
import com.shayor.compass.ui.kit.IconButton
import com.shayor.compass.ui.kit.InkButton
import com.shayor.compass.ui.kit.Label
import com.shayor.compass.ui.kit.Line
import com.shayor.compass.ui.kit.Mark
import com.shayor.compass.ui.kit.Motion
import com.shayor.compass.ui.kit.Pill
import com.shayor.compass.ui.kit.Reading
import com.shayor.compass.ui.kit.RollingDegrees
import com.shayor.compass.ui.kit.RollingLabel
import com.shayor.compass.ui.kit.Shapes
import com.shayor.compass.ui.kit.ThemeButton
import com.shayor.compass.ui.kit.TitledPanel
import com.shayor.compass.ui.kit.Tone
import com.shayor.compass.ui.kit.Type
import com.shayor.compass.ui.kit.enter
import com.shayor.compass.ui.kit.glass
import com.shayor.compass.ui.kit.pressable
import com.shayor.compass.ui.kit.rememberIntro
import com.shayor.compass.ui.kit.tile
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun HomeScreen(
    engine: CompassEngine,
    tracker: LocationTracker,
    live: LiveReadings,
    readouts: Readouts,
    trueNorth: Boolean,
    theme: ThemeMode,
    onNextTheme: (Offset) -> Unit,
    open: (Page) -> Unit,
    onRequestLocation: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val intro = rememberIntro()
    // The bars' space is part of the scrolling page, so on short screens it passes under them instead of being cut off.
    val bars = WindowInsets.safeDrawing
    val density = LocalDensity.current
    BoxWithConstraints(modifier, Alignment.TopCenter) {
        FittedColumn(
            constraints.maxHeight - bars.getTop(density) - bars.getBottom(density),
            Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 14.dp),
        ) {
            Hero(live, readouts, trueNorth, theme, onNextTheme, open, Modifier.enter(intro, 0).padding(top = 8.dp))
            Box(Modifier.enter(intro, 1, from = 0.86f), Alignment.Center) {
                if (engine.hasCompass) {
                    CompassDial(live, Modifier.padding(4.dp).size(this@BoxWithConstraints.maxWidth))
                } else {
                    Label("No magnetic sensor on this device", style = Type.Small) { Tone.Muted }
                }
            }
            Coordinates(tracker, live, engine.hasLevel, { open(Page.Level) }, Modifier.enter(intro, 2).padding(top = 10.dp))
            YourLocation(
                engine, tracker, readouts, onRequestLocation, onOpenLocationSettings,
                Modifier.enter(intro, 3).padding(top = 14.dp, bottom = 12.dp),
            )
        }
    }
}

/**
 * Column that gives its second child, the dial, whatever height the others leave, as a square. On short screens or with
 * very large text the dial keeps a useful size and the column becomes taller than [viewport], so it scrolls.
 */
@Composable
private fun FittedColumn(viewport: Int, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val row = Constraints(minWidth = width, maxWidth = width)
        val others = measurables.mapIndexed { i, m -> if (i == 1) null else m.measure(row) }
        val taken = others.sumOf { it?.height ?: 0 }
        val largest = min((width * 0.87f).roundToInt(), 380.dp.roundToPx())
        val side = (viewport - taken).coerceIn(min(248.dp.roundToPx(), largest), largest)
        val dial = measurables[1].measure(Constraints(maxWidth = side, maxHeight = side))
        val total = maxOf(viewport, taken + side)
        layout(width, total) {
            // Height the dial cannot use is spread evenly around it.
            val slack = (total - taken - dial.height) / 2
            var y = 0
            others.forEach { placeable ->
                if (placeable == null) {
                    y += slack
                    dial.place((width - dial.width) / 2, y)
                    y += dial.height + slack
                } else {
                    placeable.place(0, y)
                    y += placeable.height
                }
            }
        }
    }
}

@Composable
private fun Hero(
    live: LiveReadings, readouts: Readouts, trueNorth: Boolean, theme: ThemeMode,
    onNextTheme: (Offset) -> Unit, open: (Page) -> Unit, modifier: Modifier,
) {
    Box(modifier) {
        Column(
            Modifier.padding(bottom = 22.dp).fillMaxWidth().glass(Shapes.Panel).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Label("Compass")
                    Crossfade(trueNorth, label = "north") {
                        Label(if (it) "True north" else "Magnetic north", style = Type.Small, maxLines = 2) { Tone.Muted }
                    }
                }
                IconButton(Line.Tune, "Settings") { open(Page.Settings) }
                ThemeButton(theme, onNextTheme)
                Mark({ live.heading })
            }
            Spacer(Modifier.height(18.dp))
            val direction = live.directionIndex
            GoldChip(if (direction < 0) "—" else DIRECTION_NAMES[direction], up = live.clockwise)
            Spacer(Modifier.height(6.dp))
            RollingDegrees({ live.wheels }, { "${live.degrees} degrees" }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(18.dp))
        }
        AccuracyPill(readouts, { open(Page.Calibrate) }, Modifier.align(Alignment.BottomCenter))
    }
}

/** Turns gold when the compass needs attention. The visible pill is 30dp; the touch target is the full 44dp. */
@Composable
private fun AccuracyPill(readouts: Readouts, onClick: () -> Unit, modifier: Modifier) {
    val state = readouts.accuracy
    val alert by animateFloatAsState(if (state.isPoor) 1f else 0f, tween(400), label = "alert")
    Box(modifier.heightIn(min = 44.dp).pressable(Shapes.Pill, "calibrate", onClick = onClick), Alignment.Center) {
        AccuracyReadout(state) { alert }
    }
}

@Composable
fun AccuracyReadout(state: AccuracyState, modifier: Modifier = Modifier, alert: () -> Float) {
    Pill(modifier, { lerp(Tone.Tile, Tone.Gold, alert()) }) {
        RollingLabel(accuracyLabel(state), Type.Meta) { lerp(Tone.Muted, Tone.OnGold, alert()) }
        // Interference trumps the ± estimate: the fused sensor doesn't know the field it trusts is distorted.
        val detail = if (state.interference) "${state.fieldUt.toInt()} µT" else headingErrorLabel(state.headingErrorDeg)
        if (detail != null) Label(detail, style = Type.Meta) { lerp(Tone.Ink, Tone.OnGold, alert()) }
    }
}

@Composable
private fun Coordinates(tracker: LocationTracker, live: LiveReadings, level: Boolean, onLevel: () -> Unit, modifier: Modifier) {
    val at = tracker.location
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Coordinate("Latitude", at?.let { "${toDms(it.latitude)} ${if (it.latitude >= 0) "N" else "S"}" }, Modifier.weight(1f))
        if (level) LevelButton(live, onLevel)
        Coordinate("Longitude", at?.let { "${toDms(it.longitude)} ${if (it.longitude >= 0) "E" else "W"}" }, Modifier.weight(1f))
    }
}

@Composable
private fun Coordinate(caption: String, value: String?, modifier: Modifier) {
    Column(
        modifier.heightIn(min = 66.dp).glass(Shapes.Card).padding(horizontal = 6.dp, vertical = 8.dp).semantics(mergeDescendants = true) { },
        Arrangement.spacedBy(2.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Label(caption, style = Type.Meta) { Tone.Muted }
        RollingLabel(value ?: "—", Type.Body, maxLines = 2)
    }
}

private val MINI_REACH = sin(Math.toRadians(25.0)).toFloat()

/** Opens the level and is a tiny one itself. */
@Composable
private fun LevelButton(live: LiveReadings, onClick: () -> Unit) {
    Box(
        Modifier.size(66.dp).pressable(Shapes.Card, "open surface level", depth = 0.9f, onClick = onClick).tile(Shapes.Card)
            .semantics { contentDescription = "Surface level" },
        Alignment.Center,
    ) {
        Spacer(Modifier.size(38.dp).drawBehind {
            val hair = 1.5.dp.toPx()
            drawCircle(Tone.Ink, size.minDimension / 2 - hair, style = Stroke(hair))
            drawCircle(Tone.Muted, 6.5.dp.toPx(), style = Stroke(1.dp.toPx()))
        })
        Spacer(
            Modifier
                .size(9.dp)
                .graphicsLayer {
                    val x = live.tiltX / MINI_REACH
                    val y = -live.tiltY / MINI_REACH
                    val reach = 12.dp.toPx() / maxOf(1f, hypot(x, y))
                    translationX = x * reach
                    translationY = y * reach
                }
                .drawBehind { drawCircle(Tone.GoldLine) },
        )
    }
}

private enum class Place { NoPermission, Disabled, Searching, Ready }

@Composable
private fun YourLocation(
    engine: CompassEngine, tracker: LocationTracker, readouts: Readouts,
    onRequestLocation: () -> Unit, onOpenLocationSettings: () -> Unit, modifier: Modifier,
) {
    val place = when {
        !tracker.permissionGranted -> Place.NoPermission
        tracker.location != null -> Place.Ready
        !tracker.locationEnabled -> Place.Disabled
        else -> Place.Searching
    }
    TitledPanel("Your location", modifier) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 24.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            AnimatedContent(place, Modifier.fillMaxWidth(), transitionSpec = {
                (fadeIn(tween(300, 60)) + scaleIn(tween(460, easing = Motion.Out), 0.95f)) togetherWith fadeOut(tween(140))
            }, contentAlignment = Alignment.Center, label = "place") {
                when (it) {
                    Place.NoPermission -> InkButton("Enable location for coordinates", icon = Line.Pin, height = 44.dp, onClick = onRequestLocation)
                    Place.Disabled -> InkButton("Turn on location services", icon = Line.Pin, height = 44.dp, onClick = onOpenLocationSettings)
                    Place.Searching -> Address("Locating…", searching = true)
                    Place.Ready -> Address(tracker.address ?: tracker.location?.let(::plainCoordinates).orEmpty(), searching = false)
                }
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                val cell = Modifier.weight(1f).fillMaxHeight()
                // Without a barometer, altitude can still come from GPS, so the slot exists once location is allowed.
                if (engine.hasBarometer || tracker.permissionGranted) Reading("Altitude", cell) {
                    Label(readouts.altitude?.let(::formatAltitude) ?: "—", maxLines = 2)
                }
                if (engine.hasBarometer) Reading("Pressure", cell) {
                    Label(if (readouts.pressure > 0) "${readouts.pressure} hPa" else "—", maxLines = 2)
                }
                if (engine.hasCompass) Reading("Field", cell) {
                    Label(if (readouts.strength > 0) "${readouts.strength} µT" else "—", maxLines = 2)
                }
            }
        }
    }
}

private fun plainCoordinates(at: Location) = "%.5f, %.5f".format(at.latitude, at.longitude)

@Composable
private fun Address(text: String, searching: Boolean) {
    val hop = remember { Animatable(0f) }
    LaunchedEffect(searching) {
        // A hop every other second, resting in between, rather than an endless animation.
        while (searching) {
            hop.animateTo(1f, tween(260, easing = Motion.Out))
            hop.animateTo(0f, Motion.lively())
            delay(1600)
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Glyph(Line.Pin, Modifier.graphicsLayer { translationY = -5.dp.toPx() * hop.value }, 19.dp)
        Crossfade(text, Modifier.weight(1f), label = "address") {
            Label(it, style = Type.Small, maxLines = 2)
        }
    }
}

/** "27 m", "≈ 27 m", "≈ −7 m": a spaced "≈" and a true minus sign so an estimate never reads like a typo. */
private fun formatAltitude(reading: AltitudeReading): String {
    val value = "${if (reading.meters < 0) "−" else ""}${abs(reading.meters)}"
    return if (reading.approximate) "≈ $value m" else "$value m"
}
