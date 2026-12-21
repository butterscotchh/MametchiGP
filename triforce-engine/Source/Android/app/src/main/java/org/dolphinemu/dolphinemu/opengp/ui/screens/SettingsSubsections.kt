package org.dolphinemu.dolphinemu.opengp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.OverlayLayoutConfig
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpDivider
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingButtonRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingSliderRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingToggleRow
import kotlin.math.roundToInt

@Composable
fun ControlsSettingsSection(
    controls: ControlsConfig,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OpenGpSettingToggleRow(
            label = "Use Dolphin built-in overlay",
            help = "",
            checked = controls.useDolphinOverlay,
            onCheckedChange = { v -> onUpdateControls { it.copy(useDolphinOverlay = v) } }
        )
        OpenGpSettingToggleRow(
            label = "Tilt steering",
            help = "Steer by tilting your device.",
            checked = controls.gyroSteeringEnabled,
            onCheckedChange = { v -> onUpdateControls { it.copy(gyroSteeringEnabled = v) } }
        )
        OpenGpSettingSliderRow(
            label = "Button opacity",
            help = "Default transparency for floating buttons.",
            value = controls.overlayLayout.opacity * 100f,
            valueRange = 15f..100f,
            step = 5f,
            valueText = "${(controls.overlayLayout.opacity * 100f).roundToInt()}%",
            onValueChange = { v ->
                onUpdateControls {
                    it.copy(overlayLayout = it.overlayLayout.copy(opacity = (v / 100f).coerceIn(0.15f, 1.0f)))
                }
            }
        )
        OpenGpSettingSliderRow(
            label = "Button size",
            help = "Per-button size and opacity are in the pause menu.",
            value = controls.overlayLayout.globalScale,
            valueRange = 0.65f..1.45f,
            step = 0.05f,
            valueText = String.format(java.util.Locale.US, "%.2fx", controls.overlayLayout.globalScale),
            onValueChange = { v ->
                onUpdateControls {
                    it.copy(overlayLayout = it.overlayLayout.copy(globalScale = v.coerceIn(0.65f, 1.45f)))
                }
            }
        )
        OpenGpSettingButtonRow(
            label = "Button layout",
            help = "",
            buttonLabel = "Reset layout",
            kind = ButtonKind.Quiet,
            onClick = { onUpdateControls { it.copy(overlayLayout = OverlayLayoutConfig()) } }
        )

        OpenGpDivider()

        OpenGpSettingSliderRow(
            label = "Haptics & rumble",
            help = "",
            value = controls.forceFeedbackPercent.toFloat(),
            valueRange = 0f..200f,
            step = 5f,
            valueText = "${controls.forceFeedbackPercent}%",
            onValueChange = { v -> onUpdateControls { it.copy(forceFeedbackPercent = v.roundToInt()) } }
        )
    }
}
