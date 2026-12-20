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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onPlayCustomPuzzle: (SudokuPuzzle) -> Unit
) {
    val scope = rememberCoroutineScope()
    val supportedVariants = remember {
        listOf(SudokuVariant.CLASSIC_9X9, SudokuVariant.DIAGONAL_9X9, SudokuVariant.MINI_6X6)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Paste String, 1 = Grid Editor
    var variant by remember { mutableStateOf(SudokuVariant.CLASSIC_9X9) }
    var rawString by remember { mutableStateOf("") }
    var editorBoard by remember(variant) { mutableStateOf(IntArray(variant.cellCount)) }
    var selectedCell by remember(variant) { mutableStateOf<Int?>(0) }
    var isValidating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun validateAndStart() {
        errorMessage = null
        val givens = if (selectedTab == 0) {
            QoLHelpers.parseBoardString(rawString, variant) ?: run {
                errorMessage = "Enter exactly ${variant.cellCount} characters using 1–${variant.gridSize} and 0 or '.' for blanks."
                return
            }
        } else {
            editorBoard.copyOf()
        }

        isValidating = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                QoLHelpers.validateCustomPuzzle(givens, variant)
            }
            isValidating = false
            when (result) {
                is CustomPuzzleValidation.Valid -> onPlayCustomPuzzle(result.puzzle)
                is CustomPuzzleValidation.Invalid -> errorMessage = result.reason
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isValidating) onDismiss() },
        title = { Text("Import or Create Puzzle", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Variant selector
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    supportedVariants.forEach { v ->
                        FilterChip(
                            selected = variant == v,
                            onClick = {
                                variant = v
                                errorMessage = null
                            },
                            label = { Text(v.shortName, fontSize = 12.sp) }
                        )
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; errorMessage = null },
                        text = { Text("Paste String") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; errorMessage = null },
                        text = { Text("Tap Grid") }
                    )
                }

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = rawString,
                        onValueChange = {
                            rawString = it
                            errorMessage = null
                        },
                        label = { Text("${variant.cellCount}-char puzzle (0 or . for empty)") },
                        placeholder = {
                            Text(
                                text = if (variant == SudokuVariant.MINI_6X6) {
                                    "003010560320..."
                                } else {
                                    "530070000600195000098..."
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val parsedLen = rawString.count { !it.isWhitespace() }
                    Text(
                        text = "Length: $parsedLen / ${variant.cellCount} characters",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val n = variant.gridSize
                    val clueCount = editorBoard.count { it != 0 }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clues entered: $clueCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            editorBoard = IntArray(variant.cellCount)
                            errorMessage = null
                        }) {
                            Text("Clear Grid")
                        }
                    }

                    // Compact interactive grid
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        for (r in 0 until n) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                for (c in 0 until n) {
                                    val idx = r * n + c
                                    val isSel = selectedCell == idx
                                    val v = editorBoard[idx]
                                    val boxTint = ((r / variant.boxRows) + (c / variant.boxCols)) % 2 == 0
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .background(
                                                when {
                                                    isSel -> MaterialTheme.colorScheme.primaryContainer
                                                    boxTint -> MaterialTheme.colorScheme.surface
                                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                }
                                            )
                                            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                            .clickable { selectedCell = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (v != 0) {
                                            Text(
                                                text = v.toString(),
                                                fontSize = if (n == 6) 15.sp else 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Mini digit pad for editor
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (d in 1..n) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clickable {
                                        val cell = selectedCell ?: return@clickable
                                        val next = editorBoard.copyOf()
                                        next[cell] = if (next[cell] == d) 0 else d
                                        editorBoard = next
                                        errorMessage = null
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(d.toString(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clickable {
                                    val cell = selectedCell ?: return@clickable
                                    val next = editorBoard.copyOf()
                                    next[cell] = 0
                                    editorBoard = next
                                    errorMessage = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("×", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }

                if (isValidating) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp))
                        Text("Verifying unique solution…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isValidating,
                onClick = { validateAndStart() }
            ) {
                Text("Verify & Play")
            }
        },
        dismissButton = {
            OutlinedButton(
                enabled = !isValidating,
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    )
}
