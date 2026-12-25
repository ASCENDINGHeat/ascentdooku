package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.CoachTechnique
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import java.util.UUID

sealed class CustomPuzzleValidation {
    data class Valid(val puzzle: SudokuPuzzle) : CustomPuzzleValidation()
    data class Invalid(val reason: String) : CustomPuzzleValidation()
}

data class ChallengeTarget(
    val targetSeconds: Long,
    val targetMistakes: Int
)

data class ChallengePayload(
    val variant: SudokuVariant,
    val givens: IntArray,
    val target: ChallengeTarget
)

data class PuzzleGrade(
    val estimatedDifficulty: Difficulty,
    val techniques: List<CoachTechnique>
)

object QoLHelpers {

    /** Exports a board (givens or current state) to a compact digit string ('0' for empty). */
    fun exportBoardString(board: IntArray): String =
        board.joinToString(separator = "") { it.coerceIn(0, 9).toString() }

    /**
     * Parses an 81-char (9x9) or 36-char (6x6) Sudoku string.
     * Accepts '0', '.', or '_' as empty cells and ignores whitespace/newlines.
     */
    fun parseBoardString(raw: String, variant: SudokuVariant): IntArray? {
        if (raw.length > variant.cellCount * 8 + 64) return null
        val out = IntArray(variant.cellCount)
        val maxDigit = variant.gridSize
        var idx = 0
        for (ch in raw) {
            when {
                ch.isWhitespace() -> continue
                ch == '.' || ch == '_' || ch == '0' -> {
                    if (idx >= out.size) return null
                    out[idx++] = 0
                }
                ch in '1'..'9' -> {
                    val d = ch - '0'
                    if (d > maxDigit || idx >= out.size) return null
                    out[idx++] = d
                }
                else -> return null
            }
        }
        return if (idx == out.size) out else null
    }

    /**
     * Validates a custom puzzle for conflicts and exact uniqueness (1 solution),
     * returning a playable SudokuPuzzle if valid.
     */
    fun validateCustomPuzzle(givens: IntArray, variant: SudokuVariant): CustomPuzzleValidation {
        if (givens.size != variant.cellCount) {
            return CustomPuzzleValidation.Invalid("Expected ${variant.cellCount} cells for ${variant.displayName}.")
        }
        val clueCount = givens.count { it != 0 }
        val minClues = when (variant) {
            SudokuVariant.CLASSIC_9X9 -> 17
            SudokuVariant.DIAGONAL_9X9 -> 12
            SudokuVariant.MINI_6X6 -> 8
            SudokuVariant.KILLER_9X9 -> 1
        }
        if (clueCount < minClues) {
            return CustomPuzzleValidation.Invalid("${variant.displayName} requires at least $minClues clues (currently $clueCount).")
        }
        if (BoardGeometry.findConflicts(givens, variant, emptyList()).isNotEmpty()) {
            return CustomPuzzleValidation.Invalid("Board has conflicting digits in the starting clues.")
        }

        val solutions = SudokuSolver.countSolutions(givens, variant, emptyList(), limit = 2, maxSteps = 200_000)
        if (solutions < 0) return CustomPuzzleValidation.Invalid("Puzzle is too sparse to verify uniqueness — add more starting clues.")
        if (solutions == 0) return CustomPuzzleValidation.Invalid("This puzzle has no valid solution.")
        if (solutions > 1) return CustomPuzzleValidation.Invalid("This puzzle has multiple solutions — add more clues for a unique solution.")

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
        if (cellCount !in 1..9 || targetSum <= 0 || mustInclude.size > cellCount) return emptyList()
        if (mustInclude.any { it in excluded || it !in 1..9 }) return emptyList()

        val remainingCount = cellCount - mustInclude.size
        val remainingSum = targetSum - mustInclude.sum()
        if (remainingSum < 0) return emptyList()
        if (remainingCount == 0) return if (remainingSum == 0) listOf(mustInclude.sorted()) else emptyList()

        val pool = (1..9).filter { it !in mustInclude && it !in excluded }
        val results = ArrayList<List<Int>>()
        val current = ArrayList<Int>(remainingCount)

        fun dfs(startIdx: Int, sumLeft: Int, countLeft: Int) {
            if (countLeft == 0) {
                if (sumLeft == 0) results.add((mustInclude + current).sorted())
                return
            }
            if (startIdx + countLeft > pool.size) return

            var minPossible = 0
            var maxPossible = 0
            for (k in 0 until countLeft) {
                minPossible += pool[startIdx + k]
                maxPossible += pool[pool.size - 1 - k]
            }
            if (sumLeft !in minPossible..maxPossible) return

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
     * Returns identifiers for every completely filled, conflict-free row/col/box/diagonal/cage.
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

        fun check(key: String, cells: List<Int>) {
            if (isValidHouse(cells)) result[key] = cells.toSet()
        }

        for (i in 0 until n) {
            check("R$i", BoardGeometry.rowCells(i, n))
            check("C$i", BoardGeometry.colCells(i, n))
            check("B$i", BoardGeometry.boxCells(i, variant))
        }
        if (variant == SudokuVariant.DIAGONAL_9X9) {
            check("D0", BoardGeometry.mainDiagonalCells(n))
            check("D1", BoardGeometry.antiDiagonalCells(n))
        }
        if (variant == SudokuVariant.KILLER_9X9) {
            for (cage in cages) {
                if (isValidHouse(cage.cells) && cage.cells.sumOf { board[it] } == cage.sum) {
                    result["K${cage.id}"] = cage.cells.toSet()
                }
            }
        }
        return result
    }

    /** Generates a spoiler-free shareable result card for a completed puzzle. */
    fun buildShareResultText(
        puzzle: SudokuPuzzle,
        elapsedSeconds: Long,
        mistakes: Int,
        hintsUsed: Int
    ): String {
        val timeStr = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)
        val header = if (puzzle.isDaily) "AscentDooku Daily (${puzzle.dailyDate})"
        else "AscentDooku • ${puzzle.variant.displayName}"
        val badge = when {
            mistakes == 0 && hintsUsed == 0 -> "Flawless Pure Logic ✨"
            mistakes == 0 -> "Zero Mistakes 🏆"
            else -> "Solved ✓"
        }

        val n = puzzle.variant.gridSize
        val boxesPerRow = n / puzzle.variant.boxCols
        val gridLines = (0 until n).chunked(boxesPerRow).joinToString("\n") { boxRow ->
            boxRow.joinToString("") { boxIdx ->
                val givensInBox = BoardGeometry.boxCells(boxIdx, puzzle.variant).count { puzzle.givens[it] != 0 }
                val ratio = givensInBox.toFloat() / n
                when {
                    ratio <= 0.25f -> "🟩"
                    ratio <= 0.50f -> "🟨"
                    else -> "⬜"
                }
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

    /** Builds a compact, paste-ready Challenge a Friend text containing the puzzle and ghost target. */
    fun buildChallengeText(puzzle: SudokuPuzzle, elapsedSeconds: Long, mistakes: Int): String {
        val timeStr = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)
        val code = "ASCENT|${puzzle.variant.name}|${exportBoardString(puzzle.givens)}|$elapsedSeconds|$mistakes"
        return buildString {
            appendLine("AscentDooku Challenge • ${puzzle.variant.displayName} (${puzzle.difficulty.displayName})")
            appendLine("Can you beat $timeStr with $mistakes mistake${if (mistakes == 1) "" else "s"}?")
            appendLine("Paste this code into Import Puzzle:")
            append(code)
        }
    }

    /** Detects and parses an `ASCENT|<VARIANT>|<givens>|<seconds>|<mistakes>` challenge string. */
    fun parseChallengeText(raw: String): ChallengePayload? {
        if (raw.length > 4096) return null
        val line = raw.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("ASCENT|") } ?: return null
        if (line.length > 512) return null
        val parts = line.split('|', limit = 6)
        if (parts.size != 5) return null
        val variant = runCatching { SudokuVariant.valueOf(parts[1]) }.getOrNull() ?: return null
        if (variant == SudokuVariant.KILLER_9X9) return null
        val givens = parseBoardString(parts[2], variant) ?: return null
        val seconds = parts[3].toLongOrNull()?.takeIf { it in 0L..604_800L } ?: return null
        val mistakes = parts[4].toIntOrNull()?.takeIf { it in 0..999 } ?: return null
        return ChallengePayload(variant, givens, ChallengeTarget(seconds, mistakes))
    }

    /**
     * Simulates logical solving via [LogicalCoachEngine] to estimate difficulty and list
     * the hardest human techniques required (excluding basic singles when advanced ones exist).
     */
    fun gradeCustomPuzzle(givens: IntArray, solution: IntArray, variant: SudokuVariant): PuzzleGrade {
        val board = givens.copyOf()
        val notes = BoardGeometry.computeAllCandidates(board, variant, emptyList()).toMutableMap()
        val seenTechniques = LinkedHashSet<CoachTechnique>()
        var neededGuess = false

        for (step in 0 until 140) {
            if (board.none { it == 0 }) break
            val hint = LogicalCoachEngine.findNextHint(board, solution, variant, emptyList(), notes) ?: break
            seenTechniques.add(hint.technique)
            if (hint.technique == CoachTechnique.GUIDED_REVEAL) {
                neededGuess = true
            }
            if (hint.placementCell != null && hint.targetDigit != null) {
                val cell = hint.placementCell
                val digit = hint.targetDigit
                board[cell] = digit
                notes.remove(cell)
                for (peer in BoardGeometry.peersOf(cell, variant, emptyList())) {
                    notes[peer]?.let { set ->
                        if (digit in set) {
                            val next = set - digit
                            if (next.isEmpty()) notes.remove(peer) else notes[peer] = next
                        }
                    }
                }
            } else if (hint.eliminations.isNotEmpty()) {
                for ((cell, elim) in hint.eliminations) {
                    val cur = notes[cell] ?: continue
                    val next = cur - elim
                    if (next.isEmpty()) notes.remove(cell) else notes[cell] = next
                }
            } else {
                break
            }
        }

        val estimated = when {
            neededGuess || CoachTechnique.XY_WING in seenTechniques ->
                if (variant == SudokuVariant.MINI_6X6) Difficulty.HARD else Difficulty.MASTER
            CoachTechnique.X_WING in seenTechniques ->
                if (variant == SudokuVariant.MINI_6X6) Difficulty.HARD else Difficulty.EXPERT
            CoachTechnique.NAKED_PAIR in seenTechniques ||
                CoachTechnique.HIDDEN_PAIR in seenTechniques ||
                CoachTechnique.POINTING_PAIR in seenTechniques ||
                CoachTechnique.BOX_LINE_REDUCTION in seenTechniques ||
                CoachTechnique.KILLER_CAGE_COMBINATION in seenTechniques -> Difficulty.HARD
            CoachTechnique.HIDDEN_SINGLE in seenTechniques -> Difficulty.MEDIUM
            else -> Difficulty.EASY
        }

        val notable = seenTechniques.filter {
            it != CoachTechnique.NAKED_SINGLE &&
                it != CoachTechnique.HIDDEN_SINGLE &&
                it != CoachTechnique.GUIDED_REVEAL &&
                it != CoachTechnique.FIX_MISTAKE
        }
        val summary = notable.ifEmpty { seenTechniques.filter { it != CoachTechnique.GUIDED_REVEAL }.take(2) }
        return PuzzleGrade(estimatedDifficulty = estimated, techniques = summary)
    }
}
