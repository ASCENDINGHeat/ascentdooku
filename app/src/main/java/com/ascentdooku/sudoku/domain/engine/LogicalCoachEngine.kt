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

        // 0. Check if any user-placed digit contradicts the solution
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

        // Build effective candidates (use computed candidates, intersecting with valid user notes if any)
        val computed = BoardGeometry.computeAllCandidates(board, variant, cages)
        val candidates = HashMap<Int, Set<Int>>(computed.size)
        for ((cell, calcSet) in computed) {
            val uNotes = userNotes[cell]
            candidates[cell] = if (!uNotes.isNullOrEmpty() && solution[cell] in uNotes) {
                calcSet.intersect(uNotes).ifEmpty { calcSet }
            } else {
                calcSet
            }
        }

        // 1. Killer Cage Single (last empty cell in a cage)
        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            findKillerCageSingle(board, cages, n)?.let { return it }
        }

        // 2. Naked Single
        findNakedSingle(candidates, n)?.let { return it }

        // 3. Hidden Single
        findHiddenSingle(candidates, variant, cages)?.let { return it }

        // 4. Pointing Pair / Triple (Box -> Line)
        findPointingPair(candidates, variant)?.let { return it }

        // 5. Box-Line Reduction (Line -> Box)
        findBoxLineReduction(candidates, variant)?.let { return it }

        // 6. Naked Pair
        findNakedPair(candidates, variant, cages)?.let { return it }

        // 7. Hidden Pair
        findHiddenPair(candidates, variant, cages)?.let { return it }

        // 8. X-Wing (9x9)
        if (n == 9) {
            findXWing(candidates, n)?.let { return it }
            findXYWing(candidates, variant, cages)?.let { return it }
        }

        // 9. Guided fallback: pick the empty cell with fewest candidates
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

    private fun findKillerCageSingle(
        board: IntArray,
        cages: List<KillerCage>,
        n: Int
    ): CoachHint? {
        for (cage in cages) {
            val empties = cage.cells.filter { board[it] == 0 }
            if (empties.size == 1) {
                val target = empties[0]
                val currentSum = cage.cells.filter { it != target }.sumOf { board[it] }
                val digit = cage.sum - currentSum
                if (digit in 1..n) {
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
            }
        }
        return null
    }

    private fun findNakedSingle(candidates: Map<Int, Set<Int>>, n: Int): CoachHint? {
        val entry = candidates.entries.firstOrNull { it.value.size == 1 } ?: return null
        val cell = entry.key
        val digit = entry.value.first()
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

    private fun findHiddenSingle(
        candidates: Map<Int, Set<Int>>,
        variant: SudokuVariant,
        cages: List<KillerCage>
    ): CoachHint? {
        val n = variant.gridSize
        val units = BoardGeometry.allUnits(variant, cages)
        for (unit in units) {
            for (d in 1..n) {
                val spots = unit.cells.filter { cell -> candidates[cell]?.contains(d) == true }
                if (spots.size == 1) {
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
        }
        return null
    }

    private fun findPointingPair(
        candidates: Map<Int, Set<Int>>,
        variant: SudokuVariant
    ): CoachHint? {
        val n = variant.gridSize
        for (box in 0 until n) {
            val boxCells = BoardGeometry.boxCells(box, variant)
            val boxSet = boxCells.toSet()
            for (d in 1..n) {
                val spots = boxCells.filter { candidates[it]?.contains(d) == true }
                if (spots.size in 2..variant.boxCols) {
                    val rows = spots.map { BoardGeometry.rowOf(it, n) }.toSet()
                    if (rows.size == 1) {
                        val r = rows.first()
                        val elims = BoardGeometry.rowCells(r, n)
                            .filter { it !in boxSet && candidates[it]?.contains(d) == true }
                        if (elims.isNotEmpty()) {
                            return CoachHint(
                                technique = CoachTechnique.POINTING_PAIR,
                                step1Nudge = "Look at digit $d inside Box ${box + 1} — its candidates are locked onto a single row.",
                                step2Explanation = "In Box ${box + 1}, digit $d can only appear in Row ${r + 1}. Therefore, $d can be eliminated from all other cells in Row ${r + 1}.",
                                primaryCells = spots.toSet(),
                                secondaryCells = elims.toSet(),
                                targetDigit = d,
                                eliminations = elims.associateWith { setOf(d) }
                            )
                        }
                    }
                    val cols = spots.map { BoardGeometry.colOf(it, n) }.toSet()
                    if (cols.size == 1) {
                        val c = cols.first()
                        val elims = BoardGeometry.colCells(c, n)
                            .filter { it !in boxSet && candidates[it]?.contains(d) == true }
                        if (elims.isNotEmpty()) {
                            return CoachHint(
                                technique = CoachTechnique.POINTING_PAIR,
                                step1Nudge = "Look at digit $d inside Box ${box + 1} — its candidates are locked onto a single column.",
                                step2Explanation = "In Box ${box + 1}, digit $d can only appear in Column ${c + 1}. You can eliminate $d from the rest of Column ${c + 1}.",
                                primaryCells = spots.toSet(),
                                secondaryCells = elims.toSet(),
                                targetDigit = d,
                                eliminations = elims.associateWith { setOf(d) }
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun findBoxLineReduction(
        candidates: Map<Int, Set<Int>>,
        variant: SudokuVariant
    ): CoachHint? {
        val n = variant.gridSize
        // Rows -> Box
        for (r in 0 until n) {
            val rowCells = BoardGeometry.rowCells(r, n)
            val rowSet = rowCells.toSet()
            for (d in 1..n) {
                val spots = rowCells.filter { candidates[it]?.contains(d) == true }
                if (spots.size in 2..variant.boxCols) {
                    val boxes = spots.map {
                        BoardGeometry.boxOf(BoardGeometry.rowOf(it, n), BoardGeometry.colOf(it, n), variant)
                    }.toSet()
                    if (boxes.size == 1) {
                        val b = boxes.first()
                        val elims = BoardGeometry.boxCells(b, variant)
                            .filter { it !in rowSet && candidates[it]?.contains(d) == true }
                        if (elims.isNotEmpty()) {
                            return CoachHint(
                                technique = CoachTechnique.BOX_LINE_REDUCTION,
                                step1Nudge = "Check Row ${r + 1} for digit $d — all of its spots fall inside Box ${b + 1}.",
                                step2Explanation = "Because Row ${r + 1} must place $d inside Box ${b + 1}, you can remove $d as a candidate from the rest of Box ${b + 1}.",
                                primaryCells = spots.toSet(),
                                secondaryCells = elims.toSet(),
                                targetDigit = d,
                                eliminations = elims.associateWith { setOf(d) }
                            )
                        }
                    }
                }
            }
        }
        // Cols -> Box
        for (c in 0 until n) {
            val colCells = BoardGeometry.colCells(c, n)
            val colSet = colCells.toSet()
            for (d in 1..n) {
                val spots = colCells.filter { candidates[it]?.contains(d) == true }
                if (spots.size in 2..variant.boxRows) {
                    val boxes = spots.map {
                        BoardGeometry.boxOf(BoardGeometry.rowOf(it, n), BoardGeometry.colOf(it, n), variant)
                    }.toSet()
                    if (boxes.size == 1) {
                        val b = boxes.first()
                        val elims = BoardGeometry.boxCells(b, variant)
                            .filter { it !in colSet && candidates[it]?.contains(d) == true }
                        if (elims.isNotEmpty()) {
                            return CoachHint(
                                technique = CoachTechnique.BOX_LINE_REDUCTION,
                                step1Nudge = "Check Column ${c + 1} for digit $d — all of its spots fall inside Box ${b + 1}.",
                                step2Explanation = "Because Column ${c + 1} must place $d inside Box ${b + 1}, you can remove $d from all other cells in Box ${b + 1}.",
                                primaryCells = spots.toSet(),
                                secondaryCells = elims.toSet(),
                                targetDigit = d,
                                eliminations = elims.associateWith { setOf(d) }
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun findNakedPair(
        candidates: Map<Int, Set<Int>>,
        variant: SudokuVariant,
        cages: List<KillerCage>
    ): CoachHint? {
        val n = variant.gridSize
        for (unit in BoardGeometry.allUnits(variant, cages)) {
            val pairCells = unit.cells.filter { candidates[it]?.size == 2 }
            for (i in pairCells.indices) {
                for (j in i + 1 until pairCells.size) {
                    val c1 = pairCells[i]
                    val c2 = pairCells[j]
                    val pair = candidates[c1] ?: continue
                    if (pair == candidates[c2]) {
                        val elims = LinkedHashMap<Int, Set<Int>>()
                        for (other in unit.cells) {
                            if (other == c1 || other == c2) continue
                            val overlap = candidates[other]?.intersect(pair).orEmpty()
                            if (overlap.isNotEmpty()) {
                                elims[other] = overlap
                            }
                        }
                        if (elims.isNotEmpty()) {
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
            }
        }
        return null
    }

    private fun findHiddenPair(
        candidates: Map<Int, Set<Int>>,
        variant: SudokuVariant,
        cages: List<KillerCage>
    ): CoachHint? {
        val n = variant.gridSize
        for (unit in BoardGeometry.allUnits(variant, cages)) {
            val digitSpots = (1..n).associateWith { d ->
                unit.cells.filter { candidates[it]?.contains(d) == true }
            }.filterValues { it.size == 2 }

            val digits = digitSpots.keys.toList()
            for (i in digits.indices) {
                for (j in i + 1 until digits.size) {
                    val d1 = digits[i]
                    val d2 = digits[j]
                    val spots = digitSpots[d1] ?: continue
                    if (spots == digitSpots[d2]) {
                        val pair = setOf(d1, d2)
                        val elims = LinkedHashMap<Int, Set<Int>>()
                        for (cell in spots) {
                            val extras = candidates[cell].orEmpty() - pair
                            if (extras.isNotEmpty()) {
                                elims[cell] = extras
                            }
                        }
                        if (elims.isNotEmpty()) {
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
            }
        }
        return null
    }

    private fun findXWing(candidates: Map<Int, Set<Int>>, n: Int): CoachHint? {
        for (d in 1..n) {
            // Row-based X-Wing
            val rowPairs = (0 until n).mapNotNull { r ->
                val cols = (0 until n).filter { c -> candidates[r * n + c]?.contains(d) == true }
                if (cols.size == 2) r to cols else null
            }
            for (i in rowPairs.indices) {
                for (j in i + 1 until rowPairs.size) {
                    val (r1, cols1) = rowPairs[i]
                    val (r2, cols2) = rowPairs[j]
                    if (cols1 == cols2) {
                        val c1 = cols1[0]
                        val c2 = cols1[1]
                        val corners = setOf(r1 * n + c1, r1 * n + c2, r2 * n + c1, r2 * n + c2)
                        val elims = LinkedHashMap<Int, Set<Int>>()
                        for (r in 0 until n) {
                            if (r == r1 || r == r2) continue
                            for (c in cols1) {
                                val cell = r * n + c
                                if (candidates[cell]?.contains(d) == true) {
                                    elims[cell] = setOf(d)
                                }
                            }
                        }
                        if (elims.isNotEmpty()) {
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
            }
        }
        return null
    }

    private fun findXYWing(
        candidates: Map<Int, Set<Int>>,
        variant: SudokuVariant,
        cages: List<KillerCage>
    ): CoachHint? {
        val n = variant.gridSize
        val bivalue = candidates.filterValues { it.size == 2 }.keys.toList()
        for (pivot in bivalue) {
            val pivotCands = candidates[pivot]?.toList() ?: continue
            val x = pivotCands[0]
            val y = pivotCands[1]
            val pivotPeers = BoardGeometry.peersOf(pivot, variant, cages)
            val peerBivalues = bivalue.filter { it in pivotPeers }

            for (i in peerBivalues.indices) {
                val p1 = peerBivalues[i]
                val c1 = candidates[p1] ?: continue
                if (!(x in c1 && y !in c1)) continue
                val z = c1.first { it != x }

                for (j in peerBivalues.indices) {
                    if (i == j) continue
                    val p2 = peerBivalues[j]
                    val c2 = candidates[p2] ?: continue
                    if (c2 == setOf(y, z)) {
                        val commonPeers = BoardGeometry.peersOf(p1, variant, cages)
                            .intersect(BoardGeometry.peersOf(p2, variant, cages)) - pivot
                        val elims = commonPeers.filter { candidates[it]?.contains(z) == true }
                            .associateWith { setOf(z) }
                        if (elims.isNotEmpty()) {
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
            }
        }
        return null
    }
}
