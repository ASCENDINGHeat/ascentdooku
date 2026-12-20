package com.ascentdooku.sudoku.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.data.preferences.BoardFontScale
import com.ascentdooku.sudoku.domain.engine.BoardGeometry
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.theme.LocalBoardColors

/**
 * 5 editorial highlight swatch colors (1-indexed: 1..5).
 */
val CellHighlightPalette: List<Color> = listOf(
    Color(0xFFFDE68A), // 1: Warm Amber
    Color(0xFFBBF7D0), // 2: Soft Sage
    Color(0xFFBAE6FD), // 3: Sky Blue
    Color(0xFFFECDD3), // 4: Soft Rose
    Color(0xFFDDD6FE)  // 5: Lavender
)

@Composable
fun SudokuBoard(
    variant: SudokuVariant,
    givens: IntArray,
    board: IntArray,
    notes: Map<Int, Set<Int>>,
    cages: List<KillerCage>,
    selectedCell: Int?,
    selectedCells: Set<Int> = emptySet(),
    cellColors: Map<Int, Int> = emptyMap(),
    pulsingCells: Set<Int> = emptySet(),
    highlightedDigit: Int?,
    conflicts: Set<Int>,
    coachHint: CoachHint?,
    showPeerHighlight: Boolean,
    showSameDigitHighlight: Boolean,
    candidateDigitFilter: Boolean = true,
    showLiveConflicts: Boolean,
    showKillerRemaining: Boolean,
    fontScale: BoardFontScale = BoardFontScale.STANDARD,
    onCellClick: (Int) -> Unit,
    onDragSelectStart: ((Int) -> Unit)? = null,
    onDragSelectExtend: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalBoardColors.current
    val n = variant.gridSize

    val peers = remember(selectedCell, variant, cages) {
        if (selectedCell != null && showPeerHighlight) {
            BoardGeometry.peersOf(selectedCell, variant, cages)
        } else {
            emptySet()
        }
    }

    val cageByCell = remember(cages, n) {
        val map = HashMap<Int, KillerCage>(n * n)
        for (cage in cages) {
            for (c in cage.cells) map[c] = cage
        }
        map
    }

    val anchorLabels = remember(cages, board.contentHashCode(), showKillerRemaining) {
        val map = HashMap<Int, String>()
        for (cage in cages) {
            val anchor = cage.anchorCell
            val placedSum = cage.cells.sumOf { board.getOrElse(it) { 0 } }
            val hasPlaced = cage.cells.any { board.getOrElse(it) { 0 } != 0 }
            val rem = cage.sum - placedSum
            map[anchor] = if (showKillerRemaining && hasPlaced && rem > 0) {
                "${cage.sum}($rem)"
            } else {
                "${cage.sum}"
            }
        }
        map
    }

    val pulseTint = Color(0xFF34D399).copy(alpha = 0.35f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.boardSurface)
            .pointerInput(n, onCellClick) {
                detectTapGestures { offset ->
                    val cellW = size.width.toFloat() / n
                    val cellH = size.height.toFloat() / n
                    val c = (offset.x / cellW).toInt().coerceIn(0, n - 1)
                    val r = (offset.y / cellH).toInt().coerceIn(0, n - 1)
                    onCellClick(r * n + c)
                }
            }
            .pointerInput(n, onDragSelectStart, onDragSelectExtend) {
                if (onDragSelectStart != null && onDragSelectExtend != null) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val cellW = size.width.toFloat() / n
                            val cellH = size.height.toFloat() / n
                            val c = (offset.x / cellW).toInt().coerceIn(0, n - 1)
                            val r = (offset.y / cellH).toInt().coerceIn(0, n - 1)
                            onDragSelectStart(r * n + c)
                        },
                        onDrag = { change, _ ->
                            val pos = change.position
                            val cellW = size.width.toFloat() / n
                            val cellH = size.height.toFloat() / n
                            val c = (pos.x / cellW).toInt().coerceIn(0, n - 1)
                            val r = (pos.y / cellH).toInt().coerceIn(0, n - 1)
                            onDragSelectExtend(r * n + c)
                        }
                    )
                }
            }
    ) {
        val digitFontSize = ((if (n == 6) 24f else 20f) * fontScale.multiplier).sp
        val noteFontSize = ((if (n == 6) 10f else 8f) * fontScale.multiplier).sp

        // 1. Cell Grid Layer
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until n) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for (c in 0 until n) {
                        val idx = r * n + c
                        val value = board.getOrElse(idx) { 0 }
                        val isGiven = givens.getOrElse(idx) { 0 } != 0
                        val isSelected = selectedCell == idx || idx in selectedCells
                        val isConflict = showLiveConflicts && idx in conflicts
                        val isSameDigit = showSameDigitHighlight && highlightedDigit != null && value == highlightedDigit && value != 0
                        val isPeer = showPeerHighlight && selectedCells.size <= 1 && idx in peers
                        val isDiagonal = BoardGeometry.isOnAnyDiagonal(idx, variant)
                        val isCoachPrimary = coachHint != null && idx in coachHint.primaryCells
                        val isCoachSecondary = coachHint != null && idx in coachHint.secondaryCells
                        val isPulsing = idx in pulsingCells
                        val userColorIdx = cellColors[idx] ?: 0
                        val userColor = if (userColorIdx in 1..CellHighlightPalette.size) {
                            CellHighlightPalette[userColorIdx - 1].copy(alpha = 0.42f)
                        } else null

                        val cellNotes = notes[idx]
                        val hasFilteredCandidate = candidateDigitFilter &&
                            value == 0 &&
                            highlightedDigit != null &&
                            cellNotes != null &&
                            highlightedDigit in cellNotes

                        val targetBg = when {
                            isPulsing -> pulseTint
                            isCoachPrimary -> colors.coachPrimaryBg
                            isSelected -> colors.selectedCell
                            isConflict -> colors.conflictBg
                            isCoachSecondary -> colors.coachSecondaryBg
                            userColor != null -> userColor
                            isSameDigit -> colors.sameDigitCell
                            hasFilteredCandidate -> colors.sameDigitCell.copy(alpha = 0.55f)
                            isPeer -> colors.peerCell
                            isDiagonal -> colors.diagonalTint
                            else -> colors.boardSurface
                        }

                        val animatedBg by animateColorAsState(
                            targetValue = targetBg,
                            animationSpec = tween(durationMillis = if (isPulsing) 220 else 140),
                            label = "cell_bg_$idx"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(animatedBg),
                            contentAlignment = Alignment.Center
                        ) {
                            // Killer Cage Sum Label
                            val cageLabel = anchorLabels[idx]
                            if (cageLabel != null) {
                                Text(
                                    text = cageLabel,
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.cageLabel,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 3.dp, top = 2.dp)
                                )
                            }

                            if (value != 0) {
                                Text(
                                    text = value.toString(),
                                    fontSize = digitFontSize,
                                    fontWeight = if (isGiven) FontWeight.Bold else FontWeight.SemiBold,
                                    color = when {
                                        isConflict && !isGiven -> colors.conflictText
                                        isGiven -> colors.givenText
                                        else -> colors.userText
                                    },
                                    textAlign = TextAlign.Center
                                )
                            } else if (!cellNotes.isNullOrEmpty()) {
                                NotesSubGrid(
                                    gridSize = n,
                                    notes = cellNotes,
                                    highlightedDigit = if (candidateDigitFilter) highlightedDigit else null,
                                    noteFontSize = noteFontSize
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Grid Lines, Killer Cages, Multi-Selection Rings, and Coach Highlight Overlay Layer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / n
            val cellH = size.height / n
            val thinStroke = 1.dp.toPx()
            val thickStroke = 2.4.dp.toPx()

            // Killer dashed cage borders
            if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
                val inset = 3.5.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                val cageStroke = 1.1.dp.toPx()

                for (r in 0 until n) {
                    for (c in 0 until n) {
                        val idx = r * n + c
                        val cage = cageByCell[idx] ?: continue
                        val left = c * cellW
                        val top = r * cellH
                        val right = left + cellW
                        val bottom = top + cellH

                        val sameTop = r > 0 && cageByCell[(r - 1) * n + c]?.id == cage.id
                        val sameBottom = r < n - 1 && cageByCell[(r + 1) * n + c]?.id == cage.id
                        val sameLeft = c > 0 && cageByCell[r * n + (c - 1)]?.id == cage.id
                        val sameRight = c < n - 1 && cageByCell[r * n + (c + 1)]?.id == cage.id

                        if (!sameTop) {
                            drawLine(
                                color = colors.cageBorder,
                                start = Offset(if (sameLeft) left else left + inset, top + inset),
                                end = Offset(if (sameRight) right else right - inset, top + inset),
                                strokeWidth = cageStroke,
                                pathEffect = dash
                            )
                        }
                        if (!sameBottom) {
                            drawLine(
                                color = colors.cageBorder,
                                start = Offset(if (sameLeft) left else left + inset, bottom - inset),
                                end = Offset(if (sameRight) right else right - inset, bottom - inset),
                                strokeWidth = cageStroke,
                                pathEffect = dash
                            )
                        }
                        if (!sameLeft) {
                            drawLine(
                                color = colors.cageBorder,
                                start = Offset(left + inset, if (sameTop) top else top + inset),
                                end = Offset(left + inset, if (sameBottom) bottom else bottom - inset),
                                strokeWidth = cageStroke,
                                pathEffect = dash
                            )
                        }
                        if (!sameRight) {
                            drawLine(
                                color = colors.cageBorder,
                                start = Offset(right - inset, if (sameTop) top else top + inset),
                                end = Offset(right - inset, if (sameBottom) bottom else bottom - inset),
                                strokeWidth = cageStroke,
                                pathEffect = dash
                            )
                        }
                    }
                }
            }

            // Thin & thick inner grid lines
            for (i in 1 until n) {
                val x = i * cellW
                val y = i * cellH
                val isThickCol = i % variant.boxCols == 0
                val isThickRow = i % variant.boxRows == 0

                drawLine(
                    color = if (isThickCol) colors.gridLineThick else colors.gridLineThin,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isThickCol) thickStroke else thinStroke
                )
                drawLine(
                    color = if (isThickRow) colors.gridLineThick else colors.gridLineThin,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isThickRow) thickStroke else thinStroke
                )
            }

            // Outer frame
            drawRect(
                color = colors.gridLineThick,
                style = Stroke(width = thickStroke * 1.2f)
            )

            // Multi-selection border highlight when >1 cell selected
            if (selectedCells.size > 1) {
                val multiStroke = 2.dp.toPx()
                for (cell in selectedCells) {
                    val r = cell / n
                    val c = cell % n
                    drawRect(
                        color = colors.userText.copy(alpha = 0.7f),
                        topLeft = Offset(c * cellW + 1.5f, r * cellH + 1.5f),
                        size = Size(cellW - 3f, cellH - 3f),
                        style = Stroke(width = multiStroke)
                    )
                }
            }

            // Coach primary cell rings
            if (coachHint != null) {
                val coachStroke = 2.5.dp.toPx()
                for (cell in coachHint.primaryCells) {
                    val r = cell / n
                    val c = cell % n
                    drawRect(
                        color = colors.coachPrimaryBorder,
                        topLeft = Offset(c * cellW + 1.5f, r * cellH + 1.5f),
                        size = Size(cellW - 3f, cellH - 3f),
                        style = Stroke(width = coachStroke)
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesSubGrid(
    gridSize: Int,
    notes: Set<Int>,
    highlightedDigit: Int?,
    noteFontSize: androidx.compose.ui.unit.TextUnit
) {
    val colors = LocalBoardColors.current
    val rows = if (gridSize == 6) 2 else 3
    val cols = 3
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
    ) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                for (c in 0 until cols) {
                    val d = r * cols + c + 1
                    val present = d in notes
                    val isHighlighted = present && d == highlightedDigit
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .then(
                                if (isHighlighted) {
                                    Modifier
                                        .clip(CircleShape)
                                        .background(colors.userText.copy(alpha = 0.18f))
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (present) {
                            Text(
                                text = d.toString(),
                                fontSize = noteFontSize,
                                lineHeight = noteFontSize,
                                fontWeight = if (isHighlighted) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (isHighlighted) colors.userText else colors.noteText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
