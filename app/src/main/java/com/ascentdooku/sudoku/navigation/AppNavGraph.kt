package com.ascentdooku.sudoku.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.data.preferences.UserPreferencesRepository
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.ui.screens.game.GameScreen
import com.ascentdooku.sudoku.ui.screens.game.GameViewModel
import com.ascentdooku.sudoku.ui.screens.guidebook.GuidebookScreen
import com.ascentdooku.sudoku.ui.screens.home.HomeScreen
import com.ascentdooku.sudoku.ui.screens.settings.SettingsScreen
import com.ascentdooku.sudoku.ui.screens.stats.StatsScreen
import kotlinx.coroutines.launch

private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    PLAY("play", "Play", Icons.Rounded.GridOn),
    GUIDEBOOK("guidebook", "Guidebook", Icons.Rounded.School),
    STATS("stats", "Stats", Icons.Rounded.BarChart),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun AppNavGraph(
    repository: SudokuRepository,
    prefsRepo: UserPreferencesRepository,
    prefs: UserPreferences
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val gameViewModel: GameViewModel = viewModel(
        factory = GameViewModel.Factory(repository, prefsRepo)
    )

    val savedGames by repository.observeSavedGames().collectAsState(initial = emptyList())
    val allRecords by repository.observeAllRecords().collectAsState(initial = emptyList())
    val completedDailyList by repository.observeCompletedDailyDates().collectAsState(initial = emptyList())
    val drillProgress by repository.observeDrillProgress().collectAsState(initial = emptyList())

    val completedDailyDates = remember(completedDailyList) { completedDailyList.toSet() }
    val completedDrillIds = remember(drillProgress) { drillProgress.map { it.guideId }.toSet() }

    var pendingGuideId by remember { mutableStateOf<String?>(null) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in TopTab.entries.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    if (tab != TopTab.GUIDEBOOK) pendingGuideId = null
                                    navController.navigate(tab.route) {
                                        popUpTo(TopTab.PLAY.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.PLAY.route,
            modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier
        ) {
            composable(TopTab.PLAY.route) {
                HomeScreen(
                    savedGames = savedGames,
                    completedDailyDates = completedDailyDates,
                    onStartNewGame = { variant, difficulty ->
                        gameViewModel.startNewGame(variant, difficulty)
                        navController.navigate("game")
                    },
                    onStartCustomPuzzle = { puzzle ->
                        gameViewModel.startCustomGame(puzzle)
                        navController.navigate("game")
                    },
                    onResumeGame = { slotKey ->
                        gameViewModel.resumeGame(slotKey)
                        navController.navigate("game")
                    },
                    onStartDaily = { isoDate ->
                        gameViewModel.startDailyGame(isoDate)
                        navController.navigate("game")
                    },
                    onOpenGuidebook = {
                        pendingGuideId = null
                        navController.navigate(TopTab.GUIDEBOOK.route) {
                            popUpTo(TopTab.PLAY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable("game") {
                GameScreen(
                    viewModel = gameViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(TopTab.SETTINGS.route) },
                    onOpenGuide = { guideId ->
                        pendingGuideId = guideId
                        navController.navigate(TopTab.GUIDEBOOK.route)
                    }
                )
            }

            composable(TopTab.GUIDEBOOK.route) {
                GuidebookScreen(
                    completedDrillIds = completedDrillIds,
                    initialGuideId = pendingGuideId,
                    onDrillCompleted = { guideId, attempts ->
                        scope.launch {
                            repository.markDrillCompleted(guideId, attempts)
                        }
                    }
                )
            }

            composable(TopTab.STATS.route) {
                StatsScreen(
                    records = allRecords,
                    completedDailyDates = completedDailyDates,
                    onPlayDailyDate = { isoDate ->
                        gameViewModel.startDailyGame(isoDate)
                        navController.navigate("game")
                    }
                )
            }

            composable(TopTab.SETTINGS.route) {
                SettingsScreen(
                    prefs = prefs,
                    onSelectTheme = { style -> scope.launch { prefsRepo.setThemeStyle(style) } },
                    onSelectDarkMode = { mode -> scope.launch { prefsRepo.setDarkMode(mode) } },
                    onSelectKeypadLayout = { layout -> scope.launch { prefsRepo.setKeypadLayout(layout) } },
                    onSelectBoardFontScale = { scale -> scope.launch { prefsRepo.setBoardFontScale(scale) } },
                    onToggleSetting = { key, value -> scope.launch { prefsRepo.updateBool(key, value) } }
                )
            }
        }
    }
}
