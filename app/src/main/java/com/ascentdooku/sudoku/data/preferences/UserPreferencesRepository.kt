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
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

enum class KeypadLayout(val displayName: String) {
    COMPACT_2_ROW("2-Row"), SINGLE_ROW("Single Row"), NUMPAD_3X3("3×3 Numpad")
}

enum class BoardFontScale(val displayName: String, val multiplier: Float) {
    COMPACT("Compact", 0.88f), STANDARD("Standard", 1.0f), LARGE("Large", 1.16f)
}

enum class BoolPref(val keyName: String, val defaultValue: Boolean) {
    MISTAKE_LIMIT("mistake_limit", true),
    LIVE_CONFLICT("live_conflict", true),
    PEER_HIGHLIGHT("peer_highlight", true),
    SAME_DIGIT_HIGHLIGHT("same_digit_highlight", true),
    CANDIDATE_FILTER("candidate_filter", true),
    AUTO_REMOVE_NOTES("auto_remove_notes", true),
    SHOW_REMAINING("show_remaining", true),
    HIDE_COMPLETED("hide_completed", true),
    SHOW_TIMER("show_timer", true),
    HAPTICS("haptics", true),
    SOUND_EFFECTS("sound_effects", false),
    ZEN_MODE("zen_mode", false),
    KEEP_SCREEN_AWAKE("keep_screen_awake", true),
    DIGIT_FIRST("digit_first", true),
    KILLER_REMAINING("killer_remaining", true),
    CROSS_HATCHING("cross_hatching", false),
    COLORBLIND_MARKERS("colorblind_markers", false),
    HIGH_CONTRAST_GRID("high_contrast_grid", false);

    val prefKey: Preferences.Key<Boolean> = booleanPreferencesKey(keyName)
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
    val digitFirstDefault: Boolean = true,
    val killerCageRemainingHelper: Boolean = true,
    val crossHatching: Boolean = false,
    val colorblindMarkers: Boolean = false,
    val highContrastGrid: Boolean = false,
    val keypadLayout: KeypadLayout = KeypadLayout.COMPACT_2_ROW,
    val boardFontScale: BoardFontScale = BoardFontScale.STANDARD
)

interface UserPreferencesSource {
    val preferences: Flow<UserPreferences>
    suspend fun updateBool(pref: BoolPref, value: Boolean)
}

class UserPreferencesRepository(private val context: Context) : UserPreferencesSource {

    private object StringKeys {
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val KEYPAD_LAYOUT = stringPreferencesKey("keypad_layout")
        val BOARD_FONT_SCALE = stringPreferencesKey("board_font_scale")
    }

    private inline fun <reified E : Enum<E>> Preferences.enumPref(
        key: Preferences.Key<String>,
        default: E
    ): E = this[key]?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private operator fun Preferences.get(pref: BoolPref): Boolean = this[pref.prefKey] ?: pref.defaultValue

    override val preferences: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            themeStyle = p.enumPref(StringKeys.THEME_STYLE, AppThemeStyle.PAPER_INK),
            darkMode = p.enumPref(StringKeys.DARK_MODE, DarkModePreference.SYSTEM),
            mistakeLimitEnabled = p[BoolPref.MISTAKE_LIMIT],
            liveConflictHighlight = p[BoolPref.LIVE_CONFLICT],
            peerHighlight = p[BoolPref.PEER_HIGHLIGHT],
            sameDigitHighlight = p[BoolPref.SAME_DIGIT_HIGHLIGHT],
            candidateDigitFilter = p[BoolPref.CANDIDATE_FILTER],
            autoRemoveNotes = p[BoolPref.AUTO_REMOVE_NOTES],
            showRemainingCounts = p[BoolPref.SHOW_REMAINING],
            hideCompletedDigits = p[BoolPref.HIDE_COMPLETED],
            showTimer = p[BoolPref.SHOW_TIMER],
            hapticsEnabled = p[BoolPref.HAPTICS],
            soundEffectsEnabled = p[BoolPref.SOUND_EFFECTS],
            zenModeEnabled = p[BoolPref.ZEN_MODE],
            keepScreenAwake = p[BoolPref.KEEP_SCREEN_AWAKE],
            digitFirstDefault = p[BoolPref.DIGIT_FIRST],
            killerCageRemainingHelper = p[BoolPref.KILLER_REMAINING],
            crossHatching = p[BoolPref.CROSS_HATCHING],
            colorblindMarkers = p[BoolPref.COLORBLIND_MARKERS],
            highContrastGrid = p[BoolPref.HIGH_CONTRAST_GRID],
            keypadLayout = p.enumPref(StringKeys.KEYPAD_LAYOUT, KeypadLayout.COMPACT_2_ROW),
            boardFontScale = p.enumPref(StringKeys.BOARD_FONT_SCALE, BoardFontScale.STANDARD)
        )
    }

    suspend fun setThemeStyle(style: AppThemeStyle) { context.dataStore.edit { it[StringKeys.THEME_STYLE] = style.name } }
    suspend fun setDarkMode(mode: DarkModePreference) { context.dataStore.edit { it[StringKeys.DARK_MODE] = mode.name } }
    suspend fun setKeypadLayout(layout: KeypadLayout) { context.dataStore.edit { it[StringKeys.KEYPAD_LAYOUT] = layout.name } }
    suspend fun setBoardFontScale(scale: BoardFontScale) { context.dataStore.edit { it[StringKeys.BOARD_FONT_SCALE] = scale.name } }
    override suspend fun updateBool(pref: BoolPref, value: Boolean) { context.dataStore.edit { it[pref.prefKey] = value } }
}
