package com.ascentdooku.sudoku.ui.screens.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.ui.components.SudokuBoard
import com.ascentdooku.sudoku.ui.screens.home.formatTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val haptics = LocalHapticFeedback.current

    DisposableEffect(Unit) {
        onDispose {
            viewModel.persistCurrentState()
        }
    }

    val puzzle = state.puzzle
    val highlightedDigit = state.lockedDigit
        ?: state.selectedCell?.let { idx -> state.board.getOrNull(idx)?.takeIf { it != 0 } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (puzzle?.isDaily == true) {
                                "Daily • ${puzzle.variant.shortName}"
                            } else {
                                puzzle?.variant?.displayName ?: "AscentDooku"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (puzzle != null) {
                            Text(
                                text = puzzle.difficulty.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.persistCurrentState()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.togglePause() }) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (state.isPaused) "Resume" else "Pause"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoading || puzzle == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Generating unique-solution puzzle…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Status strip (Mistakes, Hints, Timer)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val mistakeText = if (prefs.mistakeLimitEnabled && !state.unlimitedMistakesOverride) {
                    "Mistakes: ${state.mistakes}/${state.maxMistakes}"
                } else {
                    "Mistakes: ${state.mistakes}"
                }
                Text(
                    text = mistakeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (state.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Hints: ${state.hintsUsed}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (prefs.showTimer) {
                    Text(
                        text = formatTime(state.elapsedSeconds),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Board or Pause Shield
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.isPaused) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Game Paused",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { viewModel.togglePause() }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Text("Resume")
                            }
                        }
                    }
                } else {
                    SudokuBoard(
                        variant = puzzle.variant,
                        givens = puzzle.givens,
                        board = state.board,
                        notes = state.notes,
                        cages = puzzle.cages,
                        selectedCell = state.selectedCell,
                        highlightedDigit = highlightedDigit,
                        conflicts = state.conflicts,
                        coachHint = state.coachHint,
                        showPeerHighlight = prefs.peerHighlight,
                        showSameDigitHighlight = prefs.sameDigitHighlight,
                        showLiveConflicts = prefs.liveConflictHighlight,
                        showKillerRemaining = prefs.killerCageRemainingHelper,
                        onCellClick = { idx ->
                            if (prefs.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            viewModel.selectCell(idx)
                        }
                    )
                }
            }

            // 2-Step Live Smart Coach Banner
            val coach = state.coachHint
            if (coach != null) {
                SmartCoachCard(
                    hint = coach,
                    onRevealStep2 = { viewModel.revealCoachStep2() },
                    onApply = { viewModel.applyCoachHint() },
                    onDismiss = { viewModel.dismissCoachHint() },
                    onLearnMore = coach.technique.guideId?.let { id -> { onOpenGuide(id) } }
                )
            } else if (state.statusBanner != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Action Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo",
                    enabled = state.canUndo,
                    onClick = { viewModel.undo() }
                )
                ToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = "Redo",
                    enabled = state.canRedo,
                    onClick = { viewModel.redo() }
                )
                ToolbarButton(
                    icon = Icons.Rounded.Backspace,
                    label = "Erase",
                    onClick = { viewModel.eraseSelected() }
                )
                ToolbarButton(
                    icon = Icons.Rounded.Edit,
                    label = if (state.isNotesMode) "Notes ON" else "Notes",
                    active = state.isNotesMode,
                    onClick = { viewModel.toggleNotesMode() }
                )
                ToolbarButton(
                    icon = Icons.Rounded.AutoFixHigh,
                    label = "Auto-Notes",
                    onClick = { viewModel.autoFillCandidates() }
                )
                ToolbarButton(
                    icon = Icons.Rounded.Lightbulb,
                    label = "Coach",
                    active = state.coachHint != null,
                    onClick = { viewModel.requestCoachHint() }
                )
            }

            // Number Pad (1..gridSize) — tap to input, long-press to toggle Digit-First Lock
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val n = puzzle.variant.gridSize
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (d in 1..n) {
                        val placedCount = state.board.count { it == d }
                        val remaining = (n - placedCount).coerceAtLeast(0)
                        val isHidden = prefs.hideCompletedDigits && remaining == 0
                        val isLocked = state.lockedDigit == d

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isLocked -> MaterialTheme.colorScheme.primary
                                isHidden -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (isLocked) BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimaryContainer) else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .combinedClickable(
                                    enabled = !isHidden,
                                    onClick = {
                                        if (prefs.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        if (state.lockedDigit != null) {
                                            viewModel.toggleDigitLock(d)
                                        } else {
                                            viewModel.inputDigit(d)
                                        }
                                    },
                                    onLongClick = {
                                        if (prefs.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        viewModel.toggleDigitLock(d)
                                    }
                                )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (!isHidden) {
                                    Text(
                                        text = d.toString(),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isLocked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            modifier = Modifier.size(11.dp),
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else if (prefs.showRemainingCounts) {
                                        Text(
                                            text = remaining.toString(),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = if (state.lockedDigit != null) {
                        "Digit ${state.lockedDigit} locked — tap cells to place, or tap another digit to switch"
                    } else {
                        "Tip: Long-press any digit to lock it for fast digit-first placement"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }

    // Victory Dialog
    if (state.isCompleted && puzzle != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Puzzle Solved!", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${puzzle.variant.displayName} • ${puzzle.difficulty.displayName}")
                    Text("Time: ${formatTime(state.elapsedSeconds)}")
                    Text("Mistakes: ${state.mistakes} • Coach Hints: ${state.hintsUsed}")
                    if (state.mistakes == 0) {
                        Text(
                            text = "Flawless victory — zero mistakes!",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.startNewGame(puzzle.variant, puzzle.difficulty) }) {
                    Text("New Puzzle")
                }
            },
            dismissButton = {
                TextButton(onClick = onBack) {
                    Text("Home")
                }
            }
        )
    }

    // Game Over Dialog (3-mistake limit)
    if (state.isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("3 Mistakes Reached", fontWeight = FontWeight.Bold) },
            text = {
                Text("You reached the 3-mistake limit. Continue this board in unlimited mode or restart from the beginning?")
            },
            confirmButton = {
                Button(onClick = { viewModel.continueUnlimitedAfterGameOver() }) {
                    Text("Continue Unlimited")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.restartCurrentPuzzle() }) {
                    Text("Restart")
                }
            }
        )
    }
}

@Composable
private fun SmartCoachCard(
    hint: CoachHint,
    onRevealStep2: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    onLearnMore: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Coach: ${hint.technique.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = if (hint.revealedStep2) hint.step2Explanation else hint.step1Nudge,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hint.revealedStep2) {
                    FilledTonalButton(onClick = onRevealStep2) {
                        Text("Explain Step")
                    }
                } else {
                    Button(onClick = onApply) {
                        Text(if (hint.placementCell != null) "Apply Digit" else "Apply Elimination")
                    }
                }
                if (onLearnMore != null) {
                    OutlinedButton(onClick = onLearnMore) {
                        Text("Guidebook")
                    }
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
