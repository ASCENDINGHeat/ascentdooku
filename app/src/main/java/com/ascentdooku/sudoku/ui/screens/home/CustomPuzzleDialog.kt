package com.ascentdooku.sudoku.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.domain.engine.ChallengeTarget
import com.ascentdooku.sudoku.domain.engine.CustomPuzzleValidation
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CustomPuzzleDialog(
    onDismiss: () -> Unit,
    onPlayCustomPuzzle: (SudokuPuzzle, ChallengeTarget?, String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val supportedVariants = remember {
        listOf(SudokuVariant.CLASSIC_9X9, SudokuVariant.DIAGONAL_9X9, SudokuVariant.MINI_6X6)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var variant by remember { mutableStateOf(SudokuVariant.CLASSIC_9X9) }
    var rawString by remember { mutableStateOf("") }
    var editorBoard by remember(variant) { mutableStateOf(IntArray(variant.cellCount)) }
    var selectedCell by remember(variant) { mutableStateOf<Int?>(0) }
    var isValidating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var gradePreview by remember { mutableStateOf<String?>(null) }

    val detectedChallenge = remember(rawString) { QoLHelpers.parseChallengeText(rawString) }

    LaunchedEffect(detectedChallenge) {
        detectedChallenge?.let { variant = it.variant }
    }

    fun setCellDigit(digit: Int) {
        val cell = selectedCell ?: return
        val next = editorBoard.copyOf()
        next[cell] = if (digit == 0 || next[cell] == digit) 0 else digit
        editorBoard = next
        errorMessage = null
        gradePreview = null
    }

    fun resolveInput(): Pair<SudokuVariant, IntArray>? {
        if (selectedTab == 0) {
            if (detectedChallenge != null) return detectedChallenge.variant to detectedChallenge.givens
            val parsed = QoLHelpers.parseBoardString(rawString, variant)
            if (parsed == null) {
                errorMessage = "Enter a Challenge code or exactly ${variant.cellCount} chars (1–${variant.gridSize}, 0/'.' for blanks)."
                return null
            }
            return variant to parsed
        }
        return variant to editorBoard.copyOf()
    }

    fun validateAndRun(startImmediately: Boolean) {
        errorMessage = null
        val (targetVariant, givens) = resolveInput() ?: return

        isValidating = true
        scope.launch {
            val outcome = withContext(Dispatchers.Default) {
                val res = QoLHelpers.validateCustomPuzzle(givens, targetVariant)
                if (res is CustomPuzzleValidation.Valid) {
                    val grade = QoLHelpers.gradeCustomPuzzle(res.puzzle.givens, res.puzzle.solution, targetVariant)
                    val techNames = grade.techniques.take(2).joinToString(", ") { it.displayName }
                    val summary = buildString {
                        append("Verified Unique • Est. ${grade.estimatedDifficulty.displayName}")
                        if (techNames.isNotEmpty()) append(" ($techNames)")
                    }
                    Triple(res.puzzle.copy(difficulty = grade.estimatedDifficulty), summary, null)
                } else {
                    Triple(null, null, (res as CustomPuzzleValidation.Invalid).reason)
                }
            }
            isValidating = false
            val (puzzle, summary, err) = outcome
            if (err != null || puzzle == null) {
                errorMessage = err ?: "Invalid puzzle."
            } else if (startImmediately) {
                val target = if (selectedTab == 0) detectedChallenge?.target else null
                onPlayCustomPuzzle(puzzle, target, summary)
            } else {
                gradePreview = summary
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isValidating) onDismiss() },
        title = { Text("Import or Create Puzzle", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    supportedVariants.forEach { v ->
                        FilterChip(
                            selected = variant == v,
                            onClick = { variant = v; errorMessage = null },
                            label = { Text(v.shortName, fontSize = 12.sp) }
                        )
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    listOf("Paste String", "Tap Grid").forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx; errorMessage = null },
                            text = { Text(label) }
                        )
                    }
                }

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = rawString,
                        onValueChange = { next ->
                            rawString = if (next.length > 1024) next.take(1024) else next
                            errorMessage = null
                            gradePreview = null
                        },
                        label = { Text("${variant.cellCount}-char puzzle or ASCENT challenge") },
                        placeholder = {
                            Text(
                                text = if (variant == SudokuVariant.MINI_6X6) "003010560320..." else "530070000600195000098...",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (detectedChallenge != null) {
                        val t = detectedChallenge.target
                        Text(
                            text = "Challenge detected • ${detectedChallenge.variant.shortName} • Target ${formatTime(t.targetSeconds)} (${t.targetMistakes} mistakes)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Length: ${rawString.count { !it.isWhitespace() }} / ${variant.cellCount} characters",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val n = variant.gridSize
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clues entered: ${editorBoard.count { it != 0 }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { editorBoard = IntArray(variant.cellCount); errorMessage = null }) {
                            Text("Clear Grid")
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).border(1.5.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        for (r in 0 until n) {
                            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                for (c in 0 until n) {
                                    val idx = r * n + c
                                    val v = editorBoard[idx]
                                    val boxTint = ((r / variant.boxRows) + (c / variant.boxCols)) % 2 == 0
                                    val bg = when {
                                        selectedCell == idx -> MaterialTheme.colorScheme.primaryContainer
                                        boxTint -> MaterialTheme.colorScheme.surface
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .background(bg)
                                            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                            .clickable { selectedCell = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (v != 0) {
                                            Text(v.toString(), fontSize = if (n == 6) 15.sp else 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val keyRows = if (n == 6) {
                        listOf(listOf(1, 2, 3, 4), listOf(5, 6, 0))
                    } else {
                        listOf(listOf(1, 2, 3, 4, 5), listOf(6, 7, 8, 9, 0))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        keyRows.forEach { rowKeys ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowKeys.forEach { k ->
                                    if (k == 0) {
                                        MiniKeyButton(
                                            label = "×",
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                            border = null,
                                            modifier = Modifier.weight(if (n == 6) 2f else 1f),
                                            onClick = { setCellDigit(0) }
                                        )
                                    } else {
                                        MiniKeyButton(
                                            label = k.toString(),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                            modifier = Modifier.weight(1f),
                                            onClick = { setCellDigit(k) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isValidating) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp))
                        Text("Verifying unique solution…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                gradePreview?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }

                errorMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = !isValidating, onClick = { validateAndRun(startImmediately = false) }) {
                    Text("Grade")
                }
                Button(enabled = !isValidating, onClick = { validateAndRun(startImmediately = true) }) {
                    Text("Verify & Play")
                }
            }
        },
        dismissButton = { OutlinedButton(enabled = !isValidating, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MiniKeyButton(
    label: String,
    color: Color,
    border: BorderStroke?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color,
        border = border,
        modifier = modifier.height(44.dp).clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}
