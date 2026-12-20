package org.dolphinemu.dolphinemu.opengp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.dolphinemu.dolphinemu.features.settings.ui.MenuTag
import org.dolphinemu.dolphinemu.features.settings.ui.SettingsActivity
import org.dolphinemu.dolphinemu.opengp.model.AspectRatio
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.GhostChoice
import org.dolphinemu.dolphinemu.opengp.model.GraphicsApi
import org.dolphinemu.dolphinemu.opengp.model.OPENGP_VERSION
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpBigButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpDivider
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSectionHeader
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingButtonRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingChoiceRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingSliderRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingToggleRow
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingValueRow
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState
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
    onToggleFpsOverlay: () -> Unit,
    onExportSettingsToml: () -> String,
    inGameMode: Boolean = false,
    applySafeInsets: Boolean = false,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var currentPage by remember { mutableStateOf(SettingsPage.Game) }
    var showTomlDialog by remember { mutableStateOf(false) }
    var showGameGuideDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Use a vertical sidebar only on tall wide screens (tablets).
        // On phone landscape (wide but short), horizontal pill tabs avoid stacking two sidebars and maximize width.
        val isCompactHeight = maxHeight < 520.dp
        val useSidebar = maxWidth >= 600.dp && !isCompactHeight
        val sidebarWidth = if (maxWidth >= 840.dp) 216.dp else 184.dp
        if (useSidebar) {
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = OpenGpPalette.CreamSoft,
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (applySafeInsets) {
                                    Modifier.windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Vertical + WindowInsetsSides.Start
                                        )
                                    )
                                } else Modifier
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            color = OpenGpPalette.Navy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        SettingsPage.entries.forEach { page ->
                            val selected = page == currentPage
                            Surface(
                                color = if (selected) OpenGpPalette.Navy else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_tab_${page.name.lowercase()}")
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { currentPage = page }
                            ) {
                                Text(
                                    text = page.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) OpenGpPalette.InkOnNavy else OpenGpPalette.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Dolphin Triforce Core\nMametchiGP $OPENGP_VERSION",
                            style = MaterialTheme.typography.bodySmall,
                            color = OpenGpPalette.Dim,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (applySafeInsets) {
                                Modifier.windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(
                                        WindowInsetsSides.Vertical + WindowInsetsSides.End
                                    )
                                )
                            } else Modifier
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(currentPage.title, style = MaterialTheme.typography.headlineMedium, color = OpenGpPalette.Navy)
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
                        onToggleFpsOverlay = onToggleFpsOverlay,
                        onOpenGameGuide = { showGameGuideDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (applySafeInsets) {
                            Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        } else Modifier
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 6.dp else 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = currentPage.title,
                        style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        color = OpenGpPalette.Navy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                            color = if (selected) OpenGpPalette.Navy else OpenGpPalette.CreamCard,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (selected) OpenGpPalette.Navy else OpenGpPalette.Line),
                            modifier = Modifier
                                .testTag("settings_tab_${page.name.lowercase()}")
                                .clip(RoundedCornerShape(50))
                                .clickable { currentPage = page }
                        ) {
                            Text(
                                text = page.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) OpenGpPalette.InkOnNavy else OpenGpPalette.Ink,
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
                    onToggleFpsOverlay = onToggleFpsOverlay,
                    onOpenGameGuide = { showGameGuideDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showTomlDialog) {
        val tomlText = remember(state.settings) { onExportSettingsToml() }
        AlertDialog(
            onDismissRequest = { showTomlDialog = false },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("user/settings.toml", color = OpenGpPalette.Navy) },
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
                    Text("Close", color = OpenGpPalette.Navy)
                }
            }
        )
    }

    if (showGameGuideDialog) {
        HowToGetGameDialog(onDismiss = { showGameGuideDialog = false })
    }
}

@Composable
private fun HowToGetGameDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpenGpPalette.CreamCard,
        title = {
            Text(
                text = "How do I get the game?",
                style = MaterialTheme.typography.titleLarge,
                color = OpenGpPalette.Navy
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "MametchiGP does not include or link to copyrighted game files or BIOS firmware. To play, prepare your own legally dumped files:",
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim
                )
                Surface(
                    color = OpenGpPalette.CreamSoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "1. Game Disc Image",
                            style = MaterialTheme.typography.titleSmall,
                            color = OpenGpPalette.Navy
                        )
                        Text(
                            text = "Use your own dump of Mario Kart Arcade GP (GGPE01) or Arcade GP 2 (GGPE02 / GNLE82) in .iso, .gcm, or .chd format, then select it via Games → Add Disc Image.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OpenGpPalette.Ink
                        )
                    }
                }
                Surface(
                    color = OpenGpPalette.CreamSoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "2. Triforce BIOS (segaboot.gcm)",
                            style = MaterialTheme.typography.titleSmall,
                            color = OpenGpPalette.Navy
                        )
                        Text(
                            text = "Dump segaboot.gcm from your own Triforce hardware and import it from the Games tab. MametchiGP places it in User/Triforce/segaboot.gcm automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OpenGpPalette.Ink
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = OpenGpPalette.Navy)
            }
        }
    )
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
    onToggleFpsOverlay: () -> Unit,
    onOpenGameGuide: () -> Unit,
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
                        help = if (state.heldCardName.isBlank()) "Playing without a card." else "Active card slot for this cabinet.",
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
                        help = "Which ghost races in Time Attack.",
                        selectedLabel = s.ghost.label,
                        options = GhostChoice.entries.map { it to it.label },
                        onSelect = { g -> onUpdateSettings { it.copy(ghost = g) } }
                    )
                }
                item { OpenGpSectionHeader("Pause & QoL") }
                item {
                    OpenGpSettingToggleRow(
                        label = "Pause while the menu is open",
                        help = "Pause emulation automatically while the Pause Card is open.",
                        checked = s.pauseInMenu,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(pauseInMenu = v) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Pause when unfocused",
                        help = "Pause Dolphin emulation when the app moves to the background.",
                        checked = s.pauseInBackground,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(pauseInBackground = v) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Brake goes back",
                        help = "Press the brake to go back a screen in GP 2 menus.",
                        checked = s.brakeGoesBack,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(brakeGoesBack = v) } }
                    )
                }
                item { OpenGpSectionHeader("Arcade") }
                item {
                    OpenGpSettingToggleRow(
                        label = "Free play",
                        help = "Preferred cabinet coin setting.",
                        checked = s.freePlay,
                        testTag = "free_play_toggle",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(freePlay = v) } }
                    )
                }
                item {
                    OpenGpDivider()
                    OpenGpBigButton(
                        label = "How do I get the game?",
                        kind = ButtonKind.Quiet,
                        testTag = "how_to_get_game_button",
                        onClick = onOpenGameGuide
                    )
                }
            }

            SettingsPage.Video -> {
                item {
                    OpenGpSettingToggleRow(
                        label = "Full screen",
                        help = "Expand viewport edge-to-edge on supported displays.",
                        checked = s.fullscreen,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(fullscreen = v) } }
                    )
                }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Aspect ratio",
                        help = "Synced live to Dolphin GFX Aspect Ratio.",
                        selectedLabel = s.aspect.label,
                        options = AspectRatio.entries.map { it to it.label },
                        onSelect = { ratio -> onUpdateSettings { it.copy(aspect = ratio) } }
                    )
                }
                item {
                    val resLabels = listOf(
                        0 to "Auto (1×)",
                        1 to "1× (Original 640×528)",
                        2 to "2× (720p)",
                        3 to "3× (1080p)",
                        4 to "4× (1440p)",
                        5 to "5×",
                        6 to "6× (4K)"
                    )
                    OpenGpSettingChoiceRow(
                        label = "Internal resolution",
                        help = "Synced directly to Dolphin EFB Scale.",
                        selectedLabel = resLabels.firstOrNull { it.first == s.internalResolutionScale }?.second ?: "Auto",
                        options = resLabels,
                        onSelect = { scale -> onUpdateSettings { it.copy(internalResolutionScale = scale) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "VSync",
                        help = "Lock Dolphin swap interval to display refresh rate.",
                        checked = s.vsync,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(vsync = v) } }
                    )
                }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Graphics API",
                        help = if (inGameMode) "Applies on next game launch." else "Synced to Dolphin GFX Backend.",
                        selectedLabel = s.graphicsApi.label,
                        options = GraphicsApi.entries.map { it to it.label },
                        onSelect = { api -> onUpdateSettings { it.copy(graphicsApi = api) } }
                    )
                }
            }

            SettingsPage.Sound -> {
                item {
                    OpenGpSettingSliderRow(
                        label = "Volume",
                        help = "Master audio output level synced to Dolphin Audio Volume.",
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
                    OpenGpSectionHeader("Dolphin Triforce Runtime")
                    OpenGpSettingToggleRow(
                        label = "Show FPS & Frame Times HUD",
                        help = "Toggle Dolphin's native GFX_SHOW_FPS & GFX_SHOW_FTIMES overlay.",
                        checked = state.showFpsOverlay,
                        onCheckedChange = { onToggleFpsOverlay() }
                    )
                }
                item {
                    OpenGpSettingValueRow(
                        label = "Triforce AM Baseboard",
                        help = "Hardware expansion bus configuration written to Dolphin.ini.",
                        value = "SerialPort1 = 6 · SIDevice0 = 11"
                    )
                }
                item {
                    OpenGpSettingValueRow(
                        label = "Graphics Backend",
                        help = "Active Android GPU backend configured for Dolphin.",
                        value = if (s.graphicsApi == GraphicsApi.OpenGLES) "OGL (OpenGL ES)" else "Vulkan (arm64-v8a)"
                    )
                }
                item {
                    val context = LocalContext.current
                    OpenGpSettingValueRow(
                        label = "Dolphin Core Mode",
                        help = "Dolphin telemetry, RetroAchievements, and Triforce WAN are forced offline (0.0.0.0/0=127.0.0.1).",
                        value = "Emulator Offline · App Online-Ready"
                    )
                    Spacer(modifier = Modifier.padding(top = 8.dp))
                    OpenGpSettingButtonRow(
                        label = "Advanced Dolphin Settings",
                        help = "Inspect graphics hacks, paths, and native Dolphin INI options.",
                        buttonLabel = "Open Core Settings",
                        kind = ButtonKind.Quiet,
                        onClick = { SettingsActivity.launch(context, MenuTag.SETTINGS) }
                    )
                }
            }
        }
    }
}
