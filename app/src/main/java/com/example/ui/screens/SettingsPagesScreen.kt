package com.example.ui.screens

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.AspectRatio
import com.example.model.CabinetControl
import com.example.model.CameraSource
import com.example.model.ControlsConfig
import com.example.model.DeviceKind
import com.example.model.GhostChoice
import com.example.model.GraphicsApi
import com.example.model.OPENGP_VERSION
import com.example.model.OpenGpSettings
import com.example.model.TouchControlLayout
import com.example.ui.components.ButtonKind
import com.example.ui.components.NamCamTestPattern
import com.example.ui.components.OpenGpDivider
import com.example.ui.components.OpenGpInfoBox
import com.example.ui.components.OpenGpPillButton
import com.example.ui.components.OpenGpSectionHeader
import com.example.ui.components.OpenGpSettingButtonRow
import com.example.ui.components.OpenGpSettingChoiceRow
import com.example.ui.components.OpenGpSettingSliderRow
import com.example.ui.components.OpenGpSettingToggleRow
import com.example.ui.components.OpenGpSettingValueRow
import com.example.ui.theme.OpenGpPalette
import com.example.viewmodel.OpenGpUiState
import kotlin.math.roundToInt

enum class SettingsPage(val title: String) {
    Game("Game"),
    Video("Video"),
    Sound("Sound"),
    Controls("Controls"),
    Camera("Camera"),
    Link("Linked cabinets"),
    Performance("Performance")
}

@Composable
fun SettingsPagesScreen(
    state: OpenGpUiState,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onAddBinding: (DeviceKind, CabinetControl, String) -> Unit,
    onRemoveBinding: (DeviceKind, CabinetControl, Int) -> Unit,
    onRestoreDefaultControls: () -> Unit,
    onToggleOverlay: () -> Unit,
    onExportSettingsToml: () -> String,
    inGameMode: Boolean = false,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var currentPage by remember { mutableStateOf(SettingsPage.Game) }
    var showTomlDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = OpenGpPalette.AsphaltDeep,
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            color = OpenGpPalette.Chalk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        SettingsPage.entries.forEach { page ->
                            val selected = page == currentPage
                            Surface(
                                color = if (selected) OpenGpPalette.PanelHover else OpenGpPalette.AsphaltDeep,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { currentPage = page }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(18.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(OpenGpPalette.Marquee)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = page.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) OpenGpPalette.Chalk else OpenGpPalette.Dim
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "Settings are shared by both games.\nOpenGP $OPENGP_VERSION",
                            style = MaterialTheme.typography.bodySmall,
                            color = OpenGpPalette.Faint,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(currentPage.title, style = MaterialTheme.typography.headlineMedium, color = OpenGpPalette.Chalk)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OpenGpPillButton(label = "settings.toml", onClick = { showTomlDialog = true })
                            if (onDone != null) {
                                OpenGpPillButton(label = "Done", kind = ButtonKind.Primary, onClick = onDone)
                            }
                        }
                    }
                    SettingsPageContent(
                        page = currentPage,
                        state = state,
                        inGameMode = inGameMode,
                        onUpdateSettings = onUpdateSettings,
                        onUpdateControls = onUpdateControls,
                        onAddBinding = onAddBinding,
                        onRemoveBinding = onRemoveBinding,
                        onRestoreDefaultControls = onRestoreDefaultControls,
                        onToggleOverlay = onToggleOverlay,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = currentPage.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = OpenGpPalette.Chalk
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OpenGpPillButton(label = "TOML", onClick = { showTomlDialog = true })
                        if (onDone != null) {
                            OpenGpPillButton(label = "Done", kind = ButtonKind.Primary, onClick = onDone)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsPage.entries.forEach { page ->
                        val selected = page == currentPage
                        Surface(
                            color = if (selected) OpenGpPalette.Marquee else OpenGpPalette.Panel,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (selected) OpenGpPalette.Marquee else OpenGpPalette.Line),
                            modifier = Modifier
                                .testTag("settings_tab_${page.name.lowercase()}")
                                .clip(RoundedCornerShape(50))
                                .clickable { currentPage = page }
                        ) {
                            Text(
                                text = page.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) OpenGpPalette.InkOnMarquee else OpenGpPalette.Chalk,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                SettingsPageContent(
                    page = currentPage,
                    state = state,
                    inGameMode = inGameMode,
                    onUpdateSettings = onUpdateSettings,
                    onUpdateControls = onUpdateControls,
                    onAddBinding = onAddBinding,
                    onRemoveBinding = onRemoveBinding,
                    onRestoreDefaultControls = onRestoreDefaultControls,
                    onToggleOverlay = onToggleOverlay,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showTomlDialog) {
        val tomlText = remember(state.settings) { onExportSettingsToml() }
        AlertDialog(
            onDismissRequest = { showTomlDialog = false },
            containerColor = OpenGpPalette.Panel,
            title = { Text("user/settings.toml", color = OpenGpPalette.Chalk) },
            text = {
                Text(
                    text = tomlText,
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { showTomlDialog = false }) {
                    Text("Close", color = OpenGpPalette.Marquee)
                }
            }
        )
    }
}

@Composable
private fun SettingsPageContent(
    page: SettingsPage,
    state: OpenGpUiState,
    inGameMode: Boolean,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onAddBinding: (DeviceKind, CabinetControl, String) -> Unit,
    onRemoveBinding: (DeviceKind, CabinetControl, Int) -> Unit,
    onRestoreDefaultControls: () -> Unit,
    onToggleOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = state.settings
    val c = state.controls
    val game = state.selectedGame

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (page) {
            SettingsPage.Game -> {
                item { OpenGpSectionHeader("Mario Card") }
                item {
                    val cardOptions = buildList {
                        add("" to "No card")
                        state.cards.forEach { card ->
                            val label = if (card.existsOnDisk) card.name else "${card.name} (blank)"
                            add(card.name to label)
                        }
                    }
                    OpenGpSettingChoiceRow(
                        label = "Card (${game.shortTitle})",
                        help = if (state.heldCardName.isBlank()) "Playing without a card." else "Currently selected card that gets read by the game.",
                        selectedLabel = state.heldCardName.ifBlank { "No card" },
                        options = cardOptions,
                        onSelect = { chosen ->
                            onUpdateSettings { cur ->
                                val map = cur.heldCards.toMutableMap()
                                map[game.id] = chosen
                                cur.copy(heldCards = map)
                            }
                        }
                    )
                }
                item { OpenGpSectionHeader("Time Attack") }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Ghost",
                        help = "Which ghost races in Time Attack (${game.ghostEngine} only).",
                        selectedLabel = s.ghost.label,
                        options = GhostChoice.entries.map { it to it.label },
                        onSelect = { g -> onUpdateSettings { it.copy(ghost = g) } }
                    )
                }
                item { OpenGpSectionHeader("Pause & QoL") }
                item {
                    OpenGpSettingToggleRow(
                        label = "Pause while the menu is open",
                        help = "Pause the game while the in-game menu is open (no effect in VS races).",
                        checked = s.pauseInMenu,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(pauseInMenu = v) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Pause when unfocused",
                        help = "Pause the game when the app moves to the background (no effect in VS races).",
                        checked = s.pauseInBackground,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(pauseInBackground = v) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Brake goes back",
                        help = "Press the brake to go back a screen in GP 2 menus (disabled in linked VS).",
                        checked = s.brakeGoesBack,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(brakeGoesBack = v) } }
                    )
                }
                item { OpenGpSectionHeader("Arcade") }
                item {
                    OpenGpSettingToggleRow(
                        label = "Free play",
                        help = "Enables Free Play mode without inserting coins.",
                        checked = s.freePlay,
                        testTag = "free_play_toggle",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(freePlay = v) } }
                    )
                }
            }

            SettingsPage.Video -> {
                item {
                    OpenGpSettingToggleRow(
                        label = "Full screen",
                        help = "Edge-to-edge immersive cabinet viewport during gameplay.",
                        checked = s.fullscreen,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(fullscreen = v) } }
                    )
                }
                item {
                    val sizes = listOf("640×528", "1280×720", "1280×1056", "1600×900", "1920×1080", "2560×1440")
                    OpenGpSettingChoiceRow(
                        label = "Render target size",
                        help = "Preferred virtual viewport size when not filling display.",
                        selectedLabel = s.resolutionPreset,
                        options = sizes.map { it to it },
                        onSelect = { size -> onUpdateSettings { it.copy(resolutionPreset = size) } }
                    )
                }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Aspect ratio",
                        help = "Set the aspect ratio of the game (4:3 original up to 21:9 ultrawide).",
                        selectedLabel = s.aspect.label,
                        options = AspectRatio.entries.map { it to it.label },
                        onSelect = { ratio -> onUpdateSettings { it.copy(aspect = ratio) } }
                    )
                }
                item {
                    val resLabels = listOf(
                        0 to "Auto",
                        1 to "1× (Original 640×528)",
                        2 to "2× (720p)",
                        3 to "3× (1080p)",
                        4 to "4× (1440p)",
                        5 to "5×",
                        6 to "6× (4K)",
                        7 to "7×",
                        8 to "8× (5K)"
                    )
                    OpenGpSettingChoiceRow(
                        label = "Internal resolution",
                        help = "How sharply the game draws, as a multiple of 640×528.",
                        selectedLabel = resLabels.first { it.first == s.internalResolutionScale }.second,
                        options = resLabels,
                        onSelect = { scale -> onUpdateSettings { it.copy(internalResolutionScale = scale) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "VSync",
                        help = "Lock presentation to display refresh rate.",
                        checked = s.vsync,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(vsync = v) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Frame pacing (experimental)",
                        help = "Syncs frame times to the original 59.94 Hz cabinet retrace schedule.",
                        checked = s.evenPacing,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(evenPacing = v) } }
                    )
                }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Graphics API",
                        help = "Preferred Android GPU backend.",
                        selectedLabel = s.graphicsApi.label,
                        options = GraphicsApi.entries.map { it to it.label },
                        onSelect = { api -> onUpdateSettings { it.copy(graphicsApi = api) } }
                    )
                }
                item {
                    OpenGpSettingValueRow(
                        label = "Renderer",
                        help = "Active GPU presentation pipeline.",
                        value = if (s.graphicsApi == GraphicsApi.OpenGLES) "OpenGL ES 3.2" else "Vulkan / Compose HWUI"
                    )
                }
            }

            SettingsPage.Sound -> {
                item {
                    OpenGpSettingSliderRow(
                        label = "Volume",
                        help = "Master output level for arcade chimes, audio DMA, and feedback.",
                        value = s.volume.toFloat(),
                        valueRange = 0f..100f,
                        step = 1f,
                        valueText = "${s.volume}%",
                        onValueChange = { v -> onUpdateSettings { it.copy(volume = v.roundToInt()) } }
                    )
                }
            }

            SettingsPage.Controls -> {
                item {
                    ControlsSettingsSection(
                        controls = c,
                        onUpdateControls = onUpdateControls,
                        onAddBinding = onAddBinding,
                        onRemoveBinding = onRemoveBinding,
                        onRestoreDefaults = onRestoreDefaultControls
                    )
                }
            }

            SettingsPage.Camera -> {
                item {
                    CameraSettingsSection(
                        settings = s,
                        inGameMode = inGameMode,
                        onUpdateSettings = onUpdateSettings
                    )
                }
            }

            SettingsPage.Link -> {
                item {
                    LinkSettingsSection(
                        settings = s,
                        state = state,
                        onUpdateSettings = onUpdateSettings
                    )
                }
            }

            SettingsPage.Performance -> {
                item {
                    val p = state.runtimeState.profiler
                    OpenGpSectionHeader("Live performance")
                    OpenGpSettingValueRow(
                        label = "Frame times",
                        help = "Recent game frames; busy time excludes idle waits.",
                        value = String.format(java.util.Locale.US, "%.1f fps · game %.1f ms · p99 %.1f ms", p.fps, p.guestMs, p.p99Ms)
                    )
                }
                item {
                    val p = state.runtimeState.profiler
                    OpenGpSettingValueRow(
                        label = "Drops & Hitches",
                        help = "Retraces without a new frame or long frames.",
                        value = "${p.drops} drops · ${p.hitches} hitches"
                    )
                }
                item {
                    val p = state.runtimeState.profiler
                    OpenGpSettingValueRow(
                        label = "GPU",
                        help = "Estimated texture cache and active pipelines.",
                        value = String.format(java.util.Locale.US, "%d textures, %.1f MB · %d pipelines", p.textures, p.textureMb, p.pipelines)
                    )
                }
                item {
                    val p = state.runtimeState.profiler
                    OpenGpSettingValueRow(
                        label = "Sound",
                        help = "Audio output queue latency and underruns.",
                        value = String.format(java.util.Locale.US, "%.0f ms queued · %d underruns", p.audioMs, p.audioUnderruns)
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Performance overlay",
                        help = "Show live frame times and FPS graph over the cabinet runtime.",
                        checked = state.profilerOverlay,
                        onCheckedChange = { onToggleOverlay() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsSettingsSection(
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
                    color = if (selected) OpenGpPalette.Chalk else OpenGpPalette.Panel,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (selected) OpenGpPalette.Chalk else OpenGpPalette.Line),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onUpdateControls { it.copy(activeDevice = kind) } }
                ) {
                    Text(
                        text = kind.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) OpenGpPalette.AsphaltDeep else OpenGpPalette.Chalk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (controls.activeDevice == DeviceKind.Touch) {
            OpenGpSettingChoiceRow(
                label = "On-screen touch layout",
                help = "Use full left/right steer buttons for tablets or a draggable touch wheel.",
                selectedLabel = controls.touchLayout.label,
                options = TouchControlLayout.entries.map { it to it.label },
                onSelect = { layout -> onUpdateControls { it.copy(touchLayout = layout) } }
            )
            OpenGpSettingToggleRow(
                label = "Accelerometer tilt steering",
                help = "Steer by tilting your phone or tablet horizontally in addition to on-screen buttons.",
                checked = controls.gyroSteeringEnabled,
                onCheckedChange = { v -> onUpdateControls { it.copy(gyroSteeringEnabled = v) } }
            )
            OpenGpSettingSliderRow(
                label = "Touch wheel sensitivity",
                help = "Adjusts how quickly touch steering reaches full lock.",
                value = controls.touchWheelSensitivity,
                valueRange = 0.5f..2.0f,
                step = 0.1f,
                valueText = String.format(java.util.Locale.US, "%.1f×", controls.touchWheelSensitivity),
                onValueChange = { v -> onUpdateControls { it.copy(touchWheelSensitivity = v) } }
            )
        }

        CabinetControl.entries.forEach { ctrl ->
            if (controls.activeDevice == DeviceKind.Keyboard && ctrl.isAxis) return@forEach
            val boundList = controls.bindings[controls.activeDevice]?.get(ctrl).orEmpty()
            Surface(
                color = OpenGpPalette.Panel,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OpenGpPalette.Line.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (ctrl.isProfiler) "${ctrl.label} (Profiler)" else ctrl.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = OpenGpPalette.Chalk
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        boundList.forEachIndexed { idx, label ->
                            Surface(
                                color = OpenGpPalette.AsphaltDeep,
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
                                    Text(label, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Chalk)
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove $label", tint = OpenGpPalette.Dim, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Surface(
                            color = OpenGpPalette.Marquee.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, OpenGpPalette.Marquee),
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
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = OpenGpPalette.Marquee, modifier = Modifier.size(14.dp))
                                Text("Add", style = MaterialTheme.typography.labelSmall, color = OpenGpPalette.Marquee)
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
        } else if (controls.activeDevice == DeviceKind.Gamepad || controls.activeDevice == DeviceKind.Wheel) {
            val dz = if (controls.activeDevice == DeviceKind.Gamepad) controls.gamepadDeadzonePercent else controls.wheelDeadzonePercent
            OpenGpSettingSliderRow(
                label = "Dead zone",
                help = "How far a stick or wheel moves before the game reads the input.",
                value = dz.toFloat(),
                valueRange = 0f..50f,
                step = 1f,
                valueText = "$dz%",
                onValueChange = { v ->
                    onUpdateControls {
                        if (controls.activeDevice == DeviceKind.Gamepad) it.copy(gamepadDeadzonePercent = v.roundToInt())
                        else it.copy(wheelDeadzonePercent = v.roundToInt())
                    }
                }
            )
            if (controls.activeDevice == DeviceKind.Wheel) {
                OpenGpSettingSliderRow(
                    label = "Wheel rotation",
                    help = "How far your wheel turns from lock to lock (most turn 900°).",
                    value = controls.wheelRotationDeg.toFloat(),
                    valueRange = 180f..1080f,
                    step = 10f,
                    valueText = "${controls.wheelRotationDeg}°",
                    onValueChange = { v ->
                        val rot = v.roundToInt()
                        onUpdateControls { it.copy(wheelRotationDeg = rot, wheelRangeDeg = it.wheelRangeDeg.coerceAtMost(rot)) }
                    }
                )
                OpenGpSettingSliderRow(
                    label = "Steering range",
                    help = "How far you turn your wheel for full lock. Arcade cabinets turn ~270°.",
                    value = controls.wheelRangeDeg.toFloat(),
                    valueRange = 90f..controls.wheelRotationDeg.toFloat(),
                    step = 10f,
                    valueText = "${controls.wheelRangeDeg}°",
                    onValueChange = { v -> onUpdateControls { it.copy(wheelRangeDeg = v.roundToInt()) } }
                )
            }
        }

        OpenGpSettingSliderRow(
            label = "Force feedback & Haptics",
            help = "Adjusts controller rumble and cabinet haptic bump intensity.",
            value = controls.forceFeedbackPercent.toFloat(),
            valueRange = 0f..200f,
            step = 5f,
            valueText = "${controls.forceFeedbackPercent}%",
            onValueChange = { v -> onUpdateControls { it.copy(forceFeedbackPercent = v.roundToInt()) } }
        )

        OpenGpSettingButtonRow(
            label = "Bindings",
            help = "Reset all bindings back to OpenGP's defaults.",
            buttonLabel = "Restore defaults",
            kind = ButtonKind.Danger,
            onClick = { confirmRestore = true }
        )
    }

    captureControl?.let { target ->
        AlertDialog(
            onDismissRequest = { captureControl = null },
            containerColor = OpenGpPalette.Panel,
            title = { Text("Bind ${target.label}", color = OpenGpPalette.Chalk) },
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
                    Text("Add", color = OpenGpPalette.Marquee)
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
            containerColor = OpenGpPalette.Panel,
            title = { Text("Restore default controls?", color = OpenGpPalette.Chalk) },
            text = { Text("This resets all touch, gamepad, keyboard, and wheel bindings and cannot be undone.", color = OpenGpPalette.Dim) },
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
private fun CameraSettingsSection(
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
        if (inGameMode) {
            OpenGpInfoBox("NamCam2 source changes take effect immediately in the cabinet photo check.")
        }
        OpenGpSettingChoiceRow(
            label = "NamCam2 Source",
            help = "The cabinet camera takes your racer portrait when starting a game.",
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
                    message = "Camera permission is required to use the device camera for NamCam2 photos.",
                    isProblem = true
                )
                OpenGpPillButton(
                    label = "Grant Camera Permission",
                    kind = ButtonKind.Primary,
                    onClick = { permLauncher.launch(Manifest.permission.CAMERA) }
                )
            } else {
                Text("NamCam2 Live Preview (4:3)", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
                CameraXPreviewBox(
                    useFront = settings.cameraFacing == "Front",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, OpenGpPalette.Line, RoundedCornerShape(12.dp))
                )
            }
        } else if (settings.camera == CameraSource.TestPattern) {
            Text("NamCam2 Test Pattern (4:3)", style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
            NamCamTestPattern(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, OpenGpPalette.Line, RoundedCornerShape(12.dp))
            )
        }

        OpenGpSettingValueRow(
            label = "Current camera device",
            help = "Emulated NamCam2 HTTP service at 192.168.29.104.",
            value = when (settings.camera) {
                CameraSource.Off -> "Off"
                CameraSource.DeviceCamera -> if (hasCameraPerm) "${settings.cameraFacing} Camera (320×240 JPEG)" else "Permission required"
                CameraSource.TestPattern -> "Colour bars (320×240 JPEG)"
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
private fun LinkSettingsSection(
    settings: OpenGpSettings,
    state: OpenGpUiState,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit
) {
    val link = state.linkStatus
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OpenGpInfoBox(
            "Link up to four cabinets for Versus races over your local Wi-Fi network. Give each OpenGP device its own cabinet number (1–4)."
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
            help = "Give each OpenGP its own number, 1 to 4.",
            selectedLabel = cabOptions.firstOrNull { it.first == settings.cabinet }?.second ?: "Use Machine Value",
            options = cabOptions,
            onSelect = { cab -> onUpdateSettings { it.copy(cabinet = cab) } }
        )
        OpenGpSettingToggleRow(
            label = "Link using LAN",
            help = "Broadcast UDP discovery beacons to other OpenGP cabinets on your local network.",
            checked = settings.lan,
            onCheckedChange = { v -> onUpdateSettings { it.copy(lan = v) } }
        )
        OpenGpSettingValueRow(
            label = "Base UDP/TCP port",
            help = "Ports used for cabinet beacons and M12 lockstep.",
            value = "${settings.linkPort}–${settings.linkPort + 39}"
        )

        val dotColor: androidx.compose.ui.graphics.Color
        val statusMsg: String
        when {
            !link.on || link.cabinet == 0 -> {
                dotColor = OpenGpPalette.Faint
                statusMsg = "Not linked. Select cabinet 1–4 to start LAN beacon discovery."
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
                statusMsg = "This is cabinet ${link.cabinet}, looking for other cabinets ${if (settings.lan) "on the local network" else "on loopback"}."
            }
        }

        Surface(
            color = OpenGpPalette.Panel,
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
                Text(statusMsg, style = MaterialTheme.typography.bodyMedium, color = OpenGpPalette.Chalk)
            }
        }
    }
}
