package com.ascentdooku.sudoku

import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.engine.SudokuGenerator
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.screens.game.BoardMutationOps
import com.ascentdooku.sudoku.ui.screens.game.GameHistory
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameHistoryAndOpsTest {

    private val miniPuzzle = SudokuPuzzle(
        id = "test_mini",
        variant = SudokuVariant.MINI_6X6,
        difficulty = Difficulty.EASY,
        givens = IntArray(36).apply { this[0] = 1 },
        solution = IntArray(36) { (it % 6) + 1 },
        cages = emptyList(),
        dailyDate = null
    )

    @Test
    fun historyPushUndoRedoAndMaxCap() {
        val history = GameHistory(maxSize = 2)
        val b0 = IntArray(36)
        val b1 = IntArray(36).apply { this[1] = 2 }
        val b2 = IntArray(36).apply { this[1] = 2; this[2] = 3 }
        val b3 = IntArray(36).apply { this[1] = 2; this[2] = 3; this[3] = 4 }

        history.push(b0, b1, emptyMap(), emptyMap(), emptyMap(), emptyMap(), 1)
        history.push(b1, b2, emptyMap(), emptyMap(), emptyMap(), emptyMap(), 2)
        history.push(b2, b3, emptyMap(), emptyMap(), emptyMap(), emptyMap(), 3)

        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        val u1 = history.undo()
        assertNotNull(u1)
        assertArrayEquals(b2, u1!!.prevBoard)
        assertTrue(history.canRedo)

        val u2 = history.undo()
        assertNotNull(u2)
        assertArrayEquals(b1, u2!!.prevBoard)
        // Oldest entry (b0->b1) was evicted due to maxSize = 2
        assertNull(history.undo())

        val r1 = history.redo()
        assertNotNull(r1)
        assertArrayEquals(b2, r1!!.newBoard)
    }

    @Test
    fun placeDigitStripsPeerNotesAndEraseSkipsGivens() {
        val board = miniPuzzle.givens.copyOf()
        val notes = mapOf(1 to setOf(2, 3), 2 to setOf(2, 4), 7 to setOf(2))

        val (placedBoard, strippedNotes) = BoardMutationOps.placeDigit(
            board = board,
            notes = notes,
            cell = 1,
            digit = 2,
            puzzle = miniPuzzle,
            autoRemoveNotes = true
        )
        assertEquals(2, placedBoard[1])
        assertFalse(1 in strippedNotes)
        assertEquals(setOf(4), strippedNotes[2])
        assertFalse(7 in strippedNotes)

        // Erase cell 0 (given) and cell 1 (user-placed): cell 0 must remain intact
        val erased = BoardMutationOps.eraseCells(placedBoard, miniPuzzle.givens, strippedNotes, setOf(0, 1))
        assertNotNull(erased)
        assertEquals(1, erased!!.first[0])
        assertEquals(0, erased.first[1])
    }

    @Test
    fun toggleNotesBatchAddsAndRemovesUniformly() {
        val board = miniPuzzle.givens.copyOf()
        val added = BoardMutationOps.toggleNotesBatch(board, miniPuzzle.givens, emptyMap(), setOf(0, 1, 2), 5)
        assertNotNull(added)
        assertFalse(0 in added!!) // cell 0 is a given
        assertEquals(setOf(5), added[1])
        assertEquals(setOf(5), added[2])

        // Toggling again when all editable empty targets already contain 5 removes it
        val removed = BoardMutationOps.toggleNotesBatch(board, miniPuzzle.givens, added, setOf(1, 2), 5)
        assertNotNull(removed)
        assertTrue(removed!!.isEmpty())
    }

    @Test
    fun findLastSafeStateAndReplayFramesWork() {
        val history = GameHistory()
        val b0 = miniPuzzle.givens.copyOf()
        val b1 = b0.copyOf().apply { this[1] = miniPuzzle.solution[1] } // safe
        val b2 = b1.copyOf().apply { this[2] = (miniPuzzle.solution[2] % 6) + 1 } // wrong

        history.push(b0, b1, emptyMap(), emptyMap(), emptyMap(), emptyMap(), 1)
        history.push(b1, b2, emptyMap(), emptyMap(), emptyMap(), emptyMap(), 2)

        val safe = history.findLastSafeState(miniPuzzle.solution)
        assertNotNull(safe)
        assertArrayEquals(b1, safe!!.board)

        val frames = history.buildReplayFrames(b0, b2)
        assertEquals(3, frames.size)
        assertArrayEquals(b0, frames[0])
        assertArrayEquals(b1, frames[1])
        assertArrayEquals(b2, frames[2])
    }

    @Test
    fun challengeRoundTripAndCustomGraderWork() {
        val puzzle = SudokuGenerator.generate(SudokuVariant.MINI_6X6, Difficulty.EASY)
        val shared = QoLHelpers.buildChallengeText(puzzle, elapsedSeconds = 135L, mistakes = 1)
        val parsed = QoLHelpers.parseChallengeText(shared)
        assertNotNull(parsed)
        assertEquals(SudokuVariant.MINI_6X6, parsed!!.variant)
        assertArrayEquals(puzzle.givens, parsed.givens)
        assertEquals(135L, parsed.target.targetSeconds)
        assertEquals(1, parsed.target.targetMistakes)

        val grade = QoLHelpers.gradeCustomPuzzle(puzzle.givens, puzzle.solution, puzzle.variant)
        assertTrue(grade.estimatedDifficulty in SudokuVariant.MINI_6X6.supportedDifficulties)
    }

    @Test
    fun toggleCellColorFillSinglesAndApplyEliminationsWork() {
        val colored = BoardMutationOps.toggleCellColor(emptyMap(), setOf(1, 2), 3)
        assertEquals(mapOf(1 to 3, 2 to 3), colored)
        val cleared = BoardMutationOps.toggleCellColor(colored!!, setOf(1, 2), 3)
        assertEquals(emptyMap<Int, Int>(), cleared)

        val puzzle = SudokuGenerator.generate(SudokuVariant.MINI_6X6, Difficulty.EASY, seed = 21L)
        val almostSolved = puzzle.solution.copyOf()
        val lastCell = 35
        almostSolved[lastCell] = 0
        val singleRes = BoardMutationOps.fillNakedSingles(almostSolved, emptyMap(), puzzle, autoRemoveNotes = true)
        assertNotNull(singleRes)
        assertEquals(1, singleRes!!.placedCount)
        assertEquals(puzzle.solution[lastCell], singleRes.board[lastCell])

        val bootstrapped = BoardMutationOps.applyCandidateEliminations(
            board = almostSolved,
            notes = emptyMap(),
            eliminations = mapOf(lastCell to setOf(puzzle.solution[lastCell])),
            puzzle = puzzle
        )
        assertFalse(bootstrapped.containsKey(lastCell))

        val initialNotes = mapOf(lastCell to setOf(1, 2, 3))
        val trimmed = BoardMutationOps.applyCandidateEliminations(
            board = almostSolved,
            notes = initialNotes,
            eliminations = mapOf(lastCell to setOf(2)),
            puzzle = puzzle
        )
        assertEquals(setOf(1, 3), trimmed[lastCell])
    }
}
