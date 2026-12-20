package com.ascentdooku.sudoku.ui.screens.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.data.preferences.KeypadLayout
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.components.CellHighlightPalette

@Composable
internal fun GamePrimaryToolbar(
    state: GameUiState,
    zenModeEnabled: Boolean,
    showToolsStrip: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onErase: () -> Unit,
    onToggleNotes: () -> Unit,
    onToggleTools: () -> Unit,
    onCoach: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        ToolbarButton(Icons.AutoMirrored.Rounded.Undo, "Undo", enabled = state.canUndo, onClick = onUndo)
        ToolbarButton(Icons.AutoMirrored.Rounded.Redo, "Redo", enabled = state.canRedo, onClick = onRedo)
        ToolbarButton(
            Icons.AutoMirrored.Rounded.Backspace,
            if (state.isEraseMode) "Erase ON" else "Erase",
            active = state.isEraseMode,
            onClick = onErase
        )
        ToolbarButton(
            Icons.Rounded.Edit,
            if (state.isNotesMode) "Notes ON" else "Notes",
            active = state.isNotesMode,
            onClick = onToggleNotes
        )
        ToolbarButton(Icons.Rounded.Tune, "Tools", active = showToolsStrip, onClick = onToggleTools)
        if (!zenModeEnabled) {
            ToolbarButton(Icons.Rounded.Lightbulb, "Coach", active = state.coachHint != null, onClick = onCoach)
        }
    }
}

@Composable
internal fun GameToolsStrip(
    visible: Boolean,
    variant: SudokuVariant,
    hasCheckpoint: Boolean,
    onApplyColor: (Int) -> Unit,
    onFillSingles: () -> Unit,
    onAutoNotes: () -> Unit,
    onSaveCheckpoint: () -> Unit,
    onRestoreCheckpoint: () -> Unit,
    onOpenKillerCombos: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Cell Color",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CellHighlightPalette.forEachIndexed { i, swatch ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                                .clickable { onApplyColor(i + 1) }
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.size(24.dp).clickable { onApplyColor(0) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear color", modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "Drag to multi-select",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolChip("Fill Singles", Icons.Rounded.Bolt, onFillSingles)
                    ToolChip("Auto-Notes", Icons.Rounded.AutoFixHigh, onAutoNotes)
                    ToolChip("Bookmark", Icons.Rounded.BookmarkAdd, onSaveCheckpoint)
                    if (hasCheckpoint) ToolChip("Restore", Icons.Rounded.History, onRestoreCheckpoint)
                    if (variant == SudokuVariant.KILLER_9X9) {
                        ToolChip("Cage Combos", Icons.Rounded.Calculate, onOpenKillerCombos)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
    )
}

@Composable
internal fun GameNumberPad(
    gridSize: Int,
    state: GameUiState,
    prefs: UserPreferences,
    onDigitTap: (Int) -> Unit,
    onDigitLongPress: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val rows: List<List<Int>> = if (prefs.keypadLayout == KeypadLayout.NUMPAD_3X3) {
        (1..gridSize).chunked(3)
    } else {
        listOf((1..gridSize).toList())
    }
    val heightDp = if (prefs.keypadLayout == KeypadLayout.NUMPAD_3X3) 46 else 54
    val spacingDp = if (prefs.keypadLayout == KeypadLayout.NUMPAD_3X3) 8.dp else 6.dp

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { rowDigits ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacingDp)
                ) {
                    rowDigits.forEach { d ->
                        DigitKeyButton(
                            digit = d,
                            gridSize = gridSize,
                            board = state.board,
                            lockedDigit = state.lockedDigit,
                            hideCompleted = prefs.hideCompletedDigits,
                            showRemaining = prefs.showRemainingCounts,
                            heightDp = heightDp,
                            modifier = Modifier.weight(1f),
                            onTap = {
                                if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDigitTap(d)
                            },
                            onLongPress = {
                                if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDigitLongPress(d)
                            }
                        )
                    }
                }
            }
        }

        if (!prefs.zenModeEnabled) {
            Text(
                text = when {
                    state.isEraseMode -> "Erase mode active — tap cells to clear, or tap Erase / a digit to exit"
                    state.lockedDigit != null -> "Digit ${state.lockedDigit} active — tap cells to fill/toggle, or tap ${state.lockedDigit} again to clear"
                    prefs.digitFirstDefault -> "Tap a number to highlight & fill • Tap again to clear • Drag to multi-select"
                    else -> "Cell-First mode — tap cell then digit • Long-press digit to lock"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DigitKeyButton(
    digit: Int,
    gridSize: Int,
    board: IntArray,
    lockedDigit: Int?,
    hideCompleted: Boolean,
    showRemaining: Boolean,
    heightDp: Int,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val remaining = (gridSize - board.count { it == digit }).coerceAtLeast(0)
    val isLocked = lockedDigit == digit
    val isHidden = hideCompleted && remaining == 0 && !isLocked

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isLocked -> MaterialTheme.colorScheme.primary
            isHidden -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        border = if (isLocked) BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimaryContainer) else null,
        modifier = modifier
            .height(heightDp.dp)
            .combinedClickable(enabled = !isHidden, onClick = onTap, onLongClick = onLongPress)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isHidden) {
                Text(
                    text = digit.toString(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                if (showRemaining) {
                    Text(
                        text = remaining.toString(),
                        fontSize = 10.sp,
                        fontWeight = if (isLocked) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isLocked) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 2.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(42.dp)
        ) {
            IconButton(onClick = onClick, enabled = enabled) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        active -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
