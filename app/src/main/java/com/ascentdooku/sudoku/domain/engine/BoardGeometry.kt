package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant

object BoardGeometry {

    fun rowOf(index: Int, gridSize: Int): Int = index / gridSize
    fun colOf(index: Int, gridSize: Int): Int = index % gridSize
    fun indexOf(row: Int, col: Int, gridSize: Int): Int = row * gridSize + col

    fun boxOf(row: Int, col: Int, variant: SudokuVariant): Int =
        (row / variant.boxRows) * (variant.gridSize / variant.boxCols) + (col / variant.boxCols)

    fun isOnMainDiagonal(row: Int, col: Int): Boolean = row == col
    fun isOnAntiDiagonal(row: Int, col: Int, gridSize: Int): Boolean = row + col == gridSize - 1

    fun isOnAnyDiagonal(index: Int, variant: SudokuVariant): Boolean {
        if (variant != SudokuVariant.DIAGONAL_9X9) return false
        val r = rowOf(index, variant.gridSize)
        val c = colOf(index, variant.gridSize)
        return isOnMainDiagonal(r, c) || isOnAntiDiagonal(r, c, variant.gridSize)
    }

    fun formatCellLabel(index: Int, gridSize: Int): String =
        "R${rowOf(index, gridSize) + 1}C${colOf(index, gridSize) + 1}"

    fun rowCells(row: Int, gridSize: Int): List<Int> = List(gridSize) { col -> indexOf(row, col, gridSize) }
    fun colCells(col: Int, gridSize: Int): List<Int> = List(gridSize) { row -> indexOf(row, col, gridSize) }

    fun boxCells(boxIndex: Int, variant: SudokuVariant): List<Int> {
        val boxesPerRow = variant.gridSize / variant.boxCols
        val startRow = (boxIndex / boxesPerRow) * variant.boxRows
        val startCol = (boxIndex % boxesPerRow) * variant.boxCols
        return ArrayList<Int>(variant.gridSize).apply {
            for (r in startRow until startRow + variant.boxRows) {
                for (c in startCol until startCol + variant.boxCols) add(indexOf(r, c, variant.gridSize))
            }
        }
    }

    fun mainDiagonalCells(gridSize: Int): List<Int> = List(gridSize) { i -> indexOf(i, i, gridSize) }
    fun antiDiagonalCells(gridSize: Int): List<Int> = List(gridSize) { i -> indexOf(i, gridSize - 1 - i, gridSize) }

    data class NamedUnit(val name: String, val cells: List<Int>)

    fun allUnits(
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList(),
        includeCages: Boolean = false
    ): List<NamedUnit> = buildList {
        val n = variant.gridSize
        for (r in 0 until n) add(NamedUnit("Row ${r + 1}", rowCells(r, n)))
        for (c in 0 until n) add(NamedUnit("Column ${c + 1}", colCells(c, n)))
        for (b in 0 until n) add(NamedUnit("Box ${b + 1}", boxCells(b, variant)))
        if (variant == SudokuVariant.DIAGONAL_9X9) {
            add(NamedUnit("Main Diagonal", mainDiagonalCells(n)))
            add(NamedUnit("Anti-Diagonal", antiDiagonalCells(n)))
        }
        if (includeCages && variant == SudokuVariant.KILLER_9X9) {
            cages.forEach { add(NamedUnit("Cage (sum ${it.sum})", it.cells)) }
        }
    }

    fun peersOf(index: Int, variant: SudokuVariant, cages: List<KillerCage> = emptyList()): Set<Int> {
        val n = variant.gridSize
        val r = rowOf(index, n)
        val c = colOf(index, n)
        val peers = LinkedHashSet<Int>(n * 3)
        peers.addAll(rowCells(r, n))
        peers.addAll(colCells(c, n))
        peers.addAll(boxCells(boxOf(r, c, variant), variant))
        if (variant == SudokuVariant.DIAGONAL_9X9) {
            if (isOnMainDiagonal(r, c)) peers.addAll(mainDiagonalCells(n))
            if (isOnAntiDiagonal(r, c, n)) peers.addAll(antiDiagonalCells(n))
        }
        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            cageForCell(index, cages)?.let { peers.addAll(it.cells) }
        }
        peers.remove(index)
        return peers
    }

    fun cageForCell(index: Int, cages: List<KillerCage>): KillerCage? = cages.firstOrNull { index in it.cells }

    private fun extremeSum(mask: Int, count: Int, digits: IntProgression): Int? {
        var sum = 0
        var added = 0
        for (d in digits) {
            if ((mask and (1 shl d)) == 0) {
                sum += d
                if (++added == count) return sum
            }
        }
        return null
    }

    fun isPlacementValid(
        board: IntArray,
        index: Int,
        digit: Int,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Boolean {
        val n = variant.gridSize
        if (digit !in 1..n) return false
        val r = rowOf(index, n)
        val c = colOf(index, n)

        for (i in 0 until n) {
            val rowIdx = indexOf(r, i, n)
            if (rowIdx != index && board[rowIdx] == digit) return false
            val colIdx = indexOf(i, c, n)
            if (colIdx != index && board[colIdx] == digit) return false
        }

        val startRow = (r / variant.boxRows) * variant.boxRows
        val startCol = (c / variant.boxCols) * variant.boxCols
        for (br in startRow until startRow + variant.boxRows) {
            for (bc in startCol until startCol + variant.boxCols) {
                val idx = indexOf(br, bc, n)
                if (idx != index && board[idx] == digit) return false
            }
        }

        if (variant == SudokuVariant.DIAGONAL_9X9) {
            if (isOnMainDiagonal(r, c)) {
                for (i in 0 until n) {
                    val idx = indexOf(i, i, n)
                    if (idx != index && board[idx] == digit) return false
                }
            }
            if (isOnAntiDiagonal(r, c, n)) {
                for (i in 0 until n) {
                    val idx = indexOf(i, n - 1 - i, n)
                    if (idx != index && board[idx] == digit) return false
                }
            }
        }

        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            val cage = cageForCell(index, cages) ?: return true
            var currentSum = digit
            var emptyCount = 0
            var mask = 1 shl digit
            for (cell in cage.cells) {
                if (cell == index) continue
                val v = board[cell]
                if (v == 0) {
                    emptyCount++
                } else {
                    if ((mask and (1 shl v)) != 0) return false
                    mask = mask or (1 shl v)
                    currentSum += v
                }
            }
            if (currentSum > cage.sum) return false
            if (emptyCount == 0) return currentSum == cage.sum
            val rem = cage.sum - currentSum
            val minSum = extremeSum(mask, emptyCount, 1..n) ?: return false
            val maxSum = extremeSum(mask, emptyCount, n downTo 1) ?: return false
            if (rem !in minSum..maxSum) return false
        }

        return true
    }

    fun candidatesForCell(
        board: IntArray,
        index: Int,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Set<Int> {
        if (board[index] != 0) return emptySet()
        return (1..variant.gridSize).filterTo(LinkedHashSet()) { isPlacementValid(board, index, it, variant, cages) }
    }

    fun computeAllCandidates(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Map<Int, Set<Int>> = LinkedHashMap<Int, Set<Int>>().apply {
        for (i in board.indices) if (board[i] == 0) put(i, candidatesForCell(board, i, variant, cages))
    }

    fun findConflicts(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Set<Int> = HashSet<Int>().apply {
        for (i in board.indices) {
            val v = board[i]
            if (v != 0 && !isPlacementValid(board, i, v, variant, cages)) add(i)
        }
    }

    fun isBoardSolved(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Boolean {
        if (board.size != variant.cellCount) return false
        return board.indices.all { i ->
            val v = board[i]
            v in 1..variant.gridSize && isPlacementValid(board, i, v, variant, cages)
        }
    }
}
