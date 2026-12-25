package com.ascentdooku.sudoku

import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.domain.engine.BoardGeometry
import com.ascentdooku.sudoku.domain.engine.LogicalCoachEngine
import com.ascentdooku.sudoku.domain.engine.SudokuGenerator
import com.ascentdooku.sudoku.domain.engine.SudokuSolver
import com.ascentdooku.sudoku.domain.model.CoachTechnique
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuEngineTest {

    private val classicSolution = intArrayOf(
        1, 2, 3, 4, 5, 6, 7, 8, 9,
        4, 5, 6, 7, 8, 9, 1, 2, 3,
        7, 8, 9, 1, 2, 3, 4, 5, 6,
        2, 3, 1, 5, 6, 4, 8, 9, 7,
        5, 6, 4, 8, 9, 7, 2, 3, 1,
        8, 9, 7, 2, 3, 1, 5, 6, 4,
        3, 1, 2, 6, 4, 5, 9, 7, 8,
        6, 4, 5, 9, 7, 8, 3, 1, 2,
        9, 7, 8, 3, 1, 2, 6, 4, 5
    )

    private fun fullNotes9x9(): MutableMap<Int, Set<Int>> =
        (0 until 81).associateWithTo(HashMap(81)) { (1..9).toSet() }

    @Test
    fun generatesUniqueClassic9x9Puzzle() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.CLASSIC_9X9, Difficulty.MEDIUM, seed = 42L)
        assertEquals(81, puzzle.givens.size)
        assertEquals(81, puzzle.solution.size)
        assertTrue(BoardGeometry.isBoardSolved(puzzle.solution, SudokuVariant.CLASSIC_9X9))
        assertEquals(1, SudokuSolver.countSolutions(puzzle.givens, SudokuVariant.CLASSIC_9X9, limit = 2))
    }

    @Test
    fun generatesUniqueDiagonal9x9Puzzle() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.DIAGONAL_9X9, Difficulty.EASY, seed = 101L)
        assertTrue(BoardGeometry.isBoardSolved(puzzle.solution, SudokuVariant.DIAGONAL_9X9))
        val mainDiag = (0 until 9).map { puzzle.solution[it * 9 + it] }.toSet()
        val antiDiag = (0 until 9).map { puzzle.solution[it * 9 + (8 - it)] }.toSet()
        assertEquals((1..9).toSet(), mainDiag)
        assertEquals((1..9).toSet(), antiDiag)
        assertEquals(1, SudokuSolver.countSolutions(puzzle.givens, SudokuVariant.DIAGONAL_9X9, limit = 2))
    }

    @Test
    fun generatesValidKiller9x9PuzzleWithPartitionedCages() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.KILLER_9X9, Difficulty.EASY, seed = 202L)
        assertTrue(puzzle.cages.isNotEmpty())
        val covered = puzzle.cages.flatMap { it.cells }
        assertEquals(81, covered.size)
        assertEquals((0 until 81).toSet(), covered.toSet())
        for (cage in puzzle.cages) {
            val digits = cage.cells.map { puzzle.solution[it] }
            assertEquals(digits.size, digits.toSet().size)
            assertEquals(cage.sum, digits.sum())
        }
        assertTrue(BoardGeometry.isBoardSolved(puzzle.solution, SudokuVariant.KILLER_9X9, puzzle.cages))
    }

    @Test
    fun generatesUniqueMini6x6Puzzle() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.MINI_6X6, Difficulty.HARD, seed = 303L)
        assertEquals(36, puzzle.givens.size)
        assertTrue(BoardGeometry.isBoardSolved(puzzle.solution, SudokuVariant.MINI_6X6))
        assertEquals(1, SudokuSolver.countSolutions(puzzle.givens, SudokuVariant.MINI_6X6, limit = 2))
    }

    @Test
    fun dailyPuzzleIsDeterministicForSameDate() {
        val a = SudokuGenerator.generateDaily("2026-12-20")
        val b = SudokuGenerator.generateDaily("2026-12-20")
        assertEquals(a.variant, b.variant)
        assertEquals(a.difficulty, b.difficulty)
        assertArrayEquals(a.givens, b.givens)
        assertArrayEquals(a.solution, b.solution)
        assertEquals(a.cages, b.cages)
    }

    @Test
    fun coachDetectsNakedSingleAndMistake() {
        val solution = intArrayOf(
            1, 2, 3, 4, 5, 6,
            4, 5, 6, 1, 2, 3,
            2, 3, 1, 5, 6, 4,
            5, 6, 4, 2, 3, 1,
            3, 1, 2, 6, 4, 5,
            6, 4, 5, 3, 1, 2
        )
        val board = solution.copyOf()
        board[8] = 0
        val singleHint = LogicalCoachEngine.findNextHint(board, solution, SudokuVariant.MINI_6X6)
        assertNotNull(singleHint)
        assertEquals(CoachTechnique.NAKED_SINGLE, singleHint!!.technique)
        assertEquals(8, singleHint.placementCell)
        assertEquals(6, singleHint.targetDigit)

        // Introduce a mistake
        board[8] = 1
        val mistakeHint = LogicalCoachEngine.findNextHint(board, solution, SudokuVariant.MINI_6X6)
        assertNotNull(mistakeHint)
        assertEquals(CoachTechnique.FIX_MISTAKE, mistakeHint!!.technique)
        assertEquals(8, mistakeHint.placementCell)
    }

    @Test
    fun coachDetectsKillerCageSingle() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.KILLER_9X9, Difficulty.EASY, seed = 77L)
        val board = puzzle.solution.copyOf()
        val targetCage = puzzle.cages.first()
        val emptyCell = targetCage.cells.first()
        board[emptyCell] = 0

        val hint = LogicalCoachEngine.findNextHint(board, puzzle.solution, SudokuVariant.KILLER_9X9, puzzle.cages)
        assertNotNull(hint)
        assertEquals(CoachTechnique.KILLER_CAGE_SINGLE, hint!!.technique)
        assertEquals(emptyCell, hint.placementCell)
        assertEquals(puzzle.solution[emptyCell], hint.targetDigit)
    }

    @Test
    fun killerCageDoesNotTriggerBogusHiddenSingle() {
        val cages = listOf(KillerCage(id = 1, sum = 13, cells = listOf(4, 13)))
        val notes = fullNotes9x9()
        notes[4] = setOf(4, 5, 6, 7, 8, 9)
        notes[13] = setOf(4, 5, 6, 7, 8)
        val hint = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.KILLER_9X9, cages, notes)
        assertNotNull(hint)
        assertNotEquals(CoachTechnique.HIDDEN_SINGLE, hint!!.technique)
        assertEquals(CoachTechnique.GUIDED_REVEAL, hint.technique)
    }

    @Test
    fun coachDetectsAllLogicalTechniques() {
        // Hidden Single (Row 1, digit 1 only at R1C1)
        val hiddenSingleNotes = fullNotes9x9()
        for (c in 1 until 9) hiddenSingleNotes[c] = (2..9).toSet()
        val hs = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = hiddenSingleNotes)
        assertEquals(CoachTechnique.HIDDEN_SINGLE, hs?.technique)
        assertEquals(0, hs?.placementCell)
        assertEquals(1, hs?.targetDigit)

        // Killer Cage Combination (sum 16 in 2 cells allows only {7, 9}, eliminating 8)
        val comboHint = LogicalCoachEngine.findNextHint(
            IntArray(81),
            classicSolution,
            SudokuVariant.KILLER_9X9,
            listOf(KillerCage(1, 16, listOf(34, 35))),
            fullNotes9x9()
        )
        assertEquals(CoachTechnique.KILLER_CAGE_COMBINATION, comboHint?.technique)
        assertEquals(setOf(8), comboHint?.eliminations?.get(34))

        // Pointing Pair (Box 1, digit 1 locked to Row 1)
        val pointingNotes = fullNotes9x9()
        for (cell in BoardGeometry.boxCells(0, SudokuVariant.CLASSIC_9X9)) {
            if (cell != 0 && cell != 1) pointingNotes[cell] = (2..9).toSet()
        }
        val pp = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = pointingNotes)
        assertEquals(CoachTechnique.POINTING_PAIR, pp?.technique)
        assertEquals(1, pp?.targetDigit)

        // Box-Line Reduction (Row 1, digit 1 locked to Box 1 while Box 1 still has 1 in rows 2..3)
        val blrNotes = fullNotes9x9()
        for (c in 2 until 9) blrNotes[c] = (2..9).toSet()
        val blr = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = blrNotes)
        assertEquals(CoachTechnique.BOX_LINE_REDUCTION, blr?.technique)
        assertEquals(1, blr?.targetDigit)

        // Naked Pair ({1, 2} at R1C1 and R1C2)
        val npNotes = fullNotes9x9()
        npNotes[0] = setOf(1, 2)
        npNotes[1] = setOf(1, 2)
        val np = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = npNotes)
        assertEquals(CoachTechnique.NAKED_PAIR, np?.technique)
        assertEquals(setOf(1, 2), np?.eliminations?.get(2))

        // Hidden Pair ({1, 4} at R1C1 and R1C4 spanning Box 1 and Box 2)
        val hpNotes = fullNotes9x9()
        val without1And4 = setOf(2, 3, 5, 6, 7, 8, 9)
        for (c in 1 until 9) if (c != 3) hpNotes[c] = without1And4
        val hp = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = hpNotes)
        assertEquals(CoachTechnique.HIDDEN_PAIR, hp?.technique)
        assertEquals(without1And4, hp?.eliminations?.get(0))

        // X-Wing (Rows 1 and 5, Columns 1 and 9 on digit 1 — different box bands avoid Pointing Pair)
        val xwNotes = fullNotes9x9()
        for (c in 0 until 9) {
            if (c != 0 && c != 8) {
                xwNotes[c] = (2..9).toSet()
                xwNotes[36 + c] = (2..9).toSet()
            }
        }
        val xw = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = xwNotes)
        assertEquals(CoachTechnique.X_WING, xw?.technique)
        assertEquals(1, xw?.targetDigit)

        // XY-Wing (pivot R1C1 {1,2}, pincers R1C4 {1,4} and R4C1 {2,4}, eliminates 4 from R4C4)
        val xyNotes = fullNotes9x9()
        xyNotes[0] = setOf(1, 2)
        xyNotes[3] = setOf(1, 4)
        xyNotes[27] = setOf(2, 4)
        val xy = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = xyNotes)
        assertEquals(CoachTechnique.XY_WING, xy?.technique)
        assertEquals(4, xy?.targetDigit)
        assertTrue(xy?.eliminations?.containsKey(30) == true)

        // Guided Reveal fallback when no human rule applies
        val gr = LogicalCoachEngine.findNextHint(IntArray(81), classicSolution, SudokuVariant.CLASSIC_9X9, userNotes = fullNotes9x9())
        assertEquals(CoachTechnique.GUIDED_REVEAL, gr?.technique)
    }

    @Test
    fun countSolutionsReturnsTruncatedSentinelWhenMaxStepsExhausted() {
        val result = SudokuSolver.countSolutions(IntArray(81), SudokuVariant.CLASSIC_9X9, limit = 2, maxSteps = 2)
        assertEquals(SudokuSolver.SEARCH_TRUNCATED, result)
    }

    @Test
    fun repositorySerializationRoundTripsCleanly() {
        val arr = intArrayOf(1, 0, 3, 9, 5)
        assertArrayEquals(arr, SudokuRepository.decodeIntArray(SudokuRepository.encodeIntArray(arr)))

        val notes = mapOf(0 to setOf(1, 3, 7), 12 to setOf(4, 9))
        assertEquals(notes, SudokuRepository.decodeNotes(SudokuRepository.encodeNotes(notes)))

        val cages = listOf(
            KillerCage(id = 1, sum = 15, cells = listOf(0, 1, 9)),
            KillerCage(id = 2, sum = 7, cells = listOf(2, 3))
        )
        assertEquals(cages, SudokuRepository.decodeCages(SudokuRepository.encodeCages(cages)))
    }
}
