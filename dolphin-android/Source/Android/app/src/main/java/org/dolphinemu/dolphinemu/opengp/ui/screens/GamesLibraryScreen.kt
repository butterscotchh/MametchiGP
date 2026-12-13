package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.dolphinemu.dolphinemu.R
import org.dolphinemu.dolphinemu.opengp.model.ArcadeGameDef
import org.dolphinemu.dolphinemu.opengp.model.DiscInspectionResult
import org.dolphinemu.dolphinemu.opengp.model.GameCatalog
import org.dolphinemu.dolphinemu.opengp.model.RegisteredGameImage
import org.dolphinemu.dolphinemu.opengp.model.SegabootStatus
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpBigButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpInfoBox
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState

@Composable
fun GamesLibraryScreen(
    state: OpenGpUiState,
    onSelectGame: (String) -> Unit,
    onPickDiscImage: (Uri) -> Unit,
    onRemoveDiscImage: (String) -> Unit,
    onDismissInspection: () -> Unit,
    onImportSegaboot: (Uri) -> Unit,
    onPlayGame: (String, Boolean) -> Unit,
    onNavigateToCards: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickDiscImage(uri)
    }
    val segabootPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSegaboot(uri)
    }

    var pendingLaunchTestMenu by remember { mutableStateOf<Boolean?>(null) }

    val selectedGame = state.selectedGame
    val registered = state.registeredImages[selectedGame.id]

    val handlePlayRequest: (Boolean) -> Unit = { testMenu ->
        if (registered?.verified != true) {
            filePicker.launch(arrayOf("*/*"))
        } else if (!state.segabootStatus.installed) {
            pendingLaunchTestMenu = testMenu
        } else {
            onPlayGame(selectedGame.id, testMenu)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal MametchiGP Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = OpenGpPalette.Navy
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim
                    )
                }
                OpenGpPillButton(
                    label = stringResource(R.string.action_add_image),
                    kind = ButtonKind.Quiet,
                    testTag = "add_disc_image_button",
                    onClick = { filePicker.launch(arrayOf("*/*")) }
                )
            }
        }

        // Compact Triforce AM Baseboard BIOS (segaboot.gcm) Strip
        item {
            SegabootBiosStrip(
                status = state.segabootStatus,
                importing = state.isImportingSegaboot,
                onImportClick = { segabootPicker.launch(arrayOf("*/*")) }
            )
        }

        // Clean Segmented Game Switcher (GP2 / GP1)
        item {
            Surface(
                color = OpenGpPalette.CreamSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OpenGpPalette.Line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GameCatalog.games.forEach { game ->
                        val isSelected = game.id == state.selectedGameId
                        val isVerified = state.registeredImages[game.id]?.verified == true
                        GameSegmentPill(
                            game = game,
                            selected = isSelected,
                            verified = isVerified,
                            onClick = { onSelectGame(game.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Focused Clean Selected Game Card (No AI preview art)
        item {
            SelectedGameCard(
                game = selectedGame,
                registered = registered,
                heldCard = state.heldCardName,
                onPlay = { handlePlayRequest(false) },
                onTestMenu = { handlePlayRequest(true) },
                onAddDisc = { filePicker.launch(arrayOf("*/*")) },
                onRemoveDisc = { onRemoveDiscImage(selectedGame.id) },
                onOpenCards = onNavigateToCards
            )
        }

        // Disc Verification Progress / Last Inspection Diagnostics
        if (state.isInspectingDisc) {
            item {
                Surface(
                    color = OpenGpPalette.CreamCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Navy.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = OpenGpPalette.Navy,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "Verifying disc header & main.dol SHA-1...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpenGpPalette.Ink
                        )
                    }
                }
            }
        }

        state.lastInspection?.let { inspection ->
            item {
                DiscInspectionCard(
                    inspection = inspection,
                    onDismiss = onDismissInspection
                )
            }
        }

        // Discreet single-line legal footer
        item {
            Text(
                text = "MametchiGP includes no game files · Supports GGPE02 & GGPE01 (.iso / .gcm / .chd)",
                style = MaterialTheme.typography.bodySmall,
                color = OpenGpPalette.Faint,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }

    pendingLaunchTestMenu?.let { testMenu ->
        AlertDialog(
            onDismissRequest = { pendingLaunchTestMenu = null },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Triforce BIOS Missing", color = OpenGpPalette.Navy) },
            text = {
                Text(
                    "segaboot.gcm is not installed in User/Triforce/. Booting Mario Kart Arcade GP without it may fail on the AM Baseboard IPL. Import segaboot.gcm or launch anyway?",
                    color = OpenGpPalette.Dim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingLaunchTestMenu = null
                    segabootPicker.launch(arrayOf("*/*"))
                }) {
                    Text("Import segaboot.gcm", color = OpenGpPalette.Navy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingLaunchTestMenu = null
                    onPlayGame(selectedGame.id, testMenu)
                }) {
                    Text("Launch Anyway", color = OpenGpPalette.Ink)
                }
            }
        )
    }
}

@Composable
private fun SegabootBiosStrip(
    status: SegabootStatus,
    importing: Boolean,
    onImportClick: () -> Unit
) {
    val accent = if (status.installed) OpenGpPalette.Green else OpenGpPalette.Gold
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !importing, onClick = onImportClick)
            .testTag("import_segaboot_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (status.installed) Icons.Rounded.Memory else Icons.Rounded.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (status.installed) "Triforce BIOS Ready (segaboot.gcm)" else "Triforce BIOS Missing (segaboot.gcm)",
                    style = MaterialTheme.typography.labelLarge,
                    color = OpenGpPalette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (status.installed) {
                        "${status.sizeBytes / 1024} KiB in User/Triforce/ · Tap to replace"
                    } else {
                        "Tap to import segaboot.gcm into Dolphin User/Triforce/"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (importing) {
                CircularProgressIndicator(
                    color = OpenGpPalette.Navy,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = if (status.installed) "Replace" else "Import",
                    style = MaterialTheme.typography.labelLarge,
                    color = OpenGpPalette.Navy
                )
            }
        }
    }
}

@Composable
private fun GameSegmentPill(
    game: ArcadeGameDef,
    selected: Boolean,
    verified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) OpenGpPalette.Navy else OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(10.dp),
        border = if (selected) null else BorderStroke(1.dp, OpenGpPalette.Line.copy(alpha = 0.6f)),
        modifier = modifier
            .testTag("select_game_${game.id}")
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.shortTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) OpenGpPalette.InkOnNavy else OpenGpPalette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = game.id,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) OpenGpPalette.InkOnNavy.copy(alpha = 0.72f) else OpenGpPalette.Dim
                )
            }
            Icon(
                imageVector = if (verified) Icons.Rounded.CheckCircle else Icons.Rounded.Album,
                contentDescription = null,
                tint = when {
                    verified -> OpenGpPalette.Green
                    selected -> OpenGpPalette.InkOnNavy.copy(alpha = 0.65f)
                    else -> OpenGpPalette.Faint
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectedGameCard(
    game: ArcadeGameDef,
    registered: RegisteredGameImage?,
    heldCard: String,
    onPlay: () -> Unit,
    onTestMenu: () -> Unit,
    onAddDisc: () -> Unit,
    onRemoveDisc: () -> Unit,
    onOpenCards: () -> Unit
) {
    val isVerified = registered?.verified == true
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact metadata & verification badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = OpenGpPalette.NavyTint,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${game.id} · ${game.ghostEngine}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OpenGpPalette.Navy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                if (isVerified) {
                    Surface(
                        color = OpenGpPalette.Green.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, OpenGpPalette.Green.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = if (registered?.isChd == true) "CHD Verified" else "ISO Verified",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.Green,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Title & disc file
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = OpenGpPalette.Navy
                )
                Text(
                    text = registered?.displayName ?: "No disc image selected — tap Verify ISO / CHD",
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Compact Mario Card chip row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OpenGpPalette.CreamSoft)
                    .clickable(onClick = onOpenCards)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreditCard,
                        contentDescription = null,
                        tint = OpenGpPalette.Navy,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Mario Card: ${heldCard.ifBlank { "None" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = OpenGpPalette.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelLarge,
                        color = OpenGpPalette.Navy
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = OpenGpPalette.Navy,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Primary Navy CTA
            OpenGpBigButton(
                label = if (isVerified) "Play ${game.shortTitle}" else "Verify ISO / CHD to Play",
                kind = ButtonKind.Primary,
                testTag = "play_game_button",
                onClick = onPlay
            )

            // Secondary compact action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OpenGpPillButton(
                    label = if (registered != null) "Change Disc" else "Verify ISO / CHD",
                    kind = ButtonKind.Quiet,
                    testTag = "verify_disc_button",
                    onClick = onAddDisc,
                    modifier = Modifier.weight(1f)
                )
                OpenGpPillButton(
                    label = "Test Menu",
                    kind = ButtonKind.Quiet,
                    enabled = isVerified,
                    testTag = "launch_test_menu_button",
                    onClick = onTestMenu,
                    modifier = Modifier.weight(1f)
                )
                if (registered != null) {
                    IconButton(
                        onClick = onRemoveDisc,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(OpenGpPalette.CreamSoft)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove registered disc image",
                            tint = OpenGpPalette.Red
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscInspectionCard(
    inspection: DiscInspectionResult,
    onDismiss: () -> Unit
) {
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (inspection.isPlayable) OpenGpPalette.Green else OpenGpPalette.Red
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (inspection.isPlayable) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = if (inspection.isPlayable) OpenGpPalette.Green else OpenGpPalette.Red
                    )
                    Text(
                        text = inspection.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = OpenGpPalette.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OpenGpPillButton(label = "Dismiss", onClick = onDismiss)
            }
            OpenGpInfoBox(
                message = inspection.message,
                isProblem = !inspection.isPlayable
            )
            if (inspection.dolSha1.isNotBlank()) {
                Text(
                    text = "ID: ${inspection.gameId.ifBlank { "N/A" }} · SHA-1: ${inspection.dolSha1.take(16)}...",
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim
                )
            }
        }
    }
}
