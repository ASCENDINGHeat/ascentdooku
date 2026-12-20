package com.ascentdooku.sudoku.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ascentdooku_prefs")

enum class AppThemeStyle(val displayName: String, val subtitle: String) {
    PAPER_INK("Paper & Ink", "Warm editorial paper with forest ink accents"),
    MIDNIGHT_SLATE("Midnight Slate", "Deep slate night surface with crisp ice blue"),
    SEPIA("Sepia Notebook", "Soft vintage parchment with espresso ink"),
    DYNAMIC_YOU("Material You", "Adapts to your Android wallpaper colors")
}

enum class DarkModePreference(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

data class UserPreferences(
    val themeStyle: AppThemeStyle = AppThemeStyle.PAPER_INK,
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    val mistakeLimitEnabled: Boolean = true,
    val liveConflictHighlight: Boolean = true,
    val peerHighlight: Boolean = true,
    val sameDigitHighlight: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    val showRemainingCounts: Boolean = true,
    val hideCompletedDigits: Boolean = true,
    val showTimer: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val digitFirstDefault: Boolean = false,
    val killerCageRemainingHelper: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val MISTAKE_LIMIT = booleanPreferencesKey("mistake_limit")
        val LIVE_CONFLICT = booleanPreferencesKey("live_conflict")
        val PEER_HIGHLIGHT = booleanPreferencesKey("peer_highlight")
        val SAME_DIGIT_HIGHLIGHT = booleanPreferencesKey("same_digit_highlight")
        val AUTO_REMOVE_NOTES = booleanPreferencesKey("auto_remove_notes")
        val SHOW_REMAINING = booleanPreferencesKey("show_remaining")
        val HIDE_COMPLETED = booleanPreferencesKey("hide_completed")
        val SHOW_TIMER = booleanPreferencesKey("show_timer")
        val HAPTICS = booleanPreferencesKey("haptics")
        val DIGIT_FIRST = booleanPreferencesKey("digit_first")
        val KILLER_REMAINING = booleanPreferencesKey("killer_remaining")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeStyle = prefs[Keys.THEME_STYLE]?.let {
                runCatching { AppThemeStyle.valueOf(it) }.getOrNull()
            } ?: AppThemeStyle.PAPER_INK,
            darkMode = prefs[Keys.DARK_MODE]?.let {
                runCatching { DarkModePreference.valueOf(it) }.getOrNull()
            } ?: DarkModePreference.SYSTEM,
            mistakeLimitEnabled = prefs[Keys.MISTAKE_LIMIT] ?: true,
            liveConflictHighlight = prefs[Keys.LIVE_CONFLICT] ?: true,
            peerHighlight = prefs[Keys.PEER_HIGHLIGHT] ?: true,
            sameDigitHighlight = prefs[Keys.SAME_DIGIT_HIGHLIGHT] ?: true,
            autoRemoveNotes = prefs[Keys.AUTO_REMOVE_NOTES] ?: true,
            showRemainingCounts = prefs[Keys.SHOW_REMAINING] ?: true,
            hideCompletedDigits = prefs[Keys.HIDE_COMPLETED] ?: true,
            showTimer = prefs[Keys.SHOW_TIMER] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            digitFirstDefault = prefs[Keys.DIGIT_FIRST] ?: false,
            killerCageRemainingHelper = prefs[Keys.KILLER_REMAINING] ?: true
        )
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        context.dataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setDarkMode(mode: DarkModePreference) {
        context.dataStore.edit { it[Keys.DARK_MODE] = mode.name }
    }

    suspend fun updateBool(keyName: String, value: Boolean) {
        val key = when (keyName) {
            "mistake_limit" -> Keys.MISTAKE_LIMIT
            "live_conflict" -> Keys.LIVE_CONFLICT
            "peer_highlight" -> Keys.PEER_HIGHLIGHT
            "same_digit_highlight" -> Keys.SAME_DIGIT_HIGHLIGHT
            "auto_remove_notes" -> Keys.AUTO_REMOVE_NOTES
            "show_remaining" -> Keys.SHOW_REMAINING
            "hide_completed" -> Keys.HIDE_COMPLETED
            "show_timer" -> Keys.SHOW_TIMER
            "haptics" -> Keys.HAPTICS
            "digit_first" -> Keys.DIGIT_FIRST
            "killer_remaining" -> Keys.KILLER_REMAINING
            else -> return
        }
        context.dataStore.edit { it[key] = value }
    }
}
