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
import com.ascentdooku.sudoku.data.preferences.DarkModePreference
import com.ascentdooku.sudoku.data.preferences.KeypadLayout
import com.ascentdooku.sudoku.data.preferences.UserPreferences

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSelectDarkMode: (DarkModePreference) -> Unit,
    onSelectKeypadLayout: (KeypadLayout) -> Unit,
    onSelectBoardFontScale: (BoardFontScale) -> Unit,
    onToggleSetting: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Appearance & QoL",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Theme Picker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Color Palette",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                AppThemeStyle.entries.forEach { style ->
                    val selected = prefs.themeStyle == style
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTheme(style) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(style.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = style.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Dark Mode Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Brightness Mode",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DarkModePreference.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.darkMode == mode,
                            onClick = { onSelectDarkMode(mode) },
                            label = { Text(mode.displayName) }
                        )
                    }
                }
            }
        }

        // Keypad Layout & Font Scale
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Keypad Layout",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeypadLayout.entries.forEach { layout ->
                        FilterChip(
                            selected = prefs.keypadLayout == layout,
                            onClick = { onSelectKeypadLayout(layout) },
                            label = { Text(layout.displayName) }
                        )
                    }
                }
                Text(
                    text = "Board Digit & Note Size",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardFontScale.entries.forEach { scale ->
                        FilterChip(
                            selected = prefs.boardFontScale == scale,
                            onClick = { onSelectBoardFontScale(scale) },
                            label = { Text(scale.displayName) }
                        )
                    }
                }
            }
        }

        // Gameplay Rules & Assistance
        item {
            Text(
                text = "Gameplay Rules & Assistance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QoLToggleRow(
                    title = "3-Mistake Limit",
                    subtitle = "End game after 3 incorrect placements (can still continue unlimited)",
                    checked = prefs.mistakeLimitEnabled,
                    onCheckedChange = { onToggleSetting("mistake_limit", it) }
                )
                QoLToggleRow(
                    title = "Live Conflict Highlighting",
                    subtitle = "Highlight duplicate digits and invalid Killer cage sums immediately",
                    checked = prefs.liveConflictHighlight,
                    onCheckedChange = { onToggleSetting("live_conflict", it) }
                )
                QoLToggleRow(
                    title = "Auto-Remove Pencil Marks",
                    subtitle = "Automatically clear matching notes from peer cells when placing a digit",
                    checked = prefs.autoRemoveNotes,
                    onCheckedChange = { onToggleSetting("auto_remove_notes", it) }
                )
                QoLToggleRow(
                    title = "Killer Cage Remaining Sum",
                    subtitle = "Show remaining target sum inside partially filled Killer cages",
                    checked = prefs.killerCageRemainingHelper,
                    onCheckedChange = { onToggleSetting("killer_remaining", it) }
                )
            }
        }

        // Board & Input QoL
        item {
            Text(
                text = "Board & Input Ergonomics",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QoLToggleRow(
                    title = "Peer Cell Highlighting",
                    subtitle = "Shade the active row, column, box, diagonal, or cage",
                    checked = prefs.peerHighlight,
                    onCheckedChange = { onToggleSetting("peer_highlight", it) }
                )
                QoLToggleRow(
                    title = "Same-Digit Highlighting",
                    subtitle = "Emphasize all instances of the selected digit across the board",
                    checked = prefs.sameDigitHighlight,
                    onCheckedChange = { onToggleSetting("same_digit_highlight", it) }
                )
                QoLToggleRow(
                    title = "Candidate Digit Filter",
                    subtitle = "Highlight matching pencil-mark candidates whenever a digit is selected or locked",
                    checked = prefs.candidateDigitFilter,
                    onCheckedChange = { onToggleSetting("candidate_filter", it) }
                )
                QoLToggleRow(
                    title = "Remaining Digit Counts",
                    subtitle = "Display how many placements remain under each keypad button",
                    checked = prefs.showRemainingCounts,
                    onCheckedChange = { onToggleSetting("show_remaining", it) }
                )
                QoLToggleRow(
                    title = "Hide Completed Digits",
                    subtitle = "Fade out digits on the keypad once all 9 (or 6) are placed",
                    checked = prefs.hideCompletedDigits,
                    onCheckedChange = { onToggleSetting("hide_completed", it) }
                )
                QoLToggleRow(
                    title = "Digit-First Mode",
                    subtitle = "Tap a number to highlight & toggle it, then tap cells to fill without deselecting. Turn off for Cell-First.",
                    checked = prefs.digitFirstDefault,
                    onCheckedChange = { onToggleSetting("digit_first", it) }
                )
                QoLToggleRow(
                    title = "Show Timer",
                    subtitle = "Display elapsed time while playing",
                    checked = prefs.showTimer,
                    onCheckedChange = { onToggleSetting("show_timer", it) }
                )
                QoLToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle tactile tap feedback on board & keypad interactions",
                    checked = prefs.hapticsEnabled,
                    onCheckedChange = { onToggleSetting("haptics", it) }
                )
                QoLToggleRow(
                    title = "Tactile Sound Effects",
                    subtitle = "Synthesized subtle tap, pencil tick, mistake thud, and completion chimes",
                    checked = prefs.soundEffectsEnabled,
                    onCheckedChange = { onToggleSetting("sound_effects", it) }
                )
                QoLToggleRow(
                    title = "Zen Mode",
                    subtitle = "Hide timer, mistake counter, and Coach button for distraction-free solving",
                    checked = prefs.zenModeEnabled,
                    onCheckedChange = { onToggleSetting("zen_mode", it) }
                )
                QoLToggleRow(
                    title = "Keep Screen Awake",
                    subtitle = "Prevent the display from sleeping while solving a puzzle",
                    checked = prefs.keepScreenAwake,
                    onCheckedChange = { onToggleSetting("keep_screen_awake", it) }
                )
            }
        }
    }
}

@Composable
private fun QoLToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    OutlinedCard(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
