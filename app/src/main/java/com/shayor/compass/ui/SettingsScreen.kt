package com.shayor.compass.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.shayor.compass.data.AppSettings
import com.shayor.compass.data.ThemeMode
import com.shayor.compass.ui.kit.Glyph
import com.shayor.compass.ui.kit.Label
import com.shayor.compass.ui.kit.Line
import com.shayor.compass.ui.kit.RollingLabel
import com.shayor.compass.ui.kit.Segmented
import com.shayor.compass.ui.kit.Shapes
import com.shayor.compass.ui.kit.Switch
import com.shayor.compass.ui.kit.TitledPanel
import com.shayor.compass.ui.kit.Tone
import com.shayor.compass.ui.kit.TopBar
import com.shayor.compass.ui.kit.Type
import com.shayor.compass.ui.kit.enter
import com.shayor.compass.ui.kit.glass
import com.shayor.compass.ui.kit.pressable
import com.shayor.compass.ui.kit.rememberIntro
import com.shayor.compass.ui.kit.switchable
import com.shayor.compass.ui.kit.tile
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    live: LiveReadings,
    declination: Float?,
    locationGranted: Boolean,
    onRequestLocation: () -> Unit,
    onCalibrate: () -> Unit,
    onTheme: (ThemeMode, Offset) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val intro = rememberIntro()
    // Only offered on high-refresh displays; on a 60 Hz screen there is nothing to choose.
    val view = LocalView.current
    val maxRefreshRate = remember(view) {
        view.display?.supportedModes?.maxOfOrNull { it.refreshRate }?.roundToInt() ?: 60
    }
    Column(
        modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 16.dp),
        Arrangement.spacedBy(18.dp),
    ) {
        TopBar("Settings", onBack, { live.heading }, Modifier.enter(intro, 0))
        TitledPanel("Compass", Modifier.enter(intro, 1)) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                Toggle(
                    Line.North, "True north",
                    when {
                        !locationGranted -> "Uses your location"
                        declination == null -> "Waiting for location…"
                        else -> "Declination %.1f° %s".format(abs(declination), if (declination >= 0f) "E" else "W")
                    },
                    settings.trueNorth && locationGranted,
                ) {
                    settings.trueNorth = it
                    // Asked here, in context, rather than at launch.
                    if (it && !locationGranted) onRequestLocation()
                }
                Toggle(Line.Pulse, "Haptic ticks", "Every 30°", settings.haptics) { settings.haptics = it }
                if (maxRefreshRate > 60) {
                    Toggle(
                        Line.Wave, "Smooth motion",
                        if (settings.smoothMotion) "$maxRefreshRate Hz" else "60 Hz · uses less battery", settings.smoothMotion,
                    ) { settings.smoothMotion = it }
                }
                Toggle(Line.Screen, "Keep screen on", null, settings.keepScreenOn) { settings.keepScreenOn = it }
                Setting(Line.Eight, "Calibrate", null, Modifier.pressable(Shapes.Row, onClick = onCalibrate)) { Glyph(Line.Chevron, size = 18.dp) }
            }
        }
        TitledPanel("Appearance", Modifier.enter(intro, 2)) {
            Segmented(
                ThemeMode.entries.map { it.label }, settings.theme.ordinal,
                Modifier.padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp).fillMaxWidth(),
            ) { i, at -> onTheme(ThemeMode.entries[i], at) }
        }
    }
}

@Composable
private fun Toggle(icon: String, title: String, note: String?, checked: Boolean, onChange: (Boolean) -> Unit) =
    Setting(icon, title, note, Modifier.switchable(Shapes.Row, checked, onChange)) { Switch(checked) }

@Composable
private fun Setting(icon: String, title: String, note: String?, modifier: Modifier, trailing: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).glass(Shapes.Row).padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).tile(Shapes.Tile), Alignment.Center) { Glyph(icon) }
        Column(Modifier.weight(1f)) {
            Label(title)
            if (note != null) RollingLabel(note, Type.Meta) { Tone.Muted }
        }
        trailing()
    }
}
