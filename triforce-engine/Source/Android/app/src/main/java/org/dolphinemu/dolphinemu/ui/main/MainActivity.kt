// SPDX-License-Identifier: GPL-2.0-or-later

package org.dolphinemu.dolphinemu.ui.main

import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.dolphinemu.dolphinemu.R
import org.dolphinemu.dolphinemu.opengp.ui.components.OpenGpToastOverlay
import org.dolphinemu.dolphinemu.opengp.ui.screens.CardsAndGhostsScreen
import org.dolphinemu.dolphinemu.opengp.ui.screens.GamesLibraryScreen
import org.dolphinemu.dolphinemu.opengp.ui.screens.SettingsPagesScreen
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpTheme
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpUiState
import org.dolphinemu.dolphinemu.opengp.viewmodel.OpenGpViewModel
import org.dolphinemu.dolphinemu.utils.AfterDirectoryInitializationRunner
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import org.dolphinemu.dolphinemu.utils.PermissionsHandler
import org.dolphinemu.dolphinemu.utils.StartupHandler
import org.dolphinemu.dolphinemu.utils.ThemeHelper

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
    TopDestination(
        ROUTE_LIBRARY,
        R.string.nav_library,
        Icons.Rounded.SportsEsports,
        Icons.Outlined.SportsEsports,
        "nav_library"
    ),
    TopDestination(
        ROUTE_CARDS,
        R.string.nav_cards,
        Icons.Rounded.CreditCard,
        Icons.Outlined.CreditCard,
        "nav_cards"
    ),
    TopDestination(
        ROUTE_SETTINGS,
        R.string.nav_settings,
        Icons.Rounded.Settings,
        Icons.Outlined.Settings,
        "nav_settings"
    )
)

class MainActivity : AppCompatActivity(), ThemeProvider {
    override var themeId = 0

    private val viewModel: OpenGpViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition {
            !DirectoryInitialization.areDolphinDirectoriesReady()
        }

        ThemeHelper.setTheme(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )

        super.onCreate(savedInstanceState)
        applyLightSystemBars()

        if (savedInstanceState == null) {
            StartupHandler.HandleInit(this)
        }

        if (!DirectoryInitialization.isWaitingForWriteAccess(this)) {
            AfterDirectoryInitializationRunner().runWithLifecycle(this) {
                viewModel.onDolphinDirectoriesReady()
            }
        }

        setContent {
            OpenGpTheme {
                OpenGpLauncherRoot(
                    activity = this,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onResume() {
        ThemeHelper.setCorrectTheme(this)
        super.onResume()
        applyLightSystemBars()

        if (DirectoryInitialization.shouldStart(this)) {
            DirectoryInitialization.start(this)
            AfterDirectoryInitializationRunner().runWithLifecycle(this) {
                viewModel.onDolphinDirectoriesReady()
            }
        } else if (DirectoryInitialization.areDolphinDirectoriesReady()) {
            viewModel.refreshSegabootStatus()
        }
    }

    private fun applyLightSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PermissionsHandler.REQUEST_CODE_WRITE_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_DENIED) {
                PermissionsHandler.setWritePermissionDenied()
            }
            DirectoryInitialization.start(this)
            AfterDirectoryInitializationRunner().runWithLifecycle(this) {
                viewModel.onDolphinDirectoriesReady()
            }
        }
    }

    override fun setTheme(themeId: Int) {
        super.setTheme(themeId)
        this.themeId = themeId
    }
}

@Composable
private fun OpenGpLauncherRoot(
    activity: MainActivity,
    viewModel: OpenGpViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OpenGpPalette.Cream)
    ) {
        OpenGpLauncherShell(
            activity = activity,
            state = state,
            viewModel = viewModel
        )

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
private fun OpenGpLauncherShell(
    activity: MainActivity,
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
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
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
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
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
                                onImportSegaboot = viewModel::importSegaboot,
                                onPlayGame = { gameId, testMenu ->
                                    viewModel.launchInDolphin(activity, gameId, testMenu)
                                },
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
                                onToggleFpsOverlay = viewModel::toggleFpsOverlay,
                                onExportSettingsToml = viewModel::exportSettingsTomlPreview
                            )
                        }
                    }
                }
            }
        }
    }
}
