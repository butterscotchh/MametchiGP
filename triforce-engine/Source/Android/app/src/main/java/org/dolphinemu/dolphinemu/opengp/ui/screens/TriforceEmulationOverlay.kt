package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.opengp.bridge.DolphinTriforceBridge
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpBigButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState

enum class EmulationOverlayDialog { None, PauseCard, Settings }
private enum class EmulationConfirmAction { None, Reset, Quit }

private const val FLOATING_ALPHA_IDLE = 0.50f
private const val FLOATING_ALPHA_PRESSED = 0.88f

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

    // Optional accelerometer tilt steering synced to Dolphin GCPad 0 X axis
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
    val combinedSteer = (
        (if (steerRightPressed) 1f else 0f) -
            (if (steerLeftPressed) 1f else 0f) +
            tiltSteer
        ).coerceIn(-1f, 1f)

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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        val isLandscape = maxWidth > maxHeight
        val isWide = maxWidth >= 600.dp

        val steerSize = when {
            isWide && isLandscape -> 78.dp
            isLandscape -> 66.dp
            else -> 64.dp
        }
        val pedalHeight = when {
            isWide && isLandscape -> 82.dp
            isLandscape -> 70.dp
            else -> 68.dp
        }
        val brakeWidth = when {
            isWide && isLandscape -> 74.dp
            isLandscape -> 62.dp
            else -> 60.dp
        }
        val gasWidth = when {
            isWide && isLandscape -> 86.dp
            isLandscape -> 74.dp
            else -> 70.dp
        }
        val edgePad = if (isWide) 18.dp else 12.dp
        val bottomPad = if (isLandscape) 12.dp else 20.dp

        // Top Floating HUD (no solid bar behind game surface)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = edgePad, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = OpenGpPalette.HudDark.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, OpenGpPalette.HudLine),
                    modifier = Modifier
                        .graphicsLayer { alpha = FLOATING_ALPHA_IDLE }
                        .widthIn(max = if (isLandscape) 130.dp else 170.dp)
                ) {
                    Text(
                        text = gameTitle.ifBlank { state.selectedGame.id },
                        style = MaterialTheme.typography.labelLarge,
                        color = OpenGpPalette.HudInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (isLandscape && showTouchDeck && activeDialog == EmulationOverlayDialog.None) {
                    FloatingUtilityRow(
                        coinPressed = coinPressed,
                        startPressed = startPressed,
                        servicePressed = servicePressed,
                        testPressed = testPressed,
                        coinInteraction = coinInteraction,
                        startInteraction = startInteraction,
                        serviceInteraction = serviceInteraction,
                        testInteraction = testInteraction,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(horizontal = 6.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    FloatingIconButton(
                        icon = Icons.Rounded.Gamepad,
                        contentDescription = if (showTouchDeck) "Hide touch controls" else "Show touch controls",
                        active = showTouchDeck,
                        testTag = "runtime_toggle_deck_button",
                        onClick = { showTouchDeck = !showTouchDeck }
                    )
                    FloatingIconButton(
                        icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Resume emulation" else "Pause emulation",
                        active = isPaused,
                        testTag = "runtime_pause_button",
                        onClick = { onSetPaused(!isPaused) }
                    )
                    FloatingIconButton(
                        icon = Icons.Rounded.Speed,
                        contentDescription = "Toggle FPS HUD",
                        active = state.showFpsOverlay,
                        testTag = "runtime_profiler_toggle",
                        onClick = onToggleFpsOverlay
                    )
                    FloatingIconButton(
                        icon = Icons.Rounded.Menu,
                        contentDescription = "Open MametchiGP pause menu",
                        active = activeDialog != EmulationOverlayDialog.None,
                        testTag = "runtime_menu_button",
                        onClick = {
                            val opening = activeDialog == EmulationOverlayDialog.None
                            onSetActiveDialog(
                                if (opening) EmulationOverlayDialog.PauseCard else EmulationOverlayDialog.None
                            )
                            if (state.settings.pauseInMenu) onSetPaused(opening)
                        }
                    )
                }
            }

            if (!isLandscape && showTouchDeck && activeDialog == EmulationOverlayDialog.None) {
                FloatingUtilityRow(
                    coinPressed = coinPressed,
                    startPressed = startPressed,
                    servicePressed = servicePressed,
                    testPressed = testPressed,
                    coinInteraction = coinInteraction,
                    startInteraction = startInteraction,
                    serviceInteraction = serviceInteraction,
                    testInteraction = testInteraction,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }

        if (isPaused && activeDialog == EmulationOverlayDialog.None) {
            Surface(
                color = OpenGpPalette.Navy.copy(alpha = 0.88f),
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

        // Bottom Floating 50%-Opacity Controls (100% fullscreen game visible underneath)
        if (showTouchDeck && activeDialog == EmulationOverlayDialog.None) {
            // Bottom-Left: Left / Right floating steer buttons
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = edgePad, bottom = bottomPad),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                FloatingHoldPad(
                    label = "◀",
                    subLabel = "LEFT",
                    pressed = steerLeftPressed,
                    interactionSource = steerLeftInteraction,
                    accentColor = OpenGpPalette.HudMarquee,
                    width = steerSize,
                    height = steerSize,
                    testTag = "cabinet_steer_left_button"
                )
                FloatingHoldPad(
                    label = "▶",
                    subLabel = "RIGHT",
                    pressed = steerRightPressed,
                    interactionSource = steerRightInteraction,
                    accentColor = OpenGpPalette.HudMarquee,
                    width = steerSize,
                    height = steerSize,
                    testTag = "cabinet_steer_right_button"
                )
            }

            // Bottom-Right: BACK/ITEM floating pills above BRK/GAS pedals
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = edgePad, bottom = bottomPad),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingUtilityPill(
                        label = "BACK",
                        pressed = cancelPressed,
                        interactionSource = cancelInteraction,
                        accent = OpenGpPalette.HudDim,
                        testTag = "cabinet_cancel_button"
                    )
                    FloatingUtilityPill(
                        label = "ITEM",
                        pressed = itemPressed,
                        interactionSource = itemInteraction,
                        accent = OpenGpPalette.HudMarquee,
                        testTag = "cabinet_item_button"
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    FloatingHoldPad(
                        label = "BRK",
                        subLabel = "BRAKE",
                        pressed = brakePressed,
                        interactionSource = brakeInteraction,
                        accentColor = OpenGpPalette.Red,
                        width = brakeWidth,
                        height = pedalHeight,
                        testTag = "cabinet_brake_pedal"
                    )
                    FloatingHoldPad(
                        label = "GAS",
                        subLabel = "GO",
                        pressed = gasPressed,
                        interactionSource = gasInteraction,
                        accentColor = OpenGpPalette.Green,
                        width = gasWidth,
                        height = pedalHeight + 6.dp,
                        testTag = "cabinet_gas_pedal"
                    )
                }
            }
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
                        Text(
                            text = "Test Menu tip: SVC moves cursor, TEST selects. Auto camera bypass patch is configured in Settings → Camera.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OpenGpPalette.Dim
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
            text = {
                Text(
                    "Settings are saved. Stop Dolphin core and return to MametchiGP launcher?",
                    color = OpenGpPalette.Dim
                )
            },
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
private fun FloatingUtilityRow(
    coinPressed: Boolean,
    startPressed: Boolean,
    servicePressed: Boolean,
    testPressed: Boolean,
    coinInteraction: MutableInteractionSource,
    startInteraction: MutableInteractionSource,
    serviceInteraction: MutableInteractionSource,
    testInteraction: MutableInteractionSource,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FloatingUtilityPill("COIN", coinPressed, coinInteraction, OpenGpPalette.HudMarquee, "cabinet_coin_button")
        FloatingUtilityPill("START", startPressed, startInteraction, OpenGpPalette.HudMarquee, "cabinet_start_button")
        FloatingUtilityPill("SVC", servicePressed, serviceInteraction, OpenGpPalette.Blue, "cabinet_service_button")
        FloatingUtilityPill("TEST", testPressed, testInteraction, OpenGpPalette.Green, "cabinet_test_button")
    }
}

@Composable
private fun FloatingIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer { alpha = if (active) 0.78f else FLOATING_ALPHA_IDLE }
            .testTag(testTag)
    ) {
        Surface(
            color = OpenGpPalette.HudDark.copy(alpha = 0.88f),
            shape = CircleShape,
            border = BorderStroke(
                width = 1.dp,
                color = if (active) OpenGpPalette.HudMarquee else OpenGpPalette.HudInk.copy(alpha = 0.75f)
            ),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) OpenGpPalette.HudMarquee else OpenGpPalette.HudInk,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.Transparent,
                modifier = Modifier.size(1.dp)
            )
        }
    }
}

@Composable
private fun FloatingUtilityPill(
    label: String,
    pressed: Boolean,
    interactionSource: MutableInteractionSource,
    accent: Color,
    testTag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (pressed) FLOATING_ALPHA_PRESSED else FLOATING_ALPHA_IDLE }
    ) {
        Surface(
            onClick = {},
            interactionSource = interactionSource,
            color = if (pressed) accent else OpenGpPalette.HudDark.copy(alpha = 0.88f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(
                width = if (pressed) 1.5.dp else 1.dp,
                color = if (pressed) OpenGpPalette.HudInk else accent
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (pressed) OpenGpPalette.HudDark else OpenGpPalette.HudInk
                )
            }
        }
    }
}

@Composable
private fun FloatingHoldPad(
    label: String,
    subLabel: String,
    pressed: Boolean,
    interactionSource: MutableInteractionSource,
    accentColor: Color,
    width: Dp,
    height: Dp,
    testTag: String
) {
    Surface(
        onClick = {},
        interactionSource = interactionSource,
        color = if (pressed) accentColor else OpenGpPalette.HudDark.copy(alpha = 0.85f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (pressed) 2.dp else 1.5.dp,
            color = if (pressed) OpenGpPalette.HudInk else accentColor
        ),
        modifier = Modifier
            .graphicsLayer { alpha = if (pressed) FLOATING_ALPHA_PRESSED else FLOATING_ALPHA_IDLE }
            .width(width)
            .height(height)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (pressed) OpenGpPalette.HudDark else OpenGpPalette.HudInk
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) OpenGpPalette.HudDark.copy(alpha = 0.85f) else OpenGpPalette.HudDim
            )
        }
    }
}
