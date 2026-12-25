package com.ascentdooku.sudoku.domain.engine

import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import kotlin.random.Random

object SudokuGenerator {

    fun generate(
        variant: SudokuVariant,
        difficulty: Difficulty,
        seed: Long = System.nanoTime(),
        dailyDate: String? = null,
        checkCancelled: () -> Unit = {}
    ): SudokuPuzzle {
        val effectiveDifficulty = if (difficulty in variant.supportedDifficulties) {
            difficulty
        } else {
            variant.supportedDifficulties.last()
        }
        val random = Random(seed)
        val solution = generateSolvedBoard(variant, random)
        val cages = if (variant == SudokuVariant.KILLER_9X9) {
            generateKillerCages(solution, random)
        } else {
            emptyList()
        }
        val givens = carveClues(solution, variant, effectiveDifficulty, cages, random, checkCancelled)
        val id = dailyDate?.let { "daily_$it" } ?: "${variant.name}_${effectiveDifficulty.name}_$seed"
        return SudokuPuzzle(
            id = id,
            variant = variant,
            difficulty = effectiveDifficulty,
            givens = givens,
            solution = solution,
            cages = cages,
            dailyDate = dailyDate
        )
    }

    /**
     * Generates a deterministic Daily Puzzle for an ISO date string like "2026-12-20".
     * Rotates through variants and difficulties gracefully by day of week.
     */
    fun generateDaily(isoDate: String, checkCancelled: () -> Unit = {}): SudokuPuzzle {
        val seed = isoDate.fold(0x517CC1B727220A95L) { acc, ch ->
            (acc * 31L) xor (ch.code.toLong() shl 7) xor (acc ushr 13)
        }
        val dayHash = kotlin.math.abs((seed % 7).toInt())
        val (variant, difficulty) = when (dayHash) {
            0 -> SudokuVariant.CLASSIC_9X9 to Difficulty.MEDIUM
            1 -> SudokuVariant.DIAGONAL_9X9 to Difficulty.MEDIUM
            2 -> SudokuVariant.CLASSIC_9X9 to Difficulty.HARD
            3 -> SudokuVariant.KILLER_9X9 to Difficulty.EASY
            4 -> SudokuVariant.MINI_6X6 to Difficulty.HARD
            5 -> SudokuVariant.DIAGONAL_9X9 to Difficulty.HARD
            else -> SudokuVariant.CLASSIC_9X9 to Difficulty.EXPERT
        }
        return generate(variant = variant, difficulty = difficulty, seed = seed, dailyDate = isoDate, checkCancelled = checkCancelled)
    }

    private fun generateSolvedBoard(variant: SudokuVariant, random: Random): IntArray {
        val empty = IntArray(variant.cellCount)
        // Seed first row with a shuffled permutation for Classic / Killer / Mini
        val firstRow = (1..variant.gridSize).toMutableList().apply { shuffle(random) }
        for (c in 0 until variant.gridSize) {
            empty[c] = firstRow[c]
        }
        return SudokuSolver.solve(empty, variant, emptyList(), random)
            ?: SudokuSolver.solve(IntArray(variant.cellCount), variant, emptyList(), random)
            ?: error("Unable to generate solved board for $variant")
    }

    private fun generateKillerCages(solution: IntArray, random: Random): List<KillerCage> {
        val n = 9
        val visited = BooleanArray(n * n)
        val cages = mutableListOf<KillerCage>()
        val order = (0 until n * n).toMutableList().apply { shuffle(random) }
        var cageId = 1

        for (start in order) {
            if (visited[start]) continue
            val targetSize = when (random.nextInt(100)) {
                in 0..24 -> 2
                in 25..69 -> 3
                in 70..92 -> 4
                else -> 5
            }
            val cells = mutableListOf(start)
            val usedDigits = hashSetOf(solution[start])
            visited[start] = true

            while (cells.size < targetSize) {
                val frontier = mutableListOf<Int>()
                for (c in cells) {
                    val r = c / n
                    val col = c % n
                    val neighbors = listOf(
                        if (r > 0) (r - 1) * n + col else -1,
                        if (r < n - 1) (r + 1) * n + col else -1,
                        if (col > 0) r * n + (col - 1) else -1,
                        if (col < n - 1) r * n + (col + 1) else -1
                    )
                    for (nb in neighbors) {
                        if (nb >= 0 && !visited[nb] && solution[nb] !in usedDigits) {
                            frontier.add(nb)
                        }
                    }
                }
                if (frontier.isEmpty()) break
                val next = frontier[random.nextInt(frontier.size)]
                visited[next] = true
                cells.add(next)
                usedDigits.add(solution[next])
            }

            cells.sort()
            val sum = cells.sumOf { solution[it] }
            cages.add(KillerCage(id = cageId++, sum = sum, cells = cells))
        }

        // Merge awkward 1-cell cages into an adjacent small cage if digits stay distinct
        val merged = cages.toMutableList()
        var idx = 0
        while (idx < merged.size) {
            val single = merged[idx]
            if (single.cells.size == 1) {
                val cell = single.cells[0]
                val r = cell / n
                val col = cell % n
                val adj = listOf(
                    if (r > 0) (r - 1) * n + col else -1,
                    if (r < n - 1) (r + 1) * n + col else -1,
                    if (col > 0) r * n + (col - 1) else -1,
                    if (col < n - 1) r * n + (col + 1) else -1
                ).filter { it >= 0 }

                val candidateIdx = merged.indexOfFirst { other ->
                    other.id != single.id &&
                        other.cells.size <= 4 &&
                        other.cells.any { it in adj } &&
                        other.cells.none { solution[it] == solution[cell] }
                }
                if (candidateIdx >= 0) {
                    val target = merged[candidateIdx]
                    val newCells = (target.cells + cell).sorted()
                    merged[candidateIdx] = target.copy(
                        sum = target.sum + solution[cell],
                        cells = newCells
                    )
                    merged.removeAt(idx)
                    continue
                }
            }
            idx++
        }
        return merged.mapIndexed { i, cage -> cage.copy(id = i + 1) }
    }

    private fun carveClues(
        solution: IntArray,
        variant: SudokuVariant,
        difficulty: Difficulty,
        cages: List<KillerCage>,
        random: Random,
        checkCancelled: () -> Unit
    ): IntArray {
        val board = solution.copyOf()
        val targetClues = difficulty.targetClues(variant)
        val totalCells = variant.cellCount
        var currentClues = totalCells

        // Pair symmetric indices for aesthetically balanced puzzles
        val visited = BooleanArray(totalCells)
        val candidates = mutableListOf<Int>()
        for (i in 0 until totalCells) {
            if (!visited[i]) {
                candidates.add(i)
                visited[i] = true
                val sym = totalCells - 1 - i
                visited[sym] = true
            }
        }
        candidates.shuffle(random)

        // Pass 1: symmetric removal
        for (i in candidates) {
            checkCancelled()
            if (currentClues <= targetClues) break
            val sym = totalCells - 1 - i
            val indices = if (i == sym || currentClues - 2 < targetClues) listOf(i) else listOf(i, sym)
            val saved = indices.map { it to board[it] }
            for ((idx, _) in saved) board[idx] = 0

            val count = SudokuSolver.countSolutions(board, variant, cages, limit = 2, maxSteps = 50_000)
            if (count == 1) {
                currentClues -= saved.size
            } else {
                for ((idx, v) in saved) board[idx] = v
            }
        }

        // Pass 2: single-cell removal if we still have more clues than target
        if (currentClues > targetClues) {
            val remaining = board.indices.filter { board[it] != 0 }.toMutableList().apply { shuffle(random) }
            for (idx in remaining) {
                checkCancelled()
                if (currentClues <= targetClues) break
                val old = board[idx]
                board[idx] = 0
                val count = SudokuSolver.countSolutions(board, variant, cages, limit = 2, maxSteps = 45_000)
                if (count == 1) {
                    currentClues--
                } else {
                    board[idx] = old
                }
            }
        }

        return board
    }
}
