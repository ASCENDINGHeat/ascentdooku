package com.ascentdooku.sudoku

import androidx.lifecycle.SavedStateHandle
import com.ascentdooku.sudoku.data.local.DrillProgressEntity
import com.ascentdooku.sudoku.data.local.GameRecordEntity
import com.ascentdooku.sudoku.data.local.SavedGameEntity
import com.ascentdooku.sudoku.data.local.SudokuDao
import com.ascentdooku.sudoku.data.preferences.BoolPref
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.data.preferences.UserPreferencesSource
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.domain.engine.ChallengeTarget
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.screens.game.ACTIVE_SLOT_KEY
import com.ascentdooku.sudoku.ui.screens.game.GameViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeSudokuDao : SudokuDao {
    val saved = LinkedHashMap<String, SavedGameEntity>()
    val records = ArrayList<GameRecordEntity>()
    val drills = LinkedHashMap<String, DrillProgressEntity>()

    private val savedFlow = MutableStateFlow<List<SavedGameEntity>>(emptyList())
    private val recordsFlow = MutableStateFlow<List<GameRecordEntity>>(emptyList())
    private val drillsFlow = MutableStateFlow<List<DrillProgressEntity>>(emptyList())

    override fun observeSavedGames(): Flow<List<SavedGameEntity>> = savedFlow
    override suspend fun getSavedGame(slotKey: String): SavedGameEntity? = saved[slotKey]
    override suspend fun upsertSavedGame(entity: SavedGameEntity) {
        saved[entity.slotKey] = entity
        savedFlow.value = saved.values.toList()
    }
    override suspend fun deleteSavedGame(slotKey: String) {
        saved.remove(slotKey)
        savedFlow.value = saved.values.toList()
    }
    override fun observeAllRecords(): Flow<List<GameRecordEntity>> = recordsFlow
    override suspend fun insertRecord(record: GameRecordEntity) {
        records.add(record)
        recordsFlow.value = records.toList()
    }
    override fun observeCompletedDailyDates(): Flow<List<String>> =
        recordsFlow.map { list -> list.filter { it.isDaily && it.isWon }.mapNotNull { it.dailyDate }.distinct() }
    override fun observeDrillProgress(): Flow<List<DrillProgressEntity>> = drillsFlow
    override suspend fun upsertDrillProgress(progress: DrillProgressEntity) {
        drills[progress.guideId] = progress
        drillsFlow.value = drills.values.toList()
    }
}

private class FakePreferencesSource(initial: UserPreferences = UserPreferences()) : UserPreferencesSource {
    private val state = MutableStateFlow(initial)
    override val preferences: Flow<UserPreferences> = state
    override suspend fun updateBool(pref: BoolPref, value: Boolean) {
        state.value = when (pref) {
            BoolPref.ZEN_MODE -> state.value.copy(zenModeEnabled = value)
            BoolPref.DIGIT_FIRST -> state.value.copy(digitFirstDefault = value)
            BoolPref.MISTAKE_LIMIT -> state.value.copy(mistakeLimitEnabled = value)
            else -> state.value
        }
    }
}

class RepositoryAndViewModelTest {

    private val miniSolution = intArrayOf(
        1, 2, 3, 4, 5, 6,
        4, 5, 6, 1, 2, 3,
        2, 3, 1, 5, 6, 4,
        5, 6, 4, 2, 3, 1,
        3, 1, 2, 6, 4, 5,
        6, 4, 5, 3, 1, 2
    )

    private fun testMiniPuzzle(emptyIndices: Set<Int> = setOf(0, 1, 2, 3)): SudokuPuzzle {
        val givens = miniSolution.copyOf()
        for (idx in emptyIndices) givens[idx] = 0
        return SudokuPuzzle(
            id = "vm_test_mini",
            variant = SudokuVariant.MINI_6X6,
            difficulty = Difficulty.EASY,
            givens = givens,
            solution = miniSolution
        )
    }

    private fun newVm(
        dao: FakeSudokuDao = FakeSudokuDao(),
        prefs: UserPreferences = UserPreferences(),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): Triple<GameViewModel, FakeSudokuDao, SudokuRepository> {
        val repo = SudokuRepository(dao, ioDispatcher = Dispatchers.Unconfined)
        val vm = GameViewModel(
            repository = repo,
            prefsRepo = FakePreferencesSource(prefs),
            savedStateHandle = savedStateHandle,
            mainDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined
        )
        return Triple(vm, dao, repo)
    }

    @Test
    fun repositoryRejectsCorruptSavedRowsAndDropsInvalidCheckpoint() = runBlocking {
        val dao = FakeSudokuDao()
        val repo = SudokuRepository(dao, ioDispatcher = Dispatchers.Unconfined)
        val baseBoard = SudokuRepository.encodeIntArray(miniSolution)

        // Truncated board CSV
        dao.upsertSavedGame(
            SavedGameEntity(
                slotKey = "MINI_6X6",
                puzzleId = "bad_len",
                variantName = SudokuVariant.MINI_6X6.name,
                difficultyName = Difficulty.EASY.name,
                givensCsv = "1,2,3",
                solutionCsv = baseBoard,
                currentBoardCsv = baseBoard,
                notesEncoded = "",
                cagesEncoded = "",
                dailyDate = null,
                elapsedSeconds = 10,
                mistakes = 0,
                hintsUsed = 0,
                updatedAt = 1L
            )
        )
        assertNull(repo.loadSavedGame("MINI_6X6"))

        // Out-of-range digit for Mini 6x6
        val badDigitCsv = SudokuRepository.encodeIntArray(miniSolution.copyOf().apply { this[0] = 9 })
        dao.upsertSavedGame(dao.saved["MINI_6X6"]!!.copy(givensCsv = badDigitCsv))
        assertNull(repo.loadSavedGame("MINI_6X6"))

        // Empty Killer cages
        val classic = SudokuRepository.encodeIntArray(IntArray(81) { (it % 9) + 1 })
        dao.upsertSavedGame(
            dao.saved["MINI_6X6"]!!.copy(
                slotKey = "KILLER_9X9",
                variantName = SudokuVariant.KILLER_9X9.name,
                givensCsv = classic,
                solutionCsv = classic,
                currentBoardCsv = classic,
                cagesEncoded = ""
            )
        )
        assertNull(repo.loadSavedGame("KILLER_9X9"))

        // Valid board with truncated checkpoint drops checkpoint only
        dao.upsertSavedGame(
            dao.saved["MINI_6X6"]!!.copy(
                givensCsv = baseBoard,
                checkpointEncoded = "1,2,3##"
            )
        )
        val loaded = repo.loadSavedGame("MINI_6X6")
        assertNotNull(loaded)
        assertNull(loaded!!.checkpoint)
    }

    @Test
    fun digitFirstHybridEraseCheckpointAndBacktrackWork() = runBlocking {
        val (vm, _, _) = newVm()
        try {
            val puzzle = testMiniPuzzle(emptyIndices = setOf(0, 1))
            vm.startCustomGame(puzzle)

            vm.onDigitKeyTap(miniSolution[0])
            assertEquals(miniSolution[0], vm.uiState.value.lockedDigit)

            vm.selectCell(0)
            assertEquals(miniSolution[0], vm.uiState.value.board[0])

            vm.saveCheckpoint()
            assertTrue(vm.uiState.value.hasCheckpoint)

            // Place wrong digit in cell 1 and backtrack to safe snapshot
            val wrong = (miniSolution[1] % 6) + 1
            vm.toggleDigitLock(wrong)
            vm.selectCell(1)
            assertEquals(wrong, vm.uiState.value.board[1])
            assertEquals(1, vm.uiState.value.mistakes)

            vm.backtrackToLastSafeState()
            assertEquals(0, vm.uiState.value.board[1])
            assertEquals(miniSolution[0], vm.uiState.value.board[0])

            // Hybrid erase clears non-empty cell 0 once without activating erase mode
            vm.toggleDigitLock(miniSolution[0])
            vm.selectCell(0)
            assertEquals(0, vm.uiState.value.board[0])
            vm.restoreCheckpoint()
            assertEquals(miniSolution[0], vm.uiState.value.board[0])
            vm.eraseSelected()
            assertEquals(0, vm.uiState.value.board[0])
            assertFalse(vm.uiState.value.isEraseMode)
            vm.eraseSelected()
            assertTrue(vm.uiState.value.isEraseMode)
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun cellFirstInputWorksWhenDigitFirstDisabled() = runBlocking {
        val (vm, _, _) = newVm(prefs = UserPreferences(digitFirstDefault = false))
        try {
            vm.startCustomGame(testMiniPuzzle(emptyIndices = setOf(0)))
            vm.selectCell(0)
            vm.onDigitKeyTap(miniSolution[0])
            assertEquals(miniSolution[0], vm.uiState.value.board[0])
            assertTrue(vm.uiState.value.isCompleted)
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun fillNakedSinglesBlockedWhenWrongDigitExists() = runBlocking {
        val (vm, _, _) = newVm()
        try {
            vm.startCustomGame(testMiniPuzzle(emptyIndices = setOf(0, 4, 7, 18)))
            val wrong = 5
            vm.onDigitKeyTap(wrong)
            vm.selectCell(0)
            assertEquals(wrong, vm.uiState.value.board[0])
            assertTrue(vm.uiState.value.conflicts.isEmpty())

            vm.fillNakedSingles()
            assertEquals(0, vm.uiState.value.board[4])
            assertTrue(vm.uiState.value.statusBanner.orEmpty().contains("misplaced", ignoreCase = true))
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun restartPreservesChallengeTargetAndContinueUnlimitedRecordsSingleWin() = runBlocking {
        val (vm, dao, _) = newVm()
        try {
            val target = ChallengeTarget(targetSeconds = 90L, targetMistakes = 0)
            val puzzle = testMiniPuzzle(emptyIndices = setOf(0))
            vm.startCustomGame(puzzle, challengeTarget = target)

            vm.restartCurrentPuzzle()
            assertEquals(target, vm.uiState.value.challengeTarget)

            // Trigger 3 mistakes -> Game Over (must not record a loss yet)
            val wrong = (miniSolution[0] % 6) + 1
            repeat(3) {
                vm.selectCell(0)
                if (vm.uiState.value.board[0] != 0) vm.eraseSelected()
                if (vm.uiState.value.lockedDigit != wrong) vm.toggleDigitLock(wrong)
                vm.selectCell(0)
            }
            assertTrue(vm.uiState.value.isGameOver)
            assertEquals(0, dao.records.size)

            vm.continueUnlimitedAfterGameOver()
            assertFalse(vm.uiState.value.isGameOver)
            assertTrue(vm.uiState.value.unlimitedMistakesOverride)

            vm.toggleDigitLock(miniSolution[0])
            vm.selectCell(0)
            assertTrue(vm.uiState.value.isCompleted)
            assertEquals(1, dao.records.size)
            assertTrue(dao.records[0].isWon)
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun restartFromGameOverRecordsSingleLossAndResumeKeepsUnlimitedOverride() = runBlocking {
        val (vm, dao, repo) = newVm()
        try {
            val puzzle = testMiniPuzzle(emptyIndices = setOf(0, 1))
            vm.startCustomGame(puzzle)

            val wrong = (miniSolution[0] % 6) + 1
            repeat(3) {
                vm.selectCell(0)
                if (vm.uiState.value.board[0] != 0) vm.eraseSelected()
                if (vm.uiState.value.lockedDigit != wrong) vm.toggleDigitLock(wrong)
                vm.selectCell(0)
            }
            assertTrue(vm.uiState.value.isGameOver)
            vm.restartCurrentPuzzle()
            assertEquals(1, dao.records.size)
            assertFalse(dao.records[0].isWon)

            repo.saveGame(
                puzzle = puzzle,
                currentBoard = puzzle.givens,
                notes = emptyMap(),
                elapsedSeconds = 42L,
                mistakes = 3,
                hintsUsed = 0
            )
            val handle = SavedStateHandle(mapOf(ACTIVE_SLOT_KEY to puzzle.slotKey))
            val (restoredVm, _, _) = newVm(dao = dao, savedStateHandle = handle)
            try {
                assertNotNull(restoredVm.uiState.value.puzzle)
                assertTrue(restoredVm.uiState.value.unlimitedMistakesOverride)
                restoredVm.requestCoachHint()
                assertNotNull(restoredVm.uiState.value.coachHint)
                restoredVm.onAppBackgrounded()
                assertTrue(restoredVm.uiState.value.isPaused)
                val beforeApply = restoredVm.uiState.value.board.copyOf()
                restoredVm.applyCoachHint()
                assertTrue(beforeApply.contentEquals(restoredVm.uiState.value.board))
            } finally {
                restoredVm.clearForTest()
            }
        } finally {
            vm.clearForTest()
        }
    }
}
