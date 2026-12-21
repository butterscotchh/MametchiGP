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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.GraphicsApi
import org.dolphinemu.dolphinemu.opengp.model.OPENGP_VERSION
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.TargetResolutionPresets
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpInfoBox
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
    Performance("Performance")
}

@Composable
fun SettingsPagesScreen(
    state: OpenGpUiState,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onSelectHeldCard: (String, String) -> Unit,
    onRebootToApplyCard: (() -> Unit)? = null,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onToggleFpsOverlay: () -> Unit,
    inGameMode: Boolean = false,
    applySafeInsets: Boolean = false,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var currentPage by remember { mutableStateOf(SettingsPage.Game) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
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
                            text = "MametchiGP $OPENGP_VERSION",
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
                        if (onDone != null) {
                            OpenGpPillButton(label = "Done", kind = ButtonKind.Primary, onClick = onDone)
                        }
                    }
                    SettingsPageContent(
                        page = currentPage,
                        state = state,
                        inGameMode = inGameMode,
                        onUpdateSettings = onUpdateSettings,
                        onSelectHeldCard = onSelectHeldCard,
                        onRebootToApplyCard = onRebootToApplyCard,
                        onUpdateControls = onUpdateControls,
                        onToggleFpsOverlay = onToggleFpsOverlay,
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
                    if (onDone != null) {
                        OpenGpPillButton(label = "Done", kind = ButtonKind.Primary, onClick = onDone)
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
                    onSelectHeldCard = onSelectHeldCard,
                    onRebootToApplyCard = onRebootToApplyCard,
                    onUpdateControls = onUpdateControls,
                    onToggleFpsOverlay = onToggleFpsOverlay,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingsPageContent(
    page: SettingsPage,
    state: OpenGpUiState,
    inGameMode: Boolean,
    onUpdateSettings: ((OpenGpSettings) -> OpenGpSettings) -> Unit,
    onSelectHeldCard: (String, String) -> Unit,
    onRebootToApplyCard: (() -> Unit)?,
    onUpdateControls: ((ControlsConfig) -> ControlsConfig) -> Unit,
    onToggleFpsOverlay: () -> Unit,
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
                        help = when {
                            inGameMode -> "Card changes apply after rebooting the cabinet."
                            state.heldCardName.isBlank() -> "Playing without a card."
                            else -> "Active card slot for this cabinet."
                        },
                        selectedLabel = state.heldCardName.ifBlank { "No card" },
                        options = cardOptions,
                        onSelect = { chosen ->
                            onSelectHeldCard(game.id, chosen)
                        }
                    )
                }
                if (inGameMode && onRebootToApplyCard != null) {
                    item {
                        OpenGpPillButton(
                            label = "Apply Card & Reboot",
                            kind = ButtonKind.Primary,
                            testTag = "apply_card_and_reboot_button",
                            onClick = onRebootToApplyCard,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item { OpenGpSectionHeader("Pause") }
                item {
                    OpenGpSettingToggleRow(
                        label = "Pause while the menu is open",
                        help = "",
                        checked = s.pauseInMenu,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(pauseInMenu = v) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "Pause when unfocused",
                        help = "",
                        checked = s.pauseInBackground,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(pauseInBackground = v) } }
                    )
                }
                item { OpenGpSectionHeader("Patches") }
                item {
                    OpenGpSettingToggleRow(
                        label = "Bypass camera check",
                        help = "Writes the \$Disable CAM patch to avoid camera errors at boot.",
                        checked = s.bypassCameraCheck,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(bypassCameraCheck = v) } }
                    )
                }
                if (inGameMode) {
                    item {
                        OpenGpInfoBox("Restart the game to apply camera bypass changes.")
                    }
                }
            }

            SettingsPage.Video -> {
                item {
                    OpenGpSettingToggleRow(
                        label = "Full screen",
                        help = "",
                        checked = s.fullscreen,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(fullscreen = v) } }
                    )
                }
                item {
                    val normalized = TargetResolutionPresets.normalize(s.resolutionPreset)
                    val selectedLabel = TargetResolutionPresets.options
                        .firstOrNull { it.first == normalized }?.second ?: "Native"
                    OpenGpSettingChoiceRow(
                        label = "Target resolution",
                        help = "Lower = smoother on low-end devices.",
                        selectedLabel = selectedLabel,
                        options = TargetResolutionPresets.options,
                        onSelect = { preset -> onUpdateSettings { it.copy(resolutionPreset = preset) } }
                    )
                }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Aspect ratio",
                        help = "",
                        selectedLabel = s.aspect.label,
                        options = AspectRatio.entries.map { it to it.label },
                        onSelect = { ratio -> onUpdateSettings { it.copy(aspect = ratio) } }
                    )
                }
                item {
                    val resLabels = listOf(
                        0 to "Auto (1x)",
                        1 to "1x (640x528)",
                        2 to "2x (720p)",
                        3 to "3x (1080p)",
                        4 to "4x (1440p)",
                        5 to "5x",
                        6 to "6x (4K)"
                    )
                    OpenGpSettingChoiceRow(
                        label = "Internal resolution",
                        help = "",
                        selectedLabel = resLabels.firstOrNull { it.first == s.internalResolutionScale }?.second ?: "Auto",
                        options = resLabels,
                        onSelect = { scale -> onUpdateSettings { it.copy(internalResolutionScale = scale) } }
                    )
                }
                item {
                    OpenGpSettingToggleRow(
                        label = "VSync",
                        help = "",
                        checked = s.vsync,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(vsync = v) } }
                    )
                }
                item {
                    OpenGpSettingChoiceRow(
                        label = "Graphics API",
                        help = if (inGameMode) "Applies on next launch." else "",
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
                        help = "",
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
                        onUpdateControls = onUpdateControls
                    )
                }
            }

            SettingsPage.Performance -> {
                item {
                    OpenGpSettingToggleRow(
                        label = "Show FPS & Frame Times",
                        help = "",
                        checked = state.showFpsOverlay,
                        onCheckedChange = { onToggleFpsOverlay() }
                    )
                }
                item {
                    OpenGpSettingValueRow(
                        label = "Graphics Backend",
                        help = "",
                        value = if (s.graphicsApi == GraphicsApi.OpenGLES) "OpenGL ES" else "Vulkan"
                    )
                }
                item {
                    val normalized = TargetResolutionPresets.normalize(s.resolutionPreset)
                    OpenGpSettingValueRow(
                        label = "Target Resolution",
                        help = "",
                        value = "$normalized · ${if (s.internalResolutionScale <= 0) "1x" else "${s.internalResolutionScale}x"}"
                    )
                }
                item {
                    val context = LocalContext.current
                    OpenGpSettingButtonRow(
                        label = "Advanced Dolphin Settings",
                        help = "Graphics hacks, paths, and core INI options.",
                        buttonLabel = "Open",
                        kind = ButtonKind.Quiet,
                        onClick = { SettingsActivity.launch(context, MenuTag.SETTINGS) }
                    )
                }
            }
        }
    }
}
