package com.shayor.compass.ui

import android.hardware.SensorManager
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Everything the accuracy read-outs show. [level] is one of SensorManager.SENSOR_STATUS_*, already combining the
 * OS's coarse status with the checks below, so it can't claim HIGH while the heading is clearly off.
 */
@Immutable
data class AccuracyState(
    val level: Int,
    /** Fused sensor's heading-error estimate in degrees; NaN when the device doesn't report one. */
    val headingErrorDeg: Float = Float.NaN,
    /** Measured field magnitude, µT (0 = no reading yet). */
    val fieldUt: Float = 0f,
    /** Earth's field expected at the current location, µT; NaN without a location fix. */
    val expectedUt: Float = Float.NaN,
    /** The measured field doesn't look like Earth's: nearby magnets/metal, or a badly calibrated magnetometer. */
    val interference: Boolean = false,
)

// Earth's field is ~22–67 µT everywhere; outside that (with a margin) it can't be the bare geomagnetic field.
internal const val EARTH_MIN_UT = 20f
internal const val EARTH_MAX_UT = 70f
// Relative gap from the expected field at which the heading becomes suspect / unusable. The model (WMM) itself is
// good to ~1%, so anything past these is local distortion or miscalibration.
private const val FIELD_GAP_MEDIUM = 0.10f
internal const val FIELD_GAP_BAD = 0.20f
private const val FIELD_GAP_CLEAR = 0.17f // hysteresis: interference clears only below this

fun assessAccuracy(
    status: Int,
    headingErrorDeg: Float,
    fieldUt: Float,
    expectedUt: Float,
    wasInterference: Boolean,
): AccuracyState {
    var level = status
    if (!headingErrorDeg.isNaN()) {
        level = minOf(
            level,
            when {
                headingErrorDeg <= 5f -> SensorManager.SENSOR_STATUS_ACCURACY_HIGH
                headingErrorDeg <= 15f -> SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
                else -> SensorManager.SENSOR_STATUS_ACCURACY_LOW
            },
        )
    }
    var interference = false
    if (fieldUt > 0f) {
        if (!expectedUt.isNaN() && expectedUt > 0f) {
            val gap = abs(fieldUt - expectedUt) / expectedUt
            interference = gap > (if (wasInterference) FIELD_GAP_CLEAR else FIELD_GAP_BAD)
            if (gap > FIELD_GAP_MEDIUM) level = minOf(level, SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM)
        } else {
            interference = fieldUt < EARTH_MIN_UT || fieldUt > EARTH_MAX_UT
        }
        if (interference) level = minOf(level, SensorManager.SENSOR_STATUS_ACCURACY_LOW)
    }
    return AccuracyState(level, headingErrorDeg, fieldUt, expectedUt, interference)
}

/** "±4°", or null when the device reports no heading-error estimate. */
fun headingErrorLabel(headingErrorDeg: Float): String? =
    if (headingErrorDeg.isNaN()) null else "±${headingErrorDeg.roundToInt().coerceAtLeast(1)}°"

fun accuracyLabel(accuracy: Int) = when (accuracy) {
    SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High accuracy"
    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium accuracy"
    SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Low accuracy"
    else -> "Calibrate"
}

/** Accuracy in signal bars: 0 = not calibrated, 1 = low, 2 = medium, 3 = high. */
val AccuracyState.bars get() = level.coerceIn(0, 3)

/** How the measured field compares with Earth's, in words and on the same scale as [bars]. Null without a reading. */
val AccuracyState.fieldGrade: Pair<String, Int>?
    get() {
        if (fieldUt <= 0f) return null
        val known = !expectedUt.isNaN() && expectedUt > 0f
        val normal = if (known) expectedUt else (EARTH_MIN_UT + EARTH_MAX_UT) / 2
        val bars = when {
            interference -> 1
            known && abs(fieldUt - expectedUt) / expectedUt > FIELD_GAP_MEDIUM -> 2
            else -> 3
        }
        return (if (bars == 3) "Normal" else if (fieldUt > normal) "Strong" else "Weak") to bars
    }
