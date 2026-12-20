package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.CameraSource
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.OverlayLayoutConfig
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.NamCamTestPattern
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpDivider
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpInfoBox
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingButtonRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingChoiceRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingSliderRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingToggleRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingValueRow
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsSettingsSection(
    controls: ControlsConfig,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onAddBinding: (DeviceKind, CabinetControl, String) -> Unit,
    onRemoveBinding: (DeviceKind, CabinetControl, Int) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    var captureControl by remember { mutableStateOf<CabinetControl?>(null) }
    var manualKeyText by remember { mutableStateOf("") }
    var confirmRestore by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DeviceKind.entries.forEach { kind ->
                val selected = controls.activeDevice == kind
                Surface(
                    color = if (selected) OpenGpPalette.Navy else OpenGpPalette.CreamCard,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (selected) OpenGpPalette.Navy else OpenGpPalette.Line),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onUpdateControls { it.copy(activeDevice = kind) } }
                ) {
                    Text(
                        text = kind.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) OpenGpPalette.InkOnNavy else OpenGpPalette.Ink,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (controls.activeDevice == DeviceKind.Touch) {
            OpenGpSettingToggleRow(
                label = "Use Dolphin built-in overlay",
                help = "Switch between MametchiGP floating arcade buttons and Dolphin's built-in GameCube overlay.",
                checked = controls.useDolphinOverlay,
                onCheckedChange = { v -> onUpdateControls { it.copy(useDolphinOverlay = v) } }
            )
            OpenGpSettingToggleRow(
                label = "Accelerometer tilt steering",
                help = "Steer by tilting your phone or tablet horizontally in addition to on-screen buttons.",
                checked = controls.gyroSteeringEnabled,
                onCheckedChange = { v -> onUpdateControls { it.copy(gyroSteeringEnabled = v) } }
            )
            OpenGpSettingSliderRow(
                label = "Button opacity",
                help = "Transparency of the floating on-screen arcade buttons.",
                value = (controls.overlayLayout.opacity * 100f),
                valueRange = 20f..100f,
                step = 5f,
                valueText = "${(controls.overlayLayout.opacity * 100f).roundToInt()}%",
                onValueChange = { v ->
                    onUpdateControls {
                        it.copy(overlayLayout = it.overlayLayout.copy(opacity = (v / 100f).coerceIn(0.20f, 1.0f)))
                    }
                }
            )
            OpenGpSettingSliderRow(
                label = "Button size",
                help = "Overall scale for all floating buttons. You can also drag and resize each button individually inside the pause menu.",
                value = controls.overlayLayout.globalScale,
                valueRange = 0.65f..1.45f,
                step = 0.05f,
                valueText = String.format(java.util.Locale.US, "%.2f×", controls.overlayLayout.globalScale),
                onValueChange = { v ->
                    onUpdateControls {
                        it.copy(overlayLayout = it.overlayLayout.copy(globalScale = v.coerceIn(0.65f, 1.45f)))
                    }
                }
            )
            OpenGpSettingButtonRow(
                label = "Button layout",
                help = "Restore all floating button positions, sizes, and opacity back to defaults.",
                buttonLabel = "Reset layout",
                kind = ButtonKind.Quiet,
                onClick = { onUpdateControls { it.copy(overlayLayout = OverlayLayoutConfig()) } }
            )
        }

        CabinetControl.entries.forEach { ctrl ->
            if ((controls.activeDevice == DeviceKind.Keyboard || controls.activeDevice == DeviceKind.Touch) && ctrl.isAxis) return@forEach
            val boundList = controls.bindings[controls.activeDevice]?.get(ctrl).orEmpty()
            Surface(
                color = OpenGpPalette.CreamCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OpenGpPalette.Line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (ctrl.isProfiler) "${ctrl.label} (FPS HUD)" else ctrl.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = OpenGpPalette.Ink
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        boundList.forEachIndexed { idx, label ->
                            Surface(
                                color = OpenGpPalette.CreamSoft,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, OpenGpPalette.Line),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRemoveBinding(controls.activeDevice, ctrl, idx) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Ink)
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove $label", tint = OpenGpPalette.Dim, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Surface(
                            color = OpenGpPalette.NavyTint,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, OpenGpPalette.Navy),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    manualKeyText = ""
                                    captureControl = ctrl
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = OpenGpPalette.Navy, modifier = Modifier.size(14.dp))
                                Text("Add", style = MaterialTheme.typography.labelSmall, color = OpenGpPalette.Navy)
                            }
                        }
                    }
                }
            }
        }

        OpenGpDivider()

        if (controls.activeDevice == DeviceKind.Keyboard) {
            OpenGpSettingSliderRow(
                label = "Steering speed",
                help = "How fast keys turn the wheel. Simulates analogue steering.",
                value = controls.steerSpeed,
                valueRange = 0.5f..10.0f,
                step = 0.5f,
                valueText = String.format(java.util.Locale.US, "%.1f", controls.steerSpeed),
                onValueChange = { v -> onUpdateControls { it.copy(steerSpeed = v) } }
            )
        } else if (controls.activeDevice == DeviceKind.Gamepad) {
            val dz = controls.gamepadDeadzonePercent
            OpenGpSettingSliderRow(
                label = "Dead zone",
                help = "How far a stick moves before the game reads the input.",
                value = dz.toFloat(),
                valueRange = 0f..50f,
                step = 1f,
                valueText = "$dz%",
                onValueChange = { v ->
                    onUpdateControls { it.copy(gamepadDeadzonePercent = v.roundToInt()) }
                }
            )
        }

        OpenGpSettingSliderRow(
            label = "Force feedback & Haptics",
            help = "Adjusts Dolphin adapter rumble and cabinet haptic bump intensity.",
            value = controls.forceFeedbackPercent.toFloat(),
            valueRange = 0f..200f,
            step = 5f,
            valueText = "${controls.forceFeedbackPercent}%",
            onValueChange = { v -> onUpdateControls { it.copy(forceFeedbackPercent = v.roundToInt()) } }
        )

        OpenGpSettingButtonRow(
            label = "Bindings",
            help = "Reset all bindings back to MametchiGP's defaults.",
            buttonLabel = "Restore defaults",
            kind = ButtonKind.Danger,
            onClick = { confirmRestore = true }
        )
    }

    captureControl?.let { target ->
        AlertDialog(
            onDismissRequest = { captureControl = null },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Bind ${target.label}", color = OpenGpPalette.Navy) },
            text = {
                Column(
                    modifier = Modifier.onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            val label = ev.key.toString().substringAfterLast('.')
                            onAddBinding(controls.activeDevice, target, label)
                            captureControl = null
                            true
                        } else false
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Press a hardware key/gamepad button now, or enter an input label for ${controls.activeDevice.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim
                    )
                    OutlinedTextField(
                        value = manualKeyText,
                        onValueChange = { manualKeyText = it },
                        label = { Text("Input name (e.g. Button A, Axis 0)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val txt = manualKeyText.trim()
                    if (txt.isNotEmpty()) onAddBinding(controls.activeDevice, target, txt)
                    captureControl = null
                }) {
                    Text("Add", color = OpenGpPalette.Navy)
                }
            },
            dismissButton = {
                TextButton(onClick = { captureControl = null }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Restore default controls?", color = OpenGpPalette.Navy) },
            text = {
                Text(
                    "This resets all touch, gamepad, and keyboard bindings and cannot be undone.",
                    color = OpenGpPalette.Dim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    onRestoreDefaults()
                }) {
                    Text("Restore defaults", color = OpenGpPalette.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    }
}

@Composable
fun CameraSettingsSection(
    settings: OpenGpSettings,
    inGameMode: Boolean,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        if (!granted && settings.camera == CameraSource.DeviceCamera) {
            onUpdateSettings { it.copy(camera = CameraSource.TestPattern) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OpenGpSettingToggleRow(
            label = "Bypass NamCam2 camera check",
            help = "Auto-applies Dolphin's \$Disable CAM patch for GNLE82, GGPE02, and GGPE01 so the game skips CAMERA CHECKING / CAMERA ERROR while keeping Mario Cards active.",
            checked = settings.bypassCameraCheck,
            onCheckedChange = { v -> onUpdateSettings { it.copy(bypassCameraCheck = v) } }
        )
        if (inGameMode) {
            OpenGpInfoBox("Camera bypass updates GameSettings/*.ini. Reset or relaunch the game for patch changes to take effect.")
        }
        OpenGpSettingChoiceRow(
            label = "NamCam2 Source",
            help = "Local camera source preview for arcade racer photo booths.",
            selectedLabel = settings.camera.label,
            options = CameraSource.entries.map { it to it.label },
            onSelect = { src ->
                if (src == CameraSource.DeviceCamera && !hasCameraPerm) {
                    permLauncher.launch(Manifest.permission.CAMERA)
                }
                onUpdateSettings { it.copy(camera = src) }
            }
        )

        if (settings.camera == CameraSource.DeviceCamera) {
            OpenGpSettingChoiceRow(
                label = "Camera Lens",
                help = "Choose Front (cabinet marquee mirror) or Back camera.",
                selectedLabel = settings.cameraFacing,
                options = listOf("Front" to "Front", "Back" to "Back"),
                onSelect = { facing -> onUpdateSettings { it.copy(cameraFacing = facing) } }
            )
            if (!hasCameraPerm) {
                OpenGpInfoBox(
                    message = "Camera permission is required to preview the device camera.",
                    isProblem = true
                )
                OpenGpPillButton(
                    label = "Grant Camera Permission",
                    kind = ButtonKind.Primary,
                    onClick = { permLauncher.launch(Manifest.permission.CAMERA) }
                )
            } else {
                Text("NamCam2 Live Preview (4:3)", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                CameraXPreviewBox(
                    useFront = settings.cameraFacing == "Front",
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, OpenGpPalette.Line, RoundedCornerShape(12.dp))
                )
            }
        } else if (settings.camera == CameraSource.TestPattern) {
            Text("NamCam2 Test Pattern (4:3)", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
            NamCamTestPattern(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, OpenGpPalette.Line, RoundedCornerShape(12.dp))
            )
        }

        OpenGpSettingValueRow(
            label = "Current camera device",
            help = "NamCam2 IP mapping handled locally via TriforceIPRedirections.",
            value = when (settings.camera) {
                CameraSource.Off -> "Off"
                CameraSource.DeviceCamera -> if (hasCameraPerm) "${settings.cameraFacing} Camera" else "Permission required"
                CameraSource.TestPattern -> "Colour bars (320×240)"
            }
        )
    }
}

@Composable
fun CameraXPreviewBox(
    useFront: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }

    DisposableEffect(useFront, lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            runCatching {
                provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                provider?.unbindAll()
                provider?.bindToLifecycle(lifecycleOwner, selector, preview)
            }
        }, executor)
        onDispose {
            runCatching { provider?.unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
fun LinkSettingsSection(
    settings: OpenGpSettings,
    state: OpenGpUiState,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit
) {
    val link = state.linkStatus
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OpenGpInfoBox(
            "Link up to four cabinets over local Wi-Fi (offline LAN). Assign each MametchiGP device its own cabinet number (1–4)."
        )
        val cabOptions = listOf(
            0 to "Use Machine Value (test menu)",
            1 to "Cabinet 1",
            2 to "Cabinet 2",
            3 to "Cabinet 3",
            4 to "Cabinet 4"
        )
        OpenGpSettingChoiceRow(
            label = "Cabinet number",
            help = "Give each MametchiGP cabinet its own number, 1 to 4.",
            selectedLabel = cabOptions.firstOrNull { it.first == settings.cabinet }?.second ?: "Use Machine Value",
            options = cabOptions,
            onSelect = { cab -> onUpdateSettings { it.copy(cabinet = cab) } }
        )
        OpenGpSettingToggleRow(
            label = "Link using LAN",
            help = "Broadcast UDP discovery beacons on your local Wi-Fi network.",
            checked = settings.lan,
            onCheckedChange = { v -> onUpdateSettings { it.copy(lan = v) } }
        )
        OpenGpSettingValueRow(
            label = "Base UDP/TCP port",
            help = "Ports used for cabinet beacons and local link.",
            value = "${settings.linkPort}–${settings.linkPort + 39}"
        )

        val dotColor: Color
        val statusMsg: String
        when {
            !link.on || link.cabinet == 0 -> {
                dotColor = OpenGpPalette.Faint
                statusMsg = "Not linked. Select cabinet 1–4 to start local LAN discovery."
            }
            link.error.isNotBlank() -> {
                dotColor = OpenGpPalette.Red
                statusMsg = link.error
            }
            link.clash -> {
                dotColor = OpenGpPalette.Red
                statusMsg = "Another cabinet is also number ${link.cabinet}: give each one its own number."
            }
            link.connected.isNotEmpty() -> {
                dotColor = OpenGpPalette.Green
                statusMsg = "This is cabinet ${link.cabinet}, linked with ${link.connected.joinToString()}."
            }
            link.found.isNotEmpty() -> {
                dotColor = OpenGpPalette.Blue
                statusMsg = "This is cabinet ${link.cabinet}. Found cabinet(s) ${link.found.joinToString()}."
            }
            else -> {
                dotColor = OpenGpPalette.Blue
                statusMsg = "This is cabinet ${link.cabinet}, looking for peers ${if (settings.lan) "on local Wi-Fi" else "on loopback"}."
            }
        }

        Surface(
            color = OpenGpPalette.CreamCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, OpenGpPalette.Line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(statusMsg, style = MaterialTheme.typography.bodyMedium, color = OpenGpPalette.Ink)
            }
        }
    }
}
