package com.ascentdooku.sudoku.ui.screens.game

import com.ascentdooku.sudoku.domain.engine.BoardGeometry
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant

internal data class NakedSinglesResult(
    val board: IntArray,
    val notes: Map<Int, Set<Int>>,
    val placedCount: Int,
    val firstCell: Int?
)

internal object BoardMutationOps {

    fun stripPeerNotes(
        notes: MutableMap<Int, Set<Int>>,
        cell: Int,
        digit: Int,
        variant: SudokuVariant,
        cages: List<KillerCage>
    ) {
        for (peer in BoardGeometry.peersOf(cell, variant, cages)) {
            val peerNotes = notes[peer] ?: continue
            if (digit in peerNotes) {
                val next = peerNotes - digit
                if (next.isEmpty()) notes.remove(peer) else notes[peer] = next
            }
        }
    }

    fun toggleCellColor(
        current: Map<Int, Int>,
        targets: Set<Int>,
        colorIndex: Int
    ): Map<Int, Int>? {
        val updated = current.toMutableMap()
        if (colorIndex <= 0 || targets.all { updated[it] == colorIndex }) {
            targets.forEach { updated.remove(it) }
        } else {
            targets.forEach { updated[it] = colorIndex }
        }
        return if (updated == current) null else updated
    }

    fun toggleNotesBatch(
        board: IntArray,
        givens: IntArray,
        notes: Map<Int, Set<Int>>,
        targets: Set<Int>,
        digit: Int
    ): Map<Int, Set<Int>>? {
        val editableEmpty = targets.filter { givens[it] == 0 && board[it] == 0 }
        if (editableEmpty.isEmpty()) return null
        val updated = notes.toMutableMap()
        val allHaveDigit = editableEmpty.all { digit in updated[it].orEmpty() }
        for (cell in editableEmpty) {
            val next = if (allHaveDigit) updated[cell].orEmpty() - digit else updated[cell].orEmpty() + digit
            if (next.isEmpty()) updated.remove(cell) else updated[cell] = next
        }
        return updated
    }

    fun placeDigit(
        board: IntArray,
        notes: Map<Int, Set<Int>>,
        cell: Int,
        digit: Int,
        puzzle: SudokuPuzzle,
        autoRemoveNotes: Boolean
    ): Pair<IntArray, Map<Int, Set<Int>>> {
        val newBoard = board.copyOf()
        newBoard[cell] = digit
        val updatedNotes = notes.toMutableMap()
        updatedNotes.remove(cell)
        if (autoRemoveNotes) {
            stripPeerNotes(updatedNotes, cell, digit, puzzle.variant, puzzle.cages)
        }
        return newBoard to updatedNotes
    }

    fun eraseCells(
        board: IntArray,
        givens: IntArray,
        notes: Map<Int, Set<Int>>,
        targets: Set<Int>
    ): Pair<IntArray, Map<Int, Set<Int>>>? {
        val editable = targets.filter { givens[it] == 0 }
        if (editable.isEmpty()) return null
        val newBoard = board.copyOf()
        val updatedNotes = notes.toMutableMap()
        var changed = false
        for (cell in editable) {
            if (newBoard[cell] != 0 || updatedNotes.containsKey(cell)) {
                newBoard[cell] = 0
                updatedNotes.remove(cell)
                changed = true
            }
        }
        return if (changed) newBoard to updatedNotes else null
    }

    fun fillNakedSingles(
        board: IntArray,
        notes: Map<Int, Set<Int>>,
        puzzle: SudokuPuzzle,
        autoRemoveNotes: Boolean
    ): NakedSinglesResult? {
        val singles = BoardGeometry.computeAllCandidates(board, puzzle.variant, puzzle.cages)
            .filter { (_, cands) -> cands.size == 1 }
        if (singles.isEmpty()) return null

        val newBoard = board.copyOf()
        val updatedNotes = notes.toMutableMap()
        var placedCount = 0
        var firstPlaced: Int? = null
        for ((cell, cands) in singles) {
            if (newBoard[cell] == 0) {
                val digit = cands.first()
                if (!BoardGeometry.isPlacementValid(newBoard, cell, digit, puzzle.variant, puzzle.cages)) continue
                newBoard[cell] = digit
                updatedNotes.remove(cell)
                if (firstPlaced == null) firstPlaced = cell
                placedCount++
                if (autoRemoveNotes) {
                    stripPeerNotes(updatedNotes, cell, digit, puzzle.variant, puzzle.cages)
                }
            }
        }
        return if (placedCount == 0) null else NakedSinglesResult(newBoard, updatedNotes, placedCount, firstPlaced)
    }

    fun applyCandidateEliminations(
        board: IntArray,
        notes: Map<Int, Set<Int>>,
        eliminations: Map<Int, Set<Int>>,
        puzzle: SudokuPuzzle
    ): Map<Int, Set<Int>> {
        val baseNotes = if (notes.isEmpty()) {
            BoardGeometry.computeAllCandidates(board, puzzle.variant, puzzle.cages).toMutableMap()
        } else {
            notes.toMutableMap()
        }
        for ((cell, removedDigits) in eliminations) {
            val current = baseNotes[cell] ?: BoardGeometry.candidatesForCell(board, cell, puzzle.variant, puzzle.cages)
            val remaining = current - removedDigits
            if (remaining.isEmpty()) baseNotes.remove(cell) else baseNotes[cell] = remaining
        }
        return baseNotes
    }
}
