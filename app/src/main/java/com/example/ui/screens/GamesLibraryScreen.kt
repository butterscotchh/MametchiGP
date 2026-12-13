package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.ui.components.OpenGpSectionHeader
import com.example.ui.theme.OpenGpPalette
import com.example.viewmodel.OpenGpUiState

@Composable
fun GamesLibraryScreen(
    state: OpenGpUiState,
    onSelectGame: (String) -> Unit,
    onPickDiscImage: (Uri) -> Unit,
    onRemoveDiscImage: (String) -> Unit,
    onDismissInspection: () -> Unit,
    onPlayGame: (String, Boolean) -> Unit,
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        color = OpenGpPalette.Chalk
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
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

        // Game Switcher Cards (GP2 & GP1)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GameCatalog.games.forEach { game ->
                    val isSelected = game.id == state.selectedGameId
                    val isVerified = state.registeredImages[game.id]?.verified == true
                    GameSelectorCard(
                        game = game,
                        selected = isSelected,
                        verified = isVerified,
                        onClick = { onSelectGame(game.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Selected Game Hero Showcase
        item {
            SelectedGameHeroCard(
                game = selectedGame,
                registered = registered,
                heldCard = state.heldCardName,
                onPlay = { onPlayGame(selectedGame.id, false) },
                onTestMenu = { onPlayGame(selectedGame.id, true) },
                onAddDisc = { filePicker.launch(arrayOf("*/*")) },
                onRemoveDisc = { onRemoveDiscImage(selectedGame.id) },
                onOpenCards = onNavigateToCards
            )
        }

        // Disc Verification Progress / Last Inspection Diagnostics
        if (state.isInspectingDisc) {
            item {
                Surface(
                    color = OpenGpPalette.Panel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OpenGpPalette.Blue.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = OpenGpPalette.Marquee,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "Inspecting Triforce disc header & computing main.dol SHA-1...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpenGpPalette.Chalk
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

        // Supported Releases & Disc Requirements Reference (from docs/game-files.md)
        item {
            OpenGpSectionHeader(
                title = "Supported Releases",
                note = "OpenGP includes no game files. Verify your own .iso, .gcm, or DVD .chd images."
            )
            Surface(
                color = OpenGpPalette.Panel,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OpenGpPalette.Line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GameCatalog.games.forEach { game ->
                        val verified = state.registeredImages[game.id]?.verified == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "${game.title} (${game.id})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OpenGpPalette.Chalk
                                )
                                Text(
                                    text = "Release ${game.supportedRelease} · Built ${game.builtDate} · MEM1 ${game.mem1SizeMb} MiB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OpenGpPalette.Dim
                                )
                                Text(
                                    text = "main.dol SHA-1: ${game.dolSha1.take(16)}...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OpenGpPalette.Faint
                                )
                            }
                            Surface(
                                color = if (verified) OpenGpPalette.Green.copy(alpha = 0.16f) else OpenGpPalette.AsphaltDeep,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (verified) OpenGpPalette.Green else OpenGpPalette.Line
                                )
                            ) {
                                Text(
                                    text = if (verified) "Verified" else "No image",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (verified) OpenGpPalette.Green else OpenGpPalette.Dim,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameSelectorCard(
    game: ArcadeGameDef,
    selected: Boolean,
    verified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) OpenGpPalette.PanelHover else OpenGpPalette.Panel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) OpenGpPalette.Marquee else OpenGpPalette.Line
        ),
        modifier = modifier
            .testTag("select_game_${game.id}")
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = game.id,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) OpenGpPalette.Marquee else OpenGpPalette.Dim
                )
                Icon(
                    imageVector = if (verified) Icons.Rounded.CheckCircle else Icons.Rounded.Album,
                    contentDescription = null,
                    tint = if (verified) OpenGpPalette.Green else OpenGpPalette.Faint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = game.shortTitle,
                style = MaterialTheme.typography.titleMedium,
                color = OpenGpPalette.Chalk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${game.cupCount} cups · ${game.characterCount} racers",
                style = MaterialTheme.typography.bodySmall,
                color = OpenGpPalette.Dim
            )
        }
    }
}

@Composable
private fun SelectedGameHeroCard(
    game: ArcadeGameDef,
    registered: RegisteredGameImage?,
    heldCard: String,
    onPlay: () -> Unit,
    onTestMenu: () -> Unit,
    onAddDisc: () -> Unit,
    onRemoveDisc: () -> Unit,
    onOpenCards: () -> Unit
) {
    Surface(
        color = OpenGpPalette.AsphaltDeep,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                Image(
                    painter = painterResource(id = game.heroImageRes),
                    contentDescription = stringResource(R.string.desc_game_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    OpenGpPalette.AsphaltDeep.copy(alpha = 0.65f),
                                    OpenGpPalette.AsphaltDeep
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = OpenGpPalette.AsphaltDeep.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, OpenGpPalette.Line)
                    ) {
                        Text(
                            text = "${game.id} · ${game.ghostEngine} Ghosts",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpenGpPalette.Chalk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (registered?.verified == true) {
                        Surface(
                            color = OpenGpPalette.Green.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, OpenGpPalette.Green)
                        ) {
                            Text(
                                text = if (registered.isChd) "CHD Verified" else "ISO Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = OpenGpPalette.Green,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = OpenGpPalette.Chalk
                    )
                    Text(
                        text = registered?.displayName ?: "No disc image attached — preview Triforce I/O or verify an image",
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(OpenGpPalette.Panel)
                        .clickable(onClick = onOpenCards)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreditCard,
                            contentDescription = null,
                            tint = OpenGpPalette.Marquee,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Held Mario Card: ${heldCard.ifBlank { "No card" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpenGpPalette.Chalk
                        )
                    }
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelLarge,
                        color = OpenGpPalette.Blue
                    )
                }

                OpenGpBigButton(
                    label = if (registered?.verified == true) "Play ${game.shortTitle}" else "Launch Cabinet Preview",
                    kind = ButtonKind.Primary,
                    testTag = "play_game_button",
                    onClick = onPlay
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OpenGpPillButton(
                        label = if (registered != null) "Change Image" else "Verify ISO / CHD",
                        kind = ButtonKind.Quiet,
                        testTag = "verify_disc_button",
                        onClick = onAddDisc,
                        modifier = Modifier.weight(1f)
                    )
                    OpenGpPillButton(
                        label = "Test Menu",
                        kind = ButtonKind.Quiet,
                        testTag = "launch_test_menu_button",
                        onClick = onTestMenu,
                        modifier = Modifier.weight(1f)
                    )
                    if (registered != null) {
                        IconButton(
                            onClick = onRemoveDisc,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(50))
                                .background(OpenGpPalette.Panel)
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
}

@Composable
private fun DiscInspectionCard(
    inspection: DiscInspectionResult,
    onDismiss: () -> Unit
) {
    Surface(
        color = OpenGpPalette.Panel,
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (inspection.isPlayable) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = if (inspection.isPlayable) OpenGpPalette.Green else OpenGpPalette.Red
                    )
                    Text(
                        text = inspection.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = OpenGpPalette.Chalk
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
                    text = "Header ID: ${inspection.gameId.ifBlank { "N/A" }} · main.dol SHA-1: ${inspection.dolSha1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenGpPalette.Dim
                )
            }
        }
    }
}
