package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ArcadeGameDef
import com.example.model.DiscInspectionResult
import com.example.model.GameCatalog
import com.example.model.RegisteredGameImage
import com.example.ui.components.ButtonKind
import com.example.ui.components.OpenGpBigButton
import com.example.ui.components.OpenGpInfoBox
import com.example.ui.components.OpenGpPillButton
import com.example.ui.theme.OpenGpPalette
import com.example.viewmodel.OpenGpUiState

@Composable
fun GamesLibraryScreen(
    state: OpenGpUiState,
    onSelectGame: (String) -> Unit,
    onPickDiscImage: (Uri) -> Unit,
    onRemoveDiscImage: (String) -> Unit,
    onDismissInspection: () -> Unit,
    onNavigateToCards: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickDiscImage(uri)
    }

    val selectedGame = state.selectedGame
    val registered = state.registeredImages[selectedGame.id]

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 640.dp

        if (isTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        LibraryHeader(
                            onAddClick = { filePicker.launch(arrayOf("*/*")) }
                        )
                    }
                    item {
                        GameSwitcherBar(
                            selectedGameId = state.selectedGameId,
                            registeredImages = state.registeredImages,
                            onSelectGame = onSelectGame,
                            vertical = true
                        )
                    }
                    if (state.isInspectingDisc) {
                        item { DiscInspectionProgressCard() }
                    }
                    state.lastInspection?.let { inspection ->
                        item {
                            DiscInspectionCard(
                                inspection = inspection,
                                onDismiss = onDismissInspection
                            )
                        }
                    }
                    item { LibraryFooterNote() }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SelectedGameCard(
                            game = selectedGame,
                            registered = registered,
                            heldCard = state.heldCardName,
                            onAddDisc = { filePicker.launch(arrayOf("*/*")) },
                            onRemoveDisc = { onRemoveDiscImage(selectedGame.id) },
                            onOpenCards = onNavigateToCards
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LibraryHeader(
                        onAddClick = { filePicker.launch(arrayOf("*/*")) }
                    )
                }
                item {
                    GameSwitcherBar(
                        selectedGameId = state.selectedGameId,
                        registeredImages = state.registeredImages,
                        onSelectGame = onSelectGame,
                        vertical = false
                    )
                }
                item {
                    SelectedGameCard(
                        game = selectedGame,
                        registered = registered,
                        heldCard = state.heldCardName,
                        onAddDisc = { filePicker.launch(arrayOf("*/*")) },
                        onRemoveDisc = { onRemoveDiscImage(selectedGame.id) },
                        onOpenCards = onNavigateToCards
                    )
                }
                if (state.isInspectingDisc) {
                    item { DiscInspectionProgressCard() }
                }
                state.lastInspection?.let { inspection ->
                    item {
                        DiscInspectionCard(
                            inspection = inspection,
                            onDismiss = onDismissInspection
                        )
                    }
                }
                item { LibraryFooterNote() }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryHeader(onAddClick: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.padding(end = 12.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = OpenGpPalette.Navy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = OpenGpPalette.Dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OpenGpPillButton(
            label = stringResource(R.string.action_add_image),
            kind = ButtonKind.Quiet,
            testTag = "add_disc_image_button",
            onClick = onAddClick
        )
    }
}

@Composable
private fun GameSwitcherBar(
    selectedGameId: String,
    registeredImages: Map<String, RegisteredGameImage>,
    onSelectGame: (String) -> Unit,
    vertical: Boolean
) {
    Surface(
        color = OpenGpPalette.CreamSoft,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (vertical) {
            Column(
                modifier = Modifier.padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GameCatalog.games.forEach { game ->
                    GameSegmentPill(
                        game = game,
                        selected = game.id == selectedGameId,
                        verified = registeredImages[game.id]?.verified == true,
                        onClick = { onSelectGame(game.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GameCatalog.games.forEach { game ->
                    GameSegmentPill(
                        game = game,
                        selected = game.id == selectedGameId,
                        verified = registeredImages[game.id]?.verified == true,
                        onClick = { onSelectGame(game.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscInspectionProgressCard() {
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

@Composable
private fun LibraryFooterNote() {
    Text(
        text = "MametchiGP includes no game files · Supports GGPE02 / GNLE82 & GGPE01 (.iso / .gcm / .chd)",
        style = MaterialTheme.typography.bodySmall,
        color = OpenGpPalette.Faint,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedGameCard(
    game: ArcadeGameDef,
    registered: RegisteredGameImage?,
    heldCard: String,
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
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = OpenGpPalette.NavyTint,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = game.id,
                        style = MaterialTheme.typography.labelSmall,
                        color = OpenGpPalette.Navy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = OpenGpPalette.CreamSoft,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = game.supportedRelease,
                        style = MaterialTheme.typography.labelSmall,
                        color = OpenGpPalette.Dim,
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

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = OpenGpPalette.Navy
                )
                Text(
                    text = registered?.displayName ?: "No disc image attached — tap Verify ISO / CHD",
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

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

            if (isVerified && registered != null) {
                OpenGpInfoBox(
                    message = buildString {
                        append("Disc verified (${registered.displayName}). ")
                        if (registered.dolSha1.isNotBlank()) {
                            append("main.dol SHA-1: ${registered.dolSha1.take(12)}…. ")
                        }
                        append("To boot into live Triforce gameplay, compile the merged triforce-engine/Source/Android module inside a dolphin-emu/dolphin clone.")
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OpenGpPillButton(
                        label = "Change Disc",
                        kind = ButtonKind.Primary,
                        testTag = "verify_disc_button",
                        onClick = onAddDisc,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRemoveDisc,
                        modifier = Modifier
                            .size(48.dp)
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
            } else {
                OpenGpBigButton(
                    label = "Verify ISO / CHD",
                    kind = ButtonKind.Primary,
                    testTag = "verify_disc_button",
                    onClick = onAddDisc
                )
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
