package com.ascentdooku.sudoku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.ascentdooku.sudoku.data.local.AppDatabase
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.data.preferences.UserPreferencesRepository
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.navigation.AppNavGraph
import com.ascentdooku.sudoku.ui.theme.AscentDookuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val db = remember { AppDatabase.getInstance(applicationContext) }
            val repository = remember { SudokuRepository(db.sudokuDao()) }
            val prefsRepo = remember { UserPreferencesRepository(applicationContext) }
            val prefs by prefsRepo.preferences.collectAsState(initial = UserPreferences())

            AscentDookuTheme(
                themeStyle = prefs.themeStyle,
                darkMode = prefs.darkMode
            ) {
                AppNavGraph(
                    repository = repository,
                    prefsRepo = prefsRepo,
                    prefs = prefs
                )
            }
        }
    }
}
