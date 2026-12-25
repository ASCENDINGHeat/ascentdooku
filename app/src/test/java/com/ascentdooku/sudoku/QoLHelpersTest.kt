package com.ascentdooku.sudoku

import com.ascentdooku.sudoku.data.repository.BoardCheckpoint
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.domain.engine.CustomPuzzleValidation
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.engine.SudokuGenerator
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QoLHelpersTest {

    @Test
    fun exportAndParseBoardStringRoundTrip() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.CLASSIC_9X9, Difficulty.EASY, seed = 42L)
        val exported = QoLHelpers.exportBoardString(puzzle.givens)
        assertEquals(81, exported.length)

        val parsed = QoLHelpers.parseBoardString(exported, SudokuVariant.CLASSIC_9X9)
        assertNotNull(parsed)
        assertArrayEquals(puzzle.givens, parsed)

        // Also accepts dots and whitespace
        val withDots = exported.replace('0', '.').chunked(9).joinToString("\n")
        val parsedDots = QoLHelpers.parseBoardString(withDots, SudokuVariant.CLASSIC_9X9)
        assertNotNull(parsedDots)
        assertArrayEquals(puzzle.givens, parsedDots)
    }

    @Test
    fun parseBoardStringRejectsInvalidLengthAndDigits() {
        assertNull(QoLHelpers.parseBoardString("12345", SudokuVariant.CLASSIC_9X9))
        // Digit 7 is invalid for Mini 6x6
        val badMini = "7" + "0".repeat(35)
        assertNull(QoLHelpers.parseBoardString(badMini, SudokuVariant.MINI_6X6))
    }

    @Test
    fun validateCustomPuzzleAcceptsUniqueAndRejectsInvalid() {
        val valid = SudokuGenerator.generate(SudokuVariant.CLASSIC_9X9, Difficulty.MEDIUM, seed = 99L)
        val res = QoLHelpers.validateCustomPuzzle(valid.givens, SudokuVariant.CLASSIC_9X9)
        assertTrue(res is CustomPuzzleValidation.Valid)

        // Conflict in row 0
        val conflict = IntArray(81)
        conflict[0] = 5
        conflict[1] = 5
        for (i in 2 until 20) conflict[i] = (i % 9) + 1
        val conflictRes = QoLHelpers.validateCustomPuzzle(conflict, SudokuVariant.CLASSIC_9X9)
        assertTrue(conflictRes is CustomPuzzleValidation.Invalid)

        // Too few clues (multi-solution)
        val sparse = IntArray(81)
        sparse[0] = 1
        val sparseRes = QoLHelpers.validateCustomPuzzle(sparse, SudokuVariant.CLASSIC_9X9)
        assertTrue(sparseRes is CustomPuzzleValidation.Invalid)
    }

    @Test
    fun killerCageCombinationsAreExact() {
        assertEquals(listOf(listOf(1, 2)), QoLHelpers.killerCageCombinations(targetSum = 3, cellCount = 2))

        // Sum 10 in 2 cells -> [1,9], [2,8], [3,7], [4,6]
        val tenIn2 = QoLHelpers.killerCageCombinations(targetSum = 10, cellCount = 2)
        assertEquals(4, tenIn2.size)
        assertTrue(tenIn2.all { it.sum() == 10 && it.toSet().size == 2 })

        assertEquals(
            listOf(listOf(2, 8)),
            QoLHelpers.killerCageCombinations(targetSum = 10, cellCount = 2, mustInclude = setOf(2))
        )

        // Impossible sum
        assertTrue(QoLHelpers.killerCageCombinations(targetSum = 20, cellCount = 2).isEmpty())
    }

    @Test
    fun findCompletedHousesDetectsFilledRowsColsBoxes() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.MINI_6X6, Difficulty.EASY, seed = 7L)
        val houses = QoLHelpers.findCompletedHouses(puzzle.solution, SudokuVariant.MINI_6X6, emptyList())
        // 6 rows + 6 cols + 6 boxes = 18 completed houses
        assertEquals(18, houses.size)

        val diag = SudokuGenerator.generate(SudokuVariant.DIAGONAL_9X9, Difficulty.EASY, seed = 11L)
        assertEquals(29, QoLHelpers.findCompletedHouses(diag.solution, SudokuVariant.DIAGONAL_9X9, emptyList()).size)

        val killer = SudokuGenerator.generate(SudokuVariant.KILLER_9X9, Difficulty.EASY, seed = 13L)
        assertEquals(27 + killer.cages.size, QoLHelpers.findCompletedHouses(killer.solution, SudokuVariant.KILLER_9X9, killer.cages).size)
    }

    @Test
    fun hardenedParsersAndClueMinimumsRejectInvalidInputs() {
        assertNull(QoLHelpers.parseBoardString("0".repeat(5000), SudokuVariant.CLASSIC_9X9))
        assertNull(QoLHelpers.parseChallengeText("ASCENT|" + "|".repeat(5000)))
        val validMiniGivens = "0".repeat(36)
        assertNull(QoLHelpers.parseChallengeText("ASCENT|KILLER_9X9|${"0".repeat(81)}|10|0"))
        assertNull(QoLHelpers.parseChallengeText("ASCENT|MINI_6X6|$validMiniGivens|9999999|0"))
        assertNull(QoLHelpers.parseChallengeText("ASCENT|MINI_6X6|$validMiniGivens|100|1000"))

        val sparseDiag = IntArray(81).apply { for (i in 0 until 11) this[i] = (i % 9) + 1 }
        assertTrue(QoLHelpers.validateCustomPuzzle(sparseDiag, SudokuVariant.DIAGONAL_9X9) is CustomPuzzleValidation.Invalid)

        val sparseMini = IntArray(36).apply { for (i in 0 until 7) this[i] = (i % 6) + 1 }
        assertTrue(QoLHelpers.validateCustomPuzzle(sparseMini, SudokuVariant.MINI_6X6) is CustomPuzzleValidation.Invalid)
    }

    @Test
    fun shareResultCardContainsStatsWithoutSolutionDigits() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.CLASSIC_9X9, Difficulty.HARD, seed = 123L)
        val text = QoLHelpers.buildShareResultText(
            puzzle = puzzle,
            elapsedSeconds = 185L,
            mistakes = 0,
            hintsUsed = 0
        )
        assertTrue(text.contains("AscentDooku"))
        assertTrue(text.contains("03:05"))
        assertTrue(text.contains("Flawless Pure Logic"))
    }

    @Test
    fun repositoryCellColorsAndCheckpointRoundTrip() {
        val colors = mapOf(0 to 1, 15 to 4, 80 to 5)
        val encodedColors = SudokuRepository.encodeCellColors(colors)
        assertEquals(colors, SudokuRepository.decodeCellColors(encodedColors))

        val cp = BoardCheckpoint(
            board = IntArray(81) { if (it % 10 == 0) (it % 9) + 1 else 0 },
            notes = mapOf(1 to setOf(2, 4, 9), 5 to setOf(1, 3)),
            cellColors = colors
        )
        val encodedCp = SudokuRepository.encodeCheckpoint(cp)
        val decodedCp = SudokuRepository.decodeCheckpoint(encodedCp)
        assertNotNull(decodedCp)
        assertArrayEquals(cp.board, decodedCp!!.board)
        assertEquals(cp.notes, decodedCp.notes)
        assertEquals(cp.cellColors, decodedCp.cellColors)
    }
}
