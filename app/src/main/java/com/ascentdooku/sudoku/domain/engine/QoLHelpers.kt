package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import java.util.UUID

sealed class CustomPuzzleValidation {
    data class Valid(val puzzle: SudokuPuzzle) : CustomPuzzleValidation()
    data class Invalid(val reason: String) : CustomPuzzleValidation()
}

object QoLHelpers {

    /**
     * Exports a board (givens or current state) to a compact digit string ('0' for empty).
     */
    fun exportBoardString(board: IntArray): String =
        board.joinToString(separator = "") { it.coerceIn(0, 9).toString() }

    /**
     * Parses an 81-char (9x9) or 36-char (6x6) Sudoku string.
     * Accepts '0', '.', or '_' as empty cells and ignores whitespace/newlines.
     */
    fun parseBoardString(raw: String, variant: SudokuVariant): IntArray? {
        val cleaned = buildString {
            for (ch in raw) {
                when {
                    ch.isWhitespace() -> continue
                    ch == '.' || ch == '_' || ch == '0' -> append('0')
                    ch in '1'..'9' -> append(ch)
                    else -> return null
                }
            }
        }
        val expectedLen = variant.cellCount
        if (cleaned.length != expectedLen) return null
        val maxDigit = variant.gridSize
        val result = IntArray(expectedLen)
        for (i in 0 until expectedLen) {
            val d = cleaned[i] - '0'
            if (d > maxDigit) return null
            result[i] = d
        }
        return result
    }

    /**
     * Validates a custom puzzle for conflicts and exact uniqueness (1 solution),
     * returning a playable SudokuPuzzle if valid.
     */
    fun validateCustomPuzzle(
        givens: IntArray,
        variant: SudokuVariant
    ): CustomPuzzleValidation {
        if (givens.size != variant.cellCount) {
            return CustomPuzzleValidation.Invalid("Expected ${variant.cellCount} cells for ${variant.displayName}.")
        }
        val clueCount = givens.count { it != 0 }
        val minClues = if (variant == SudokuVariant.MINI_6X6) 6 else 17
        if (clueCount < minClues && variant == SudokuVariant.CLASSIC_9X9) {
            return CustomPuzzleValidation.Invalid("Classic 9×9 requires at least 17 clues (currently $clueCount).")
        }
        if (clueCount == 0) {
            return CustomPuzzleValidation.Invalid("Enter at least a few starting digits first.")
        }

        val conflicts = BoardGeometry.findConflicts(givens, variant, emptyList())
        if (conflicts.isNotEmpty()) {
            return CustomPuzzleValidation.Invalid("Board has conflicting digits in the starting clues.")
        }

        val solutions = SudokuSolver.countSolutions(givens, variant, emptyList(), limit = 2)
        if (solutions == 0) {
            return CustomPuzzleValidation.Invalid("This puzzle has no valid solution.")
        }
        if (solutions > 1) {
            return CustomPuzzleValidation.Invalid("This puzzle has multiple solutions — add more clues for a unique solution.")
        }

        val solved = SudokuSolver.solve(givens, variant, emptyList())
            ?: return CustomPuzzleValidation.Invalid("Could not solve this puzzle.")

        val difficulty = when {
            variant == SudokuVariant.MINI_6X6 -> when {
                clueCount >= 15 -> Difficulty.EASY
                clueCount >= 11 -> Difficulty.MEDIUM
                else -> Difficulty.HARD
            }
            clueCount >= 36 -> Difficulty.EASY
            clueCount >= 30 -> Difficulty.MEDIUM
            clueCount >= 26 -> Difficulty.HARD
            clueCount >= 22 -> Difficulty.EXPERT
            else -> Difficulty.MASTER
        }

        return CustomPuzzleValidation.Valid(
            SudokuPuzzle(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                variant = variant,
                difficulty = difficulty,
                givens = givens.copyOf(),
                solution = solved,
                cages = emptyList(),
                dailyDate = null
            )
        )
    }

    /**
     * Computes all valid sorted unique-digit combinations from 1..9 of size [cellCount]
     * summing to [targetSum], honoring [mustInclude] and [excluded] digits.
     */
    fun killerCageCombinations(
        targetSum: Int,
        cellCount: Int,
        mustInclude: Set<Int> = emptySet(),
        excluded: Set<Int> = emptySet()
    ): List<List<Int>> {
        if (cellCount <= 0 || cellCount > 9 || targetSum <= 0) return emptyList()
        if (mustInclude.any { it in excluded || it !in 1..9 }) return emptyList()
        if (mustInclude.size > cellCount) return emptyList()

        val remainingCount = cellCount - mustInclude.size
        val remainingSum = targetSum - mustInclude.sum()
        if (remainingSum < 0) return emptyList()
        if (remainingCount == 0) {
            return if (remainingSum == 0) listOf(mustInclude.sorted()) else emptyList()
        }

        val pool = (1..9).filter { it !in mustInclude && it !in excluded }
        val results = ArrayList<List<Int>>()
        val current = ArrayList<Int>(remainingCount)

        fun dfs(startIdx: Int, sumLeft: Int, countLeft: Int) {
            if (countLeft == 0) {
                if (sumLeft == 0) {
                    results.add((mustInclude + current).sorted())
                }
                return
            }
            if (startIdx + countLeft > pool.size) return

            // Prune with min/max possible sums from remaining pool
            var minPossible = 0
            var maxPossible = 0
            for (k in 0 until countLeft) {
                minPossible += pool[startIdx + k]
                maxPossible += pool[pool.size - 1 - k]
            }
            if (sumLeft < minPossible || sumLeft > maxPossible) return

            for (i in startIdx..pool.size - countLeft) {
                val d = pool[i]
                if (d > sumLeft) break
                current.add(d)
                dfs(i + 1, sumLeft - d, countLeft - 1)
                current.removeAt(current.lastIndex)
            }
        }

        dfs(0, remainingSum, remainingCount)
        return results
    }

    /**
     * Returns identifiers for every completely filled, conflict-free row/col/box/diagonal.
     * Used to detect newly completed houses for completion pulse & chime.
     */
    fun findCompletedHouses(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage>
    ): Map<String, Set<Int>> {
        val n = variant.gridSize
        if (board.size != n * n) return emptyMap()
        val result = LinkedHashMap<String, Set<Int>>()

        fun isValidHouse(cells: List<Int>): Boolean {
            var mask = 0
            for (idx in cells) {
                val v = board[idx]
                if (v !in 1..n) return false
                val bit = 1 shl v
                if ((mask and bit) != 0) return false
                mask = mask or bit
            }
            return true
        }

        for (r in 0 until n) {
            val cells = (0 until n).map { c -> r * n + c }
            if (isValidHouse(cells)) result["R$r"] = cells.toSet()
        }
        for (c in 0 until n) {
            val cells = (0 until n).map { r -> r * n + c }
            if (isValidHouse(cells)) result["C$c"] = cells.toSet()
        }
        val boxRows = variant.boxRows
        val boxCols = variant.boxCols
        var boxId = 0
        for (br in 0 until n step boxRows) {
            for (bc in 0 until n step boxCols) {
                val cells = ArrayList<Int>(n)
                for (r in br until br + boxRows) {
                    for (c in bc until bc + boxCols) {
                        cells.add(r * n + c)
                    }
                }
                if (isValidHouse(cells)) result["B$boxId"] = cells.toSet()
                boxId++
            }
        }
        if (variant == SudokuVariant.DIAGONAL_9X9) {
            val mainDiag = (0 until n).map { i -> i * n + i }
            val antiDiag = (0 until n).map { i -> i * n + (n - 1 - i) }
            if (isValidHouse(mainDiag)) result["D0"] = mainDiag.toSet()
            if (isValidHouse(antiDiag)) result["D1"] = antiDiag.toSet()
        }
        if (variant == SudokuVariant.KILLER_9X9) {
            for (cage in cages) {
                if (cage.cells.all { board[it] in 1..n } &&
                    cage.cells.map { board[it] }.toSet().size == cage.cells.size &&
                    cage.cells.sumOf { board[it] } == cage.sum
                ) {
                    result["K${cage.id}"] = cage.cells.toSet()
                }
            }
        }
        return result
    }

    /**
     * Generates a spoiler-free shareable result card for a completed puzzle.
     */
    fun buildShareResultText(
        puzzle: SudokuPuzzle,
        elapsedSeconds: Long,
        mistakes: Int,
        hintsUsed: Int
    ): String {
        val mins = elapsedSeconds / 60
        val secs = elapsedSeconds % 60
        val timeStr = "%02d:%02d".format(mins, secs)
        val header = if (puzzle.isDaily) {
            "AscentDooku Daily (${puzzle.dailyDate})"
        } else {
            "AscentDooku • ${puzzle.variant.displayName}"
        }
        val badge = when {
            mistakes == 0 && hintsUsed == 0 -> "Flawless Pure Logic ✨"
            mistakes == 0 -> "Zero Mistakes 🏆"
            else -> "Solved ✓"
        }

        // Compact box-level spoiler-free grid: 🟩 = solved mostly by player, 🟨 = balanced, ⬜ = given-heavy
        val n = puzzle.variant.gridSize
        val boxRows = puzzle.variant.boxRows
        val boxCols = puzzle.variant.boxCols
        val gridLines = buildString {
            for (br in 0 until n step boxRows) {
                for (bc in 0 until n step boxCols) {
                    var givensInBox = 0
                    for (r in br until br + boxRows) {
                        for (c in bc until bc + boxCols) {
                            if (puzzle.givens[r * n + c] != 0) givensInBox++
                        }
                    }
                    val ratio = givensInBox.toFloat() / n.toFloat()
                    append(
                        when {
                            ratio <= 0.25f -> "🟩"
                            ratio <= 0.50f -> "🟨"
                            else -> "⬜"
                        }
                    )
                }
                if (br + boxRows < n) append('\n')
            }
        }

        return buildString {
            appendLine(header)
            appendLine("${puzzle.difficulty.displayName} • $badge")
            appendLine("⏱ $timeStr  |  ❌ $mistakes  |  💡 $hintsUsed")
            appendLine()
            append(gridLines)
        }
    }
}
