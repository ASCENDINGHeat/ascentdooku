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

enum class KeypadLayout(val displayName: String) {
    SINGLE_ROW("Single Row"),
    NUMPAD_3X3("3×3 Numpad")
}

enum class BoardFontScale(val displayName: String, val multiplier: Float) {
    COMPACT("Compact", 0.88f),
    STANDARD("Standard", 1.0f),
    LARGE("Large", 1.16f)
}

data class UserPreferences(
    val themeStyle: AppThemeStyle = AppThemeStyle.PAPER_INK,
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    val mistakeLimitEnabled: Boolean = true,
    val liveConflictHighlight: Boolean = true,
    val peerHighlight: Boolean = true,
    val sameDigitHighlight: Boolean = true,
    val candidateDigitFilter: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    val showRemainingCounts: Boolean = true,
    val hideCompletedDigits: Boolean = true,
    val showTimer: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = false,
    val zenModeEnabled: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val digitFirstDefault: Boolean = false,
    val killerCageRemainingHelper: Boolean = true,
    val keypadLayout: KeypadLayout = KeypadLayout.SINGLE_ROW,
    val boardFontScale: BoardFontScale = BoardFontScale.STANDARD
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val MISTAKE_LIMIT = booleanPreferencesKey("mistake_limit")
        val LIVE_CONFLICT = booleanPreferencesKey("live_conflict")
        val PEER_HIGHLIGHT = booleanPreferencesKey("peer_highlight")
        val SAME_DIGIT_HIGHLIGHT = booleanPreferencesKey("same_digit_highlight")
        val CANDIDATE_FILTER = booleanPreferencesKey("candidate_filter")
        val AUTO_REMOVE_NOTES = booleanPreferencesKey("auto_remove_notes")
        val SHOW_REMAINING = booleanPreferencesKey("show_remaining")
        val HIDE_COMPLETED = booleanPreferencesKey("hide_completed")
        val SHOW_TIMER = booleanPreferencesKey("show_timer")
        val HAPTICS = booleanPreferencesKey("haptics")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
        val ZEN_MODE = booleanPreferencesKey("zen_mode")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val DIGIT_FIRST = booleanPreferencesKey("digit_first")
        val KILLER_REMAINING = booleanPreferencesKey("killer_remaining")
        val KEYPAD_LAYOUT = stringPreferencesKey("keypad_layout")
        val BOARD_FONT_SCALE = stringPreferencesKey("board_font_scale")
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
            candidateDigitFilter = prefs[Keys.CANDIDATE_FILTER] ?: true,
            autoRemoveNotes = prefs[Keys.AUTO_REMOVE_NOTES] ?: true,
            showRemainingCounts = prefs[Keys.SHOW_REMAINING] ?: true,
            hideCompletedDigits = prefs[Keys.HIDE_COMPLETED] ?: true,
            showTimer = prefs[Keys.SHOW_TIMER] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: false,
            zenModeEnabled = prefs[Keys.ZEN_MODE] ?: false,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            digitFirstDefault = prefs[Keys.DIGIT_FIRST] ?: false,
            killerCageRemainingHelper = prefs[Keys.KILLER_REMAINING] ?: true,
            keypadLayout = prefs[Keys.KEYPAD_LAYOUT]?.let {
                runCatching { KeypadLayout.valueOf(it) }.getOrNull()
            } ?: KeypadLayout.SINGLE_ROW,
            boardFontScale = prefs[Keys.BOARD_FONT_SCALE]?.let {
                runCatching { BoardFontScale.valueOf(it) }.getOrNull()
            } ?: BoardFontScale.STANDARD
        )
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        context.dataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setDarkMode(mode: DarkModePreference) {
        context.dataStore.edit { it[Keys.DARK_MODE] = mode.name }
    }

    suspend fun setKeypadLayout(layout: KeypadLayout) {
        context.dataStore.edit { it[Keys.KEYPAD_LAYOUT] = layout.name }
    }

    suspend fun setBoardFontScale(scale: BoardFontScale) {
        context.dataStore.edit { it[Keys.BOARD_FONT_SCALE] = scale.name }
    }

    suspend fun updateBool(keyName: String, value: Boolean) {
        val key = when (keyName) {
            "mistake_limit" -> Keys.MISTAKE_LIMIT
            "live_conflict" -> Keys.LIVE_CONFLICT
            "peer_highlight" -> Keys.PEER_HIGHLIGHT
            "same_digit_highlight" -> Keys.SAME_DIGIT_HIGHLIGHT
            "candidate_filter" -> Keys.CANDIDATE_FILTER
            "auto_remove_notes" -> Keys.AUTO_REMOVE_NOTES
            "show_remaining" -> Keys.SHOW_REMAINING
            "hide_completed" -> Keys.HIDE_COMPLETED
            "show_timer" -> Keys.SHOW_TIMER
            "haptics" -> Keys.HAPTICS
            "sound_effects" -> Keys.SOUND_EFFECTS
            "zen_mode" -> Keys.ZEN_MODE
            "keep_screen_awake" -> Keys.KEEP_SCREEN_AWAKE
            "digit_first" -> Keys.DIGIT_FIRST
            "killer_remaining" -> Keys.KILLER_REMAINING
            else -> return
        }
        context.dataStore.edit { it[key] = value }
    }
}
