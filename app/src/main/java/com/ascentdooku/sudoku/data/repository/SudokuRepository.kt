package com.ascentdooku.sudoku.data.repository

import com.ascentdooku.sudoku.data.local.DrillProgressEntity
import com.ascentdooku.sudoku.data.local.GameRecordEntity
import com.ascentdooku.sudoku.data.local.SavedGameEntity
import com.ascentdooku.sudoku.data.local.SudokuDao
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class BoardCheckpoint(
    val board: IntArray,
    val notes: Map<Int, Set<Int>>,
    val cellColors: Map<Int, Int>
)

data class SavedGameSnapshot(
    val puzzle: SudokuPuzzle,
    val currentBoard: IntArray,
    val notes: Map<Int, Set<Int>>,
    val cellColors: Map<Int, Int>,
    val checkpoint: BoardCheckpoint?,
    val elapsedSeconds: Long,
    val mistakes: Int,
    val hintsUsed: Int,
    val updatedAt: Long
)

class SudokuRepository(
    private val dao: SudokuDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    fun observeSavedGames(): Flow<List<SavedGameEntity>> = dao.observeSavedGames()
    fun observeAllRecords(): Flow<List<GameRecordEntity>> = dao.observeAllRecords()
    fun observeCompletedDailyDates(): Flow<List<String>> = dao.observeCompletedDailyDates()
    fun observeDrillProgress(): Flow<List<DrillProgressEntity>> = dao.observeDrillProgress()

    suspend fun loadSavedGame(slotKey: String): SavedGameSnapshot? = withContext(ioDispatcher) {
        val entity = dao.getSavedGame(slotKey) ?: return@withContext null
        val variant = runCatching { SudokuVariant.valueOf(entity.variantName) }.getOrNull() ?: return@withContext null
        val difficulty = runCatching { Difficulty.valueOf(entity.difficultyName) }.getOrNull() ?: return@withContext null
        val cellCount = variant.cellCount
        val maxDigit = variant.gridSize

        val givens = decodeIntArray(entity.givensCsv)
        val solution = decodeIntArray(entity.solutionCsv)
        val currentBoard = decodeIntArray(entity.currentBoardCsv)
        if (givens.size != cellCount || solution.size != cellCount || currentBoard.size != cellCount) {
            return@withContext null
        }
        if (givens.any { it !in 0..maxDigit } || solution.any { it !in 1..maxDigit } || currentBoard.any { it !in 0..maxDigit }) {
            return@withContext null
        }

        val cages = decodeCages(entity.cagesEncoded)
        if (variant == SudokuVariant.KILLER_9X9 &&
            (cages.isEmpty() || cages.any { it.cells.isEmpty() || it.cells.any { c -> c !in 0 until cellCount } })
        ) {
            return@withContext null
        }

        val notes = sanitizeNotes(decodeNotes(entity.notesEncoded), cellCount, maxDigit)
        val cellColors = sanitizeCellColors(decodeCellColors(entity.cellColorsEncoded), cellCount)
        val checkpoint = decodeCheckpoint(entity.checkpointEncoded)?.let { cp ->
            if (cp.board.size == cellCount && cp.board.all { it in 0..maxDigit }) {
                cp.copy(
                    notes = sanitizeNotes(cp.notes, cellCount, maxDigit),
                    cellColors = sanitizeCellColors(cp.cellColors, cellCount)
                )
            } else null
        }

        val puzzle = SudokuPuzzle(
            id = entity.puzzleId,
            variant = variant,
            difficulty = difficulty,
            givens = givens,
            solution = solution,
            cages = cages,
            dailyDate = entity.dailyDate
        )
        SavedGameSnapshot(
            puzzle = puzzle,
            currentBoard = currentBoard,
            notes = notes,
            cellColors = cellColors,
            checkpoint = checkpoint,
            elapsedSeconds = entity.elapsedSeconds.coerceAtLeast(0L),
            mistakes = entity.mistakes.coerceAtLeast(0),
            hintsUsed = entity.hintsUsed.coerceAtLeast(0),
            updatedAt = entity.updatedAt
        )
    }

    suspend fun saveGame(
        puzzle: SudokuPuzzle,
        currentBoard: IntArray,
        notes: Map<Int, Set<Int>>,
        cellColors: Map<Int, Int> = emptyMap(),
        checkpoint: BoardCheckpoint? = null,
        elapsedSeconds: Long,
        mistakes: Int,
        hintsUsed: Int
    ) = withContext(ioDispatcher) {
        dao.upsertSavedGame(
            SavedGameEntity(
                slotKey = puzzle.slotKey,
                puzzleId = puzzle.id,
                variantName = puzzle.variant.name,
                difficultyName = puzzle.difficulty.name,
                givensCsv = encodeIntArray(puzzle.givens),
                solutionCsv = encodeIntArray(puzzle.solution),
                currentBoardCsv = encodeIntArray(currentBoard),
                notesEncoded = encodeNotes(notes),
                cagesEncoded = encodeCages(puzzle.cages),
                dailyDate = puzzle.dailyDate,
                elapsedSeconds = elapsedSeconds,
                mistakes = mistakes,
                hintsUsed = hintsUsed,
                updatedAt = System.currentTimeMillis(),
                cellColorsEncoded = encodeCellColors(cellColors),
                checkpointEncoded = encodeCheckpoint(checkpoint)
            )
        )
    }

    suspend fun clearSavedGame(slotKey: String) = withContext(ioDispatcher) {
        dao.deleteSavedGame(slotKey)
    }

    suspend fun recordCompletion(
        puzzle: SudokuPuzzle,
        elapsedSeconds: Long,
        mistakes: Int,
        hintsUsed: Int,
        isWon: Boolean
    ) = withContext(ioDispatcher) {
        dao.insertRecord(
            GameRecordEntity(
                variantName = puzzle.variant.name,
                difficultyName = puzzle.difficulty.name,
                elapsedSeconds = elapsedSeconds,
                mistakes = mistakes,
                hintsUsed = hintsUsed,
                isWon = isWon,
                isDaily = puzzle.isDaily,
                dailyDate = puzzle.dailyDate,
                completedAt = System.currentTimeMillis()
            )
        )
        if (isWon) dao.deleteSavedGame(puzzle.slotKey)
    }

    suspend fun markDrillCompleted(guideId: String, attempts: Int) = withContext(ioDispatcher) {
        dao.upsertDrillProgress(DrillProgressEntity(guideId, System.currentTimeMillis(), attempts))
    }

    companion object {
        private fun sanitizeNotes(notes: Map<Int, Set<Int>>, cellCount: Int, maxDigit: Int): Map<Int, Set<Int>> =
            LinkedHashMap<Int, Set<Int>>().apply {
                for ((cell, digits) in notes) {
                    if (cell !in 0 until cellCount) continue
                    val validDigits = digits.filterTo(LinkedHashSet()) { it in 1..maxDigit }
                    if (validDigits.isNotEmpty()) put(cell, validDigits)
                }
            }

        private fun sanitizeCellColors(colors: Map<Int, Int>, cellCount: Int): Map<Int, Int> =
            colors.filterKeys { it in 0 until cellCount }
        private inline fun <V> decodeSemicolonMap(encoded: String, parseValue: (String) -> V?): Map<Int, V> {
            if (encoded.isBlank()) return emptyMap()
            return LinkedHashMap<Int, V>().apply {
                for (part in encoded.split(";")) {
                    val sep = part.indexOf(':')
                    if (sep <= 0) continue
                    val key = part.substring(0, sep).toIntOrNull() ?: continue
                    val value = parseValue(part.substring(sep + 1)) ?: continue
                    put(key, value)
                }
            }
        }

        fun encodeIntArray(arr: IntArray): String = arr.joinToString(",")

        fun decodeIntArray(csv: String): IntArray =
            if (csv.isBlank()) IntArray(0) else csv.split(",").mapNotNull { it.toIntOrNull() }.toIntArray()

        fun encodeNotes(notes: Map<Int, Set<Int>>): String =
            notes.entries.filter { it.value.isNotEmpty() }
                .joinToString(";") { (cell, digits) -> "$cell:${digits.sorted().joinToString(",")}" }

        fun decodeNotes(encoded: String): Map<Int, Set<Int>> = decodeSemicolonMap(encoded) { raw ->
            raw.split(",").mapNotNull { it.toIntOrNull() }.toSet().takeIf { it.isNotEmpty() }
        }

        fun encodeCages(cages: List<KillerCage>): String =
            cages.joinToString(";") { "${it.id}|${it.sum}|${it.cells.joinToString(",")}" }

        fun decodeCages(encoded: String): List<KillerCage> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { part ->
                val f = part.split("|")
                if (f.size != 3) return@mapNotNull null
                val id = f[0].toIntOrNull() ?: return@mapNotNull null
                val sum = f[1].toIntOrNull() ?: return@mapNotNull null
                val cells = f[2].split(",").mapNotNull { it.toIntOrNull() }
                if (cells.isEmpty()) return@mapNotNull null
                KillerCage(id = id, sum = sum, cells = cells)
            }
        }

        fun encodeCellColors(colors: Map<Int, Int>): String =
            colors.entries.filter { it.value > 0 }.joinToString(";") { (cell, idx) -> "$cell:$idx" }

        fun decodeCellColors(encoded: String): Map<Int, Int> = decodeSemicolonMap(encoded) { raw ->
            raw.toIntOrNull()?.takeIf { it > 0 }
        }

        fun encodeCheckpoint(cp: BoardCheckpoint?): String = cp?.let {
            "${encodeIntArray(it.board)}#${encodeNotes(it.notes)}#${encodeCellColors(it.cellColors)}"
        } ?: ""

        fun decodeCheckpoint(encoded: String): BoardCheckpoint? {
            if (encoded.isBlank()) return null
            val parts = encoded.split("#")
            if (parts.size < 2) return null
            val board = decodeIntArray(parts[0]).takeIf { it.isNotEmpty() } ?: return null
            return BoardCheckpoint(
                board = board,
                notes = decodeNotes(parts[1]),
                cellColors = if (parts.size >= 3) decodeCellColors(parts[2]) else emptyMap()
            )
        }
    }
}
