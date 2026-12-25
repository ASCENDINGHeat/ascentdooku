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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatColorReset
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.data.preferences.KeypadLayout
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.components.CellHighlightPalette
import com.ascentdooku.sudoku.ui.components.CellHighlightSymbols
import com.ascentdooku.sudoku.ui.theme.LocalReducedMotion

@Composable
internal fun GamePrimaryToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    isEraseMode: Boolean,
    isNotesMode: Boolean,
    hasCoachHint: Boolean,
    zenModeEnabled: Boolean,
    showEraseInToolbar: Boolean,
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
        ToolbarButton(Icons.AutoMirrored.Rounded.Undo, "Undo", enabled = canUndo, onClick = onUndo)
        ToolbarButton(Icons.AutoMirrored.Rounded.Redo, "Redo", enabled = canRedo, onClick = onRedo)
        if (showEraseInToolbar) {
            ToolbarButton(
                Icons.AutoMirrored.Rounded.Backspace,
                "Erase",
                active = isEraseMode,
                onClick = onErase
            )
        }
        ToolbarButton(
            Icons.Rounded.Edit,
            "Notes",
            active = isNotesMode,
            onClick = onToggleNotes
        )
        ToolbarButton(Icons.Rounded.Tune, "Tools", active = showToolsStrip, onClick = onToggleTools)
        if (!zenModeEnabled) {
            ToolbarButton(Icons.Rounded.Lightbulb, "Coach", active = hasCoachHint, onClick = onCoach)
        }
    }
}

@Composable
internal fun GameToolsStrip(
    visible: Boolean,
    variant: SudokuVariant,
    hasCheckpoint: Boolean,
    showColorblindMarkers: Boolean,
    onApplyColor: (Int) -> Unit,
    onFillSingles: () -> Unit,
    onAutoNotes: () -> Unit,
    onCheckBoard: () -> Unit,
    onBacktrackSafe: () -> Unit,
    onClearAllNotes: () -> Unit,
    onClearAllColors: () -> Unit,
    onSaveCheckpoint: () -> Unit,
    onRestoreCheckpoint: () -> Unit,
    onOpenKillerCombos: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val content: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp).size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CellHighlightPalette.forEachIndexed { i, swatch ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { onApplyColor(i + 1) }
                                .semantics { contentDescription = "Highlight color ${i + 1}" },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (showColorblindMarkers) {
                                    Text(
                                        text = CellHighlightSymbols[i],
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onApplyColor(0) }
                            .semantics { contentDescription = "Clear cell color" },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolChip("Check", Icons.AutoMirrored.Rounded.FactCheck, onCheckBoard)
                    ToolChip("Last Safe", Icons.Rounded.Restore, onBacktrackSafe)
                    ToolChip("Fill Singles", Icons.Rounded.Bolt, onFillSingles)
                    ToolChip("Auto-Notes", Icons.Rounded.AutoFixHigh, onAutoNotes)
                    ToolChip("Clear Notes", Icons.Rounded.CleaningServices, onClearAllNotes)
                    ToolChip("Clear Colors", Icons.Rounded.FormatColorReset, onClearAllColors)
                    ToolChip("Bookmark", Icons.Rounded.BookmarkAdd, onSaveCheckpoint)
                    if (hasCheckpoint) ToolChip("Restore", Icons.Rounded.History, onRestoreCheckpoint)
                    if (variant == SudokuVariant.KILLER_9X9) {
                        ToolChip("Cage Combos", Icons.Rounded.Calculate, onOpenKillerCombos)
                    }
                }
            }
        }
    }
    if (reducedMotion) {
        if (visible) content()
    } else {
        AnimatedVisibility(visible = visible) { content() }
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
    board: IntArray,
    lockedDigit: Int?,
    isEraseMode: Boolean,
    prefs: UserPreferences,
    onDigitTap: (Int) -> Unit,
    onDigitLongPress: (Int) -> Unit,
    onEraseTap: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val isCompact2Row = prefs.keypadLayout == KeypadLayout.COMPACT_2_ROW
    val remainingByDigit = remember(board, gridSize) {
        val counts = IntArray(gridSize + 1) { gridSize }
        for (v in board) if (v in 1..gridSize) counts[v] = (counts[v] - 1).coerceAtLeast(0)
        counts
    }
    val rows: List<List<Int>> = remember(prefs.keypadLayout, gridSize) {
        when (prefs.keypadLayout) {
            KeypadLayout.COMPACT_2_ROW -> if (gridSize == 6) {
                listOf(listOf(1, 2, 3, 4), listOf(5, 6, 0))
            } else {
                listOf(listOf(1, 2, 3, 4, 5), listOf(6, 7, 8, 9, 0))
            }
            KeypadLayout.NUMPAD_3X3 -> (1..gridSize).chunked(3)
            KeypadLayout.SINGLE_ROW -> listOf((1..gridSize).toList())
        }
    }
    val heightDp = when (prefs.keypadLayout) {
        KeypadLayout.COMPACT_2_ROW -> 52
        KeypadLayout.SINGLE_ROW -> 58
        KeypadLayout.NUMPAD_3X3 -> 46
    }
    val spacingDp = when (prefs.keypadLayout) {
        KeypadLayout.COMPACT_2_ROW -> 6.dp
        KeypadLayout.SINGLE_ROW -> 3.dp
        KeypadLayout.NUMPAD_3X3 -> 8.dp
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacingDp)
            ) {
                rowDigits.forEach { d ->
                    if (d == 0 && isCompact2Row) {
                        EraseKeyButton(
                            active = isEraseMode,
                            heightDp = heightDp,
                            modifier = Modifier.weight(if (gridSize == 6) 2f else 1f),
                            onClick = {
                                if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEraseTap()
                            }
                        )
                    } else {
                        DigitKeyButton(
                            digit = d,
                            remaining = remainingByDigit.getOrElse(d) { 0 },
                            lockedDigit = lockedDigit,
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
    }
}

@Composable
private fun EraseKeyButton(
    active: Boolean,
    heightDp: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        border = if (active) BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimaryContainer) else null,
        modifier = modifier.height(heightDp.dp).clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = "Erase",
                modifier = Modifier.size(20.dp),
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = "Erase",
                fontSize = 10.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DigitKeyButton(
    digit: Int,
    remaining: Int,
    lockedDigit: Int?,
    hideCompleted: Boolean,
    showRemaining: Boolean,
    heightDp: Int,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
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
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        active -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                active -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            softWrap = false
        )
    }
}
