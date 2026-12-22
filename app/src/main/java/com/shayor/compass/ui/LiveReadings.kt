package com.shayor.compass.ui

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.shayor.compass.sensor.CompassEngine
import com.shayor.compass.sensor.HEADING_WAKE_DEG
import com.shayor.compass.sensor.TILT_WAKE
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Display-ready values, smoothed once per frame. Read them only in draw / layer lambdas (or through
 * derivedStateOf) so per-frame changes invalidate drawing, never composition.
 */
@Stable
class LiveReadings {
    /** Displayed heading in degrees [0, 360). */
    var heading by mutableFloatStateOf(0f)
    /** Whole-degree read-out, with hysteresis so it never flickers between two numbers. */
    var degrees by mutableIntStateOf(0)
    /** Position of the rolling number wheels, [0, 360); comes to rest exactly on [degrees]. */
    var wheels by mutableFloatStateOf(0f)
    /** Index into [DIRECTION_NAMES], with hysteresis so the label never flickers at a sector boundary. -1 = unknown. */
    var directionIndex by mutableIntStateOf(-1)
    /** Whether the last change of [directionIndex] was clockwise. */
    var clockwise = true
    /** Smoothed screen-space tilt (unit gravity components). */
    var tiltX by mutableFloatStateOf(0f)
    var tiltY by mutableFloatStateOf(0f)
}

private const val HEADING_OMEGA = 17f // rad/s – higher = snappier needle
private const val BUBBLE_OMEGA = 13f
private const val WHEEL_RESPONSE = 18f // 1/s

/**
 * A critically damped spring, solved exactly for any frame time. Unlike a plain easing filter its speed is continuous,
 * so motion stays fluid at 120 Hz although the sensors deliver only about 50 samples a second.
 */
private class Glide(private val omega: Float) {
    var velocity = 0f

    /** The new distance from the target, given the current one. */
    fun step(distance: Float, dt: Float): Float {
        val push = (velocity + omega * distance) * dt
        val decay = exp(-omega * dt)
        velocity = (velocity - omega * push) * decay
        return (distance + push) * decay
    }
}

/**
 * Pulls the latest sensor values on every vsync and glides the displayed values toward them. A value starts moving only
 * once the sensor is past its wake threshold, then travels all the way to its target. When everything has settled the
 * loop parks in the engine, which wakes it only for a real change, so a still phone costs no frames and almost no CPU.
 *
 * Only what is on screen is followed: [followHeading] on the compass, [followTilt] there and on the level. With neither,
 * no loop runs at all.
 */
@Composable
fun SensorAnimationLoop(
    engine: CompassEngine,
    live: LiveReadings,
    headingOffset: Float,
    hapticsEnabled: Boolean,
    followHeading: Boolean,
    followTilt: Boolean,
) {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val haptics by rememberUpdatedState(hapticsEnabled)

    // Restarts on a new offset too, so switching to true north turns the dial even on a phone that lies still.
    LaunchedEffect(engine, lifecycle, headingOffset, followHeading, followTilt) {
        if (!followHeading && !followTilt) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val turn = Glide(HEADING_OMEGA)
            val rollX = Glide(BUBBLE_OMEGA)
            val rollY = Glide(BUBBLE_OMEGA)
            var lastNanos = 0L
            var firedLabel = -1
            var hapticsArmed = false
            var headingMoving = true
            var tiltMoving = true
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1e9f).coerceIn(0f, 0.1f)
                lastNanos = now
                var moving = false

                if (followHeading && engine.hasHeading) {
                    val target = normalizeDegrees(engine.headingDegrees + headingOffset)
                    val distance = shortestDelta(target, live.heading)
                    if (abs(distance) >= HEADING_WAKE_DEG) headingMoving = true
                    if (headingMoving) {
                        val left = turn.step(distance, dt)
                        if (abs(left) < 0.04f && abs(turn.velocity) < 0.8f) {
                            headingMoving = false
                            turn.velocity = 0f
                            live.heading = target
                        } else {
                            moving = true
                            live.heading = normalizeDegrees(target + left)
                        }
                    }
                    val heading = live.heading

                    // The read-out changes a little past the halfway point.
                    if (abs(shortestDelta(live.degrees.toFloat(), heading)) > 0.6f) live.degrees = heading.roundToInt() % 360
                    val toWheel = shortestDelta(live.wheels, live.degrees.toFloat())
                    if (toWheel != 0f) {
                        if (abs(toWheel) < 0.012f) {
                            live.wheels = live.degrees.toFloat()
                        } else {
                            live.wheels = normalizeDegrees(live.wheels + toWheel * (1f - exp(-dt * WHEEL_RESPONSE)))
                            moving = true
                        }
                    }

                    // Direction label with ±1.5° hysteresis.
                    val sector = ((heading + 22.5f) / 45f).toInt() % 8
                    if (sector != live.directionIndex &&
                        (live.directionIndex < 0 || abs(shortestDelta(sector * 45f, heading)) < 21f)
                    ) {
                        live.clockwise = (sector - live.directionIndex + 8) % 8 in 1..4
                        live.directionIndex = sector
                    }

                    // Haptic tick on every 30° mark (stronger on cardinals). Armed once the intro spin settles.
                    if (!hapticsArmed && abs(distance) < 2f) hapticsArmed = true
                    val nearest = (heading / 30f).roundToInt() % 12
                    if (firedLabel >= 0 && abs(shortestDelta(firedLabel * 30f, heading)) > 4f) firedLabel = -1
                    if (abs(shortestDelta(nearest * 30f, heading)) < 1f && nearest != firedLabel) {
                        if (hapticsArmed && haptics) {
                            view.performHapticFeedback(
                                if (nearest % 3 == 0) HapticFeedbackConstants.VIRTUAL_KEY
                                else HapticFeedbackConstants.CLOCK_TICK
                            )
                        }
                        firedLabel = nearest
                    }
                }

                if (followTilt && engine.hasTilt) {
                    val targetX = engine.tiltX
                    val targetY = engine.tiltY
                    val dx = live.tiltX - targetX
                    val dy = live.tiltY - targetY
                    if (abs(dx) >= TILT_WAKE || abs(dy) >= TILT_WAKE) tiltMoving = true
                    if (tiltMoving) {
                        val leftX = rollX.step(dx, dt)
                        val leftY = rollY.step(dy, dt)
                        if (hypot(leftX, leftY) < 4e-4f && hypot(rollX.velocity, rollY.velocity) < 6e-3f) {
                            tiltMoving = false
                            rollX.velocity = 0f
                            rollY.velocity = 0f
                        } else {
                            moving = true
                        }
                        live.tiltX = targetX + leftX
                        live.tiltY = targetY + leftY
                    }
                }

                if (!moving) {
                    do {
                        val shown = if (live.directionIndex < 0) Float.NaN else normalizeDegrees(live.heading - headingOffset)
                        engine.awaitChange(shown, live.tiltX, live.tiltY, followHeading, followTilt)
                    } while (!engine.needsFrame(live, headingOffset, followHeading, followTilt))
                    lastNanos = 0L
                }
            }
        }
    }
}

private fun CompassEngine.needsFrame(live: LiveReadings, offset: Float, heading: Boolean, tilt: Boolean): Boolean {
    if (heading && hasHeading) {
        if (live.directionIndex < 0) return true
        val target = normalizeDegrees(headingDegrees + offset)
        if (abs(shortestDelta(live.heading, target)) >= HEADING_WAKE_DEG) return true
    }
    return tilt && hasTilt && (abs(tiltX - live.tiltX) >= TILT_WAKE || abs(tiltY - live.tiltY) >= TILT_WAKE)
}
