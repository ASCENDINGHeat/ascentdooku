package com.ascentdooku.sudoku.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ascentdooku.sudoku.data.preferences.AppThemeStyle
import com.ascentdooku.sudoku.data.preferences.BoardFontScale
import com.ascentdooku.sudoku.data.preferences.BoolPref
import com.ascentdooku.sudoku.data.preferences.DarkModePreference
import com.ascentdooku.sudoku.data.preferences.KeypadLayout
import com.ascentdooku.sudoku.data.preferences.UserPreferences

private data class ToggleSpec(
    val pref: BoolPref,
    val title: String,
    val subtitle: String,
    val getter: (UserPreferences) -> Boolean
)

private val gameplayToggles = listOf(
    ToggleSpec(BoolPref.MISTAKE_LIMIT, "3-Mistake Limit", "End game after 3 incorrect placements (can still continue unlimited)") { it.mistakeLimitEnabled },
    ToggleSpec(BoolPref.LIVE_CONFLICT, "Live Conflict Highlighting", "Highlight duplicate digits and invalid Killer cage sums immediately") { it.liveConflictHighlight },
    ToggleSpec(BoolPref.AUTO_REMOVE_NOTES, "Auto-Remove Pencil Marks", "Automatically clear matching notes from peer cells when placing a digit") { it.autoRemoveNotes },
    ToggleSpec(BoolPref.KILLER_REMAINING, "Killer Cage Remaining Sum", "Show remaining target sum inside partially filled Killer cages") { it.killerCageRemainingHelper }
)

private val ergonomicsToggles = listOf(
    ToggleSpec(BoolPref.PEER_HIGHLIGHT, "Peer Cell Highlighting", "Shade the active row, column, box, diagonal, or cage") { it.peerHighlight },
    ToggleSpec(BoolPref.SAME_DIGIT_HIGHLIGHT, "Same-Digit Highlighting", "Emphasize all instances of the selected digit across the board") { it.sameDigitHighlight },
    ToggleSpec(BoolPref.CANDIDATE_FILTER, "Candidate Digit Filter", "Highlight matching pencil-mark candidates whenever a digit is selected or locked") { it.candidateDigitFilter },
    ToggleSpec(BoolPref.CROSS_HATCHING, "Cross-Hatching (Seen Cells)", "Subtly shade cells seen by placed instances of the active digit") { it.crossHatching },
    ToggleSpec(BoolPref.COLORBLIND_MARKERS, "Colorblind Cell Markers", "Show distinct geometric symbols (● ▲ ■ ◆ ★) on colored cells and swatches") { it.colorblindMarkers },
    ToggleSpec(BoolPref.HIGH_CONTRAST_GRID, "High-Contrast Grid Lines", "Thicker, higher-contrast grid lines for sunlight or low-vision readability") { it.highContrastGrid },
    ToggleSpec(BoolPref.SHOW_REMAINING, "Remaining Digit Counts", "Display how many placements remain under each keypad button") { it.showRemainingCounts },
    ToggleSpec(BoolPref.HIDE_COMPLETED, "Hide Completed Digits", "Fade out digits on the keypad once all 9 (or 6) are placed") { it.hideCompletedDigits },
    ToggleSpec(BoolPref.DIGIT_FIRST, "Digit-First Mode", "Tap a number to highlight & toggle it, then tap cells to fill without deselecting. Turn off for Cell-First.") { it.digitFirstDefault },
    ToggleSpec(BoolPref.SHOW_TIMER, "Show Timer", "Display elapsed time while playing") { it.showTimer },
    ToggleSpec(BoolPref.HAPTICS, "Haptic Feedback", "Subtle tactile tap feedback on board & keypad interactions") { it.hapticsEnabled },
    ToggleSpec(BoolPref.SOUND_EFFECTS, "Tactile Sound Effects", "Synthesized subtle tap, pencil tick, mistake thud, and completion chimes") { it.soundEffectsEnabled },
    ToggleSpec(BoolPref.ZEN_MODE, "Zen Mode", "Hide timer, mistake counter, and Coach button for distraction-free solving") { it.zenModeEnabled },
    ToggleSpec(BoolPref.KEEP_SCREEN_AWAKE, "Keep Screen Awake", "Prevent the display from sleeping while solving a puzzle") { it.keepScreenAwake }
)

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSelectDarkMode: (DarkModePreference) -> Unit,
    onSelectKeypadLayout: (KeypadLayout) -> Unit,
    onSelectBoardFontScale: (BoardFontScale) -> Unit,
    onToggleSetting: (BoolPref, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("Appearance & QoL", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Color Palette")
                AppThemeStyle.entries.forEach { style ->
                    val selected = prefs.themeStyle == style
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth().clickable { onSelectTheme(style) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(style.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            EnumChipSelector(
                title = "Brightness Mode",
                entries = DarkModePreference.entries,
                selected = prefs.darkMode,
                label = { it.displayName },
                onSelect = onSelectDarkMode
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EnumChipSelector(
                    title = "Keypad Layout",
                    entries = KeypadLayout.entries,
                    selected = prefs.keypadLayout,
                    label = { it.displayName },
                    onSelect = onSelectKeypadLayout
                )
                EnumChipSelector(
                    title = "Board Digit & Note Size",
                    entries = BoardFontScale.entries,
                    selected = prefs.boardFontScale,
                    label = { it.displayName },
                    onSelect = onSelectBoardFontScale
                )
            }
        }

        item { ToggleSection("Gameplay Rules & Assistance", gameplayToggles, prefs, onToggleSetting) }
        item { ToggleSection("Board & Input Ergonomics", ergonomicsToggles, prefs, onToggleSetting) }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun <T> EnumChipSelector(
    title: String,
    entries: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            entries.forEach { item ->
                FilterChip(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    label = { Text(label(item)) }
                )
            }
        }
    }
}

@Composable
private fun ToggleSection(
    title: String,
    specs: List<ToggleSpec>,
    prefs: UserPreferences,
    onToggleSetting: (BoolPref, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title)
        specs.forEach { spec ->
            val checked = spec.getter(prefs)
            OutlinedCard(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().clickable { onToggleSetting(spec.pref, !checked) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = checked, onCheckedChange = { onToggleSetting(spec.pref, it) })
                }
            }
        }
    }
}
