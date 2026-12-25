package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.CoachTechnique
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant

object LogicalCoachEngine {

    fun findNextHint(
        board: IntArray,
        solution: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList(),
        userNotes: Map<Int, Set<Int>> = emptyMap()
    ): CoachHint? {
        val n = variant.gridSize

        for (i in board.indices) {
            if (board[i] != 0 && board[i] != solution[i]) {
                val cellLabel = BoardGeometry.formatCellLabel(i, n)
                return CoachHint(
                    technique = CoachTechnique.FIX_MISTAKE,
                    step1Nudge = "Check $cellLabel — there's a misplaced digit on the board.",
                    step2Explanation = "The digit ${board[i]} in $cellLabel doesn't match the unique solution. Clear it (or replace it with ${solution[i]}) before continuing.",
                    primaryCells = setOf(i),
                    targetDigit = solution[i],
                    placementCell = i
                )
            }
        }

        if (board.none { it == 0 }) return null

        val computed = BoardGeometry.computeAllCandidates(board, variant, cages)
        val candidates = HashMap<Int, Set<Int>>(computed.size)
        for ((cell, calcSet) in computed) {
            val uNotes = userNotes[cell]
            candidates[cell] = if (!uNotes.isNullOrEmpty() && solution[cell] in uNotes) {
                calcSet.intersect(uNotes).ifEmpty { calcSet }
            } else calcSet
        }

        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            findKillerCageSingle(board, cages, n)?.let { return it }
        }
        findNakedSingle(candidates, n)?.let { return it }
        findHiddenSingle(candidates, variant)?.let { return it }
        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            findKillerCageCombination(board, candidates, cages)?.let { return it }
        }
        findPointingPair(candidates, variant)?.let { return it }
        findBoxLineReduction(candidates, variant)?.let { return it }
        findNakedPair(candidates, variant, cages)?.let { return it }
        findHiddenPair(candidates, variant)?.let { return it }
        if (n == 9) {
            findXWing(candidates, n)?.let { return it }
            findXYWing(candidates, variant, cages)?.let { return it }
        }

        val bestCell = candidates.entries.minByOrNull { it.value.size }?.key ?: return null
        val digit = solution[bestCell]
        val label = BoardGeometry.formatCellLabel(bestCell, n)
        return CoachHint(
            technique = CoachTechnique.GUIDED_REVEAL,
            step1Nudge = "Focus on $label — it is one of the most constrained cells on the board.",
            step2Explanation = "This position requires a deeper forcing chain. Placing $digit in $label unlocks the next wave of logical deductions.",
            primaryCells = setOf(bestCell),
            targetDigit = digit,
            placementCell = bestCell
        )
    }

    private fun findKillerCageSingle(board: IntArray, cages: List<KillerCage>, n: Int): CoachHint? {
        for (cage in cages) {
            val empties = cage.cells.filter { board[it] == 0 }
            if (empties.size != 1) continue
            val target = empties[0]
            val currentSum = cage.cells.filter { it != target }.sumOf { board[it] }
            val digit = cage.sum - currentSum
            if (digit !in 1..n) continue
            val label = BoardGeometry.formatCellLabel(target, n)
            return CoachHint(
                technique = CoachTechnique.KILLER_CAGE_SINGLE,
                step1Nudge = "Look at the cage with target sum ${cage.sum} — only one cell is left empty.",
                step2Explanation = "The filled cells in this cage sum to $currentSum. To reach ${cage.sum}, $label must be $digit.",
                primaryCells = setOf(target),
                secondaryCells = cage.cells.toSet() - target,
                targetDigit = digit,
                placementCell = target
            )
        }
        return null
    }

    private fun findNakedSingle(candidates: Map<Int, Set<Int>>, n: Int): CoachHint? {
        val (cell, cands) = candidates.entries.firstOrNull { it.value.size == 1 } ?: return null
        val digit = cands.first()
        val label = BoardGeometry.formatCellLabel(cell, n)
        return CoachHint(
            technique = CoachTechnique.NAKED_SINGLE,
            step1Nudge = "Inspect $label — every digit except one is already blocked by its peers.",
            step2Explanation = "$label is a Naked Single: all other digits appear in its row, column, box, or variant constraints, leaving only $digit.",
            primaryCells = setOf(cell),
            targetDigit = digit,
            placementCell = cell
        )
    }

    private fun findHiddenSingle(candidates: Map<Int, Set<Int>>, variant: SudokuVariant): CoachHint? {
        val n = variant.gridSize
        for (unit in BoardGeometry.allUnits(variant)) {
            for (d in 1..n) {
                val spots = unit.cells.filter { candidates[it]?.contains(d) == true }
                if (spots.size != 1) continue
                val target = spots[0]
                val label = BoardGeometry.formatCellLabel(target, n)
                return CoachHint(
                    technique = CoachTechnique.HIDDEN_SINGLE,
                    step1Nudge = "Look across ${unit.name} for where digit $d can still go.",
                    step2Explanation = "In ${unit.name}, $label is the only cell that can hold $d (a Hidden Single).",
                    primaryCells = setOf(target),
                    secondaryCells = unit.cells.toSet() - target,
                    targetDigit = d,
                    placementCell = target
                )
            }
        }
        return null
    }

    private fun findKillerCageCombination(
        board: IntArray,
        candidates: Map<Int, Set<Int>>,
        cages: List<KillerCage>
    ): CoachHint? {
        for (cage in cages) {
            val empties = cage.cells.filter { board[it] == 0 }
            if (empties.size < 2) continue
            val placedDigits = cage.cells.mapNotNull { board[it].takeIf { d -> d != 0 } }.toSet()
            val combos = QoLHelpers.killerCageCombinations(cage.sum, cage.cells.size, mustInclude = placedDigits)
            if (combos.isEmpty()) continue
            val allowedInEmpty = combos.flatten().toSet() - placedDigits
            val elims = empties.mapNotNull { cell ->
                (candidates[cell].orEmpty() - allowedInEmpty).takeIf { it.isNotEmpty() }?.let { cell to it }
            }.toMap(LinkedHashMap())
            if (elims.isEmpty()) continue
            return CoachHint(
                technique = CoachTechnique.KILLER_CAGE_COMBINATION,
                step1Nudge = "Check valid digit combinations for the cage with sum ${cage.sum}.",
                step2Explanation = "Valid combinations for sum ${cage.sum} allow only ${allowedInEmpty.sorted().joinToString(", ")} in its empty cells, eliminating other candidates.",
                primaryCells = empties.toSet(),
                secondaryCells = elims.keys,
                eliminations = elims
            )
        }
        return null
    }

    private fun findPointingPair(candidates: Map<Int, Set<Int>>, variant: SudokuVariant): CoachHint? {
        val n = variant.gridSize
        for (box in 0 until n) {
            val boxCells = BoardGeometry.boxCells(box, variant)
            val boxSet = boxCells.toSet()
            for (d in 1..n) {
                val spots = boxCells.filter { candidates[it]?.contains(d) == true }
                if (spots.size !in 2..variant.boxCols) continue
                for (isRow in listOf(true, false)) {
                    val lines = spots.map { if (isRow) BoardGeometry.rowOf(it, n) else BoardGeometry.colOf(it, n) }.toSet()
                    if (lines.size != 1) continue
                    val lineIdx = lines.first()
                    val lineCells = if (isRow) BoardGeometry.rowCells(lineIdx, n) else BoardGeometry.colCells(lineIdx, n)
                    val elims = lineCells.filter { it !in boxSet && candidates[it]?.contains(d) == true }
                    if (elims.isEmpty()) continue
                    val axis = if (isRow) "row" else "column"
                    val axisCap = if (isRow) "Row" else "Column"
                    return CoachHint(
                        technique = CoachTechnique.POINTING_PAIR,
                        step1Nudge = "Look at digit $d inside Box ${box + 1} — its candidates are locked onto a single $axis.",
                        step2Explanation = "In Box ${box + 1}, digit $d can only appear in $axisCap ${lineIdx + 1}. Eliminate $d from the rest of $axisCap ${lineIdx + 1}.",
                        primaryCells = spots.toSet(),
                        secondaryCells = elims.toSet(),
                        targetDigit = d,
                        eliminations = elims.associateWith { setOf(d) }
                    )
                }
            }
        }
        return null
    }

    private fun findBoxLineReduction(candidates: Map<Int, Set<Int>>, variant: SudokuVariant): CoachHint? {
        val n = variant.gridSize
        for (isRow in listOf(true, false)) {
            val maxSpots = if (isRow) variant.boxCols else variant.boxRows
            val axisCap = if (isRow) "Row" else "Column"
            for (lineIdx in 0 until n) {
                val lineCells = if (isRow) BoardGeometry.rowCells(lineIdx, n) else BoardGeometry.colCells(lineIdx, n)
                val lineSet = lineCells.toSet()
                for (d in 1..n) {
                    val spots = lineCells.filter { candidates[it]?.contains(d) == true }
                    if (spots.size !in 2..maxSpots) continue
                    val boxes = spots.map {
                        BoardGeometry.boxOf(BoardGeometry.rowOf(it, n), BoardGeometry.colOf(it, n), variant)
                    }.toSet()
                    if (boxes.size != 1) continue
                    val b = boxes.first()
                    val elims = BoardGeometry.boxCells(b, variant).filter { it !in lineSet && candidates[it]?.contains(d) == true }
                    if (elims.isEmpty()) continue
                    return CoachHint(
                        technique = CoachTechnique.BOX_LINE_REDUCTION,
                        step1Nudge = "Check $axisCap ${lineIdx + 1} for digit $d — all of its spots fall inside Box ${b + 1}.",
                        step2Explanation = "Because $axisCap ${lineIdx + 1} must place $d inside Box ${b + 1}, remove $d from all other cells in Box ${b + 1}.",
                        primaryCells = spots.toSet(),
                        secondaryCells = elims.toSet(),
                        targetDigit = d,
                        eliminations = elims.associateWith { setOf(d) }
                    )
                }
            }
        }
        return null
    }

    private fun findNakedPair(candidates: Map<Int, Set<Int>>, variant: SudokuVariant, cages: List<KillerCage>): CoachHint? {
        val n = variant.gridSize
        for (unit in BoardGeometry.allUnits(variant, cages, includeCages = true)) {
            val pairCells = unit.cells.filter { candidates[it]?.size == 2 }
            for (i in pairCells.indices) {
                for (j in i + 1 until pairCells.size) {
                    val c1 = pairCells[i]
                    val c2 = pairCells[j]
                    val pair = candidates[c1] ?: continue
                    if (pair != candidates[c2]) continue
                    val elims = unit.cells
                        .filter { it != c1 && it != c2 }
                        .mapNotNull { cell -> candidates[cell]?.intersect(pair)?.takeIf { it.isNotEmpty() }?.let { cell to it } }
                        .toMap(LinkedHashMap())
                    if (elims.isEmpty()) continue
                    val pairText = pair.sorted().joinToString(" & ")
                    val l1 = BoardGeometry.formatCellLabel(c1, n)
                    val l2 = BoardGeometry.formatCellLabel(c2, n)
                    return CoachHint(
                        technique = CoachTechnique.NAKED_PAIR,
                        step1Nudge = "Two cells in ${unit.name} share the exact same two candidates.",
                        step2Explanation = "$l1 and $l2 form a Naked Pair {$pairText} in ${unit.name}. Eliminate $pairText from the other cells in ${unit.name}.",
                        primaryCells = setOf(c1, c2),
                        secondaryCells = elims.keys,
                        eliminations = elims
                    )
                }
            }
        }
        return null
    }

    private fun findHiddenPair(candidates: Map<Int, Set<Int>>, variant: SudokuVariant): CoachHint? {
        val n = variant.gridSize
        for (unit in BoardGeometry.allUnits(variant)) {
            val digitSpots = (1..n).associateWith { d -> unit.cells.filter { candidates[it]?.contains(d) == true } }
                .filterValues { it.size == 2 }
            val digits = digitSpots.keys.toList()
            for (i in digits.indices) {
                for (j in i + 1 until digits.size) {
                    val d1 = digits[i]
                    val d2 = digits[j]
                    val spots = digitSpots[d1] ?: continue
                    if (spots != digitSpots[d2]) continue
                    val pair = setOf(d1, d2)
                    val elims = spots.mapNotNull { cell ->
                        (candidates[cell].orEmpty() - pair).takeIf { it.isNotEmpty() }?.let { cell to it }
                    }.toMap(LinkedHashMap())
                    if (elims.isEmpty()) continue
                    val l1 = BoardGeometry.formatCellLabel(spots[0], n)
                    val l2 = BoardGeometry.formatCellLabel(spots[1], n)
                    return CoachHint(
                        technique = CoachTechnique.HIDDEN_PAIR,
                        step1Nudge = "In ${unit.name}, digits $d1 and $d2 only appear in two cells.",
                        step2Explanation = "$l1 and $l2 form a Hidden Pair for {$d1, $d2} in ${unit.name}. All other candidates in those two cells can be eliminated.",
                        primaryCells = spots.toSet(),
                        secondaryCells = elims.keys,
                        eliminations = elims
                    )
                }
            }
        }
        return null
    }

    private fun findXWing(candidates: Map<Int, Set<Int>>, n: Int): CoachHint? {
        for (d in 1..n) {
            val rowPairs = (0 until n).mapNotNull { r ->
                val cols = (0 until n).filter { c -> candidates[r * n + c]?.contains(d) == true }
                if (cols.size == 2) r to cols else null
            }
            for (i in rowPairs.indices) {
                for (j in i + 1 until rowPairs.size) {
                    val (r1, cols1) = rowPairs[i]
                    val (r2, cols2) = rowPairs[j]
                    if (cols1 != cols2) continue
                    val (c1, c2) = cols1
                    val corners = setOf(r1 * n + c1, r1 * n + c2, r2 * n + c1, r2 * n + c2)
                    val elims = LinkedHashMap<Int, Set<Int>>()
                    for (r in 0 until n) {
                        if (r == r1 || r == r2) continue
                        for (c in cols1) {
                            val cell = r * n + c
                            if (candidates[cell]?.contains(d) == true) elims[cell] = setOf(d)
                        }
                    }
                    if (elims.isEmpty()) continue
                    return CoachHint(
                        technique = CoachTechnique.X_WING,
                        step1Nudge = "Look for an X-Wing rectangle on digit $d across Rows ${r1 + 1} and ${r2 + 1}.",
                        step2Explanation = "Digit $d is restricted to Columns ${c1 + 1} and ${c2 + 1} in both Row ${r1 + 1} and Row ${r2 + 1}. Eliminate $d from all other cells in Columns ${c1 + 1} and ${c2 + 1}.",
                        primaryCells = corners,
                        secondaryCells = elims.keys,
                        targetDigit = d,
                        eliminations = elims
                    )
                }
            }
        }
        return null
    }

    private fun findXYWing(candidates: Map<Int, Set<Int>>, variant: SudokuVariant, cages: List<KillerCage>): CoachHint? {
        val n = variant.gridSize
        val bivalue = candidates.filterValues { it.size == 2 }.keys.toList()
        for (pivot in bivalue) {
            val (x, y) = candidates[pivot]?.toList() ?: continue
            val pivotPeers = BoardGeometry.peersOf(pivot, variant, cages)
            val peerBivalues = bivalue.filter { it in pivotPeers }

            for (i in peerBivalues.indices) {
                val p1 = peerBivalues[i]
                val c1 = candidates[p1] ?: continue
                if (x !in c1 || y in c1) continue
                val z = c1.first { it != x }

                for (j in peerBivalues.indices) {
                    if (i == j) continue
                    val p2 = peerBivalues[j]
                    if (candidates[p2] != setOf(y, z)) continue
                    val commonPeers = BoardGeometry.peersOf(p1, variant, cages)
                        .intersect(BoardGeometry.peersOf(p2, variant, cages)) - pivot
                    val elims = commonPeers.filter { candidates[it]?.contains(z) == true }.associateWith { setOf(z) }
                    if (elims.isEmpty()) continue
                    val pl = BoardGeometry.formatCellLabel(pivot, n)
                    val l1 = BoardGeometry.formatCellLabel(p1, n)
                    val l2 = BoardGeometry.formatCellLabel(p2, n)
                    return CoachHint(
                        technique = CoachTechnique.XY_WING,
                        step1Nudge = "Spot an XY-Wing with pivot $pl and pincers $l1 & $l2.",
                        step2Explanation = "Pivot $pl {$x,$y} connects to pincers $l1 {$x,$z} and $l2 {$y,$z}. Either pincer must contain $z, so eliminate $z from cells seeing both $l1 and $l2.",
                        primaryCells = setOf(pivot, p1, p2),
                        secondaryCells = elims.keys,
                        targetDigit = z,
                        eliminations = elims
                    )
                }
            }
        }
        return null
    }
}
