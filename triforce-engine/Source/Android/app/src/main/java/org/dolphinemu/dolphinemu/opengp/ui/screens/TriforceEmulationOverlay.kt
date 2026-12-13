package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.opengp.bridge.DolphinTriforceBridge
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.TouchControlLayout
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpBigButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class EmulationOverlayDialog { None, PauseCard, Settings }
private enum class EmulationConfirmAction { None, Reset, Quit }

@Composable
fun TriforceEmulationOverlay(
    state: OpenGpUiState,
    gameTitle: String,
    isPaused: Boolean,
    activeDialog: EmulationOverlayDialog,
    onSetActiveDialog: (EmulationOverlayDialog) -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onToggleFpsOverlay: () -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onResetEmulation: () -> Unit,
    onQuitEmulation: () -> Unit,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onAddBinding: (DeviceKind, CabinetControl, String) -> Unit,
    onRemoveBinding: (DeviceKind, CabinetControl, Int) -> Unit,
    onRestoreDefaultControls: () -> Unit,
    onExportSettingsToml: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showTouchDeck by remember { mutableStateOf(true) }
    var confirmAction by remember { mutableStateOf(EmulationConfirmAction.None) }

    var touchSteer by remember { mutableFloatStateOf(0f) }
    var tiltSteer by remember { mutableFloatStateOf(0f) }

    val steerLeftInteraction = remember { MutableInteractionSource() }
    val steerRightInteraction = remember { MutableInteractionSource() }
    val gasInteraction = remember { MutableInteractionSource() }
    val brakeInteraction = remember { MutableInteractionSource() }
    val itemInteraction = remember { MutableInteractionSource() }
    val cancelInteraction = remember { MutableInteractionSource() }
    val startInteraction = remember { MutableInteractionSource() }
    val coinInteraction = remember { MutableInteractionSource() }
    val serviceInteraction = remember { MutableInteractionSource() }
    val testInteraction = remember { MutableInteractionSource() }

    val steerLeftPressed by steerLeftInteraction.collectIsPressedAsState()
    val steerRightPressed by steerRightInteraction.collectIsPressedAsState()
    val gasPressed by gasInteraction.collectIsPressedAsState()
    val brakePressed by brakeInteraction.collectIsPressedAsState()
    val itemPressed by itemInteraction.collectIsPressedAsState()
    val cancelPressed by cancelInteraction.collectIsPressedAsState()
    val startPressed by startInteraction.collectIsPressedAsState()
    val coinPressed by coinInteraction.collectIsPressedAsState()
    val servicePressed by serviceInteraction.collectIsPressedAsState()
    val testPressed by testInteraction.collectIsPressedAsState()

    // Accelerometer tilt steering synced to Dolphin GCPad 0 X axis
    DisposableEffect(state.controls.gyroSteeringEnabled) {
        if (!state.controls.gyroSteeringEnabled) {
            tiltSteer = 0f
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values.getOrNull(0) ?: 0f
                    tiltSteer = (-x / 6.5f).coerceIn(-1f, 1f)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (accel != null) {
                sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
            }
            onDispose {
                sm?.unregisterListener(listener)
            }
        }
    }

    // Stream continuous analog steering + pedals to Dolphin InputOverrider
    val combinedSteer = (touchSteer +
        (if (steerRightPressed) 1f else 0f) -
        (if (steerLeftPressed) 1f else 0f) +
        tiltSteer).coerceIn(-1f, 1f)

    LaunchedEffect(combinedSteer, gasPressed, brakePressed) {
        DolphinTriforceBridge.sendAnalogState(
            steer = combinedSteer,
            gas = if (gasPressed) 1f else 0f,
            brake = if (brakePressed) 1f else 0f
        )
    }

    // Stream real-time digital button press/release states to Dolphin InputOverrider
    LaunchedEffect(steerLeftPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.SteerLeft, steerLeftPressed)
    }
    LaunchedEffect(steerRightPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.SteerRight, steerRightPressed)
    }
    LaunchedEffect(itemPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Item, itemPressed)
        if (itemPressed) DolphinTriforceBridge.triggerHapticPulse(context, state.controls.forceFeedbackPercent)
    }
    LaunchedEffect(cancelPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Cancel, cancelPressed)
        if (cancelPressed) DolphinTriforceBridge.triggerHapticPulse(context, state.controls.forceFeedbackPercent)
    }
    LaunchedEffect(startPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Start, startPressed)
        if (startPressed) DolphinTriforceBridge.triggerHapticPulse(context, state.controls.forceFeedbackPercent, strong = true)
    }
    LaunchedEffect(coinPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Coin, coinPressed)
        if (coinPressed) DolphinTriforceBridge.triggerHapticPulse(context, state.controls.forceFeedbackPercent)
    }
    LaunchedEffect(servicePressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Service, servicePressed)
    }
    LaunchedEffect(testPressed) {
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Test, testPressed)
    }

    BackHandler {
        when {
            confirmAction != EmulationConfirmAction.None -> confirmAction = EmulationConfirmAction.None
            activeDialog == EmulationOverlayDialog.Settings -> onSetActiveDialog(EmulationOverlayDialog.PauseCard)
            activeDialog == EmulationOverlayDialog.PauseCard -> {
                onSetActiveDialog(EmulationOverlayDialog.None)
                if (state.settings.pauseInMenu) onSetPaused(false)
            }
            else -> {
                onSetActiveDialog(EmulationOverlayDialog.PauseCard)
                if (state.settings.pauseInMenu) onSetPaused(true)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        // Translucent Top Cabinet HUD Bar over Dolphin SurfaceView
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = OpenGpPalette.HudDark.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OpenGpPalette.HudLine),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = gameTitle.ifBlank { state.selectedGame.title },
                    style = MaterialTheme.typography.labelLarge,
                    color = OpenGpPalette.HudInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OverlayCircleButton(
                    icon = Icons.Rounded.Gamepad,
                    contentDescription = if (showTouchDeck) "Hide touch controls" else "Show touch controls",
                    active = showTouchDeck,
                    testTag = "runtime_toggle_deck_button",
                    onClick = { showTouchDeck = !showTouchDeck }
                )
                OverlayCircleButton(
                    icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) "Resume emulation" else "Pause emulation",
                    active = isPaused,
                    testTag = "runtime_pause_button",
                    onClick = { onSetPaused(!isPaused) }
                )
                OverlayCircleButton(
                    icon = Icons.Rounded.Speed,
                    contentDescription = "Toggle FPS HUD",
                    active = state.showFpsOverlay,
                    testTag = "runtime_profiler_toggle",
                    onClick = onToggleFpsOverlay
                )
                OverlayCircleButton(
                    icon = Icons.Rounded.Menu,
                    contentDescription = "Open MametchiGP pause menu",
                    active = activeDialog != EmulationOverlayDialog.None,
                    testTag = "runtime_menu_button",
                    onClick = {
                        val opening = activeDialog == EmulationOverlayDialog.None
                        onSetActiveDialog(if (opening) EmulationOverlayDialog.PauseCard else EmulationOverlayDialog.None)
                        if (state.settings.pauseInMenu) onSetPaused(opening)
                    }
                )
            }
        }

        if (isPaused && activeDialog == EmulationOverlayDialog.None) {
            Surface(
                color = OpenGpPalette.Navy.copy(alpha = 0.90f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OpenGpPalette.Cream),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "PAUSED",
                    style = MaterialTheme.typography.headlineMedium,
                    color = OpenGpPalette.InkOnNavy,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                )
            }
        }

        // Bottom 13-Control Arcade Touch Deck
        if (showTouchDeck && activeDialog == EmulationOverlayDialog.None) {
            TriforceTouchDeck(
                touchLayout = state.controls.touchLayout,
                touchSteer = touchSteer,
                combinedSteer = combinedSteer,
                sensitivity = state.controls.touchWheelSensitivity,
                isPaused = isPaused,
                fpsEnabled = state.showFpsOverlay,
                onSteerChange = { touchSteer = it },
                onToggleTouchLayout = {
                    val next = if (state.controls.touchLayout == TouchControlLayout.ArcadeButtons) {
                        TouchControlLayout.WheelAndPedals
                    } else {
                        TouchControlLayout.ArcadeButtons
                    }
                    onUpdateControls { it.copy(touchLayout = next) }
                },
                steerLeftInteraction = steerLeftInteraction,
                steerRightInteraction = steerRightInteraction,
                gasInteraction = gasInteraction,
                brakeInteraction = brakeInteraction,
                itemInteraction = itemInteraction,
                cancelInteraction = cancelInteraction,
                startInteraction = startInteraction,
                coinInteraction = coinInteraction,
                serviceInteraction = serviceInteraction,
                testInteraction = testInteraction,
                onTogglePause = { onSetPaused(!isPaused) },
                onToggleFps = onToggleFpsOverlay,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Pause Card Modal (Cream & Navy)
        if (activeDialog == EmulationOverlayDialog.PauseCard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OpenGpPalette.Navy.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = OpenGpPalette.CreamCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Line),
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = gameTitle.ifBlank { state.selectedGame.title },
                            style = MaterialTheme.typography.titleLarge,
                            color = OpenGpPalette.Navy
                        )
                        Text(
                            text = if (isPaused) "Dolphin Triforce · Paused" else "Dolphin Triforce · Running",
                            style = MaterialTheme.typography.bodySmall,
                            color = OpenGpPalette.Dim
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        OpenGpBigButton(
                            label = "Resume",
                            kind = ButtonKind.Primary,
                            testTag = "in_game_resume_button",
                            onClick = {
                                onSetPaused(false)
                                onSetActiveDialog(EmulationOverlayDialog.None)
                            }
                        )
                        OpenGpBigButton(
                            label = "MametchiGP Settings",
                            kind = ButtonKind.Quiet,
                            testTag = "in_game_settings_button",
                            onClick = { onSetActiveDialog(EmulationOverlayDialog.Settings) }
                        )
                        OpenGpBigButton(
                            label = "Trigger Test Switch (F2)",
                            kind = ButtonKind.Quiet,
                            onClick = {
                                onSetPaused(false)
                                onSetActiveDialog(EmulationOverlayDialog.None)
                                scope.launch {
                                    DolphinTriforceBridge.setDigitalButton(CabinetControl.Test, true)
                                    delay(250L)
                                    DolphinTriforceBridge.setDigitalButton(CabinetControl.Test, false)
                                }
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpenGpPillButton(
                                label = "Quick Save",
                                onClick = {
                                    onQuickSave()
                                    onSetPaused(false)
                                    onSetActiveDialog(EmulationOverlayDialog.None)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            OpenGpPillButton(
                                label = "Quick Load",
                                onClick = {
                                    onQuickLoad()
                                    onSetPaused(false)
                                    onSetActiveDialog(EmulationOverlayDialog.None)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpenGpPillButton(
                                label = "Reset",
                                onClick = { confirmAction = EmulationConfirmAction.Reset },
                                modifier = Modifier.weight(1f)
                            )
                            OpenGpPillButton(
                                label = "Quit",
                                kind = ButtonKind.Danger,
                                testTag = "in_game_quit_button",
                                onClick = { confirmAction = EmulationConfirmAction.Quit },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else if (activeDialog == EmulationOverlayDialog.Settings) {
            Surface(
                color = OpenGpPalette.Cream,
                modifier = Modifier.fillMaxSize()
            ) {
                SettingsPagesScreen(
                    state = state,
                    onUpdateSettings = onUpdateSettings,
                    onUpdateControls = onUpdateControls,
                    onAddBinding = onAddBinding,
                    onRemoveBinding = onRemoveBinding,
                    onRestoreDefaultControls = onRestoreDefaultControls,
                    onToggleFpsOverlay = onToggleFpsOverlay,
                    onExportSettingsToml = onExportSettingsToml,
                    inGameMode = true,
                    onDone = { onSetActiveDialog(EmulationOverlayDialog.PauseCard) }
                )
            }
        }
    }

    if (confirmAction == EmulationConfirmAction.Reset) {
        AlertDialog(
            onDismissRequest = { confirmAction = EmulationConfirmAction.None },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Reset Triforce cabinet?", color = OpenGpPalette.Navy) },
            text = { Text("Unsaved race progress will be lost.", color = OpenGpPalette.Dim) },
            confirmButton = {
                TextButton(onClick = {
                    confirmAction = EmulationConfirmAction.None
                    onSetActiveDialog(EmulationOverlayDialog.None)
                    onSetPaused(false)
                    onResetEmulation()
                }) {
                    Text("Reset", color = OpenGpPalette.Navy)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = EmulationConfirmAction.None }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    } else if (confirmAction == EmulationConfirmAction.Quit) {
        AlertDialog(
            onDismissRequest = { confirmAction = EmulationConfirmAction.None },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Quit emulation?", color = OpenGpPalette.Navy) },
            text = { Text("Settings are saved. Stop Dolphin core and return to MametchiGP launcher?", color = OpenGpPalette.Dim) },
            confirmButton = {
                TextButton(onClick = {
                    confirmAction = EmulationConfirmAction.None
                    onQuitEmulation()
                }) {
                    Text("Quit", color = OpenGpPalette.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = EmulationConfirmAction.None }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    }
}

@Composable
private fun OverlayCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = OpenGpPalette.HudDark.copy(alpha = 0.80f),
        shape = CircleShape,
        border = BorderStroke(1.dp, if (active) OpenGpPalette.HudMarquee else OpenGpPalette.HudLine),
        modifier = Modifier.size(44.dp).testTag(testTag)
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) OpenGpPalette.HudMarquee else OpenGpPalette.HudInk,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TriforceTouchDeck(
    touchLayout: TouchControlLayout,
    touchSteer: Float,
    combinedSteer: Float,
    sensitivity: Float,
    isPaused: Boolean,
    fpsEnabled: Boolean,
    onSteerChange: (Float) -> Unit,
    onToggleTouchLayout: () -> Unit,
    steerLeftInteraction: MutableInteractionSource,
    steerRightInteraction: MutableInteractionSource,
    gasInteraction: MutableInteractionSource,
    brakeInteraction: MutableInteractionSource,
    itemInteraction: MutableInteractionSource,
    cancelInteraction: MutableInteractionSource,
    startInteraction: MutableInteractionSource,
    coinInteraction: MutableInteractionSource,
    serviceInteraction: MutableInteractionSource,
    testInteraction: MutableInteractionSource,
    onTogglePause: () -> Unit,
    onToggleFps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steerLeftPressed by steerLeftInteraction.collectIsPressedAsState()
    val steerRightPressed by steerRightInteraction.collectIsPressedAsState()
    val gasPressed by gasInteraction.collectIsPressedAsState()
    val brakePressed by brakeInteraction.collectIsPressedAsState()
    val itemPressed by itemInteraction.collectIsPressedAsState()
    val cancelPressed by cancelInteraction.collectIsPressedAsState()
    val startPressed by startInteraction.collectIsPressedAsState()
    val coinPressed by coinInteraction.collectIsPressedAsState()
    val servicePressed by serviceInteraction.collectIsPressedAsState()
    val testPressed by testInteraction.collectIsPressedAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OpenGpPalette.HudDark.copy(alpha = 0.52f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Operator & Cabinet System Bar: Coin, Start, Service, Test, Pause, FPS, Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldPillButton("Coin", coinPressed, coinInteraction, OpenGpPalette.HudMarquee, "cabinet_coin_button")
            HoldPillButton("Start", startPressed, startInteraction, OpenGpPalette.HudMarquee, "cabinet_start_button")
            HoldPillButton("Service", servicePressed, serviceInteraction, OpenGpPalette.Blue, "cabinet_service_button")
            HoldPillButton("Test", testPressed, testInteraction, OpenGpPalette.Green, "cabinet_test_button")
            OpenGpPillButton(
                label = if (isPaused) "Resume" else "Pause",
                kind = if (isPaused) ButtonKind.Primary else ButtonKind.Quiet,
                onClick = onTogglePause,
                testTag = "cabinet_pause_button"
            )
            OpenGpPillButton(
                label = if (fpsEnabled) "FPS On" else "FPS",
                kind = if (fpsEnabled) ButtonKind.Primary else ButtonKind.Quiet,
                onClick = onToggleFps,
                testTag = "cabinet_fps_button"
            )
            OpenGpPillButton(
                label = if (touchLayout == TouchControlLayout.ArcadeButtons) "Mode: Buttons" else "Mode: Wheel",
                onClick = onToggleTouchLayout,
                testTag = "cabinet_layout_toggle_button"
            )
        }

        // Driving Deck: Steer + Center Item/Cancel + Pedals
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isTabletWide = maxWidth >= 600.dp
            val pedalWidth = if (isTabletWide) 88.dp else 66.dp
            val steerBtnWidth = if (isTabletWide) 92.dp else 68.dp
            val controlHeight = if (isTabletWide) 92.dp else 80.dp

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (touchLayout == TouchControlLayout.ArcadeButtons) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldPadButton(
                            label = "◀",
                            subLabel = "LEFT",
                            pressed = steerLeftPressed,
                            interactionSource = steerLeftInteraction,
                            accentColor = OpenGpPalette.HudMarquee,
                            modifier = Modifier
                                .width(steerBtnWidth)
                                .height(controlHeight)
                                .testTag("cabinet_steer_left_button")
                        )
                        HoldPadButton(
                            label = "▶",
                            subLabel = "RIGHT",
                            pressed = steerRightPressed,
                            interactionSource = steerRightInteraction,
                            accentColor = OpenGpPalette.HudMarquee,
                            modifier = Modifier
                                .width(steerBtnWidth)
                                .height(controlHeight)
                                .testTag("cabinet_steer_right_button")
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(controlHeight + 14.dp)
                            .clip(CircleShape)
                            .background(OpenGpPalette.HudPanel.copy(alpha = 0.82f))
                            .border(2.dp, OpenGpPalette.HudLine, CircleShape)
                            .pointerInput(sensitivity) {
                                detectDragGestures(
                                    onDragEnd = { onSteerChange(0f) },
                                    onDragCancel = { onSteerChange(0f) }
                                ) { change, dragAmount ->
                                    change.consume()
                                    val next = (touchSteer + (dragAmount.x / 70f) * sensitivity).coerceIn(-1f, 1f)
                                    onSteerChange(next)
                                }
                            }
                            .testTag("cabinet_touch_wheel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                            val r = size.minDimension / 2f
                            drawCircle(
                                color = OpenGpPalette.HudMarquee,
                                radius = r,
                                style = Stroke(width = 8f)
                            )
                            val angleRad = combinedSteer * (PI.toFloat() * 0.65f) - PI.toFloat() / 2f
                            val marker = Offset(
                                center.x + cos(angleRad) * r,
                                center.y + sin(angleRad) * r
                            )
                            drawLine(
                                color = OpenGpPalette.Blue,
                                start = center,
                                end = marker,
                                strokeWidth = 6f,
                                cap = StrokeCap.Round
                            )
                        }
                        Text("STEER", style = MaterialTheme.typography.labelSmall, color = OpenGpPalette.HudDim)
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HoldPillButton("ITEM", itemPressed, itemInteraction, OpenGpPalette.HudMarquee, "cabinet_item_button")
                    HoldPillButton("BACK", cancelPressed, cancelInteraction, OpenGpPalette.HudDim, "cabinet_cancel_button")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldPadButton(
                        label = "BRK",
                        subLabel = "BRAKE",
                        pressed = brakePressed,
                        interactionSource = brakeInteraction,
                        accentColor = OpenGpPalette.Red,
                        modifier = Modifier
                            .width(pedalWidth)
                            .height(controlHeight)
                            .testTag("cabinet_brake_pedal")
                    )
                    HoldPadButton(
                        label = "GAS",
                        subLabel = "GO",
                        pressed = gasPressed,
                        interactionSource = gasInteraction,
                        accentColor = OpenGpPalette.Green,
                        modifier = Modifier
                            .width(pedalWidth + 8.dp)
                            .height(controlHeight)
                            .testTag("cabinet_gas_pedal")
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldPillButton(
    label: String,
    pressed: Boolean,
    interactionSource: MutableInteractionSource,
    accent: Color,
    testTag: String
) {
    Surface(
        onClick = {},
        interactionSource = interactionSource,
        color = if (pressed) accent.copy(alpha = 0.88f) else OpenGpPalette.HudPanel.copy(alpha = 0.85f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (pressed) OpenGpPalette.HudInk else accent.copy(alpha = 0.75f)),
        modifier = Modifier
            .defaultMinSize(minWidth = 54.dp, minHeight = 42.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (pressed) OpenGpPalette.HudDark else OpenGpPalette.HudInk
            )
        }
    }
}

@Composable
private fun HoldPadButton(
    label: String,
    subLabel: String,
    pressed: Boolean,
    interactionSource: MutableInteractionSource,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = {},
        interactionSource = interactionSource,
        color = accentColor.copy(alpha = if (pressed) 0.56f else 0.24f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (pressed) 2.5.dp else 1.5.dp, accentColor),
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = OpenGpPalette.HudInk
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = OpenGpPalette.HudDim
            )
        }
    }
}
