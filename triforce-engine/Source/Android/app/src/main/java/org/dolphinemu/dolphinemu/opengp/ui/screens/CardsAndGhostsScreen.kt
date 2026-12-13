package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.dolphinemu.dolphinemu.opengp.model.ArcadeGameDef
import org.dolphinemu.dolphinemu.opengp.model.GameCatalog
import org.dolphinemu.dolphinemu.opengp.model.GhostChoice
import org.dolphinemu.dolphinemu.opengp.model.GhostRunInfo
import org.dolphinemu.dolphinemu.opengp.model.MarioCardInfo
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpInfoBox
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSectionHeader
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSettingChoiceRow
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState

@Composable
fun CardsAndGhostsScreen(
    state: OpenGpUiState,
    onSelectGame: (String) -> Unit,
    onSelectHeldCard: (String, String) -> Unit,
    onNewCard: (String, Boolean) -> Unit,
    onDispenseCard: (String, String) -> Unit,
    onRenameCard: (String, String, String) -> Unit,
    onDeleteCard: (String, String) -> Unit,
    onImportCard: (String, Uri, String) -> Unit,
    onExportCard: (String, String, Uri) -> Unit,
    onChangeGhostChoice: (GhostChoice) -> Unit,
    onImportGhost: (String, Uri, String) -> Unit,
    onExportGhost: (String, String, Uri) -> Unit,
    onDeleteGhost: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val game = state.selectedGame
    var pendingExportCard by remember { mutableStateOf<String?>(null) }
    var pendingExportGhost by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteCardTarget by remember { mutableStateOf<String?>(null) }

    val importCardLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Card"
            onImportCard(game.id, uri, name)
        }
    }
    val exportCardLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val cardName = pendingExportCard
        pendingExportCard = null
        if (uri != null && cardName != null) {
            onExportCard(game.id, cardName, uri)
        }
    }
    val importGhostLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "ghost.bin"
            onImportGhost(game.id, uri, name)
        }
    }
    val exportGhostLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val ghostFile = pendingExportGhost
        pendingExportGhost = null
        if (uri != null && ghostFile != null) {
            onExportGhost(game.id, ghostFile, uri)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 640.dp

        if (isTwoPane) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CardsGameSwitcher(
                    selectedGameId = game.id,
                    onSelectGame = onSelectGame
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            CardsHeaderBlock(
                                game = game,
                                onNewCard = { onNewCard(game.id, true) },
                                onImportCard = { importCardLauncher.launch(arrayOf("*/*")) },
                                onNoCard = { onSelectHeldCard(game.id, "") }
                            )
                        }
                        if (state.cards.isEmpty()) {
                            item {
                                OpenGpInfoBox("Playing without a Mario Card. Create a New Card or import an existing .bin backup.")
                            }
                        } else {
                            items(state.cards, key = { "${it.gameId}_${it.name}" }) { card ->
                                MarioCardRow(
                                    card = card,
                                    isHeld = card.name == state.heldCardName,
                                    onSelect = { onSelectHeldCard(game.id, card.name) },
                                    onDispense = { onDispenseCard(game.id, card.name) },
                                    onRename = {
                                        renameTarget = card.name
                                        renameText = card.name
                                    },
                                    onExport = {
                                        pendingExportCard = card.name
                                        exportCardLauncher.launch("${card.name}.bin")
                                    },
                                    onDelete = { deleteCardTarget = card.name }
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            GhostsHeaderBlock(
                                game = game,
                                ghostChoice = state.settings.ghost,
                                onChangeGhostChoice = onChangeGhostChoice,
                                onImportGhost = { importGhostLauncher.launch(arrayOf("*/*")) }
                            )
                        }
                        if (state.ghosts.isEmpty()) {
                            item {
                                OpenGpInfoBox("No saved Time Attack ghosts yet. Import a .bin ghost or play Time Attack.")
                            }
                        } else {
                            items(state.ghosts, key = { "${it.gameId}_${it.fileName}" }) { ghost ->
                                GhostRunRow(
                                    ghost = ghost,
                                    onExport = {
                                        pendingExportGhost = ghost.fileName
                                        exportGhostLauncher.launch(ghost.fileName)
                                    },
                                    onDelete = { onDeleteGhost(game.id, ghost.fileName) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CardsGameSwitcher(
                        selectedGameId = game.id,
                        onSelectGame = onSelectGame
                    )
                }
                item {
                    CardsHeaderBlock(
                        game = game,
                        onNewCard = { onNewCard(game.id, true) },
                        onImportCard = { importCardLauncher.launch(arrayOf("*/*")) },
                        onNoCard = { onSelectHeldCard(game.id, "") }
                    )
                }
                if (state.cards.isEmpty()) {
                    item {
                        OpenGpInfoBox("Playing without a Mario Card. Create a New Card or import an existing .bin backup.")
                    }
                } else {
                    items(state.cards, key = { "${it.gameId}_${it.name}" }) { card ->
                        MarioCardRow(
                            card = card,
                            isHeld = card.name == state.heldCardName,
                            onSelect = { onSelectHeldCard(game.id, card.name) },
                            onDispense = { onDispenseCard(game.id, card.name) },
                            onRename = {
                                renameTarget = card.name
                                renameText = card.name
                            },
                            onExport = {
                                pendingExportCard = card.name
                                exportCardLauncher.launch("${card.name}.bin")
                            },
                            onDelete = { deleteCardTarget = card.name }
                        )
                    }
                }
                item {
                    GhostsHeaderBlock(
                        game = game,
                        ghostChoice = state.settings.ghost,
                        onChangeGhostChoice = onChangeGhostChoice,
                        onImportGhost = { importGhostLauncher.launch(arrayOf("*/*")) }
                    )
                }
                if (state.ghosts.isEmpty()) {
                    item {
                        OpenGpInfoBox("No saved Time Attack ghosts yet. Import a .bin ghost or play Time Attack.")
                    }
                } else {
                    items(state.ghosts, key = { "${it.gameId}_${it.fileName}" }) { ghost ->
                        GhostRunRow(
                            ghost = ghost,
                            onExport = {
                                pendingExportGhost = ghost.fileName
                                exportGhostLauncher.launch(ghost.fileName)
                            },
                            onDelete = { onDeleteGhost(game.id, ghost.fileName) }
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { oldName ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Rename Mario Card", color = OpenGpPalette.Navy) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Card name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = renameText.trim()
                    renameTarget = null
                    if (trimmed.isNotEmpty()) onRenameCard(game.id, oldName, trimmed)
                }) {
                    Text("Rename", color = OpenGpPalette.Navy)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    }

    deleteCardTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCardTarget = null },
            containerColor = OpenGpPalette.CreamCard,
            title = { Text("Delete \"$target\"?", color = OpenGpPalette.Navy) },
            text = { Text("This deletes the card file from your device storage and cannot be undone.", color = OpenGpPalette.Dim) },
            confirmButton = {
                TextButton(onClick = {
                    deleteCardTarget = null
                    onDeleteCard(game.id, target)
                }) {
                    Text("Delete", color = OpenGpPalette.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCardTarget = null }) {
                    Text("Cancel", color = OpenGpPalette.Dim)
                }
            }
        )
    }
}

@Composable
private fun CardsGameSwitcher(
    selectedGameId: String,
    onSelectGame: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GameCatalog.games.forEach { g ->
            val selected = g.id == selectedGameId
            Surface(
                color = if (selected) OpenGpPalette.Navy else OpenGpPalette.CreamCard,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (selected) OpenGpPalette.Navy else OpenGpPalette.Line),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelectGame(g.id) }
            ) {
                Text(
                    text = "${g.shortTitle} (${g.id})",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) OpenGpPalette.InkOnNavy else OpenGpPalette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardsHeaderBlock(
    game: ArcadeGameDef,
    onNewCard: () -> Unit,
    onImportCard: () -> Unit,
    onNoCard: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OpenGpSectionHeader(
            title = "Mario Cards",
            note = "Sanwa magnetic save cards stored in Triforce/cards/${game.id}/."
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OpenGpPillButton(
                label = "New Card",
                kind = ButtonKind.Primary,
                testTag = "new_mario_card_button",
                onClick = onNewCard
            )
            OpenGpPillButton(
                label = "Import .bin",
                kind = ButtonKind.Quiet,
                testTag = "import_mario_card_button",
                onClick = onImportCard
            )
            OpenGpPillButton(
                label = "No Card",
                kind = ButtonKind.Quiet,
                onClick = onNoCard
            )
        }
    }
}

@Composable
private fun GhostsHeaderBlock(
    game: ArcadeGameDef,
    ghostChoice: GhostChoice,
    onChangeGhostChoice: (GhostChoice) -> Unit,
    onImportGhost: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OpenGpSectionHeader(
            title = "Time Attack Ghosts",
            note = "Share Time Attack .bin ghost recordings for ${game.shortTitle} across MametchiGP."
        )
        OpenGpSettingChoiceRow(
            label = "Active Ghost",
            help = "Choose whether Time Attack races Namco's staff ghost, your best run, or no ghost.",
            selectedLabel = ghostChoice.label,
            options = GhostChoice.entries.map { it to it.label },
            onSelect = onChangeGhostChoice
        )
        OpenGpPillButton(
            label = "Import Ghost .bin",
            kind = ButtonKind.Quiet,
            testTag = "import_ghost_button",
            onClick = onImportGhost
        )
    }
}

@Composable
private fun MarioCardRow(
    card: MarioCardInfo,
    isHeld: Boolean,
    onSelect: () -> Unit,
    onDispense: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = if (isHeld) OpenGpPalette.NavyTint else OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isHeld) 2.dp else 1.dp,
            color = if (isHeld) OpenGpPalette.Navy else OpenGpPalette.Line
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreditCard,
                        contentDescription = null,
                        tint = if (isHeld) OpenGpPalette.Navy else OpenGpPalette.Dim
                    )
                    Column {
                        Text(
                            text = if (card.existsOnDisk) card.name else "${card.name} (blank)",
                            style = MaterialTheme.typography.titleMedium,
                            color = OpenGpPalette.Ink
                        )
                        Text(
                            text = when {
                                card.inserted -> "In card reader · ${card.sizeBytes} bytes"
                                isHeld && card.existsOnDisk -> "Held card · ${card.sizeBytes} bytes"
                                !card.existsOnDisk -> "Blank slot · dispense tracks or create in-game"
                                else -> "Saved card · ${card.sizeBytes} bytes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isHeld) OpenGpPalette.Navy else OpenGpPalette.Dim
                        )
                    }
                }
                if (isHeld) {
                    Surface(
                        color = OpenGpPalette.Navy,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Held",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.InkOnNavy,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (card.existsOnDisk) {
                Surface(
                    color = OpenGpPalette.CreamSoft,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("T1: ${card.track1Preview}", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                        Text("T2: ${card.track2Preview}", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                        Text("T3: ${card.track3Preview}", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!card.existsOnDisk) {
                    OpenGpPillButton(label = "Format Now", onClick = onDispense)
                } else {
                    IconButton(onClick = onRename, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename card", tint = OpenGpPalette.Navy)
                    }
                    IconButton(onClick = onExport, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "Export card", tint = OpenGpPalette.Blue)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete card", tint = OpenGpPalette.Red)
                    }
                }
            }
        }
    }
}

@Composable
private fun GhostRunRow(
    ghost: GhostRunInfo,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = OpenGpPalette.Navy)
                Column {
                    Text(ghost.courseName, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                    Text(
                        "${ghost.formattedTime} · ${ghost.characterName} · ${ghost.frameCount} frames",
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim
                    )
                }
            }
            Row {
                IconButton(onClick = onExport, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Export ghost", tint = OpenGpPalette.Navy)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ghost", tint = OpenGpPalette.Red)
                }
            }
        }
    }
}
