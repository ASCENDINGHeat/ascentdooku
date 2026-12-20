package com.ascentdooku.sudoku.ui.screens.game

import com.ascentdooku.sudoku.data.repository.BoardCheckpoint

internal data class BoardSnapshotEntry(
    val prevBoard: IntArray,
    val newBoard: IntArray,
    val prevNotes: Map<Int, Set<Int>>,
    val newNotes: Map<Int, Set<Int>>,
    val prevCellColors: Map<Int, Int>,
    val newCellColors: Map<Int, Int>,
    val focusCell: Int?
)

internal class GameHistory(private val maxSize: Int = 150) {
    private val undoStack = ArrayDeque<BoardSnapshotEntry>()
    private val redoStack = ArrayDeque<BoardSnapshotEntry>()

    var checkpoint: BoardCheckpoint? = null

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(
        prevBoard: IntArray,
        newBoard: IntArray,
        prevNotes: Map<Int, Set<Int>>,
        newNotes: Map<Int, Set<Int>>,
        prevColors: Map<Int, Int>,
        newColors: Map<Int, Int>,
        focusCell: Int?
    ) {
        undoStack.addLast(
            BoardSnapshotEntry(
                prevBoard = prevBoard.copyOf(),
                newBoard = newBoard.copyOf(),
                prevNotes = prevNotes.mapValues { it.value.toSet() },
                newNotes = newNotes.mapValues { it.value.toSet() },
                prevCellColors = prevColors.toMap(),
                newCellColors = newColors.toMap(),
                focusCell = focusCell
            )
        )
        if (undoStack.size > maxSize) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(): BoardSnapshotEntry? {
        if (undoStack.isEmpty()) return null
        val entry = undoStack.removeLast()
        redoStack.addLast(entry)
        return entry
    }

    fun redo(): BoardSnapshotEntry? {
        if (redoStack.isEmpty()) return null
        val entry = redoStack.removeLast()
        undoStack.addLast(entry)
        return entry
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        checkpoint = null
    }

    /** Finds the most recent board snapshot with zero wrong placements compared to [solution]. */
    fun findLastSafeState(solution: IntArray): SafeSnapshot? {
        fun isSafe(board: IntArray): Boolean =
            board.size == solution.size && board.indices.all { i -> board[i] == 0 || board[i] == solution[i] }

        for (i in undoStack.indices.reversed()) {
            val e = undoStack[i]
            if (isSafe(e.newBoard)) {
                return SafeSnapshot(e.newBoard.copyOf(), e.newNotes.mapValues { it.value.toSet() }, e.newCellColors.toMap(), e.focusCell)
            }
            if (isSafe(e.prevBoard)) {
                return SafeSnapshot(e.prevBoard.copyOf(), e.prevNotes.mapValues { it.value.toSet() }, e.prevCellColors.toMap(), e.focusCell)
            }
        }
        return null
    }

    /** Builds a deduplicated sequence of board frames from [initialGivens] to [finalBoard] for Post-Game Replay. */
    fun buildReplayFrames(initialGivens: IntArray, finalBoard: IntArray): List<IntArray> {
        val frames = ArrayList<IntArray>(undoStack.size + 2)
        frames.add(initialGivens.copyOf())
        for (entry in undoStack) {
            if (!frames.last().contentEquals(entry.newBoard)) {
                frames.add(entry.newBoard.copyOf())
            }
        }
        if (finalBoard.isNotEmpty() && !frames.last().contentEquals(finalBoard)) {
            frames.add(finalBoard.copyOf())
        }
        return frames
    }
}

internal data class SafeSnapshot(
    val board: IntArray,
    val notes: Map<Int, Set<Int>>,
    val cellColors: Map<Int, Int>,
    val focusCell: Int?
)
