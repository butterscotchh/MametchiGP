package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.CabinetRuntimeState
import com.example.data.CabinetScene
import com.example.model.AspectRatio
import com.example.model.CabinetControl
import com.example.model.CameraSource
import com.example.model.ControlsConfig
import com.example.model.DeviceKind
import com.example.model.GameCatalog
import com.example.model.OpenGpSettings
import com.example.model.ProfilerLiveStats
import com.example.model.TouchControlLayout
import com.example.model.formatRaceTime
import com.example.ui.components.ButtonKind
import com.example.ui.components.NamCamTestPattern
import com.example.ui.components.OpenGpBigButton
import com.example.ui.components.OpenGpPillButton
import com.example.ui.theme.OpenGpPalette
import com.example.viewmodel.OpenGpUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class InGameOverlayScreen { None, Card, Settings }
private enum class InGameConfirm { None, TestMenu, Quit }

@Composable
fun CabinetRuntimeScreen(
    state: OpenGpUiState,
    onSetPaused: (Boolean) -> Unit,
    onUpdateAnalog: (steer: Float, gas: Float, brake: Float) -> Unit,
    onInsertCoin: () -> Unit,
    onPressStart: () -> Unit,
    onPressItem: () -> Unit,
    onPressCancel: () -> Unit,
    onPressService: () -> Unit,
    onCycleCharacter: (Int) -> Unit,
    onCycleCourse: (Int) -> Unit,
    onFinishTimeAttack: () -> Unit,
    onOpenTestMenu: () -> Unit,
    onToggleOverlay: () -> Unit,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onAddBinding: (DeviceKind, CabinetControl, String) -> Unit,
    onRemoveBinding: (DeviceKind, CabinetControl, Int) -> Unit,
    onRestoreDefaultControls: () -> Unit,
    onExportSettingsToml: () -> String,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rt = state.runtimeState
    var menuScreen by remember { mutableStateOf(InGameOverlayScreen.None) }
    var confirmAction by remember { mutableStateOf(InGameConfirm.None) }
    var manualPaused by remember { mutableStateOf(false) }

    var touchSteer by remember { mutableFloatStateOf(0f) }
    var tiltSteer by remember { mutableFloatStateOf(0f) }

    val steerLeftInteraction = remember { MutableInteractionSource() }
    val steerRightInteraction = remember { MutableInteractionSource() }
    val gasInteraction = remember { MutableInteractionSource() }
    val brakeInteraction = remember { MutableInteractionSource() }

    val steerLeftPressed by steerLeftInteraction.collectIsPressedAsState()
    val steerRightPressed by steerRightInteraction.collectIsPressedAsState()
    val gasPressed by gasInteraction.collectIsPressedAsState()
    val brakePressed by brakeInteraction.collectIsPressedAsState()

    var keyGas by remember { mutableStateOf(false) }
    var keyBrake by remember { mutableStateOf(false) }
    var keyLeft by remember { mutableStateOf(false) }
    var keyRight by remember { mutableStateOf(false) }

    // Optional accelerometer tilt steering
    val context = LocalContext.current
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

    LaunchedEffect(
        touchSteer,
        tiltSteer,
        steerLeftPressed,
        steerRightPressed,
        gasPressed,
        brakePressed,
        keyGas,
        keyBrake,
        keyLeft,
        keyRight
    ) {
        val buttonSteer = (if (steerRightPressed) 1f else 0f) - (if (steerLeftPressed) 1f else 0f)
        val keySteer = (if (keyRight) 1f else 0f) - (if (keyLeft) 1f else 0f)
        val combinedSteer = (touchSteer + buttonSteer + tiltSteer + keySteer).coerceIn(-1f, 1f)
        val gas = if (gasPressed || keyGas) 1f else 0f
        val brake = if (brakePressed || keyBrake) 1f else 0f
        onUpdateAnalog(combinedSteer, gas, brake)
    }

    LaunchedEffect(menuScreen, manualPaused, state.settings.pauseInMenu) {
        val menuPause = menuScreen != InGameOverlayScreen.None && state.settings.pauseInMenu
        onSetPaused(manualPaused || menuPause)
    }

    BackHandler {
        when {
            confirmAction != InGameConfirm.None -> confirmAction = InGameConfirm.None
            menuScreen == InGameOverlayScreen.Settings -> menuScreen = InGameOverlayScreen.Card
            menuScreen == InGameOverlayScreen.Card -> menuScreen = InGameOverlayScreen.None
            else -> menuScreen = InGameOverlayScreen.Card
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
            .onPreviewKeyEvent { ev ->
                val isDown = ev.type == KeyEventType.KeyDown
                val isUp = ev.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Escape -> {
                        if (isDown) {
                            menuScreen = when (menuScreen) {
                                InGameOverlayScreen.None -> InGameOverlayScreen.Card
                                InGameOverlayScreen.Settings -> InGameOverlayScreen.Card
                                InGameOverlayScreen.Card -> InGameOverlayScreen.None
                            }
                        }
                        true
                    }
                    Key.P -> {
                        if (isDown) manualPaused = !manualPaused
                        true
                    }
                    Key.F1 -> {
                        if (isDown) onPressService()
                        true
                    }
                    Key.F2 -> {
                        if (isDown) {
                            if (rt.scene == CabinetScene.TestMenu) onPressStart() else onOpenTestMenu()
                        }
                        true
                    }
                    Key.F7, Key.ButtonThumbRight -> {
                        if (isDown) onToggleOverlay()
                        true
                    }
                    Key.DirectionUp, Key.W, Key.ButtonR2 -> {
                        keyGas = isDown
                        true
                    }
                    Key.DirectionDown, Key.S, Key.ButtonL2 -> {
                        keyBrake = isDown
                        true
                    }
                    Key.DirectionLeft, Key.A -> {
                        keyLeft = isDown
                        true
                    }
                    Key.DirectionRight, Key.D -> {
                        keyRight = isDown
                        true
                    }
                    Key.Spacebar, Key.J, Key.ButtonA, Key.ButtonR1 -> {
                        if (isDown) onPressItem()
                        true
                    }
                    Key.Backspace, Key.K, Key.ButtonB, Key.ButtonL1 -> {
                        if (isDown) onPressCancel()
                        true
                    }
                    Key.Enter, Key.One, Key.ButtonStart -> {
                        if (isDown) onPressStart()
                        true
                    }
                    Key.C, Key.Five, Key.ButtonSelect -> {
                        if (isDown) onInsertCoin()
                        true
                    }
                    else -> false
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Cabinet Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OpenGpPalette.AsphaltDeep)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${rt.game.title} · ${rt.scene.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = OpenGpPalette.Chalk
                    )
                    Text(
                        text = rt.statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { manualPaused = !manualPaused },
                        modifier = Modifier.size(48.dp).testTag("runtime_pause_button")
                    ) {
                        Icon(
                            imageVector = if (rt.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (rt.paused) "Resume cabinet" else "Pause cabinet",
                            tint = if (rt.paused) OpenGpPalette.Marquee else OpenGpPalette.Dim
                        )
                    }
                    IconButton(
                        onClick = onToggleOverlay,
                        modifier = Modifier.size(48.dp).testTag("runtime_profiler_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = "Toggle performance overlay",
                            tint = if (state.profilerOverlay) OpenGpPalette.Marquee else OpenGpPalette.Dim
                        )
                    }
                    IconButton(
                        onClick = {
                            menuScreen = if (menuScreen == InGameOverlayScreen.None) InGameOverlayScreen.Card else InGameOverlayScreen.None
                        },
                        modifier = Modifier.size(48.dp).testTag("runtime_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open in-game menu",
                            tint = OpenGpPalette.Chalk
                        )
                    }
                }
            }

            // Arcade Viewport
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val targetRatio = when (state.settings.aspect) {
                    AspectRatio.Original -> 4f / 3f
                    AspectRatio.Wide16x9 -> 16f / 9f
                    AspectRatio.Wide16x10 -> 16f / 10f
                    AspectRatio.Wide21x9 -> 21f / 9f
                    AspectRatio.Auto -> (maxWidth / maxHeight).coerceIn(4f / 3f, 21f / 9f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(targetRatio, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.dp, OpenGpPalette.Line)
                ) {
                    ArcadeViewportCanvas(
                        rt = rt,
                        settings = state.settings,
                        heldCardName = state.heldCardName,
                        onCycleCharacter = onCycleCharacter,
                        onCycleCourse = onCycleCourse,
                        onFinishTimeAttack = onFinishTimeAttack
                    )

                    if (rt.paused && menuScreen == InGameOverlayScreen.None) {
                        Surface(
                            color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, OpenGpPalette.Marquee),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = "PAUSED",
                                style = MaterialTheme.typography.headlineMedium,
                                color = OpenGpPalette.Marquee,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                if (state.profilerOverlay) {
                    ProfilerOverlayCard(
                        stats = rt.profiler,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }
            }

            // Full Android Button / Touch Arcade Controls Deck
            CabinetTouchDeck(
                rt = rt,
                touchLayout = state.controls.touchLayout,
                touchSteer = touchSteer,
                sensitivity = state.controls.touchWheelSensitivity,
                isPaused = rt.paused,
                overlayEnabled = state.profilerOverlay,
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
                onInsertCoin = onInsertCoin,
                onPressStart = onPressStart,
                onPressItem = onPressItem,
                onPressCancel = onPressCancel,
                onPressService = onPressService,
                onPressTest = {
                    if (rt.scene == CabinetScene.TestMenu) onPressStart() else onOpenTestMenu()
                },
                onTogglePause = { manualPaused = !manualPaused },
                onToggleOverlay = onToggleOverlay
            )
        }

        // In-Game Pause Card & Settings Overlay
        if (menuScreen == InGameOverlayScreen.Card) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OpenGpPalette.AsphaltDeep.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Line),
                    modifier = Modifier
                        .width(360.dp)
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(rt.game.title, style = MaterialTheme.typography.titleLarge, color = OpenGpPalette.Chalk)
                        Text(
                            text = if (rt.paused) "Paused" else "Running",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpenGpPalette.Dim
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OpenGpBigButton(
                            label = "Resume",
                            kind = ButtonKind.Primary,
                            testTag = "in_game_resume_button",
                            onClick = {
                                manualPaused = false
                                menuScreen = InGameOverlayScreen.None
                            }
                        )
                        OpenGpBigButton(
                            label = "Settings",
                            kind = ButtonKind.Quiet,
                            testTag = "in_game_settings_button",
                            onClick = { menuScreen = InGameOverlayScreen.Settings }
                        )
                        OpenGpBigButton(
                            label = "Test menu",
                            kind = ButtonKind.Quiet,
                            onClick = { confirmAction = InGameConfirm.TestMenu }
                        )
                        OpenGpBigButton(
                            label = "Quit",
                            kind = ButtonKind.Danger,
                            testTag = "in_game_quit_button",
                            onClick = { confirmAction = InGameConfirm.Quit }
                        )
                    }
                }
            }
        } else if (menuScreen == InGameOverlayScreen.Settings) {
            Surface(
                color = OpenGpPalette.Asphalt,
                modifier = Modifier.fillMaxSize()
            ) {
                SettingsPagesScreen(
                    state = state,
                    onUpdateSettings = onUpdateSettings,
                    onUpdateControls = onUpdateControls,
                    onAddBinding = onAddBinding,
                    onRemoveBinding = onRemoveBinding,
                    onRestoreDefaultControls = onRestoreDefaultControls,
                    onToggleOverlay = onToggleOverlay,
                    onExportSettingsToml = onExportSettingsToml,
                    inGameMode = true,
                    onDone = { menuScreen = InGameOverlayScreen.Card }
                )
            }
        }
    }

    if (confirmAction == InGameConfirm.TestMenu) {
        AlertDialog(
            onDismissRequest = { confirmAction = InGameConfirm.None },
            containerColor = OpenGpPalette.Panel,
            title = { Text("Open the test menu?", color = OpenGpPalette.Chalk) },
            text = { Text("The cabinet switches into the operator's test menu.", color = OpenGpPalette.Dim) },
            confirmButton = {
                TextButton(onClick = {
                    confirmAction = InGameConfirm.None
                    menuScreen = InGameOverlayScreen.None
                    manualPaused = false
                    onOpenTestMenu()
                }) {
                    Text("Test menu", color = OpenGpPalette.Marquee)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = InGameConfirm.None }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    } else if (confirmAction == InGameConfirm.Quit) {
        AlertDialog(
            onDismissRequest = { confirmAction = InGameConfirm.None },
            containerColor = OpenGpPalette.Panel,
            title = { Text("Quit ${rt.game.title}?", color = OpenGpPalette.Chalk) },
            text = { Text("Your settings are saved. A race in progress ends, and the cabinet closes.", color = OpenGpPalette.Dim) },
            confirmButton = {
                TextButton(onClick = {
                    confirmAction = InGameConfirm.None
                    onQuit()
                }) {
                    Text("Quit", color = OpenGpPalette.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = InGameConfirm.None }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    }
}

@Composable
private fun ArcadeViewportCanvas(
    rt: CabinetRuntimeState,
    settings: OpenGpSettings,
    heldCardName: String,
    onCycleCharacter: (Int) -> Unit,
    onCycleCourse: (Int) -> Unit,
    onFinishTimeAttack: () -> Unit
) {
    val context = LocalContext.current
    val courses = remember(rt.game.id) { GameCatalog.coursesForGame(rt.game.id) }
    val chars = remember(rt.game.id) { GameCatalog.charactersForGame(rt.game.id) }
    val currentCourse = courses.getOrNull(rt.selectedCourseIdx) ?: courses.first()
    val currentChar = chars.getOrNull(rt.selectedCharIdx) ?: chars.first()

    Box(modifier = Modifier.fillMaxSize()) {
        // Dynamic 3D-style road perspective Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizon = h * 0.42f

            // Sky
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(OpenGpPalette.AsphaltDeep, Color(0xFF1F365C), Color(0xFF2E5485)),
                    startY = 0f,
                    endY = horizon
                ),
                size = Size(w, horizon)
            )
            // Ground
            drawRect(
                color = Color(0xFF16241B),
                topLeft = Offset(0f, horizon),
                size = Size(w, h - horizon)
            )

            // Perspective road curving with steering & scrolling with distanceProgress
            val curveOffset = rt.steerInput * w * 0.16f
            val roadTopW = w * 0.14f
            val roadBotW = w * 0.86f
            val roadPath = Path().apply {
                moveTo(w * 0.5f - roadTopW * 0.5f + curveOffset, horizon)
                lineTo(w * 0.5f + roadTopW * 0.5f + curveOffset, horizon)
                lineTo(w * 0.5f + roadBotW * 0.5f, h)
                lineTo(w * 0.5f - roadBotW * 0.5f, h)
                close()
            }
            drawPath(roadPath, color = OpenGpPalette.Asphalt)

            // Animated dashed center line
            val stripePhase = (rt.distanceProgress * 24f) % 1f
            for (i in 0 until 8) {
                val t0 = ((i + stripePhase) / 8f).coerceIn(0f, 1f)
                val t1 = ((i + stripePhase + 0.45f) / 8f).coerceIn(0f, 1f)
                val y0 = horizon + (h - horizon) * t0 * t0
                val y1 = horizon + (h - horizon) * t1 * t1
                val cx0 = w * 0.5f + curveOffset * (1f - t0 * t0)
                val cx1 = w * 0.5f + curveOffset * (1f - t1 * t1)
                drawLine(
                    color = OpenGpPalette.Marquee.copy(alpha = 0.85f),
                    start = Offset(cx0, y0),
                    end = Offset(cx1, y1),
                    strokeWidth = (2f + t1 * 6f)
                )
            }

            // Kart silhouette at bottom center
            val kartX = w * 0.5f + rt.steerInput * 28f
            val kartY = h * 0.84f
            drawOval(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(kartX - 42f, kartY + 12f),
                size = Size(84f, 20f)
            )
            drawRoundRect(
                color = OpenGpPalette.Red,
                topLeft = Offset(kartX - 28f, kartY - 12f),
                size = Size(56f, 30f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawCircle(color = OpenGpPalette.Marquee, radius = 10f, center = Offset(kartX, kartY - 14f))
        }

        // Scene-specific Triforce cabinet HUD overlays
        when (rt.scene) {
            CabinetScene.Attract -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = rt.game.title.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = OpenGpPalette.Marquee
                    )
                    Text(
                        text = if (rt.freePlay) "FREE PLAY — PRESS START OR ITEM" else "INSERT COIN (${rt.credits} CREDITS)",
                        style = MaterialTheme.typography.labelLarge,
                        color = OpenGpPalette.Chalk
                    )
                }
            }

            CabinetScene.CardPrompt -> {
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Marquee),
                    modifier = Modifier.align(Alignment.Center).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("SANWA CRP-1231LR CARD READER", style = MaterialTheme.typography.labelSmall, color = OpenGpPalette.Marquee)
                        Text(
                            text = if (heldCardName.isNotBlank()) "Mario Card Inserted: $heldCardName" else "No Mario Card Selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = OpenGpPalette.Chalk
                        )
                        Text("Press START or ITEM to continue", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                    }
                }
            }

            CabinetScene.CameraPhoto -> {
                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Blue),
                    modifier = Modifier.align(Alignment.Center).padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("NamCam2 — Align your face within the frame!", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
                        Box(
                            modifier = Modifier
                                .width(180.dp)
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(2.dp, OpenGpPalette.Marquee, RoundedCornerShape(8.dp))
                        ) {
                            when {
                                settings.camera == CameraSource.DeviceCamera && hasPerm -> {
                                    CameraXPreviewBox(
                                        useFront = settings.cameraFacing == "Front",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                settings.camera == CameraSource.TestPattern -> {
                                    NamCamTestPattern(modifier = Modifier.fillMaxSize())
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(OpenGpPalette.Panel),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Camera Off", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                                    }
                                }
                            }
                        }
                        Text("Press ITEM or START to snap photo", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Marquee)
                    }
                }
            }

            CabinetScene.CourseSelect -> {
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Line),
                    modifier = Modifier.align(Alignment.Center).padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("RACER & COURSE SELECT", style = MaterialTheme.typography.labelLarge, color = OpenGpPalette.Marquee)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OpenGpPillButton(label = "<", onClick = { onCycleCharacter(-1) })
                            Text(currentChar.name, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
                            OpenGpPillButton(label = ">", onClick = { onCycleCharacter(1) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OpenGpPillButton(label = "<", onClick = { onCycleCourse(-1) })
                            Text(currentCourse.name, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Blue)
                            OpenGpPillButton(label = ">", onClick = { onCycleCourse(1) })
                        }
                        Text("Press START or ITEM to start race", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                    }
                }
            }

            CabinetScene.Racing -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("${currentCourse.name} · ${currentChar.name}", style = MaterialTheme.typography.labelSmall, color = OpenGpPalette.Marquee)
                            Text("LAP ${rt.lap}/${rt.totalLaps} · ${formatRaceTime(rt.raceElapsedMs)}", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Item: ${rt.itemHeld}",
                                style = MaterialTheme.typography.labelLarge,
                                color = OpenGpPalette.Blue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        OpenGpPillButton(
                            label = "Finish TA",
                            kind = ButtonKind.Primary,
                            testTag = "finish_time_attack_button",
                            onClick = onFinishTimeAttack
                        )
                    }
                }
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${rt.speedKmh.toInt()} km/h",
                        style = MaterialTheme.typography.titleLarge,
                        color = OpenGpPalette.Marquee,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            CabinetScene.TimeAttackFinish -> {
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Marquee),
                    modifier = Modifier.align(Alignment.Center).padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("TIME ATTACK FINISH!", style = MaterialTheme.typography.titleLarge, color = OpenGpPalette.Marquee)
                        Text("${currentCourse.name} · ${formatRaceTime(rt.raceElapsedMs.coerceAtLeast(48_250L))}", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
                        Text("Ghost saved locally in user/ghosts/${rt.game.id}/", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Green)
                        Text("Press START to race again", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                    }
                }
            }

            CabinetScene.TestMenu -> {
                val menuItems = listOf(
                    "1. I/O & PEDAL CHECK (STEER ${String.format(java.util.Locale.US, "%+.2f", rt.steerInput)} · GAS ${(rt.gasInput * 255).toInt()} · BRK ${(rt.brakeInput * 255).toInt()})",
                    "2. GAME ID: ${rt.game.id} (${rt.game.supportedRelease}) · MEM1 ${rt.game.mem1SizeMb} MiB",
                    "3. CABINET NO: ${if (settings.cabinet == 0) 1 else settings.cabinet} · FREE PLAY: ${if (settings.freePlay) "ON" else "OFF"}",
                    "4. MARIO CARD READER: SANWA CRP-1231LR (${if (heldCardName.isBlank()) "EMPTY" else heldCardName})"
                )
                Surface(
                    color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Green),
                    modifier = Modifier.align(Alignment.Center).padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("TRIFORCE OPERATOR TEST MENU", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Green)
                        menuItems.forEachIndexed { idx, line ->
                            val selected = idx == rt.testMenuItemIndex
                            Text(
                                text = (if (selected) "> " else "  ") + line,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) OpenGpPalette.Marquee else OpenGpPalette.Chalk
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("SERVICE: Move cursor · TEST or START: Exit test menu", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                    }
                }
            }
        }
    }
}

@Composable
private fun CabinetTouchDeck(
    rt: CabinetRuntimeState,
    touchLayout: TouchControlLayout,
    touchSteer: Float,
    sensitivity: Float,
    isPaused: Boolean,
    overlayEnabled: Boolean,
    onSteerChange: (Float) -> Unit,
    onToggleTouchLayout: () -> Unit,
    steerLeftInteraction: MutableInteractionSource,
    steerRightInteraction: MutableInteractionSource,
    gasInteraction: MutableInteractionSource,
    brakeInteraction: MutableInteractionSource,
    onInsertCoin: () -> Unit,
    onPressStart: () -> Unit,
    onPressItem: () -> Unit,
    onPressCancel: () -> Unit,
    onPressService: () -> Unit,
    onPressTest: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleOverlay: () -> Unit
) {
    val steerLeftPressed by steerLeftInteraction.collectIsPressedAsState()
    val steerRightPressed by steerRightInteraction.collectIsPressedAsState()
    val gasPressed by gasInteraction.collectIsPressedAsState()
    val brakePressed by brakeInteraction.collectIsPressedAsState()

    Surface(
        color = OpenGpPalette.AsphaltDeep,
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Arcade System & Operator Button Bar (Coin, Start, Service, Test, Pause, FPS, Mode)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OpenGpPillButton(
                    label = "Coin (${rt.credits})",
                    onClick = onInsertCoin,
                    testTag = "cabinet_coin_button"
                )
                OpenGpPillButton(
                    label = "Start",
                    kind = ButtonKind.Primary,
                    onClick = onPressStart,
                    testTag = "cabinet_start_button"
                )
                OpenGpPillButton(
                    label = "Service",
                    onClick = onPressService,
                    testTag = "cabinet_service_button"
                )
                OpenGpPillButton(
                    label = if (rt.scene == CabinetScene.TestMenu) "Exit Test" else "Test",
                    onClick = onPressTest,
                    testTag = "cabinet_test_button"
                )
                OpenGpPillButton(
                    label = if (isPaused) "Resume" else "Pause",
                    kind = if (isPaused) ButtonKind.Primary else ButtonKind.Quiet,
                    onClick = onTogglePause,
                    testTag = "cabinet_pause_button"
                )
                OpenGpPillButton(
                    label = if (overlayEnabled) "FPS On" else "FPS",
                    kind = if (overlayEnabled) ButtonKind.Primary else ButtonKind.Quiet,
                    onClick = onToggleOverlay,
                    testTag = "cabinet_fps_button"
                )
                OpenGpPillButton(
                    label = if (touchLayout == TouchControlLayout.ArcadeButtons) "Mode: Buttons" else "Mode: Wheel",
                    onClick = onToggleTouchLayout,
                    testTag = "cabinet_layout_toggle_button"
                )
            }

            // Primary Driving Deck: Left-hand Steering + Center Actions + Right-hand Pedals
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isTabletWide = maxWidth >= 600.dp
                val pedalWidth = if (isTabletWide) 88.dp else 64.dp
                val steerBtnWidth = if (isTabletWide) 92.dp else 68.dp
                val controlHeight = if (isTabletWide) 92.dp else 80.dp

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Steering Controls
                    if (touchLayout == TouchControlLayout.ArcadeButtons) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HoldPadButton(
                                label = "◀",
                                subLabel = "LEFT",
                                pressed = steerLeftPressed,
                                interactionSource = steerLeftInteraction,
                                accentColor = OpenGpPalette.Blue,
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
                                accentColor = OpenGpPalette.Blue,
                                modifier = Modifier
                                    .width(steerBtnWidth)
                                    .height(controlHeight)
                                    .testTag("cabinet_steer_right_button")
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(controlHeight + 12.dp)
                                .clip(CircleShape)
                                .background(OpenGpPalette.Panel)
                                .border(2.dp, OpenGpPalette.Line, CircleShape)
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
                                    color = OpenGpPalette.Marquee,
                                    radius = r,
                                    style = Stroke(width = 8f)
                                )
                                val angleRad = rt.steerInput * (PI.toFloat() * 0.65f) - PI.toFloat() / 2f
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
                            Text("STEER", style = MaterialTheme.typography.labelSmall, color = OpenGpPalette.Dim)
                        }
                    }

                    // Action Buttons: Item & VS Cancel / Back
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OpenGpPillButton(
                            label = "ITEM",
                            kind = ButtonKind.Primary,
                            onClick = onPressItem,
                            testTag = "cabinet_item_button"
                        )
                        OpenGpPillButton(
                            label = "BACK",
                            onClick = onPressCancel,
                            testTag = "cabinet_cancel_button"
                        )
                    }

                    // Brake & Gas Pedal Buttons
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
        color = accentColor.copy(alpha = if (pressed) 0.52f else 0.22f),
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
                color = OpenGpPalette.Chalk
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = OpenGpPalette.Dim
            )
        }
    }
}

@Composable
private fun ProfilerOverlayCard(
    stats: ProfilerLiveStats,
    modifier: Modifier = Modifier
) {
    Surface(
        color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = modifier.width(210.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = String.format(java.util.Locale.US, "%.1f fps · %.1f ms (p99 %.1f)", stats.fps, stats.guestMs, stats.p99Ms),
                style = MaterialTheme.typography.labelLarge,
                color = OpenGpPalette.Marquee
            )
            Text(
                text = "Drops ${stats.drops} · Hitches ${stats.hitches} · ${stats.textures} tex",
                style = MaterialTheme.typography.bodySmall,
                color = OpenGpPalette.Chalk
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val hist = stats.frameHistoryMs
                if (hist.isNotEmpty()) {
                    val stepW = size.width / hist.size.coerceAtLeast(1)
                    hist.forEachIndexed { idx, ms ->
                        val norm = (ms / 33.3f).coerceIn(0.1f, 1f)
                        val barH = size.height * norm
                        drawRect(
                            color = if (ms > 21f) OpenGpPalette.Red else OpenGpPalette.Green,
                            topLeft = Offset(idx * stepW, size.height - barH),
                            size = Size((stepW - 1f).coerceAtLeast(1f), barH)
                        )
                    }
                }
            }
        }
    }
}
