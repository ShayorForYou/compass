package com.shayor.compass.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.shayor.compass.location.LocationTracker
import com.shayor.compass.sensor.AltitudeEstimator
import com.shayor.compass.sensor.AltitudeReading
import com.shayor.compass.sensor.CompassEngine
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Slow read-outs, polled four times a second. Each is its own state, so a change recomposes just the text showing it. */
@Stable
class Readouts(engine: CompassEngine) {
    /** Field strength in µT; 0 = no reading yet. */
    var strength by mutableIntStateOf(0)
        internal set
    var accuracy by mutableStateOf(AccuracyState(engine.accuracy))
        internal set
    /** Air pressure in hPa; 0 = no reading yet. */
    var pressure by mutableIntStateOf(0)
        internal set
    var altitude by mutableStateOf<AltitudeReading?>(null)
        internal set
}

/** [expectedField] is Earth's field strength here in µT, to spot local distortion the OS status misses. */
@Composable
fun rememberReadouts(engine: CompassEngine, tracker: LocationTracker, expectedField: Float): Readouts {
    val out = remember(engine) { Readouts(engine) }
    val expected by rememberUpdatedState(expectedField)
    val altitudeEstimator = remember { AltitudeEstimator() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(engine, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var headingError = Float.NaN
            while (true) {
                // Read-outs hold their shown value until the reading clearly moves, so noise never flickers a digit
                // (and never costs a redraw on a resting phone).
                val field = engine.fieldStrength
                if (abs(field - out.strength) > 0.8f) out.strength = field.roundToInt()
                val err = engine.headingErrorDeg
                if (err.isNaN() != headingError.isNaN() || abs(err - headingError) >= 1f) headingError = err
                // Judged on the held strength, so the state (and composition) only changes when a shown value does.
                val next = assessAccuracy(
                    engine.accuracy, headingError, out.strength.toFloat(), expected, out.accuracy.interference,
                )
                if (next != out.accuracy) out.accuracy = next
                val hpa = engine.pressureHpa
                if (!hpa.isNaN() && (out.pressure == 0 || abs(hpa - out.pressure) > 0.8f)) out.pressure = hpa.roundToInt()
                out.altitude = altitudeEstimator.update(hpa, tracker.altitude)
                delay(250)
            }
        }
    }
    return out
}
