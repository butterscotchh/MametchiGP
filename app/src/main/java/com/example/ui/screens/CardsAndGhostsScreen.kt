package com.example.ui.screens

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.GameCatalog
import com.example.model.GhostChoice
import com.example.model.GhostRunInfo
import com.example.model.MarioCardInfo
import com.example.ui.components.ButtonKind
import com.example.ui.components.OpenGpInfoBox
import com.example.ui.components.OpenGpPillButton
import com.example.ui.components.OpenGpSectionHeader
import com.example.ui.components.OpenGpSettingChoiceRow
import com.example.ui.theme.OpenGpPalette
import com.example.viewmodel.OpenGpUiState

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameCatalog.games.forEach { g ->
                    val selected = g.id == game.id
                    Surface(
                        color = if (selected) OpenGpPalette.Marquee else OpenGpPalette.Panel,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (selected) OpenGpPalette.Marquee else OpenGpPalette.Line),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectGame(g.id) }
                    ) {
                        Text(
                            text = "${g.shortTitle} (${g.id})",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) OpenGpPalette.InkOnMarquee else OpenGpPalette.Chalk,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        item {
            OpenGpSectionHeader(
                title = "Mario Cards",
                note = "Sanwa CRP-1231LR magnetic save cards (3 tracks × 69 bytes). Stored per game in user/cards/${game.id}/."
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OpenGpPillButton(
                    label = "New Card",
                    kind = ButtonKind.Primary,
                    testTag = "new_mario_card_button",
                    onClick = { onNewCard(game.id, true) },
                    modifier = Modifier.weight(1f)
                )
                OpenGpPillButton(
                    label = "Import .bin",
                    kind = ButtonKind.Quiet,
                    testTag = "import_mario_card_button",
                    onClick = { importCardLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                )
                OpenGpPillButton(
                    label = "No Card",
                    kind = ButtonKind.Quiet,
                    onClick = { onSelectHeldCard(game.id, "") },
                    modifier = Modifier.weight(0.9f)
                )
            }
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
            OpenGpSectionHeader(
                title = "Time Attack Ghosts",
                note = "${game.shortTitle} races ghosts at ${game.ghostEngine}. Share .bin input recordings across OpenGP."
            )
            OpenGpSettingChoiceRow(
                label = "Active Ghost",
                help = "Choose whether Time Attack races Namco's staff ghost, your best run, or no ghost.",
                selectedLabel = state.settings.ghost.label,
                options = GhostChoice.entries.map { it to it.label },
                onSelect = onChangeGhostChoice
            )
            Spacer(modifier = Modifier.height(8.dp))
            OpenGpPillButton(
                label = "Import Ghost .bin",
                kind = ButtonKind.Quiet,
                testTag = "import_ghost_button",
                onClick = { importGhostLauncher.launch(arrayOf("*/*")) }
            )
        }

        if (state.ghosts.isEmpty()) {
            item {
                OpenGpInfoBox(
                    "No recorded ${game.ghostEngine} ghosts yet. Complete a Time Attack run in the Cabinet Runtime or import a .bin ghost."
                )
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

    renameTarget?.let { oldName ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = OpenGpPalette.Panel,
            title = { Text("Rename Mario Card", color = OpenGpPalette.Chalk) },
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
                    Text("Rename", color = OpenGpPalette.Marquee)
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
            containerColor = OpenGpPalette.Panel,
            title = { Text("Delete \"$target\"?", color = OpenGpPalette.Chalk) },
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
        color = if (isHeld) OpenGpPalette.PanelHover else OpenGpPalette.Panel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isHeld) 2.dp else 1.dp,
            color = if (isHeld) OpenGpPalette.Marquee else OpenGpPalette.Line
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
                        tint = if (isHeld) OpenGpPalette.Marquee else OpenGpPalette.Dim
                    )
                    Column {
                        Text(
                            text = if (card.existsOnDisk) card.name else "${card.name} (blank)",
                            style = MaterialTheme.typography.titleMedium,
                            color = OpenGpPalette.Chalk
                        )
                        Text(
                            text = when {
                                card.inserted -> "In card reader · ${card.sizeBytes} bytes"
                                isHeld && card.existsOnDisk -> "Held card · ${card.sizeBytes} bytes"
                                !card.existsOnDisk -> "Blank slot · dispense tracks or create in-game"
                                else -> "Saved card · ${card.sizeBytes} bytes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isHeld) OpenGpPalette.Marquee else OpenGpPalette.Dim
                        )
                    }
                }
                if (isHeld) {
                    Surface(
                        color = OpenGpPalette.Marquee.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, OpenGpPalette.Marquee)
                    ) {
                        Text(
                            text = "Held",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.Marquee,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (card.existsOnDisk) {
                Surface(
                    color = OpenGpPalette.AsphaltDeep,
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
                        Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename card", tint = OpenGpPalette.Chalk)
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
        color = OpenGpPalette.Panel,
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
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = OpenGpPalette.Blue)
                Column {
                    Text(ghost.courseName, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Chalk)
                    Text(
                        "${ghost.formattedTime} · ${ghost.characterName} · ${ghost.frameCount} frames",
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim
                    )
                }
            }
            Row {
                IconButton(onClick = onExport, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Export ghost", tint = OpenGpPalette.Blue)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ghost", tint = OpenGpPalette.Red)
                }
            }
        }
    }
}
