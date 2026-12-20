package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant

object BoardGeometry {

    fun rowOf(index: Int, gridSize: Int): Int = index / gridSize

    fun colOf(index: Int, gridSize: Int): Int = index % gridSize

    fun indexOf(row: Int, col: Int, gridSize: Int): Int = row * gridSize + col

    fun boxOf(row: Int, col: Int, variant: SudokuVariant): Int {
        val boxesPerRow = variant.gridSize / variant.boxCols
        return (row / variant.boxRows) * boxesPerRow + (col / variant.boxCols)
    }

    fun isOnMainDiagonal(row: Int, col: Int): Boolean = row == col

    fun isOnAntiDiagonal(row: Int, col: Int, gridSize: Int): Boolean = row + col == gridSize - 1

    fun isOnAnyDiagonal(index: Int, variant: SudokuVariant): Boolean {
        if (variant != SudokuVariant.DIAGONAL_9X9) return false
        val r = rowOf(index, variant.gridSize)
        val c = colOf(index, variant.gridSize)
        return isOnMainDiagonal(r, c) || isOnAntiDiagonal(r, c, variant.gridSize)
    }

    fun formatCellLabel(index: Int, gridSize: Int): String {
        val r = rowOf(index, gridSize) + 1
        val c = colOf(index, gridSize) + 1
        return "R${r}C${c}"
    }

    fun rowCells(row: Int, gridSize: Int): List<Int> =
        List(gridSize) { col -> indexOf(row, col, gridSize) }

    fun colCells(col: Int, gridSize: Int): List<Int> =
        List(gridSize) { row -> indexOf(row, col, gridSize) }

    fun boxCells(boxIndex: Int, variant: SudokuVariant): List<Int> {
        val boxesPerRow = variant.gridSize / variant.boxCols
        val startRow = (boxIndex / boxesPerRow) * variant.boxRows
        val startCol = (boxIndex % boxesPerRow) * variant.boxCols
        val result = ArrayList<Int>(variant.gridSize)
        for (r in startRow until startRow + variant.boxRows) {
            for (c in startCol until startCol + variant.boxCols) {
                result.add(indexOf(r, c, variant.gridSize))
            }
        }
        return result
    }

    fun mainDiagonalCells(gridSize: Int): List<Int> =
        List(gridSize) { i -> indexOf(i, i, gridSize) }

    fun antiDiagonalCells(gridSize: Int): List<Int> =
        List(gridSize) { i -> indexOf(i, gridSize - 1 - i, gridSize) }

    data class NamedUnit(val name: String, val cells: List<Int>)

    fun allUnits(variant: SudokuVariant, cages: List<KillerCage> = emptyList()): List<NamedUnit> {
        val units = mutableListOf<NamedUnit>()
        for (r in 0 until variant.gridSize) {
            units.add(NamedUnit("Row ${r + 1}", rowCells(r, variant.gridSize)))
        }
        for (c in 0 until variant.gridSize) {
            units.add(NamedUnit("Column ${c + 1}", colCells(c, variant.gridSize)))
        }
        for (b in 0 until variant.gridSize) {
            units.add(NamedUnit("Box ${b + 1}", boxCells(b, variant)))
        }
        if (variant == SudokuVariant.DIAGONAL_9X9) {
            units.add(NamedUnit("Main Diagonal", mainDiagonalCells(variant.gridSize)))
            units.add(NamedUnit("Anti-Diagonal", antiDiagonalCells(variant.gridSize)))
        }
        if (variant == SudokuVariant.KILLER_9X9) {
            cages.forEach { cage ->
                units.add(NamedUnit("Cage (sum ${cage.sum})", cage.cells))
            }
        }
        return units
    }

    fun peersOf(
        index: Int,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Set<Int> {
        val n = variant.gridSize
        val r = rowOf(index, n)
        val c = colOf(index, n)
        val b = boxOf(r, c, variant)
        val peers = LinkedHashSet<Int>(n * 3)
        peers.addAll(rowCells(r, n))
        peers.addAll(colCells(c, n))
        peers.addAll(boxCells(b, variant))
        if (variant == SudokuVariant.DIAGONAL_9X9) {
            if (isOnMainDiagonal(r, c)) peers.addAll(mainDiagonalCells(n))
            if (isOnAntiDiagonal(r, c, n)) peers.addAll(antiDiagonalCells(n))
        }
        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            val cage = cages.firstOrNull { index in it.cells }
            if (cage != null) {
                peers.addAll(cage.cells)
            }
        }
        peers.remove(index)
        return peers
    }

    fun cageForCell(index: Int, cages: List<KillerCage>): KillerCage? =
        cages.firstOrNull { index in it.cells }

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

        // Row & column check
        for (i in 0 until n) {
            val rowIdx = indexOf(r, i, n)
            if (rowIdx != index && board[rowIdx] == digit) return false
            val colIdx = indexOf(i, c, n)
            if (colIdx != index && board[colIdx] == digit) return false
        }

        // Box check
        val startRow = (r / variant.boxRows) * variant.boxRows
        val startCol = (c / variant.boxCols) * variant.boxCols
        for (br in startRow until startRow + variant.boxRows) {
            for (bc in startCol until startCol + variant.boxCols) {
                val idx = indexOf(br, bc, n)
                if (idx != index && board[idx] == digit) return false
            }
        }

        // Diagonal check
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

        // Killer cage check
        if (variant == SudokuVariant.KILLER_9X9 && cages.isNotEmpty()) {
            val cage = cageForCell(index, cages)
            if (cage != null) {
                var currentSum = digit
                var emptyCount = 0
                val usedMask = 1 shl digit
                var mask = usedMask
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
                if (emptyCount == 0 && currentSum != cage.sum) return false
                if (emptyCount > 0) {
                    // Check min and max possible sum with remaining distinct digits
                    val rem = cage.sum - currentSum
                    var minSum = 0
                    var minAdded = 0
                    for (d in 1..n) {
                        if ((mask and (1 shl d)) == 0) {
                            minSum += d
                            minAdded++
                            if (minAdded == emptyCount) break
                        }
                    }
                    if (minAdded < emptyCount || rem < minSum) return false

                    var maxSum = 0
                    var maxAdded = 0
                    for (d in n downTo 1) {
                        if ((mask and (1 shl d)) == 0) {
                            maxSum += d
                            maxAdded++
                            if (maxAdded == emptyCount) break
                        }
                    }
                    if (rem > maxSum) return false
                }
            }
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
        val result = LinkedHashSet<Int>()
        for (d in 1..variant.gridSize) {
            if (isPlacementValid(board, index, d, variant, cages)) {
                result.add(d)
            }
        }
        return result
    }

    fun computeAllCandidates(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Map<Int, Set<Int>> {
        val map = LinkedHashMap<Int, Set<Int>>()
        for (i in board.indices) {
            if (board[i] == 0) {
                map[i] = candidatesForCell(board, i, variant, cages)
            }
        }
        return map
    }

    fun findConflicts(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Set<Int> {
        val conflicts = HashSet<Int>()
        for (i in board.indices) {
            val v = board[i]
            if (v != 0 && !isPlacementValid(board, i, v, variant, cages)) {
                conflicts.add(i)
            }
        }
        return conflicts
    }

    fun isBoardSolved(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList()
    ): Boolean {
        if (board.size != variant.cellCount) return false
        for (i in board.indices) {
            val v = board[i]
            if (v !in 1..variant.gridSize) return false
            if (!isPlacementValid(board, i, v, variant, cages)) return false
        }
        return true
    }
}
