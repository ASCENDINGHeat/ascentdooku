package com.ascentdooku.sudoku.ui.screens.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ascentdooku.sudoku.domain.engine.ChallengeTarget
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.ui.components.SudokuBoard
import com.ascentdooku.sudoku.ui.screens.home.formatTime
import kotlinx.coroutines.delay

@Composable
internal fun SmartCoachCard(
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
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss coach hint", modifier = Modifier.size(18.dp))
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
                    FilledTonalButton(onClick = onRevealStep2) { Text("Explain Step") }
                } else {
                    Button(onClick = onApply) {
                        Text(if (hint.placementCell != null) "Apply Digit" else "Apply Elimination")
                    }
                }
                if (onLearnMore != null) {
                    OutlinedButton(onClick = onLearnMore) { Text("Guidebook") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun KillerCombosSheet(
    cage: KillerCage?,
    board: IntArray,
    struckCombos: Map<Int, Set<String>>,
    onToggleStrike: (Int, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cage == null) {
                Text("Select a cage on the board to see its sum combinations.")
            } else {
                val placedDigits = cage.cells.mapNotNull { board.getOrNull(it)?.takeIf { d -> d != 0 } }.toSet()
                val combos = remember(cage, placedDigits) {
                    QoLHelpers.killerCageCombinations(cage.sum, cage.cells.size, mustInclude = placedDigits)
                }
                val cageStruck = struckCombos[cage.id].orEmpty()

                Text(
                    text = "Cage Sum ${cage.sum} (${cage.cells.size} cells)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (placedDigits.isNotEmpty()) {
                        "Already placed: ${placedDigits.sorted().joinToString(", ")} • Tap any combination to strike it out."
                    } else {
                        "Valid unique-digit combinations • Tap any combination to strike it out."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (combos.isEmpty()) {
                    Text(
                        text = "No valid combinations match the current digits in this cage.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        combos.forEach { combo ->
                            val key = combo.joinToString("+")
                            val isStruck = key in cageStruck
                            FilterChip(
                                selected = !isStruck,
                                onClick = { onToggleStrike(cage.id, if (isStruck) cageStruck - key else cageStruck + key) },
                                label = {
                                    Text(
                                        text = combo.joinToString(" · "),
                                        textDecoration = if (isStruck) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
internal fun VictoryDialog(
    puzzle: SudokuPuzzle,
    elapsedSeconds: Long,
    mistakes: Int,
    hintsUsed: Int,
    challengeTarget: ChallengeTarget?,
    canChallenge: Boolean,
    hasReplay: Boolean,
    onShare: () -> Unit,
    onChallengeFriend: () -> Unit,
    onWatchReplay: () -> Unit,
    onNewPuzzle: () -> Unit,
    onHome: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Puzzle Solved!", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${puzzle.variant.displayName} • ${puzzle.difficulty.displayName}")
                Text("Time: ${formatTime(elapsedSeconds)}")
                Text("Mistakes: $mistakes • Coach Hints: $hintsUsed")
                if (challengeTarget != null) {
                    val delta = challengeTarget.targetSeconds - elapsedSeconds
                    val verdict = when {
                        delta > 0 -> "Beat friend's ${formatTime(challengeTarget.targetSeconds)} by ${delta}s!"
                        delta == 0L -> "Tied friend's ${formatTime(challengeTarget.targetSeconds)}!"
                        else -> "Friend's target: ${formatTime(challengeTarget.targetSeconds)} (${-delta}s faster)"
                    }
                    Text(
                        text = verdict,
                        color = if (delta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (mistakes == 0) {
                    Text(
                        text = "Flawless victory: zero mistakes!",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Spoiler-Free Result")
                }
                if (canChallenge) {
                    OutlinedButton(onClick = onChallengeFriend, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Challenge a Friend")
                    }
                }
                if (hasReplay) {
                    FilledTonalButton(onClick = onWatchReplay, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Watch Solve Replay")
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onNewPuzzle) { Text("New Puzzle") } },
        dismissButton = { TextButton(onClick = onHome) { Text("Home") } }
    )
}

@Composable
internal fun SolveReplayDialog(
    puzzle: SudokuPuzzle,
    frames: List<IntArray>,
    onDismiss: () -> Unit
) {
    if (frames.isEmpty()) return
    var frameIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableIntStateOf(2) }
    val lastIdx = frames.lastIndex

    LaunchedEffect(isPlaying, speedMultiplier, frameIdx) {
        if (isPlaying && frameIdx < lastIdx) {
            delay(500L / speedMultiplier)
            frameIdx++
        } else if (frameIdx >= lastIdx) {
            isPlaying = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Solve Replay (${frameIdx}/${lastIdx})", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SudokuBoard(
                    variant = puzzle.variant,
                    givens = puzzle.givens,
                    board = frames[frameIdx],
                    notes = emptyMap(),
                    cages = puzzle.cages,
                    selectedCell = null,
                    highlightedDigit = null,
                    conflicts = emptySet(),
                    coachHint = null,
                    showPeerHighlight = false,
                    showSameDigitHighlight = false,
                    showLiveConflicts = false,
                    showKillerRemaining = false,
                    onCellClick = {}
                )
                if (lastIdx > 0) {
                    Slider(
                        value = frameIdx.toFloat(),
                        onValueChange = { isPlaying = false; frameIdx = it.toInt().coerceIn(0, lastIdx) },
                        valueRange = 0f..lastIdx.toFloat()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(onClick = {
                        if (frameIdx >= lastIdx) frameIdx = 0
                        isPlaying = !isPlaying
                    }) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPlaying) "Pause" else "Play")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 4).forEach { spd ->
                            FilterChip(
                                selected = speedMultiplier == spd,
                                onClick = { speedMultiplier = spd },
                                label = { Text("${spd}×") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
internal fun GameOverDialog(
    onContinueUnlimited: () -> Unit,
    onRestart: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("3 Mistakes Reached", fontWeight = FontWeight.Bold) },
        text = {
            Text("You reached the 3-mistake limit. Continue this board in unlimited mode or restart from the beginning?")
        },
        confirmButton = { Button(onClick = onContinueUnlimited) { Text("Continue Unlimited") } },
        dismissButton = { TextButton(onClick = onRestart) { Text("Restart") } }
    )
}
