package org.dolphinemu.dolphinemu.opengp.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.dolphinemu.dolphinemu.R
import org.dolphinemu.dolphinemu.opengp.model.GameCatalog
import org.dolphinemu.dolphinemu.opengp.model.MarioCardInfo
import org.dolphinemu.dolphinemu.opengp.ui.components.ButtonKind
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpInfoBox
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpPillButton
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpSectionHeader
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
    modifier: Modifier = Modifier
) {
    val game = state.selectedGame
    var pendingExportCard by rememberSaveable { mutableStateOf<String?>(null) }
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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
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
            text = { Text("Delete this card permanently?", color = OpenGpPalette.Dim) },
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
            val isGp2 = g.id == "GGPE02"
            val logoRes = if (isGp2) R.drawable.img_logo_mkgp2 else R.drawable.img_logo_mkgp1
            val logoHeight = if (isGp2) 36.dp else 23.dp
            Surface(
                color = if (selected) OpenGpPalette.Navy else OpenGpPalette.CreamCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (selected) OpenGpPalette.Navy else OpenGpPalette.Line),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectGame(g.id) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .height(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = logoRes),
                        contentDescription = g.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(logoHeight)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardsHeaderBlock(
    onNewCard: () -> Unit,
    onImportCard: () -> Unit,
    onNoCard: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OpenGpSectionHeader(title = "Mario Cards")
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
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isHeld) 2.5.dp else 1.dp,
            color = if (isHeld) OpenGpPalette.Navy else OpenGpPalette.Line
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 148.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_mario_card_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to OpenGpPalette.CreamCard.copy(alpha = 0.88f),
                            0.56f to OpenGpPalette.CreamCard.copy(alpha = 0.78f),
                            1f to OpenGpPalette.CreamCard.copy(alpha = 0.16f)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                            tint = OpenGpPalette.Navy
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
                                    isHeld && card.existsOnDisk -> "Active · ${card.sizeBytes} bytes"
                                    !card.existsOnDisk -> "Blank slot · create in-game"
                                    else -> "Saved · ${card.sizeBytes} bytes"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = OpenGpPalette.Navy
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
                        color = OpenGpPalette.CreamCard.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, OpenGpPalette.Line.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(0.76f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("T1: ${card.track1Preview}", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("T2: ${card.track2Preview}", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("T3: ${card.track3Preview}", style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!card.existsOnDisk) {
                        OpenGpPillButton(label = "Format Now", onClick = onDispense)
                    } else {
                        OpenGpPillButton(
                            label = "Export .bin",
                            kind = ButtonKind.Quiet,
                            testTag = "export_card_${card.name}",
                            onClick = onExport
                        )
                        IconButton(
                            onClick = onRename,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(OpenGpPalette.CreamCard.copy(alpha = 0.90f))
                        ) {
                            Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename card", tint = OpenGpPalette.Navy)
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(OpenGpPalette.CreamCard.copy(alpha = 0.90f))
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete card", tint = OpenGpPalette.Red)
                        }
                    }
                }
            }
        }
    }
}
