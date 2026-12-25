package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import kotlin.random.Random

object SudokuSolver {

    const val SEARCH_TRUNCATED = -1

    fun solve(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList(),
        random: Random? = null,
        maxSteps: Int = 250_000
    ): IntArray? {
        val work = board.copyOf()
        val cageByCell = buildCageMap(variant.cellCount, cages)
        val steps = IntArray(1)
        return if (backtrackSingle(work, variant, cageByCell, random, maxSteps, steps)) work else null
    }

    fun countSolutions(
        board: IntArray,
        variant: SudokuVariant,
        cages: List<KillerCage> = emptyList(),
        limit: Int = 2,
        maxSteps: Int = 120_000
    ): Int {
        val work = board.copyOf()
        val cageByCell = buildCageMap(variant.cellCount, cages)
        val counter = IntArray(3) // [solutionsFound, stepsUsed, truncatedFlag]
        backtrackCount(work, variant, cageByCell, limit, maxSteps, counter)
        return if (counter[2] != 0 && counter[0] < limit) SEARCH_TRUNCATED else counter[0]
    }

    private fun buildCageMap(cellCount: Int, cages: List<KillerCage>): Array<KillerCage?> {
        val map = arrayOfNulls<KillerCage>(cellCount)
        for (cage in cages) {
            for (cell in cage.cells) {
                if (cell in 0 until cellCount) {
                    map[cell] = cage
                }
            }
        }
        return map
    }

    private fun findBestCell(
        board: IntArray,
        variant: SudokuVariant,
        cageByCell: Array<KillerCage?>
    ): Pair<Int, Int> {
        val n = variant.gridSize
        var bestIdx = -1
        var bestMask = 0
        var bestCount = Int.MAX_VALUE

        for (i in board.indices) {
            if (board[i] != 0) continue
            val mask = candidateMask(board, i, variant, cageByCell[i])
            val count = Integer.bitCount(mask)
            if (count == 0) return i to 0
            if (count < bestCount) {
                bestCount = count
                bestIdx = i
                bestMask = mask
                if (count == 1) break
            }
        }
        return bestIdx to bestMask
    }

    private fun backtrackSingle(
        board: IntArray,
        variant: SudokuVariant,
        cageByCell: Array<KillerCage?>,
        random: Random?,
        maxSteps: Int,
        steps: IntArray
    ): Boolean {
        if (steps[0] >= maxSteps) return false
        steps[0]++
        val (cell, mask) = findBestCell(board, variant, cageByCell)
        if (cell == -1) return true // Solved
        if (mask == 0) return false

        val digits = maskToDigits(mask, variant.gridSize)
        if (random != null && digits.size > 1) {
            digits.shuffle(random)
        }
        for (d in digits) {
            board[cell] = d
            if (backtrackSingle(board, variant, cageByCell, random, maxSteps, steps)) return true
            board[cell] = 0
        }
        return false
    }

    private fun backtrackCount(
        board: IntArray,
        variant: SudokuVariant,
        cageByCell: Array<KillerCage?>,
        limit: Int,
        maxSteps: Int,
        counter: IntArray
    ) {
        if (counter[0] >= limit) return
        if (counter[1] >= maxSteps) {
            counter[2] = 1
            return
        }
        counter[1]++

        val (cell, mask) = findBestCell(board, variant, cageByCell)
        if (cell == -1) {
            counter[0]++
            return
        }
        if (mask == 0) return

        val n = variant.gridSize
        for (d in 1..n) {
            if ((mask and (1 shl d)) == 0) continue
            board[cell] = d
            backtrackCount(board, variant, cageByCell, limit, maxSteps, counter)
            board[cell] = 0
            if (counter[0] >= limit || counter[2] != 0) return
        }
    }

    private fun candidateMask(
        board: IntArray,
        index: Int,
        variant: SudokuVariant,
        cage: KillerCage?
    ): Int {
        val n = variant.gridSize
        val r = index / n
        val c = index % n
        var used = 0

        for (i in 0 until n) {
            val rv = board[r * n + i]
            if (rv != 0) used = used or (1 shl rv)
            val cv = board[i * n + c]
            if (cv != 0) used = used or (1 shl cv)
        }

        val sr = (r / variant.boxRows) * variant.boxRows
        val sc = (c / variant.boxCols) * variant.boxCols
        for (br in sr until sr + variant.boxRows) {
            for (bc in sc until sc + variant.boxCols) {
                val bv = board[br * n + bc]
                if (bv != 0) used = used or (1 shl bv)
            }
        }

        if (variant == SudokuVariant.DIAGONAL_9X9) {
            if (r == c) {
                for (i in 0 until n) {
                    val dv = board[i * n + i]
                    if (dv != 0) used = used or (1 shl dv)
                }
            }
            if (r + c == n - 1) {
                for (i in 0 until n) {
                    val dv = board[i * n + (n - 1 - i)]
                    if (dv != 0) used = used or (1 shl dv)
                }
            }
        }

        val fullMask = ((1 shl (n + 1)) - 2) // bits 1..n
        var avail = fullMask and used.inv()

        if (variant == SudokuVariant.KILLER_9X9 && cage != null && avail != 0) {
            var cageUsed = 0
            var placedSum = 0
            var otherEmpty = 0
            for (cell in cage.cells) {
                if (cell == index) continue
                val v = board[cell]
                if (v == 0) {
                    otherEmpty++
                } else {
                    cageUsed = cageUsed or (1 shl v)
                    placedSum += v
                }
            }
            avail = avail and cageUsed.inv()
            if (avail == 0) return 0

            val remSum = cage.sum - placedSum
            if (otherEmpty == 0) {
                return if (remSum in 1..n && (avail and (1 shl remSum)) != 0) (1 shl remSum) else 0
            }

            var filtered = 0
            for (d in 1..n) {
                if ((avail and (1 shl d)) == 0) continue
                val remAfter = remSum - d
                if (remAfter <= 0) continue
                val maskWithD = cageUsed or (1 shl d)

                var minSum = 0
                var minCnt = 0
                for (x in 1..n) {
                    if ((maskWithD and (1 shl x)) == 0) {
                        minSum += x
                        minCnt++
                        if (minCnt == otherEmpty) break
                    }
                }
                if (minCnt < otherEmpty || remAfter < minSum) continue

                var maxSum = 0
                var maxCnt = 0
                for (x in n downTo 1) {
                    if ((maskWithD and (1 shl x)) == 0) {
                        maxSum += x
                        maxCnt++
                        if (maxCnt == otherEmpty) break
                    }
                }
                if (remAfter <= maxSum) {
                    filtered = filtered or (1 shl d)
                }
            }
            avail = filtered
        }

        return avail
    }

    private fun maskToDigits(mask: Int, n: Int): MutableList<Int> {
        val list = ArrayList<Int>(n)
        for (d in 1..n) {
            if ((mask and (1 shl d)) != 0) list.add(d)
        }
        return list
    }
}
