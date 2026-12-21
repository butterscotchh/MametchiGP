package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.R
import org.dolphinemu.dolphinemu.opengp.bridge.DolphinTriforceBridge
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.OverlayButtonPlacement
import org.dolphinemu.dolphinemu.opengp.model.OverlayLayoutConfig
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpBigButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState
import java.util.Locale
import kotlin.math.roundToInt

enum class EmulationOverlayDialog { None, PauseCard, Settings }
private enum class EmulationConfirmAction { None, Reset, Quit }

private const val MIN_PULSE_MS = 150L
private const val HOP_PULSE_MS = 90L
private const val DOUBLE_TAP_GAP_MS = 35L
private const val PRESSED_ALPHA_BOOST = 0.94f

private object OverlayBtnId {
    const val COIN = "coin"
    const val START = "start"
    const val TIME_ATTACK = "time_attack"
    const val LEFT = "left"
    const val RIGHT = "right"
    const val JUMP = "jump"
    const val ITEM = "item"
    const val BRAKE = "brake"
    const val GAS = "gas"

    fun displayName(id: String): String = when (id) {
        COIN -> "COIN"
        START -> "START"
        TIME_ATTACK -> "TIME ATK"
        LEFT -> "LEFT"
        RIGHT -> "RIGHT"
        JUMP -> "JUMP"
        ITEM -> "ITEM"
        BRAKE -> "BRAKE"
        GAS -> "GAS"
        else -> "All Buttons"
    }
}

@Composable
fun TriforceEmulationOverlay(
    state: OpenGpUiState,
    gameTitle: String,
    isPaused: Boolean,
    activeDialog: EmulationOverlayDialog,
    onSetActiveDialog: (EmulationOverlayDialog) -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onToggleFpsOverlay: () -> Unit,
    onToggleDolphinOverlay: (Boolean) -> Unit,
    onResetEmulation: () -> Unit,
    onQuitEmulation: () -> Unit,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onSelectHeldCard: (String, String) -> Unit,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var showTouchDeck by remember { mutableStateOf(true) }
    var isEditingLayout by remember { mutableStateOf(false) }
    var selectedEditId by remember { mutableStateOf<String?>(null) }
    var draftLayout by remember { mutableStateOf(state.controls.overlayLayout) }
    var confirmAction by remember { mutableStateOf(EmulationConfirmAction.None) }

    // Real-time multi-touch states
    var tiltSteer by remember { mutableFloatStateOf(0f) }
    var steerLeftPressed by remember { mutableStateOf(false) }
    var steerRightPressed by remember { mutableStateOf(false) }
    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var jumpPressed by remember { mutableStateOf(false) }
    var jumpPulseActive by remember { mutableStateOf(false) }
    var jumpPulseJob by remember { mutableStateOf<Job?>(null) }
    var itemPressed by remember { mutableStateOf(false) }
    var timeAttackToggled by remember { mutableStateOf(false) }
    var startPressed by remember { mutableStateOf(false) }
    var coinPressed by remember { mutableStateOf(false) }

    val activeLayout = if (isEditingLayout) draftLayout else state.controls.overlayLayout
    val idleAlpha = activeLayout.opacity.coerceIn(0.15f, 1.0f)
    val globalScale = activeLayout.globalScale.coerceIn(0.65f, 1.45f)

    // Keep draft synced when not editing
    LaunchedEffect(state.controls.overlayLayout, isEditingLayout) {
        if (!isEditingLayout) {
            draftLayout = state.controls.overlayLayout
        }
    }

    // Ensure Dolphin InputOverrider is registered whenever entering live play
    LaunchedEffect(activeDialog, isEditingLayout, state.controls.useDolphinOverlay) {
        if (activeDialog == EmulationOverlayDialog.None && !isEditingLayout) {
            DolphinTriforceBridge.registerInputOverride(force = true)
        }
    }

    fun pushAnalogNow(
        left: Boolean = steerLeftPressed,
        right: Boolean = steerRightPressed,
        gas: Boolean = gasPressed,
        brake: Boolean = brakePressed,
        jumpPulse: Boolean = jumpPulseActive,
        tilt: Float = tiltSteer
    ) {
        val steer = ((if (right) 1f else 0f) - (if (left) 1f else 0f) + tilt).coerceIn(-1f, 1f)
        val effectiveBrake = if (brake || jumpPulse) 1f else 0f
        DolphinTriforceBridge.sendAnalogState(
            steer = steer,
            gas = if (gas) 1f else 0f,
            brake = effectiveBrake
        )
    }

    // Optional accelerometer tilt steering synced to Dolphin GCPad 0 X axis
    DisposableEffect(state.controls.gyroSteeringEnabled, isEditingLayout) {
        if (!state.controls.gyroSteeringEnabled || isEditingLayout) {
            tiltSteer = 0f
            pushAnalogNow(tilt = 0f)
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values.getOrNull(0) ?: 0f
                    tiltSteer = (-x / 6.5f).coerceIn(-1f, 1f)
                    pushAnalogNow(tilt = tiltSteer)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (accel != null) {
                sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
            }
            onDispose {
                sm?.unregisterListener(listener)
                tiltSteer = 0f
            }
        }
    }

    // Cleanly release all held controls on dispose or entering edit/menu mode
    LaunchedEffect(activeDialog, isEditingLayout) {
        if (activeDialog != EmulationOverlayDialog.None || isEditingLayout) {
            steerLeftPressed = false
            steerRightPressed = false
            gasPressed = false
            brakePressed = false
            jumpPulseJob?.cancel()
            jumpPulseJob = null
            jumpPulseActive = false
            jumpPressed = false
            itemPressed = false
            timeAttackToggled = false
            startPressed = false
            coinPressed = false
            DolphinTriforceBridge.sendAnalogState(0f, 0f, 0f)
            listOf(
                CabinetControl.SteerLeft,
                CabinetControl.SteerRight,
                CabinetControl.Brake,
                CabinetControl.Item,
                CabinetControl.Cancel,
                CabinetControl.Start,
                CabinetControl.Coin,
                CabinetControl.Service,
                CabinetControl.Test
            ).forEach { DolphinTriforceBridge.setDigitalButton(it, false) }
        }
    }

    BackHandler {
        when {
            confirmAction != EmulationConfirmAction.None -> confirmAction = EmulationConfirmAction.None
            isEditingLayout -> {
                isEditingLayout = false
                selectedEditId = null
                draftLayout = state.controls.overlayLayout
            }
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

    // Helper for momentary arcade buttons (guaranteed minimum pulse hold so 60Hz SI polling never drops quick taps)
    fun bindMomentaryButton(
        control: CabinetControl,
        strongHaptic: Boolean = false,
        setVisual: (Boolean) -> Unit
    ): Pair<(Boolean) -> Unit, LongArray> {
        val pressTimestamp = longArrayOf(0L)
        val handler: (Boolean) -> Unit = { down ->
            if (down) {
                pressTimestamp[0] = SystemClock.uptimeMillis()
                setVisual(true)
                DolphinTriforceBridge.setDigitalButton(control, true)
                if (control != CabinetControl.Service && control != CabinetControl.Test) {
                    DolphinTriforceBridge.triggerHapticPulse(
                        context = context,
                        forceFeedbackPercent = state.controls.forceFeedbackPercent,
                        strong = strongHaptic
                    )
                }
            } else {
                val elapsed = SystemClock.uptimeMillis() - pressTimestamp[0]
                val remaining = (MIN_PULSE_MS - elapsed).coerceAtLeast(0L)
                if (remaining > 0L) {
                    scope.launch {
                        delay(remaining)
                        setVisual(false)
                        DolphinTriforceBridge.setDigitalButton(control, false)
                    }
                } else {
                    setVisual(false)
                    DolphinTriforceBridge.setDigitalButton(control, false)
                }
            }
        }
        return handler to pressTimestamp
    }

    val coinAction = remember(state.controls.forceFeedbackPercent) {
        bindMomentaryButton(CabinetControl.Coin) { coinPressed = it }.first
    }
    val startAction = remember(state.controls.forceFeedbackPercent) {
        bindMomentaryButton(CabinetControl.Start, strongHaptic = true) { startPressed = it }.first
    }
    val itemAction = remember(state.controls.forceFeedbackPercent) {
        bindMomentaryButton(CabinetControl.Item) { itemPressed = it }.first
    }
    val toggleTimeAttack: () -> Unit = {
        val next = !timeAttackToggled
        timeAttackToggled = next
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Cancel, next)
        DolphinTriforceBridge.triggerHapticPulse(
            context = context,
            forceFeedbackPercent = state.controls.forceFeedbackPercent,
            strong = next
        )
    }

    val steerLeftAction: (Boolean) -> Unit = { down ->
        steerLeftPressed = down
        DolphinTriforceBridge.setDigitalButton(CabinetControl.SteerLeft, down)
        pushAnalogNow(left = down)
    }
    val steerRightAction: (Boolean) -> Unit = { down ->
        steerRightPressed = down
        DolphinTriforceBridge.setDigitalButton(CabinetControl.SteerRight, down)
        pushAnalogNow(right = down)
    }
    val brakeAction: (Boolean) -> Unit = { down ->
        brakePressed = down
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Brake, down || jumpPulseActive)
        pushAnalogNow(brake = down)
    }
    // Mario Kart Arcade GP 2 hops/drifts (+ drift shield) on a crisp Brake (L) tap pulse while driving.
    // Holding Brake continuously only decelerates, so JUMP always auto-releases after HOP_PULSE_MS.
    val jumpAction: (Boolean) -> Unit = { down ->
        jumpPressed = down
        if (down) {
            DolphinTriforceBridge.triggerHapticPulse(
                context = context,
                forceFeedbackPercent = state.controls.forceFeedbackPercent,
                strong = false
            )
            val needsReleaseGap = jumpPulseActive && !brakePressed
            jumpPulseJob?.cancel()
            jumpPulseJob = scope.launch {
                if (needsReleaseGap) {
                    jumpPulseActive = false
                    DolphinTriforceBridge.setDigitalButton(CabinetControl.Brake, brakePressed)
                    pushAnalogNow(jumpPulse = false)
                    delay(DOUBLE_TAP_GAP_MS)
                }
                jumpPulseActive = true
                DolphinTriforceBridge.setDigitalButton(CabinetControl.Brake, true)
                pushAnalogNow(jumpPulse = true)
                delay(HOP_PULSE_MS)
                jumpPulseActive = false
                DolphinTriforceBridge.setDigitalButton(CabinetControl.Brake, brakePressed)
                pushAnalogNow(jumpPulse = false)
            }
        }
    }
    val gasAction: (Boolean) -> Unit = { down ->
        gasPressed = down
        DolphinTriforceBridge.setDigitalButton(CabinetControl.Gas, down)
        pushAnalogNow(gas = down)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isLandscape = maxWidth > maxHeight
        val isWide = maxWidth >= 600.dp
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val baseSteerSize = when {
            isWide && isLandscape -> 84.dp
            isLandscape -> 72.dp
            else -> 68.dp
        }
        val baseActionSize = when {
            isWide && isLandscape -> 74.dp
            isLandscape -> 64.dp
            else -> 60.dp
        }
        val baseBrakeSize = when {
            isWide && isLandscape -> 74.dp
            isLandscape -> 64.dp
            else -> 60.dp
        }
        val baseGasSize = when {
            isWide && isLandscape -> 88.dp
            isLandscape -> 76.dp
            else -> 72.dp
        }
        val edgePad = if (isWide) 18.dp else 12.dp
        val bottomPad = if (isLandscape) 12.dp else 20.dp

        fun onDragButton(id: String, dragX: Float, dragY: Float) {
            selectedEditId = id
            val current = draftLayout.placementFor(id)
            val next = current.copy(
                offsetXFraction = (current.offsetXFraction + dragX / containerWidthPx).coerceIn(-0.85f, 0.85f),
                offsetYFraction = (current.offsetYFraction + dragY / containerHeightPx).coerceIn(-0.85f, 0.85f)
            )
            draftLayout = draftLayout.copy(
                buttons = draftLayout.buttons + (id to next)
            )
        }

        fun placementOffset(id: String): IntOffset {
            val p = activeLayout.placementFor(id)
            return IntOffset(
                x = (p.offsetXFraction * containerWidthPx).roundToInt(),
                y = (p.offsetYFraction * containerHeightPx).roundToInt()
            )
        }

        fun scaleFor(id: String): Float {
            return (globalScale * activeLayout.placementFor(id).scale).coerceIn(0.55f, 1.9f)
        }

        fun opacityFor(id: String): Float {
            return activeLayout.opacityFor(id)
        }

        // Full-bleed tint overlay while editing layout (covers cutout area cleanly)
        if (isEditingLayout) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OpenGpPalette.HudDark.copy(alpha = 0.25f))
            )
        }

        // Safe-inset layer for floating HUD, arcade buttons, and layout editor panel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
        // Top Floating Header (icons pinned right; no game ID pill on top-left)
        if (!isEditingLayout) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = edgePad, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    FloatingIconButton(
                        icon = Icons.Rounded.Gamepad,
                        contentDescription = if (state.controls.useDolphinOverlay) {
                            "Switch to MametchiGP floating buttons"
                        } else if (showTouchDeck) {
                            "Hide touch controls"
                        } else {
                            "Show touch controls"
                        },
                        active = showTouchDeck || state.controls.useDolphinOverlay,
                        idleAlpha = idleAlpha,
                        testTag = "runtime_toggle_deck_button",
                        onClick = {
                            if (state.controls.useDolphinOverlay) {
                                onToggleDolphinOverlay(false)
                                showTouchDeck = true
                            } else {
                                showTouchDeck = !showTouchDeck
                            }
                        }
                    )
                    FloatingIconButton(
                        icon = Icons.Rounded.Speed,
                        contentDescription = "Toggle FPS HUD",
                        active = state.showFpsOverlay,
                        idleAlpha = idleAlpha,
                        testTag = "runtime_profiler_toggle",
                        onClick = onToggleFpsOverlay
                    )
                    FloatingIconButton(
                        icon = Icons.Rounded.Menu,
                        contentDescription = "Open MametchiGP pause menu",
                        active = activeDialog != EmulationOverlayDialog.None,
                        idleAlpha = idleAlpha,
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
        }

        // 100% Independently Floating & Draggable Arcade Controls on the Top Layer
        if ((showTouchDeck || isEditingLayout) && activeDialog == EmulationOverlayDialog.None) {
            // Top Utility Controls: COIN, START, TIME ATK (toggle)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isLandscape) 6.dp else 54.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingUtilityPill(
                    id = OverlayBtnId.COIN,
                    label = "COIN",
                    pressed = coinPressed,
                    accent = OpenGpPalette.HudMarquee,
                    idleAlpha = opacityFor(OverlayBtnId.COIN),
                    scale = scaleFor(OverlayBtnId.COIN),
                    offset = placementOffset(OverlayBtnId.COIN),
                    isEditing = isEditingLayout,
                    isSelected = selectedEditId == OverlayBtnId.COIN,
                    onSelect = { selectedEditId = OverlayBtnId.COIN },
                    onDrag = { dx, dy -> onDragButton(OverlayBtnId.COIN, dx, dy) },
                    onPressChange = coinAction,
                    testTag = "cabinet_coin_button"
                )
                FloatingUtilityPill(
                    id = OverlayBtnId.START,
                    label = "START",
                    pressed = startPressed,
                    accent = OpenGpPalette.HudMarquee,
                    idleAlpha = opacityFor(OverlayBtnId.START),
                    scale = scaleFor(OverlayBtnId.START),
                    offset = placementOffset(OverlayBtnId.START),
                    isEditing = isEditingLayout,
                    isSelected = selectedEditId == OverlayBtnId.START,
                    onSelect = { selectedEditId = OverlayBtnId.START },
                    onDrag = { dx, dy -> onDragButton(OverlayBtnId.START, dx, dy) },
                    onPressChange = startAction,
                    testTag = "cabinet_start_button"
                )
                FloatingTogglePill(
                    id = OverlayBtnId.TIME_ATTACK,
                    label = "TIME ATK",
                    toggled = timeAttackToggled,
                    accent = OpenGpPalette.HudMarquee,
                    idleAlpha = opacityFor(OverlayBtnId.TIME_ATTACK),
                    scale = scaleFor(OverlayBtnId.TIME_ATTACK),
                    offset = placementOffset(OverlayBtnId.TIME_ATTACK),
                    isEditing = isEditingLayout,
                    isSelected = selectedEditId == OverlayBtnId.TIME_ATTACK,
                    onSelect = { selectedEditId = OverlayBtnId.TIME_ATTACK },
                    onDrag = { dx, dy -> onDragButton(OverlayBtnId.TIME_ATTACK, dx, dy) },
                    onToggle = toggleTimeAttack,
                    testTag = "cabinet_time_attack_button"
                )
            }

            // Bottom-Left: Round LEFT & RIGHT Steering Buttons (hidden in Dolphin built-in overlay mode)
            if (!state.controls.useDolphinOverlay || isEditingLayout) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = edgePad, bottom = bottomPad),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                FloatingRoundIconButton(
                    id = OverlayBtnId.LEFT,
                    iconRes = R.drawable.img_btn_left,
                    contentDescription = "Steer Left",
                    pressed = steerLeftPressed,
                    accentColor = OpenGpPalette.HudMarquee,
                    size = baseSteerSize * scaleFor(OverlayBtnId.LEFT),
                    idleAlpha = opacityFor(OverlayBtnId.LEFT),
                    offset = placementOffset(OverlayBtnId.LEFT),
                    isEditing = isEditingLayout,
                    isSelected = selectedEditId == OverlayBtnId.LEFT,
                    onSelect = { selectedEditId = OverlayBtnId.LEFT },
                    onDrag = { dx, dy -> onDragButton(OverlayBtnId.LEFT, dx, dy) },
                    onPressChange = steerLeftAction,
                    testTag = "cabinet_steer_left_button"
                )
                FloatingRoundIconButton(
                    id = OverlayBtnId.RIGHT,
                    iconRes = R.drawable.img_btn_right,
                    contentDescription = "Steer Right",
                    pressed = steerRightPressed,
                    accentColor = OpenGpPalette.HudMarquee,
                    size = baseSteerSize * scaleFor(OverlayBtnId.RIGHT),
                    idleAlpha = opacityFor(OverlayBtnId.RIGHT),
                    offset = placementOffset(OverlayBtnId.RIGHT),
                    isEditing = isEditingLayout,
                    isSelected = selectedEditId == OverlayBtnId.RIGHT,
                    onSelect = { selectedEditId = OverlayBtnId.RIGHT },
                    onDrag = { dx, dy -> onDragButton(OverlayBtnId.RIGHT, dx, dy) },
                    onPressChange = steerRightAction,
                    testTag = "cabinet_steer_right_button"
                )
            }

            // Bottom-Right: Larger Round JUMP & ITEM above Round BRAKE & GAS
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = edgePad, bottom = bottomPad),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingRoundIconButton(
                        id = OverlayBtnId.JUMP,
                        iconRes = R.drawable.img_btn_jump,
                        contentDescription = "Jump and Drift",
                        pressed = jumpPressed || jumpPulseActive,
                        accentColor = OpenGpPalette.Blue,
                        size = baseActionSize * scaleFor(OverlayBtnId.JUMP),
                        idleAlpha = opacityFor(OverlayBtnId.JUMP),
                        offset = placementOffset(OverlayBtnId.JUMP),
                        isEditing = isEditingLayout,
                        isSelected = selectedEditId == OverlayBtnId.JUMP,
                        onSelect = { selectedEditId = OverlayBtnId.JUMP },
                        onDrag = { dx, dy -> onDragButton(OverlayBtnId.JUMP, dx, dy) },
                        onPressChange = jumpAction,
                        testTag = "cabinet_jump_button"
                    )
                    FloatingRoundIconButton(
                        id = OverlayBtnId.ITEM,
                        iconRes = R.drawable.img_btn_item,
                        contentDescription = "Use Item",
                        pressed = itemPressed,
                        accentColor = OpenGpPalette.HudMarquee,
                        size = baseActionSize * scaleFor(OverlayBtnId.ITEM),
                        idleAlpha = opacityFor(OverlayBtnId.ITEM),
                        offset = placementOffset(OverlayBtnId.ITEM),
                        isEditing = isEditingLayout,
                        isSelected = selectedEditId == OverlayBtnId.ITEM,
                        onSelect = { selectedEditId = OverlayBtnId.ITEM },
                        onDrag = { dx, dy -> onDragButton(OverlayBtnId.ITEM, dx, dy) },
                        onPressChange = itemAction,
                        testTag = "cabinet_item_button"
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    FloatingRoundIconButton(
                        id = OverlayBtnId.BRAKE,
                        iconRes = R.drawable.img_btn_brake,
                        contentDescription = "Brake",
                        pressed = brakePressed,
                        accentColor = OpenGpPalette.Red,
                        size = baseBrakeSize * scaleFor(OverlayBtnId.BRAKE),
                        idleAlpha = opacityFor(OverlayBtnId.BRAKE),
                        offset = placementOffset(OverlayBtnId.BRAKE),
                        isEditing = isEditingLayout,
                        isSelected = selectedEditId == OverlayBtnId.BRAKE,
                        onSelect = { selectedEditId = OverlayBtnId.BRAKE },
                        onDrag = { dx, dy -> onDragButton(OverlayBtnId.BRAKE, dx, dy) },
                        onPressChange = brakeAction,
                        testTag = "cabinet_brake_pedal"
                    )
                    FloatingRoundIconButton(
                        id = OverlayBtnId.GAS,
                        iconRes = R.drawable.img_btn_gas,
                        contentDescription = "Gas",
                        pressed = gasPressed,
                        accentColor = OpenGpPalette.Green,
                        size = baseGasSize * scaleFor(OverlayBtnId.GAS),
                        idleAlpha = opacityFor(OverlayBtnId.GAS),
                        offset = placementOffset(OverlayBtnId.GAS),
                        isEditing = isEditingLayout,
                        isSelected = selectedEditId == OverlayBtnId.GAS,
                        onSelect = { selectedEditId = OverlayBtnId.GAS },
                        onDrag = { dx, dy -> onDragButton(OverlayBtnId.GAS, dx, dy) },
                        onPressChange = gasAction,
                        testTag = "cabinet_gas_pedal"
                    )
                }
            }
            }
        }

        // Custom Button Layout Editor Toolbar (floating center pill card)
        if (isEditingLayout && activeDialog == EmulationOverlayDialog.None) {
            val selectedLabel = selectedEditId?.let(OverlayBtnId::displayName) ?: "All Buttons"
            val currentSizeValue = if (selectedEditId != null) {
                draftLayout.placementFor(selectedEditId!!).scale
            } else {
                draftLayout.globalScale
            }
            val currentOpacityValue = if (selectedEditId != null) {
                draftLayout.opacityFor(selectedEditId!!)
            } else {
                draftLayout.opacity.coerceIn(0.15f, 1.0f)
            }
            val sizeRange = if (selectedEditId != null) 0.60f..1.50f else 0.65f..1.45f

            Surface(
                color = OpenGpPalette.HudDark.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, OpenGpPalette.HudMarquee),
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("layout_editor_panel")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Edit Button Layout",
                                style = MaterialTheme.typography.titleSmall,
                                color = OpenGpPalette.HudInk,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap/drag any button · $selectedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = OpenGpPalette.HudMarquee
                            )
                        }
                        if (selectedEditId != null) {
                            TextButton(onClick = { selectedEditId = null }) {
                                Text("All", color = OpenGpPalette.HudInk, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Size",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.HudInk,
                            modifier = Modifier.width(50.dp)
                        )
                        Slider(
                            value = currentSizeValue.coerceIn(sizeRange.start, sizeRange.endInclusive),
                            onValueChange = { nextScale ->
                                val sid = selectedEditId
                                draftLayout = if (sid != null) {
                                    val p = draftLayout.placementFor(sid)
                                    draftLayout.copy(
                                        buttons = draftLayout.buttons + (sid to p.copy(scale = nextScale))
                                    )
                                } else {
                                    draftLayout.copy(globalScale = nextScale)
                                }
                            },
                            valueRange = sizeRange,
                            colors = SliderDefaults.colors(
                                thumbColor = OpenGpPalette.HudMarquee,
                                activeTrackColor = OpenGpPalette.HudMarquee
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f×", currentSizeValue),
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.HudInk,
                            modifier = Modifier.width(42.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Opacity",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.HudInk,
                            modifier = Modifier.width(50.dp)
                        )
                        Slider(
                            value = currentOpacityValue.coerceIn(0.15f, 1.0f),
                            onValueChange = { nextAlpha ->
                                val clamped = nextAlpha.coerceIn(0.15f, 1.0f)
                                val sid = selectedEditId
                                draftLayout = if (sid != null) {
                                    val p = draftLayout.placementFor(sid)
                                    draftLayout.copy(
                                        buttons = draftLayout.buttons + (sid to p.copy(opacity = clamped))
                                    )
                                } else {
                                    draftLayout.copy(opacity = clamped)
                                }
                            },
                            valueRange = 0.15f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = OpenGpPalette.HudMarquee,
                                activeTrackColor = OpenGpPalette.HudMarquee
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(currentOpacityValue * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.HudInk,
                            modifier = Modifier.width(42.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OpenGpPillButton(
                            label = "Reset",
                            kind = ButtonKind.Quiet,
                            onClick = {
                                draftLayout = OverlayLayoutConfig()
                                selectedEditId = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OpenGpPillButton(
                            label = "Done",
                            kind = ButtonKind.Primary,
                            testTag = "layout_editor_done_button",
                            onClick = {
                                val saved = draftLayout
                                onUpdateControls { it.copy(overlayLayout = saved) }
                                isEditingLayout = false
                                selectedEditId = null
                                if (state.settings.pauseInMenu) onSetPaused(false)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (isPaused && !isEditingLayout && activeDialog == EmulationOverlayDialog.None) {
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
        } // end safeDrawingPadding HUD/controls Box

        // Pause Card Modal (Full-bleed backdrop covers display cutouts cleanly)
        if (activeDialog == EmulationOverlayDialog.PauseCard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OpenGpPalette.Navy.copy(alpha = 0.65f))
                    .safeDrawingPadding(),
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
                            text = if (isPaused) "Paused" else "Running",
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
                            label = if (state.controls.useDolphinOverlay) {
                                "Controls: Dolphin"
                            } else {
                                "Controls: MametchiGP"
                            },
                            kind = ButtonKind.Quiet,
                            testTag = "in_game_toggle_overlay_mode_button",
                            onClick = {
                                val next = !state.controls.useDolphinOverlay
                                onToggleDolphinOverlay(next)
                                if (!next) showTouchDeck = true
                            }
                        )
                        OpenGpBigButton(
                            label = "Edit Button Layout",
                            kind = ButtonKind.Quiet,
                            testTag = "in_game_edit_layout_button",
                            onClick = {
                                if (state.controls.useDolphinOverlay) {
                                    onToggleDolphinOverlay(false)
                                }
                                draftLayout = state.controls.overlayLayout
                                selectedEditId = null
                                isEditingLayout = true
                                showTouchDeck = true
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
                            label = "Test Menu (F2)",
                            kind = ButtonKind.Quiet,
                            onClick = {
                                onSetPaused(false)
                                onSetActiveDialog(EmulationOverlayDialog.None)
                                scope.launch {
                                    DolphinTriforceBridge.registerInputOverride(force = true)
                                    DolphinTriforceBridge.setDigitalButton(CabinetControl.Test, true)
                                    delay(260L)
                                    DolphinTriforceBridge.setDigitalButton(CabinetControl.Test, false)
                                }
                            }
                        )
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
                    onSelectHeldCard = onSelectHeldCard,
                    onRebootToApplyCard = {
                        onSetActiveDialog(EmulationOverlayDialog.None)
                        onResetEmulation()
                    },
                    onUpdateControls = onUpdateControls,
                    onToggleFpsOverlay = onToggleFpsOverlay,
                    inGameMode = true,
                    applySafeInsets = true,
                    onDone = { onSetActiveDialog(EmulationOverlayDialog.PauseCard) }
                )
            }
        }
    }

    if (confirmAction == EmulationConfirmAction.Reset) {
        AlertDialog(
            onDismissRequest = { confirmAction = EmulationConfirmAction.None },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Reset game?", color = OpenGpPalette.Navy) },
            text = { Text("Reboot the cabinet? Unsaved race progress will be lost.", color = OpenGpPalette.Dim) },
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
            title = { Text("Quit game?", color = OpenGpPalette.Navy) },
            text = {
                Text(
                    "Return to the launcher?",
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
private fun FloatingIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    idleAlpha: Float,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer { alpha = if (active) (idleAlpha + 0.28f).coerceAtMost(0.95f) else idleAlpha }
            .testTag(testTag)
    ) {
        Surface(
            color = if (active) OpenGpPalette.Navy.copy(alpha = 0.92f) else OpenGpPalette.CreamCard.copy(alpha = 0.90f),
            shape = CircleShape,
            border = BorderStroke(
                width = 1.5.dp,
                color = if (active) OpenGpPalette.HudMarquee else OpenGpPalette.Navy.copy(alpha = 0.85f)
            ),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) OpenGpPalette.HudMarquee else OpenGpPalette.Navy,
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
    id: String,
    label: String,
    pressed: Boolean,
    accent: Color,
    idleAlpha: Float,
    scale: Float,
    offset: IntOffset,
    isEditing: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onPressChange: (Boolean) -> Unit,
    testTag: String
) {
    val currentOnPress by rememberUpdatedState(onPressChange)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnDrag by rememberUpdatedState(onDrag)

    val touchModifier = if (isEditing) {
        Modifier.pointerInput(id, true) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                currentOnSelect()
                var lastPos = down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - lastPos
                    lastPos = change.position
                    if (delta.x != 0f || delta.y != 0f) {
                        change.consume()
                        currentOnDrag(delta.x, delta.y)
                    }
                }
            }
        }
    } else {
        Modifier.pointerInput(id, false) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                currentOnPress(true)
                try {
                    waitForUpOrCancellation()
                } finally {
                    currentOnPress(false)
                }
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { offset }
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (pressed || isSelected) PRESSED_ALPHA_BOOST else idleAlpha }
            .then(touchModifier)
            .testTag(testTag)
    ) {
        Surface(
            color = if (pressed) accent else OpenGpPalette.CreamCard.copy(alpha = 0.90f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(
                width = when {
                    isSelected -> 2.5.dp
                    pressed -> 2.dp
                    else -> 1.5.dp
                },
                color = when {
                    isSelected -> OpenGpPalette.HudMarquee
                    else -> OpenGpPalette.Navy.copy(alpha = if (pressed) 1f else 0.85f)
                }
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = OpenGpPalette.Navy
                )
            }
        }
    }
}

@Composable
private fun FloatingRoundIconButton(
    id: String,
    @DrawableRes iconRes: Int,
    contentDescription: String,
    pressed: Boolean,
    accentColor: Color,
    size: Dp,
    idleAlpha: Float,
    offset: IntOffset,
    isEditing: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onPressChange: (Boolean) -> Unit,
    testTag: String
) {
    val currentOnPress by rememberUpdatedState(onPressChange)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnDrag by rememberUpdatedState(onDrag)

    val touchModifier = if (isEditing) {
        Modifier.pointerInput(id, true) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                currentOnSelect()
                var lastPos = down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - lastPos
                    lastPos = change.position
                    if (delta.x != 0f || delta.y != 0f) {
                        change.consume()
                        currentOnDrag(delta.x, delta.y)
                    }
                }
            }
        }
    } else {
        Modifier.pointerInput(id, false) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                currentOnPress(true)
                try {
                    waitForUpOrCancellation()
                } finally {
                    currentOnPress(false)
                }
            }
        }
    }

    val clampedSize = size.coerceAtLeast(48.dp)
    Surface(
        color = if (pressed) OpenGpPalette.CreamSoft.copy(alpha = 0.96f) else OpenGpPalette.CreamCard.copy(alpha = 0.88f),
        shape = CircleShape,
        border = BorderStroke(
            width = when {
                isSelected -> 3.dp
                pressed -> 3.dp
                else -> 2.dp
            },
            color = when {
                isSelected -> OpenGpPalette.HudMarquee
                pressed -> accentColor
                else -> OpenGpPalette.Navy.copy(alpha = 0.85f)
            }
        ),
        modifier = Modifier
            .offset { offset }
            .size(clampedSize)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                alpha = if (pressed) PRESSED_ALPHA_BOOST.coerceAtLeast(idleAlpha) else idleAlpha
                val s = if (pressed) 0.92f else 1f
                scaleX = s
                scaleY = s
            }
            .then(touchModifier)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(clampedSize * 0.12f)
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun FloatingTogglePill(
    id: String,
    label: String,
    toggled: Boolean,
    accent: Color,
    idleAlpha: Float,
    scale: Float,
    offset: IntOffset,
    isEditing: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onToggle: () -> Unit,
    testTag: String
) {
    val currentOnToggle by rememberUpdatedState(onToggle)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnDrag by rememberUpdatedState(onDrag)

    val touchModifier = if (isEditing) {
        Modifier.pointerInput(id, true) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                currentOnSelect()
                var lastPos = down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - lastPos
                    lastPos = change.position
                    if (delta.x != 0f || delta.y != 0f) {
                        change.consume()
                        currentOnDrag(delta.x, delta.y)
                    }
                }
            }
        }
    } else {
        Modifier.pointerInput(id, false) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val up = waitForUpOrCancellation()
                if (up != null) {
                    currentOnToggle()
                }
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { offset }
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (toggled || isSelected) PRESSED_ALPHA_BOOST else idleAlpha }
            .then(touchModifier)
            .testTag(testTag)
    ) {
        Surface(
            color = if (toggled) accent else OpenGpPalette.CreamCard.copy(alpha = 0.90f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(
                width = when {
                    isSelected -> 2.5.dp
                    toggled -> 2.dp
                    else -> 1.5.dp
                },
                color = when {
                    isSelected -> OpenGpPalette.HudMarquee
                    else -> OpenGpPalette.Navy.copy(alpha = if (toggled) 1f else 0.85f)
                }
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (toggled) "$label ON" else label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = OpenGpPalette.Navy
                )
            }
        }
    }
}
