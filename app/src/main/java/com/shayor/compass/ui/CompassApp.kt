package com.shayor.compass.ui

import android.hardware.GeomagneticField
import android.view.Surface
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.shayor.compass.data.AppSettings
import com.shayor.compass.data.ThemeMode
import com.shayor.compass.location.LocationTracker
import com.shayor.compass.sensor.CompassEngine
import com.shayor.compass.ui.kit.Backdrop
import com.shayor.compass.ui.kit.Motion
import com.shayor.compass.ui.kit.ThemeHost
import com.shayor.compass.ui.kit.rememberThemeReveal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** The screens. The other two open over the compass. */
enum class Page { Compass, Level, Settings }

@Composable
fun CompassApp(
    engine: CompassEngine,
    tracker: LocationTracker,
    settings: AppSettings,
    onRequestLocation: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val live = remember { LiveReadings() }
    var page by rememberSaveable { mutableStateOf(Page.Compass) }
    var calibrating by rememberSaveable { mutableStateOf(false) }

    // Keep the sensor remapping in sync with the display rotation (re-runs on configuration change).
    val view = LocalView.current
    LocalConfiguration.current
    SideEffect { engine.displayRotation = view.display?.rotation ?: Surface.ROTATION_0 }

    val location = tracker.location
    val geoField = remember(location) {
        location?.let {
            GeomagneticField(
                it.latitude.toFloat(), it.longitude.toFloat(), it.altitude.toFloat(), System.currentTimeMillis(),
            )
        }
    }
    val declination = geoField?.declination
    val trueNorth = settings.trueNorth && declination != null
    SensorAnimationLoop(
        engine, live, if (trueNorth) declination else 0f,
        // Waving the phone in a figure 8 would set off a tick at every mark.
        settings.haptics && !calibrating,
        followHeading = page == Page.Compass, followTilt = page == Page.Compass || page == Page.Level,
    )
    // The model gives nT.
    val readouts = rememberReadouts(engine, tracker, geoField?.fieldStrength?.div(1000f) ?: Float.NaN)

    val reveal = rememberThemeReveal()
    val systemDark = isSystemInDarkTheme()
    fun changeTheme(mode: ThemeMode, at: Offset) = reveal.change(mode.isDark(systemDark), at) { settings.theme = mode }

    // How far a back swipe has pulled the open screen away.
    val pull = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = page != Page.Compass) { swipe ->
        try {
            swipe.collect { pull.snapTo(it.progress) }
            page = Page.Compass
        } catch (e: CancellationException) {
            scope.launch { pull.animateTo(0f, Motion.soft()) }
            throw e
        }
        scope.launch { pull.animateTo(0f, tween(260)) }
    }

    ThemeHost(reveal) {
        Backdrop { live.heading }

        // The compass stays composed under the other screens, so coming back is instant. While covered it is neither
        // drawn nor updated.
        val covered = page != Page.Compass
        val shown = animateFloatAsState(if (covered) 0f else 1f, tween(if (covered) 200 else 340, easing = Motion.Out), label = "compass")
        HomeScreen(
            engine, tracker, live, readouts, trueNorth, settings.theme,
            onNextTheme = { changeTheme(settings.theme.next, it) },
            open = { page = it },
            onCalibrate = { calibrating = true },
            onRequestLocation, onOpenLocationSettings,
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = shown.value
                    alpha = t
                    scaleX = 0.94f + 0.06f * t
                    scaleY = scaleX
                }
                .then(if (covered || calibrating) Modifier.clearAndSetSemantics { } else Modifier),
        )
        AnimatedContent(
            page,
            Modifier.fillMaxSize().graphicsLayer {
                val t = pull.value
                scaleX = 1f - 0.08f * t
                scaleY = scaleX
                alpha = 1f - 0.35f * t
            }.then(if (calibrating) Modifier.clearAndSetSemantics { } else Modifier),
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(tween(420, easing = Motion.Out), 0.96f)) togetherWith
                    (fadeOut(tween(170)) + scaleOut(tween(220), 0.96f))
            },
            label = "page",
        ) { open ->
            if (open == Page.Compass) {
                Spacer(Modifier.fillMaxSize())
            } else {
                Box(
                    // Keeps touches from reaching the compass underneath.
                    Modifier.fillMaxSize().pointerInput(Unit) { },
                    Alignment.TopCenter,
                ) {
                    val body = Modifier.widthIn(max = 480.dp).fillMaxWidth().fillMaxHeight()
                    val back = { page = Page.Compass }
                    when (open) {
                        Page.Level -> LevelScreen(live, back, body.safeDrawingPadding())
                        else -> SettingsScreen(
                            settings, live, declination, tracker.permissionGranted, onRequestLocation,
                            onCalibrate = { calibrating = true }, onTheme = ::changeTheme, onBack = back, body,
                        )
                    }
                }
            }
        }
        CalibrationPopup(calibrating, readouts, settings.haptics) { calibrating = false }
    }
}
