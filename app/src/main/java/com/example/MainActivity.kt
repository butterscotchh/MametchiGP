package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.OpenGpToastOverlay
import com.example.ui.screens.CardsAndGhostsScreen
import com.example.ui.screens.GamesLibraryScreen
import com.example.ui.screens.SettingsPagesScreen
import com.example.ui.theme.OpenGpPalette
import com.example.ui.theme.OpenGpTheme
import com.example.viewmodel.OpenGpUiState
import com.example.viewmodel.OpenGpViewModel

private const val ROUTE_LIBRARY = "games_library"
private const val ROUTE_CARDS = "cards_and_ghosts"
private const val ROUTE_SETTINGS = "settings_pages"

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector?,
    val unselectedIcon: ImageVector?,
    val testTag: String,
    val iconRes: Int? = null
)

private val TopDestinations = listOf(
    TopDestination(ROUTE_LIBRARY, R.string.nav_library, null, null, "nav_library", iconRes = R.drawable.img_mametchi),
    TopDestination(ROUTE_CARDS, R.string.nav_cards, Icons.Rounded.CreditCard, Icons.Outlined.CreditCard, "nav_cards"),
    TopDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    private val viewModel: OpenGpViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            OpenGpTheme {
                OpenGpRootApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun OpenGpRootApp(viewModel: OpenGpViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OpenGpPalette.Cream)
    ) {
        LauncherShell(state = state, viewModel = viewModel)

        OpenGpToastOverlay(
            notices = state.notices,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp)
        )
    }
}

@Composable
private fun LauncherShell(
    state: OpenGpUiState,
    viewModel: OpenGpViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIBRARY

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp || maxWidth > maxHeight

        Scaffold(
            containerColor = OpenGpPalette.Cream,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = OpenGpPalette.CreamCard,
                        contentColor = OpenGpPalette.Ink
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    if (dest.iconRes != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .then(
                                                    if (selected) Modifier.background(OpenGpPalette.Cream)
                                                    else Modifier
                                                )
                                                .padding(2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(id = dest.iconRes),
                                                contentDescription = stringResource(dest.labelRes),
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    } else {
                                        val vec = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (vec != null) {
                                            Icon(
                                                imageVector = vec,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OpenGpPalette.InkOnNavy,
                                    selectedTextColor = OpenGpPalette.Navy,
                                    indicatorColor = OpenGpPalette.Navy,
                                    unselectedIconColor = OpenGpPalette.Dim,
                                    unselectedTextColor = OpenGpPalette.Dim
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    Surface(
                        color = OpenGpPalette.CreamCard,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRail(
                            containerColor = Color.Transparent,
                            contentColor = OpenGpPalette.Ink,
                            windowInsets = WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Vertical + WindowInsetsSides.Start
                            ),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            TopDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        if (dest.iconRes != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .then(
                                                        if (selected) Modifier.background(OpenGpPalette.Cream)
                                                        else Modifier
                                                    )
                                                    .padding(2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    painter = painterResource(id = dest.iconRes),
                                                    contentDescription = stringResource(dest.labelRes),
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        } else {
                                            val vec = if (selected) dest.selectedIcon else dest.unselectedIcon
                                            if (vec != null) {
                                                Icon(
                                                    imageVector = vec,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = OpenGpPalette.InkOnNavy,
                                        selectedTextColor = OpenGpPalette.Navy,
                                        indicatorColor = OpenGpPalette.Navy,
                                        unselectedIconColor = OpenGpPalette.Dim,
                                        unselectedTextColor = OpenGpPalette.Dim
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(OpenGpPalette.Line)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(
                            if (useRail) {
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Vertical + WindowInsetsSides.End
                                )
                            } else {
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                )
                            }
                        ),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIBRARY,
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 1080.dp)
                    ) {
                        composable(ROUTE_LIBRARY) {
                            GamesLibraryScreen(
                                state = state,
                                onSelectGame = viewModel::selectGame,
                                onPickDiscImage = viewModel::inspectAndAddDiscImage,
                                onRemoveDiscImage = viewModel::removeRegisteredImage,
                                onDismissInspection = viewModel::dismissLastInspection,
                                onNavigateToCards = { navigateTo(ROUTE_CARDS) }
                            )
                        }
                        composable(ROUTE_CARDS) {
                            CardsAndGhostsScreen(
                                state = state,
                                onSelectGame = viewModel::selectGame,
                                onSelectHeldCard = viewModel::selectHeldCard,
                                onNewCard = viewModel::createNewBlankCard,
                                onDispenseCard = viewModel::dispenseCardNow,
                                onRenameCard = viewModel::renameCard,
                                onDeleteCard = viewModel::deleteCard,
                                onImportCard = viewModel::importCard,
                                onExportCard = viewModel::exportCard
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            SettingsPagesScreen(
                                state = state,
                                onUpdateSettings = viewModel::updateSettings,
                                onUpdateControls = viewModel::updateControls
                            )
                        }
                    }
                }
            }
        }
    }
}
