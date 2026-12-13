package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.OpenGpToastOverlay
import com.example.ui.screens.CabinetRuntimeScreen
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
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    TopDestination(ROUTE_LIBRARY, R.string.nav_library, Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_library"),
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
        setContent {
            OpenGpTheme {
                OpenGpRootApp(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val state = viewModel.uiState.value
        if (state.runtimeState.running && state.settings.pauseInBackground) {
            viewModel.setRuntimePaused(true)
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
        if (state.runtimeState.running) {
            CabinetRuntimeScreen(
                state = state,
                onSetPaused = viewModel::setRuntimePaused,
                onUpdateAnalog = viewModel::updateRuntimeAnalog,
                onInsertCoin = viewModel::runtimeInsertCoin,
                onPressStart = viewModel::runtimePressStart,
                onPressItem = viewModel::runtimePressItem,
                onPressCancel = viewModel::runtimePressCancel,
                onPressService = viewModel::runtimePressService,
                onCycleCharacter = viewModel::runtimeCycleCharacter,
                onCycleCourse = viewModel::runtimeCycleCourse,
                onFinishTimeAttack = viewModel::runtimeFinishTimeAttack,
                onOpenTestMenu = viewModel::runtimeOpenTestMenu,
                onToggleOverlay = viewModel::toggleProfilerOverlay,
                onUpdateSettings = viewModel::updateSettings,
                onUpdateControls = viewModel::updateControls,
                onAddBinding = viewModel::addControlBinding,
                onRemoveBinding = viewModel::removeControlBinding,
                onRestoreDefaultControls = viewModel::restoreDefaultControls,
                onExportSettingsToml = viewModel::exportSettingsTomlPreview,
                onQuit = viewModel::stopGameRuntime
            )
        } else {
            LauncherShell(state = state, viewModel = viewModel)
        }

        OpenGpToastOverlay(
            notices = state.notices,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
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
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = OpenGpPalette.Cream,
            contentWindowInsets = WindowInsets.safeDrawing,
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
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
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
                    NavigationRail(
                        containerColor = OpenGpPalette.CreamCard,
                        contentColor = OpenGpPalette.Ink,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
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
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIBRARY,
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 960.dp)
                    ) {
                        composable(ROUTE_LIBRARY) {
                            GamesLibraryScreen(
                                state = state,
                                onSelectGame = viewModel::selectGame,
                                onPickDiscImage = viewModel::inspectAndAddDiscImage,
                                onRemoveDiscImage = viewModel::removeRegisteredImage,
                                onDismissInspection = viewModel::dismissLastInspection,
                                onPlayGame = viewModel::startGameRuntime,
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
                                onExportCard = viewModel::exportCard,
                                onChangeGhostChoice = { choice ->
                                    viewModel.updateSettings { it.copy(ghost = choice) }
                                },
                                onImportGhost = viewModel::importGhost,
                                onExportGhost = viewModel::exportGhost,
                                onDeleteGhost = viewModel::deleteGhost
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            SettingsPagesScreen(
                                state = state,
                                onUpdateSettings = viewModel::updateSettings,
                                onUpdateControls = viewModel::updateControls,
                                onAddBinding = viewModel::addControlBinding,
                                onRemoveBinding = viewModel::removeControlBinding,
                                onRestoreDefaultControls = viewModel::restoreDefaultControls,
                                onToggleOverlay = viewModel::toggleProfilerOverlay,
                                onExportSettingsToml = viewModel::exportSettingsTomlPreview
                            )
                        }
                    }
                }
            }
        }
    }
}
