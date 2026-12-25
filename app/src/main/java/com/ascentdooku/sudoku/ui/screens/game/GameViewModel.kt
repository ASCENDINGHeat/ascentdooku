package com.ascentdooku.sudoku.ui.screens.game

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.ascentdooku.sudoku.data.preferences.BoolPref
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.data.preferences.UserPreferencesSource
import com.ascentdooku.sudoku.data.repository.BoardCheckpoint
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.domain.engine.BoardGeometry
import com.ascentdooku.sudoku.domain.engine.ChallengeTarget
import com.ascentdooku.sudoku.domain.engine.LogicalCoachEngine
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.engine.SudokuGenerator
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.audio.SoundEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val ACTIVE_SLOT_KEY = "active_slot_key"

data class GameUiState(
    val isLoading: Boolean = true,
    val puzzle: SudokuPuzzle? = null,
    val board: IntArray = IntArray(0),
    val notes: Map<Int, Set<Int>> = emptyMap(),
    val cellColors: Map<Int, Int> = emptyMap(),
    val conflicts: Set<Int> = emptySet(),
    val selectedCell: Int? = null,
    val selectedCells: Set<Int> = emptySet(),
    val pulsingCells: Set<Int> = emptySet(),
    val checkedWrongCells: Set<Int> = emptySet(),
    val lockedDigit: Int? = null,
    val isEraseMode: Boolean = false,
    val isNotesMode: Boolean = false,
    val hasCheckpoint: Boolean = false,
    val mistakes: Int = 0,
    val maxMistakes: Int = 3,
    val unlimitedMistakesOverride: Boolean = false,
    val hintsUsed: Int = 0,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val isGameOver: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val coachHint: CoachHint? = null,
    val statusBanner: String? = null,
    val challengeTarget: ChallengeTarget? = null
)

class GameViewModel(
    private val repository: SudokuRepository,
    private val prefsRepo: UserPreferencesSource,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val vmScope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val saveMutex = Mutex()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _prefs = MutableStateFlow(UserPreferences())
    val prefs: StateFlow<UserPreferences> = _prefs.asStateFlow()

    private val _soundEvents = MutableSharedFlow<SoundEvent>(extraBufferCapacity = 8)
    val soundEvents: SharedFlow<SoundEvent> = _soundEvents.asSharedFlow()

    private val history = GameHistory()
    private var completedHouseKeys: Set<String> = emptySet()
    private var activeSessionCompleted = false
    private var lossRecordedForPuzzleId: String? = null
    private var loadJob: Job? = null
    private var hintJob: Job? = null
    private var timerJob: Job? = null
    private var pulseJob: Job? = null
    private var checkJob: Job? = null

    init {
        vmScope.launch { prefsRepo.preferences.collect { _prefs.value = it } }
        savedStateHandle.get<String>(ACTIVE_SLOT_KEY)?.let { restoredKey ->
            if (_uiState.value.puzzle == null) resumeGame(restoredKey)
        }
    }

    fun ensurePuzzleLoaded() {
        if (_uiState.value.puzzle != null || loadJob?.isActive == true) return
        val restored = savedStateHandle.get<String>(ACTIVE_SLOT_KEY)
        if (restored != null) resumeGame(restored)
        else startNewGame(SudokuVariant.CLASSIC_9X9, Difficulty.MEDIUM)
    }

    private fun GameUiState.isInteractive(): Boolean =
        puzzle != null && !isPaused && !isCompleted && !isGameOver

    private fun GameUiState.activeTargets(): Set<Int> =
        selectedCells.ifEmpty { selectedCell?.let { setOf(it) } ?: emptySet() }

    fun startNewGame(variant: SudokuVariant, difficulty: Difficulty) {
        finalizePendingLossIfAny()
        resetInternalState()
        savedStateHandle[ACTIVE_SLOT_KEY] = variant.name
        _elapsedSeconds.value = 0L
        _uiState.value = GameUiState(isLoading = true)
        loadJob = vmScope.launch {
            val puzzle = withContext(computeDispatcher) {
                SudokuGenerator.generate(
                    variant = variant,
                    difficulty = difficulty,
                    checkCancelled = { ensureActive() }
                )
            }
            activatePuzzle(puzzle = puzzle, persist = true)
        }
    }

    fun startCustomGame(
        puzzle: SudokuPuzzle,
        challengeTarget: ChallengeTarget? = null,
        gradeSummary: String? = null
    ) {
        finalizePendingLossIfAny()
        resetInternalState()
        savedStateHandle[ACTIVE_SLOT_KEY] = puzzle.slotKey
        val banner = when {
            challengeTarget != null -> {
                val t = "%02d:%02d".format(challengeTarget.targetSeconds / 60, challengeTarget.targetSeconds % 60)
                "Challenge target: $t (${challengeTarget.targetMistakes} mistakes)"
            }
            gradeSummary != null -> gradeSummary
            else -> "Custom puzzle loaded (unique solution verified)"
        }
        loadJob = vmScope.launch {
            activatePuzzle(
                puzzle = puzzle,
                statusBanner = banner,
                challengeTarget = challengeTarget,
                persist = true
            )
        }
    }

    fun startDailyGame(isoDate: String) {
        finalizePendingLossIfAny()
        resetInternalState()
        val slotKey = "DAILY_$isoDate"
        savedStateHandle[ACTIVE_SLOT_KEY] = slotKey
        _elapsedSeconds.value = 0L
        _uiState.value = GameUiState(isLoading = true)
        loadJob = vmScope.launch {
            val saved = repository.loadSavedGame(slotKey)
            if (saved != null) {
                activatePuzzle(
                    puzzle = saved.puzzle,
                    board = saved.currentBoard,
                    notes = saved.notes,
                    cellColors = saved.cellColors,
                    checkpoint = saved.checkpoint,
                    elapsed = saved.elapsedSeconds,
                    mistakes = saved.mistakes,
                    hintsUsed = saved.hintsUsed,
                    unlimitedMistakesOverride = saved.mistakes >= 3
                )
            } else {
                val puzzle = withContext(computeDispatcher) {
                    SudokuGenerator.generateDaily(isoDate, checkCancelled = { ensureActive() })
                }
                activatePuzzle(puzzle = puzzle, persist = true)
            }
        }
    }

    fun resumeGame(slotKey: String) {
        finalizePendingLossIfAny()
        resetInternalState()
        savedStateHandle[ACTIVE_SLOT_KEY] = slotKey
        _elapsedSeconds.value = 0L
        _uiState.value = GameUiState(isLoading = true)
        loadJob = vmScope.launch {
            val saved = repository.loadSavedGame(slotKey)
            if (saved != null) {
                activatePuzzle(
                    puzzle = saved.puzzle,
                    board = saved.currentBoard,
                    notes = saved.notes,
                    cellColors = saved.cellColors,
                    checkpoint = saved.checkpoint,
                    elapsed = saved.elapsedSeconds,
                    mistakes = saved.mistakes,
                    hintsUsed = saved.hintsUsed,
                    unlimitedMistakesOverride = saved.mistakes >= 3
                )
            } else {
                startNewGame(SudokuVariant.CLASSIC_9X9, Difficulty.MEDIUM)
            }
        }
    }

    private fun resetInternalState() {
        loadJob?.cancel()
        hintJob?.cancel()
        timerJob?.cancel()
        pulseJob?.cancel()
        checkJob?.cancel()
        history.clear()
        completedHouseKeys = emptySet()
    }

    private fun activatePuzzle(
        puzzle: SudokuPuzzle,
        board: IntArray = puzzle.givens.copyOf(),
        notes: Map<Int, Set<Int>> = emptyMap(),
        cellColors: Map<Int, Int> = emptyMap(),
        checkpoint: BoardCheckpoint? = null,
        elapsed: Long = 0L,
        mistakes: Int = 0,
        hintsUsed: Int = 0,
        statusBanner: String? = null,
        challengeTarget: ChallengeTarget? = null,
        unlimitedMistakesOverride: Boolean = false,
        persist: Boolean = false
    ) {
        activeSessionCompleted = false
        lossRecordedForPuzzleId = null
        savedStateHandle[ACTIVE_SLOT_KEY] = puzzle.slotKey
        history.checkpoint = checkpoint
        completedHouseKeys = QoLHelpers.findCompletedHouses(board, puzzle.variant, puzzle.cages).keys
        val conflicts = BoardGeometry.findConflicts(board, puzzle.variant, puzzle.cages)
        _elapsedSeconds.value = elapsed
        _uiState.value = GameUiState(
            isLoading = false,
            puzzle = puzzle,
            board = board,
            notes = notes,
            cellColors = cellColors,
            conflicts = conflicts,
            hasCheckpoint = checkpoint != null,
            mistakes = mistakes,
            unlimitedMistakesOverride = unlimitedMistakesOverride,
            hintsUsed = hintsUsed,
            statusBanner = statusBanner,
            challengeTarget = challengeTarget
        )
        if (persist) persistCurrentState()
        startTimer()
    }

    private fun finalizePendingLossIfAny() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isGameOver || lossRecordedForPuzzleId == puzzle.id) return
        lossRecordedForPuzzleId = puzzle.id
        activeSessionCompleted = true
        savedStateHandle[ACTIVE_SLOT_KEY] = null
        val elapsed = _elapsedSeconds.value
        val mistakes = state.mistakes
        val hints = state.hintsUsed
        vmScope.launch {
            saveMutex.withLock {
                repository.recordCompletion(
                    puzzle = puzzle,
                    elapsedSeconds = elapsed,
                    mistakes = mistakes,
                    hintsUsed = hints,
                    isWon = false
                )
                repository.clearSavedGame(puzzle.slotKey)
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = vmScope.launch {
            while (true) {
                delay(1000L)
                val s = _uiState.value
                if (!s.isLoading && s.isInteractive()) {
                    _elapsedSeconds.update { it + 1 }
                }
            }
        }
    }

    private fun emitSound(event: SoundEvent) {
        if (_prefs.value.soundEffectsEnabled) _soundEvents.tryEmit(event)
    }

    private fun checkNewHouseCompletions(newBoard: IntArray, puzzle: SudokuPuzzle): Boolean {
        val currentHouses = QoLHelpers.findCompletedHouses(newBoard, puzzle.variant, puzzle.cages)
        val newlyCompleted = currentHouses.keys - completedHouseKeys
        completedHouseKeys = currentHouses.keys
        if (newlyCompleted.isEmpty()) return false
        val cellsToPulse = newlyCompleted.flatMap { currentHouses[it].orEmpty() }.toSet()
        if (cellsToPulse.isNotEmpty()) {
            pulseJob?.cancel()
            _uiState.update { it.copy(pulsingCells = cellsToPulse) }
            pulseJob = vmScope.launch {
                delay(700L)
                _uiState.update { it.copy(pulsingCells = emptySet()) }
            }
        }
        return true
    }

    private fun commitMutation(
        newBoard: IntArray = _uiState.value.board,
        newNotes: Map<Int, Set<Int>> = _uiState.value.notes,
        newColors: Map<Int, Int> = _uiState.value.cellColors,
        focusCell: Int? = _uiState.value.selectedCell,
        recomputeBoard: Boolean = false,
        nextMistakes: Int = _uiState.value.mistakes,
        solved: Boolean = false,
        gameOver: Boolean = false,
        clearCoachHint: Boolean = true,
        sound: SoundEvent? = null,
        statusBanner: String? = null
    ) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        history.push(state.board, newBoard, state.notes, newNotes, state.cellColors, newColors, focusCell)

        val conflicts = if (recomputeBoard) {
            BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)
        } else {
            state.conflicts
        }
        sound?.let(::emitSound)

        _uiState.update {
            it.copy(
                board = newBoard,
                notes = newNotes,
                cellColors = newColors,
                conflicts = conflicts,
                checkedWrongCells = emptySet(),
                mistakes = nextMistakes,
                isCompleted = solved,
                isGameOver = gameOver,
                canUndo = history.canUndo,
                canRedo = false,
                coachHint = if (clearCoachHint) null else it.coachHint,
                statusBanner = statusBanner
            )
        }

        if (solved) {
            timerJob?.cancel()
            activeSessionCompleted = true
            savedStateHandle[ACTIVE_SLOT_KEY] = null
            val elapsed = _elapsedSeconds.value
            val hints = _uiState.value.hintsUsed
            vmScope.launch {
                saveMutex.withLock {
                    repository.recordCompletion(
                        puzzle = puzzle,
                        elapsedSeconds = elapsed,
                        mistakes = nextMistakes,
                        hintsUsed = hints,
                        isWon = true
                    )
                }
            }
        } else if (gameOver) {
            timerJob?.cancel()
        } else {
            persistCurrentState()
        }
    }

    fun selectCell(index: Int) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return

        if (state.isEraseMode) {
            _uiState.update { it.copy(selectedCell = index, selectedCells = setOf(index), statusBanner = null) }
            eraseTargets(setOf(index))
            return
        }

        val locked = state.lockedDigit
        if (locked != null) {
            val givenVal = puzzle.givens[index]
            if (givenVal != 0) {
                _uiState.update {
                    it.copy(selectedCell = index, selectedCells = setOf(index), lockedDigit = givenVal, statusBanner = null)
                }
            } else {
                _uiState.update { it.copy(selectedCell = index, selectedCells = setOf(index), statusBanner = null) }
                if (!state.isNotesMode && state.board[index] == locked) eraseTargets(setOf(index)) else inputDigit(locked)
            }
        } else {
            _uiState.update { it.copy(selectedCell = index, selectedCells = setOf(index), statusBanner = null) }
        }
    }

    fun startDragSelection(index: Int) {
        if (!_uiState.value.isInteractive()) return
        _uiState.update { it.copy(selectedCell = index, selectedCells = setOf(index), statusBanner = null) }
    }

    fun extendDragSelection(index: Int) {
        val state = _uiState.value
        if (!state.isInteractive() || index in state.selectedCells) return
        _uiState.update { it.copy(selectedCell = index, selectedCells = it.selectedCells + index) }
    }

    fun onDigitKeyTap(digit: Int) {
        val state = _uiState.value
        if (!state.isInteractive()) return

        if (_prefs.value.digitFirstDefault) {
            if (state.selectedCells.size > 1 && state.isNotesMode) {
                _uiState.update { it.copy(lockedDigit = digit, isEraseMode = false, statusBanner = null) }
                inputDigit(digit)
            } else {
                toggleDigitLock(digit)
            }
        } else if (state.lockedDigit != null) {
            toggleDigitLock(digit)
        } else {
            _uiState.update { it.copy(isEraseMode = false) }
            inputDigit(digit)
        }
    }

    fun toggleDigitLock(digit: Int) {
        _uiState.update {
            it.copy(lockedDigit = if (it.lockedDigit == digit) null else digit, isEraseMode = false, statusBanner = null)
        }
    }

    fun toggleNotesMode() = _uiState.update { it.copy(isNotesMode = !it.isNotesMode) }

    fun toggleZenMode() {
        vmScope.launch { prefsRepo.updateBool(BoolPref.ZEN_MODE, !_prefs.value.zenModeEnabled) }
    }

    fun applyCellColor(colorIndex: Int) {
        val state = _uiState.value
        if (!state.isInteractive()) return
        val targets = state.activeTargets()
        if (targets.isEmpty()) return
        val updated = BoardMutationOps.toggleCellColor(state.cellColors, targets, colorIndex) ?: return
        commitMutation(newColors = updated, clearCoachHint = false, statusBanner = state.statusBanner)
    }

    fun inputDigit(digit: Int) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return
        val targets = state.activeTargets()
        if (targets.isEmpty()) return

        if (state.isNotesMode) {
            val updatedNotes = BoardMutationOps.toggleNotesBatch(state.board, puzzle.givens, state.notes, targets, digit) ?: return
            commitMutation(newNotes = updatedNotes, sound = SoundEvent.NOTE)
            return
        }

        val cell = state.selectedCell ?: targets.first()
        if (puzzle.givens[cell] != 0 || state.board[cell] == digit) return

        val (newBoard, updatedNotes) = BoardMutationOps.placeDigit(
            state.board, state.notes, cell, digit, puzzle, _prefs.value.autoRemoveNotes
        )
        val isMistake = digit != puzzle.solution[cell]
        val nextMistakes = if (isMistake) state.mistakes + 1 else state.mistakes
        val limitActive = _prefs.value.mistakeLimitEnabled && !state.unlimitedMistakesOverride
        val gameOver = limitActive && nextMistakes >= state.maxMistakes
        val solved = !gameOver && BoardGeometry.isBoardSolved(newBoard, puzzle.variant, puzzle.cages)
        val houseCompleted = if (!isMistake && !solved) checkNewHouseCompletions(newBoard, puzzle) else false
        val sound = when {
            solved -> SoundEvent.PUZZLE_COMPLETE
            isMistake -> SoundEvent.MISTAKE
            houseCompleted -> SoundEvent.HOUSE_COMPLETE
            else -> SoundEvent.PLACE
        }

        commitMutation(
            newBoard = newBoard,
            newNotes = updatedNotes,
            focusCell = cell,
            recomputeBoard = true,
            nextMistakes = nextMistakes,
            solved = solved,
            gameOver = gameOver,
            sound = sound
        )
    }

    /** Toggles erase mode off, clears editable selected cells once if non-empty, or activates erase mode. */
    fun eraseSelected() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return
        if (state.isEraseMode) {
            _uiState.update { it.copy(isEraseMode = false) }
            return
        }
        val targets = state.activeTargets()
        val hasClosable = targets.any { puzzle.givens[it] == 0 && (state.board[it] != 0 || state.notes.containsKey(it)) }
        if (hasClosable) {
            eraseTargets(targets)
        } else {
            _uiState.update { it.copy(isEraseMode = true, lockedDigit = null, statusBanner = null) }
        }
    }

    private fun eraseTargets(targets: Set<Int>) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val (newBoard, updatedNotes) = BoardMutationOps.eraseCells(state.board, puzzle.givens, state.notes, targets) ?: return
        completedHouseKeys = QoLHelpers.findCompletedHouses(newBoard, puzzle.variant, puzzle.cages).keys
        commitMutation(newBoard = newBoard, newNotes = updatedNotes, recomputeBoard = true)
    }

    /** Manual on-demand Fill Singles tool: fills all current naked singles in one undoable step. */
    fun fillNakedSingles() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return
        if (state.conflicts.isNotEmpty()) {
            _uiState.update { it.copy(statusBanner = "Fix current conflicts before filling singles") }
            return
        }
        if (state.board.indices.any { state.board[it] != 0 && state.board[it] != puzzle.solution[it] }) {
            _uiState.update { it.copy(statusBanner = "Fix misplaced digits before filling singles (try Check Board)") }
            return
        }
        val res = BoardMutationOps.fillNakedSingles(state.board, state.notes, puzzle, _prefs.value.autoRemoveNotes)
        if (res == null) {
            _uiState.update { it.copy(statusBanner = "No naked singles available right now") }
            return
        }
        val solved = BoardGeometry.isBoardSolved(res.board, puzzle.variant, puzzle.cages)
        val houseCompleted = if (!solved) checkNewHouseCompletions(res.board, puzzle) else false
        val sound = when {
            solved -> SoundEvent.PUZZLE_COMPLETE
            houseCompleted -> SoundEvent.HOUSE_COMPLETE
            else -> SoundEvent.PLACE
        }
        commitMutation(
            newBoard = res.board,
            newNotes = res.notes,
            focusCell = res.firstCell,
            recomputeBoard = true,
            solved = solved,
            sound = sound,
            statusBanner = "Filled ${res.placedCount} naked single${if (res.placedCount == 1) "" else "s"}"
        )
    }

    fun saveCheckpoint() {
        val state = _uiState.value
        if (state.puzzle == null || state.isCompleted || state.isGameOver) return
        history.checkpoint = BoardCheckpoint(
            board = state.board.copyOf(),
            notes = state.notes.mapValues { it.value.toSet() },
            cellColors = state.cellColors.toMap()
        )
        _uiState.update { it.copy(hasCheckpoint = true, statusBanner = "Checkpoint saved") }
        persistCurrentState()
    }

    fun restoreCheckpoint() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val cp = history.checkpoint ?: return
        if (!state.isInteractive()) return
        val restoredBoard = cp.board.copyOf()
        completedHouseKeys = QoLHelpers.findCompletedHouses(restoredBoard, puzzle.variant, puzzle.cages).keys
        commitMutation(
            newBoard = restoredBoard,
            newNotes = cp.notes.mapValues { it.value.toSet() },
            newColors = cp.cellColors.toMap(),
            recomputeBoard = true,
            statusBanner = "Restored saved checkpoint"
        )
    }

    fun undo() {
        val state = _uiState.value
        if (!state.isInteractive()) return
        val entry = history.undo() ?: return
        applyHistorySnapshot(entry.prevBoard.copyOf(), entry.prevNotes, entry.prevCellColors, entry.focusCell)
    }

    fun redo() {
        val state = _uiState.value
        if (!state.isInteractive()) return
        val entry = history.redo() ?: return
        applyHistorySnapshot(entry.newBoard.copyOf(), entry.newNotes, entry.newCellColors, entry.focusCell)
    }

    private fun applyHistorySnapshot(
        board: IntArray,
        notes: Map<Int, Set<Int>>,
        cellColors: Map<Int, Int>,
        focusCell: Int?
    ) {
        val puzzle = _uiState.value.puzzle ?: return
        val conflicts = BoardGeometry.findConflicts(board, puzzle.variant, puzzle.cages)
        completedHouseKeys = QoLHelpers.findCompletedHouses(board, puzzle.variant, puzzle.cages).keys
        _uiState.update {
            it.copy(
                board = board,
                notes = notes,
                cellColors = cellColors,
                conflicts = conflicts,
                checkedWrongCells = emptySet(),
                selectedCell = focusCell ?: it.selectedCell,
                selectedCells = focusCell?.let { c -> setOf(c) } ?: emptySet(),
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                coachHint = null
            )
        }
        persistCurrentState()
    }

    fun autoFillCandidates() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return
        val computed = BoardGeometry.computeAllCandidates(state.board, puzzle.variant, puzzle.cages)
        commitMutation(
            newNotes = computed,
            clearCoachHint = false,
            statusBanner = "Pencil marks filled for all empty cells"
        )
    }

    /** Sanity flash: temporarily highlights user-placed digits that disagree with the solution. */
    fun checkBoard() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return
        val wrong = state.board.indices.filter { i ->
            puzzle.givens[i] == 0 && state.board[i] != 0 && state.board[i] != puzzle.solution[i]
        }.toSet()
        checkJob?.cancel()
        if (wrong.isEmpty()) {
            _uiState.update { it.copy(checkedWrongCells = emptySet(), statusBanner = "Board looks good — no wrong digits!") }
            return
        }
        _uiState.update {
            it.copy(
                checkedWrongCells = wrong,
                statusBanner = "Found ${wrong.size} incorrect digit${if (wrong.size == 1) "" else "s"}"
            )
        }
        checkJob = vmScope.launch {
            delay(2500L)
            _uiState.update { it.copy(checkedWrongCells = emptySet()) }
        }
    }

    /** Restores the most recent history snapshot with zero wrong placements as a single undoable step. */
    fun backtrackToLastSafeState() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return
        val hasMistakeNow = state.board.indices.any { i ->
            state.board[i] != 0 && state.board[i] != puzzle.solution[i]
        }
        if (!hasMistakeNow) {
            _uiState.update { it.copy(statusBanner = "Current board already has no wrong digits") }
            return
        }
        val safe = history.findLastSafeState(puzzle.solution)
        val targetBoard = safe?.board ?: puzzle.givens.copyOf()
        val targetNotes = safe?.notes ?: emptyMap()
        val targetColors = safe?.cellColors ?: emptyMap()
        completedHouseKeys = QoLHelpers.findCompletedHouses(targetBoard, puzzle.variant, puzzle.cages).keys
        commitMutation(
            newBoard = targetBoard,
            newNotes = targetNotes,
            newColors = targetColors,
            focusCell = safe?.focusCell,
            recomputeBoard = true,
            statusBanner = if (safe != null) "Backtracked to last safe state" else "Reset to starting givens (no earlier safe state)"
        )
    }

    fun clearAllNotes() {
        val state = _uiState.value
        if (!state.isInteractive() || state.notes.isEmpty()) return
        commitMutation(newNotes = emptyMap(), clearCoachHint = false, statusBanner = "Cleared all pencil marks")
    }

    fun clearAllColors() {
        val state = _uiState.value
        if (!state.isInteractive() || state.cellColors.isEmpty()) return
        commitMutation(newColors = emptyMap(), clearCoachHint = false, statusBanner = "Cleared all cell colors")
    }

    fun requestCoachHint() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (!state.isInteractive()) return

        val existing = state.coachHint
        if (existing != null && !existing.revealedStep2) {
            _uiState.update { it.copy(coachHint = existing.copy(revealedStep2 = true)) }
            return
        }

        if (hintJob?.isActive == true) return
        val boardSnap = state.board.copyOf()
        val notesSnap = state.notes
        hintJob = vmScope.launch {
            val hint = withContext(computeDispatcher) {
                LogicalCoachEngine.findNextHint(boardSnap, puzzle.solution, puzzle.variant, puzzle.cages, notesSnap)
            } ?: return@launch
            val cur = _uiState.value
            if (!cur.isInteractive() || cur.puzzle?.id != puzzle.id || !cur.board.contentEquals(boardSnap)) return@launch
            val focus = hint.primaryCells.firstOrNull()
            _uiState.update {
                it.copy(
                    coachHint = hint,
                    hintsUsed = it.hintsUsed + 1,
                    selectedCell = focus ?: it.selectedCell,
                    selectedCells = focus?.let { c -> setOf(c) } ?: it.selectedCells,
                    statusBanner = null
                )
            }
            persistCurrentState()
        }
    }

    fun revealCoachStep2() {
        _uiState.update { s -> s.coachHint?.let { s.copy(coachHint = it.copy(revealedStep2 = true)) } ?: s }
    }

    fun dismissCoachHint() = _uiState.update { it.copy(coachHint = null) }

    fun applyCoachHint() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val hint = state.coachHint ?: return
        if (!state.isInteractive()) return

        if (hint.placementCell != null && hint.targetDigit != null) {
            _uiState.update {
                it.copy(selectedCell = hint.placementCell, selectedCells = setOf(hint.placementCell), isNotesMode = false, coachHint = null)
            }
            inputDigit(hint.targetDigit)
        } else if (hint.eliminations.isNotEmpty()) {
            val updatedNotes = BoardMutationOps.applyCandidateEliminations(state.board, state.notes, hint.eliminations, puzzle)
            commitMutation(
                newNotes = updatedNotes,
                statusBanner = "Eliminated candidates via ${hint.technique.displayName}"
            )
        }
    }

    fun togglePause() {
        _uiState.update { it.copy(isPaused = !it.isPaused) }
        persistCurrentState()
    }

    fun onAppBackgrounded() {
        if (_uiState.value.isInteractive()) {
            _uiState.update { it.copy(isPaused = true) }
        }
        persistCurrentState()
    }

    fun onLeaveGameScreen() {
        if (_uiState.value.isGameOver) finalizePendingLossIfAny()
        else persistCurrentState()
    }

    fun continueUnlimitedAfterGameOver() {
        _uiState.update { it.copy(isGameOver = false, unlimitedMistakesOverride = true) }
        persistCurrentState()
        startTimer()
    }

    fun restartCurrentPuzzle() {
        finalizePendingLossIfAny()
        val current = _uiState.value
        val puzzle = current.puzzle ?: return
        val target = current.challengeTarget
        resetInternalState()
        activatePuzzle(puzzle = puzzle, statusBanner = "Puzzle restarted", challengeTarget = target, persist = true)
    }

    fun exportGivensString(): String? = _uiState.value.puzzle?.let { QoLHelpers.exportBoardString(it.givens) }

    fun exportCurrentBoardString(): String? = _uiState.value.board.takeIf { it.isNotEmpty() }?.let(QoLHelpers::exportBoardString)

    fun buildShareResultText(): String? {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return null
        return QoLHelpers.buildShareResultText(puzzle, _elapsedSeconds.value, state.mistakes, state.hintsUsed)
    }

    fun buildChallengeShareText(): String? {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return null
        if (puzzle.variant == SudokuVariant.KILLER_9X9) return null
        return QoLHelpers.buildChallengeText(puzzle, _elapsedSeconds.value, state.mistakes)
    }

    fun buildReplayFrames(): List<IntArray> {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return emptyList()
        return history.buildReplayFrames(puzzle.givens, state.board)
    }

    fun showTransientBanner(message: String) = _uiState.update { it.copy(statusBanner = message) }

    fun persistCurrentState() {
        val initial = _uiState.value
        val sessionId = initial.puzzle?.id ?: return
        if (initial.isCompleted || initial.isGameOver || activeSessionCompleted) return
        vmScope.launch {
            saveMutex.withLock {
                val latest = _uiState.value
                val latestPuzzle = latest.puzzle ?: return@withLock
                if (activeSessionCompleted || latest.isCompleted || latest.isGameOver || latestPuzzle.id != sessionId) {
                    return@withLock
                }
                repository.saveGame(
                    puzzle = latestPuzzle,
                    currentBoard = latest.board.copyOf(),
                    notes = latest.notes,
                    cellColors = latest.cellColors,
                    checkpoint = history.checkpoint,
                    elapsedSeconds = _elapsedSeconds.value,
                    mistakes = latest.mistakes,
                    hintsUsed = latest.hintsUsed
                )
            }
        }
    }

    internal fun clearForTest() {
        resetInternalState()
        vmScope.cancel()
    }

    override fun onCleared() {
        resetInternalState()
        vmScope.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: SudokuRepository,
        private val prefsRepo: UserPreferencesSource
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
            GameViewModel(repository, prefsRepo, extras.createSavedStateHandle()) as T

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GameViewModel(repository, prefsRepo) as T
    }
}
