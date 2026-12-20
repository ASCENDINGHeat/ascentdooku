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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.ui.screens.home.formatTime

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
    onShare: () -> Unit,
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
                if (mistakes == 0) {
                    Text(
                        text = "Flawless victory — zero mistakes!",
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
            }
        },
        confirmButton = { Button(onClick = onNewPuzzle) { Text("New Puzzle") } },
        dismissButton = { TextButton(onClick = onHome) { Text("Home") } }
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
