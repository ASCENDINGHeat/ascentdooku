package com.ascentdooku.sudoku.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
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

private fun previewSwatches(style: AppThemeStyle): Pair<Color, Color> = when (style) {
    AppThemeStyle.PAPER_INK -> Color(0xFFF7F3EB) to Color(0xFF2E5A4C)
    AppThemeStyle.MIDNIGHT_SLATE -> Color(0xFF0F141B) to Color(0xFF60A5FA)
    AppThemeStyle.SEPIA -> Color(0xFFF3E8D4) to Color(0xFF8A4E24)
    AppThemeStyle.DYNAMIC_YOU -> Color(0xFFE5E0D8) to Color(0xFF5D6B47)
}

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
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text("Appearance & QoL", style = MaterialTheme.typography.headlineSmall)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("Color Palette")
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AppThemeStyle.entries.forEachIndexed { index, style ->
                            val selected = prefs.themeStyle == style
                            val (bgSwatch, accentSwatch) = previewSwatches(style)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 60.dp)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else Color.Transparent
                                    )
                                    .clickable(role = Role.RadioButton) { onSelectTheme(style) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(bgSwatch)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(accentSwatch)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (index < AppThemeStyle.entries.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                )
                            }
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                specs.forEachIndexed { index, spec ->
                    val checked = spec.getter(prefs)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .toggleable(
                                value = checked,
                                role = Role.Switch,
                                onValueChange = { onToggleSetting(spec.pref, it) }
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = checked, onCheckedChange = null)
                    }
                    if (index < specs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        )
                    }
                }
            }
        }
    }
}
