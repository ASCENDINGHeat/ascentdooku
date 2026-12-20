package com.ascentdooku.sudoku.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.data.preferences.UserPreferencesRepository
import com.ascentdooku.sudoku.data.repository.BoardCheckpoint
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.domain.engine.BoardGeometry
import com.ascentdooku.sudoku.domain.engine.LogicalCoachEngine
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.engine.SudokuGenerator
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.audio.SoundEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BoardSnapshotEntry(
    val prevBoard: IntArray,
    val newBoard: IntArray,
    val prevNotes: Map<Int, Set<Int>>,
    val newNotes: Map<Int, Set<Int>>,
    val prevCellColors: Map<Int, Int>,
    val newCellColors: Map<Int, Int>,
    val focusCell: Int?
)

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
    val lockedDigit: Int? = null,
    val isEraseMode: Boolean = false,
    val isNotesMode: Boolean = false,
    val hasCheckpoint: Boolean = false,
    val mistakes: Int = 0,
    val maxMistakes: Int = 3,
    val unlimitedMistakesOverride: Boolean = false,
    val elapsedSeconds: Long = 0,
    val hintsUsed: Int = 0,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val isGameOver: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val coachHint: CoachHint? = null,
    val statusBanner: String? = null
)

class GameViewModel(
    private val repository: SudokuRepository,
    private val prefsRepo: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _prefs = MutableStateFlow(UserPreferences())
    val prefs: StateFlow<UserPreferences> = _prefs.asStateFlow()

    private val _soundEvents = MutableSharedFlow<SoundEvent>(extraBufferCapacity = 8)
    val soundEvents: SharedFlow<SoundEvent> = _soundEvents.asSharedFlow()

    private val undoStack = ArrayDeque<BoardSnapshotEntry>()
    private val redoStack = ArrayDeque<BoardSnapshotEntry>()
    private var savedCheckpoint: BoardCheckpoint? = null
    private var completedHouseKeys: Set<String> = emptySet()
    private var timerJob: Job? = null
    private var pulseJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.preferences.collect { p ->
                _prefs.value = p
            }
        }
    }

    fun startNewGame(variant: SudokuVariant, difficulty: Difficulty) {
        resetInternalState()
        _uiState.value = GameUiState(isLoading = true)
        viewModelScope.launch {
            val puzzle = withContext(Dispatchers.Default) {
                SudokuGenerator.generate(variant = variant, difficulty = difficulty)
            }
            val board = puzzle.givens.copyOf()
            completedHouseKeys = QoLHelpers.findCompletedHouses(board, puzzle.variant, puzzle.cages).keys
            _uiState.value = GameUiState(
                isLoading = false,
                puzzle = puzzle,
                board = board
            )
            persistCurrentState()
            startTimer()
        }
    }

    fun startCustomGame(puzzle: SudokuPuzzle) {
        resetInternalState()
        viewModelScope.launch {
            val board = puzzle.givens.copyOf()
            completedHouseKeys = QoLHelpers.findCompletedHouses(board, puzzle.variant, puzzle.cages).keys
            _uiState.value = GameUiState(
                isLoading = false,
                puzzle = puzzle,
                board = board,
                statusBanner = "Custom puzzle loaded (unique solution verified)"
            )
            persistCurrentState()
            startTimer()
        }
    }

    fun startDailyGame(isoDate: String) {
        resetInternalState()
        _uiState.value = GameUiState(isLoading = true)
        viewModelScope.launch {
            val slotKey = "DAILY_$isoDate"
            val saved = repository.loadSavedGame(slotKey)
            if (saved != null) {
                loadSnapshot(
                    puzzle = saved.puzzle,
                    board = saved.currentBoard,
                    notes = saved.notes,
                    cellColors = saved.cellColors,
                    checkpoint = saved.checkpoint,
                    elapsed = saved.elapsedSeconds,
                    mistakes = saved.mistakes,
                    hintsUsed = saved.hintsUsed
                )
            } else {
                val puzzle = withContext(Dispatchers.Default) {
                    SudokuGenerator.generateDaily(isoDate)
                }
                loadSnapshot(
                    puzzle = puzzle,
                    board = puzzle.givens.copyOf(),
                    notes = emptyMap(),
                    cellColors = emptyMap(),
                    checkpoint = null,
                    elapsed = 0L,
                    mistakes = 0,
                    hintsUsed = 0
                )
                persistCurrentState()
            }
        }
    }

    fun resumeGame(slotKey: String) {
        resetInternalState()
        _uiState.value = GameUiState(isLoading = true)
        viewModelScope.launch {
            val saved = repository.loadSavedGame(slotKey)
            if (saved != null) {
                loadSnapshot(
                    puzzle = saved.puzzle,
                    board = saved.currentBoard,
                    notes = saved.notes,
                    cellColors = saved.cellColors,
                    checkpoint = saved.checkpoint,
                    elapsed = saved.elapsedSeconds,
                    mistakes = saved.mistakes,
                    hintsUsed = saved.hintsUsed
                )
            } else {
                startNewGame(SudokuVariant.CLASSIC_9X9, Difficulty.MEDIUM)
            }
        }
    }

    private fun resetInternalState() {
        timerJob?.cancel()
        pulseJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        savedCheckpoint = null
        completedHouseKeys = emptySet()
    }

    private fun loadSnapshot(
        puzzle: SudokuPuzzle,
        board: IntArray,
        notes: Map<Int, Set<Int>>,
        cellColors: Map<Int, Int>,
        checkpoint: BoardCheckpoint?,
        elapsed: Long,
        mistakes: Int,
        hintsUsed: Int
    ) {
        savedCheckpoint = checkpoint
        completedHouseKeys = QoLHelpers.findCompletedHouses(board, puzzle.variant, puzzle.cages).keys
        val conflicts = BoardGeometry.findConflicts(board, puzzle.variant, puzzle.cages)
        _uiState.value = GameUiState(
            isLoading = false,
            puzzle = puzzle,
            board = board,
            notes = notes,
            cellColors = cellColors,
            conflicts = conflicts,
            hasCheckpoint = checkpoint != null,
            elapsedSeconds = elapsed,
            mistakes = mistakes,
            hintsUsed = hintsUsed
        )
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (!state.isLoading && !state.isPaused && !state.isCompleted && !state.isGameOver && state.puzzle != null) {
                    _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    private fun emitSound(event: SoundEvent) {
        if (_prefs.value.soundEffectsEnabled) {
            _soundEvents.tryEmit(event)
        }
    }

    private fun checkNewHouseCompletions(newBoard: IntArray, puzzle: SudokuPuzzle): Boolean {
        val currentHouses = QoLHelpers.findCompletedHouses(newBoard, puzzle.variant, puzzle.cages)
        val newlyCompleted = currentHouses.keys - completedHouseKeys
        completedHouseKeys = currentHouses.keys
        if (newlyCompleted.isNotEmpty()) {
            val cellsToPulse = newlyCompleted.flatMap { currentHouses[it].orEmpty() }.toSet()
            triggerPulse(cellsToPulse)
            return true
        }
        return false
    }

    private fun triggerPulse(cells: Set<Int>) {
        if (cells.isEmpty()) return
        pulseJob?.cancel()
        _uiState.update { it.copy(pulsingCells = cells) }
        pulseJob = viewModelScope.launch {
            delay(700L)
            _uiState.update { it.copy(pulsingCells = emptySet()) }
        }
    }

    fun selectCell(index: Int) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        if (state.isEraseMode) {
            _uiState.update {
                it.copy(
                    selectedCell = index,
                    selectedCells = setOf(index),
                    statusBanner = null
                )
            }
            eraseTargets(setOf(index))
            return
        }

        val locked = state.lockedDigit
        if (locked != null) {
            val givenVal = puzzle.givens[index]
            if (givenVal != 0) {
                // Tapping a given cell switches the active highlight/digit to that given's number
                _uiState.update {
                    it.copy(
                        selectedCell = index,
                        selectedCells = setOf(index),
                        lockedDigit = givenVal,
                        statusBanner = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        selectedCell = index,
                        selectedCells = setOf(index),
                        statusBanner = null
                    )
                }
                if (!state.isNotesMode && state.board[index] == locked) {
                    // Tapping a user-filled cell with the same active digit clears it; keeps digit active
                    eraseTargets(setOf(index))
                } else {
                    // Fills empty cell, overwrites different user digit, or toggles note; keeps digit active
                    inputDigit(locked)
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    selectedCell = index,
                    selectedCells = setOf(index),
                    statusBanner = null
                )
            }
        }
    }

    fun startDragSelection(index: Int) {
        val state = _uiState.value
        if (state.isPaused || state.isCompleted || state.isGameOver || state.puzzle == null) return
        _uiState.update {
            it.copy(
                selectedCell = index,
                selectedCells = setOf(index),
                statusBanner = null
            )
        }
    }

    fun extendDragSelection(index: Int) {
        val state = _uiState.value
        if (state.isPaused || state.isCompleted || state.isGameOver || state.puzzle == null) return
        if (index in state.selectedCells) return
        _uiState.update {
            it.copy(
                selectedCell = index,
                selectedCells = it.selectedCells + index
            )
        }
    }

    fun onDigitKeyTap(digit: Int) {
        val state = _uiState.value
        if (state.isPaused || state.isCompleted || state.isGameOver || state.puzzle == null) return

        if (_prefs.value.digitFirstDefault) {
            // If user drag-selected multiple cells in Notes mode, batch-toggle the note and activate digit
            if (state.selectedCells.size > 1 && state.isNotesMode) {
                _uiState.update { it.copy(lockedDigit = digit, isEraseMode = false, statusBanner = null) }
                inputDigit(digit)
            } else {
                // Toggle active digit (tap again to return to clear state)
                _uiState.update {
                    it.copy(
                        lockedDigit = if (it.lockedDigit == digit) null else digit,
                        isEraseMode = false,
                        statusBanner = null
                    )
                }
            }
        } else {
            // Cell-First mode: if a digit is locked, toggle/switch lock; otherwise input into selected cell
            if (state.lockedDigit != null) {
                toggleDigitLock(digit)
            } else {
                _uiState.update { it.copy(isEraseMode = false) }
                inputDigit(digit)
            }
        }
    }

    fun toggleDigitLock(digit: Int) {
        _uiState.update { state ->
            state.copy(
                lockedDigit = if (state.lockedDigit == digit) null else digit,
                isEraseMode = false,
                statusBanner = null
            )
        }
    }

    fun toggleNotesMode() {
        _uiState.update { it.copy(isNotesMode = !it.isNotesMode) }
    }

    fun toggleZenMode() {
        viewModelScope.launch {
            prefsRepo.updateBool("zen_mode", !_prefs.value.zenModeEnabled)
        }
    }

    fun applyCellColor(colorIndex: Int) {
        val state = _uiState.value
        if (state.isPaused || state.isCompleted || state.isGameOver || state.puzzle == null) return
        val targets = state.selectedCells.ifEmpty { state.selectedCell?.let { setOf(it) } ?: emptySet() }
        if (targets.isEmpty()) return

        val updated = state.cellColors.toMutableMap()
        if (colorIndex <= 0) {
            targets.forEach { updated.remove(it) }
        } else {
            val allAlreadyColor = targets.all { updated[it] == colorIndex }
            if (allAlreadyColor) {
                targets.forEach { updated.remove(it) }
            } else {
                targets.forEach { updated[it] = colorIndex }
            }
        }
        if (updated == state.cellColors) return

        pushUndo(
            prevBoard = state.board,
            newBoard = state.board,
            prevNotes = state.notes,
            newNotes = state.notes,
            prevColors = state.cellColors,
            newColors = updated,
            focusCell = state.selectedCell
        )
        _uiState.update {
            it.copy(
                cellColors = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        persistCurrentState()
    }

    fun inputDigit(digit: Int) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        val targets = state.selectedCells.ifEmpty { state.selectedCell?.let { setOf(it) } ?: emptySet() }
        if (targets.isEmpty()) return

        // Notes mode supports multi-cell batch toggling
        if (state.isNotesMode) {
            val editableEmpty = targets.filter { puzzle.givens[it] == 0 && state.board[it] == 0 }
            if (editableEmpty.isEmpty()) return
            val updatedMap = state.notes.toMutableMap()
            val allHaveDigit = editableEmpty.all { digit in updatedMap[it].orEmpty() }
            for (cell in editableEmpty) {
                val old = updatedMap[cell].orEmpty()
                val next = if (allHaveDigit) old - digit else old + digit
                if (next.isEmpty()) updatedMap.remove(cell) else updatedMap[cell] = next
            }
            pushUndo(
                prevBoard = state.board,
                newBoard = state.board,
                prevNotes = state.notes,
                newNotes = updatedMap,
                prevColors = state.cellColors,
                newColors = state.cellColors,
                focusCell = state.selectedCell
            )
            emitSound(SoundEvent.NOTE)
            _uiState.update {
                it.copy(
                    notes = updatedMap,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false,
                    coachHint = null
                )
            }
            persistCurrentState()
            return
        }

        // Single-cell digit placement
        val cell = state.selectedCell ?: targets.first()
        if (puzzle.givens[cell] != 0) return
        val prevValue = state.board[cell]
        if (prevValue == digit) return

        val newBoard = state.board.copyOf()
        newBoard[cell] = digit
        val updatedNotes = state.notes.toMutableMap()
        updatedNotes.remove(cell)

        if (_prefs.value.autoRemoveNotes) {
            for (peer in BoardGeometry.peersOf(cell, puzzle.variant, puzzle.cages)) {
                val peerNotes = updatedNotes[peer]
                if (peerNotes != null && digit in peerNotes) {
                    val nextPeerNotes = peerNotes - digit
                    if (nextPeerNotes.isEmpty()) updatedNotes.remove(peer) else updatedNotes[peer] = nextPeerNotes
                }
            }
        }

        val isMistake = digit != puzzle.solution[cell]
        val nextMistakes = if (isMistake) state.mistakes + 1 else state.mistakes
        val limitActive = _prefs.value.mistakeLimitEnabled && !state.unlimitedMistakesOverride
        val gameOver = limitActive && nextMistakes >= state.maxMistakes

        val conflicts = BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)
        val solved = !gameOver && BoardGeometry.isBoardSolved(newBoard, puzzle.variant, puzzle.cages)

        pushUndo(
            prevBoard = state.board,
            newBoard = newBoard,
            prevNotes = state.notes,
            newNotes = updatedNotes,
            prevColors = state.cellColors,
            newColors = state.cellColors,
            focusCell = cell
        )

        val houseCompleted = if (!isMistake && !solved) checkNewHouseCompletions(newBoard, puzzle) else false
        when {
            solved -> emitSound(SoundEvent.PUZZLE_COMPLETE)
            isMistake -> emitSound(SoundEvent.MISTAKE)
            houseCompleted -> emitSound(SoundEvent.HOUSE_COMPLETE)
            else -> emitSound(SoundEvent.PLACE)
        }

        _uiState.update {
            it.copy(
                board = newBoard,
                notes = updatedNotes,
                conflicts = conflicts,
                mistakes = nextMistakes,
                isCompleted = solved,
                isGameOver = gameOver,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                coachHint = null,
                statusBanner = null
            )
        }

        if (solved) {
            timerJob?.cancel()
            viewModelScope.launch {
                repository.recordCompletion(
                    puzzle = puzzle,
                    elapsedSeconds = _uiState.value.elapsedSeconds,
                    mistakes = nextMistakes,
                    hintsUsed = _uiState.value.hintsUsed,
                    isWon = true
                )
            }
        } else if (gameOver) {
            timerJob?.cancel()
            viewModelScope.launch {
                repository.recordCompletion(
                    puzzle = puzzle,
                    elapsedSeconds = _uiState.value.elapsedSeconds,
                    mistakes = nextMistakes,
                    hintsUsed = _uiState.value.hintsUsed,
                    isWon = false
                )
            }
        } else {
            persistCurrentState()
        }
    }

    /**
     * Hybrid Erase:
     * - If Erase mode is already ON, turns it OFF.
     * - If Erase mode is OFF and an editable selected cell has a value or notes, clears it once.
     * - Otherwise (nothing selected, or selected cell is empty/given), activates Erase mode (clears active digit).
     */
    fun eraseSelected() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        if (state.isEraseMode) {
            _uiState.update { it.copy(isEraseMode = false) }
            return
        }

        val targets = state.selectedCells.ifEmpty { state.selectedCell?.let { setOf(it) } ?: emptySet() }
        val hasClosableContent = targets.any { cell ->
            puzzle.givens[cell] == 0 && (state.board[cell] != 0 || state.notes.containsKey(cell))
        }
        if (hasClosableContent) {
            eraseTargets(targets)
        } else {
            _uiState.update {
                it.copy(
                    isEraseMode = true,
                    lockedDigit = null,
                    statusBanner = null
                )
            }
        }
    }

    private fun eraseTargets(targets: Set<Int>) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val editable = targets.filter { puzzle.givens[it] == 0 }
        if (editable.isEmpty()) return

        val newBoard = state.board.copyOf()
        val updatedNotes = state.notes.toMutableMap()
        var changed = false
        for (cell in editable) {
            if (newBoard[cell] != 0 || updatedNotes.containsKey(cell)) {
                newBoard[cell] = 0
                updatedNotes.remove(cell)
                changed = true
            }
        }
        if (!changed) return

        val conflicts = BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)
        completedHouseKeys = QoLHelpers.findCompletedHouses(newBoard, puzzle.variant, puzzle.cages).keys

        pushUndo(
            prevBoard = state.board,
            newBoard = newBoard,
            prevNotes = state.notes,
            newNotes = updatedNotes,
            prevColors = state.cellColors,
            newColors = state.cellColors,
            focusCell = state.selectedCell
        )
        _uiState.update {
            it.copy(
                board = newBoard,
                notes = updatedNotes,
                conflicts = conflicts,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                coachHint = null
            )
        }
        persistCurrentState()
    }

    /**
     * Manual on-demand Fill Singles tool: fills all current naked singles in one undoable step.
     */
    fun fillNakedSingles() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        if (state.conflicts.isNotEmpty()) {
            _uiState.update { it.copy(statusBanner = "Fix current conflicts before filling singles") }
            return
        }

        val candidatesMap = BoardGeometry.computeAllCandidates(state.board, puzzle.variant, puzzle.cages)
        val singles = candidatesMap.filter { (_, cands) -> cands.size == 1 }
        if (singles.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "No naked singles available right now") }
            return
        }

        val newBoard = state.board.copyOf()
        val updatedNotes = state.notes.toMutableMap()
        var placedCount = 0
        for ((cell, cands) in singles) {
            if (newBoard[cell] == 0) {
                val digit = cands.first()
                newBoard[cell] = digit
                updatedNotes.remove(cell)
                placedCount++
                if (_prefs.value.autoRemoveNotes) {
                    for (peer in BoardGeometry.peersOf(cell, puzzle.variant, puzzle.cages)) {
                        val peerNotes = updatedNotes[peer]
                        if (peerNotes != null && digit in peerNotes) {
                            val next = peerNotes - digit
                            if (next.isEmpty()) updatedNotes.remove(peer) else updatedNotes[peer] = next
                        }
                    }
                }
            }
        }
        if (placedCount == 0) return

        val conflicts = BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)
        val solved = BoardGeometry.isBoardSolved(newBoard, puzzle.variant, puzzle.cages)
        pushUndo(
            prevBoard = state.board,
            newBoard = newBoard,
            prevNotes = state.notes,
            newNotes = updatedNotes,
            prevColors = state.cellColors,
            newColors = state.cellColors,
            focusCell = singles.keys.firstOrNull()
        )

        val houseCompleted = if (!solved) checkNewHouseCompletions(newBoard, puzzle) else false
        when {
            solved -> emitSound(SoundEvent.PUZZLE_COMPLETE)
            houseCompleted -> emitSound(SoundEvent.HOUSE_COMPLETE)
            else -> emitSound(SoundEvent.PLACE)
        }

        _uiState.update {
            it.copy(
                board = newBoard,
                notes = updatedNotes,
                conflicts = conflicts,
                isCompleted = solved,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                coachHint = null,
                statusBanner = "Filled $placedCount naked single${if (placedCount == 1) "" else "s"}"
            )
        }

        if (solved) {
            timerJob?.cancel()
            viewModelScope.launch {
                repository.recordCompletion(
                    puzzle = puzzle,
                    elapsedSeconds = _uiState.value.elapsedSeconds,
                    mistakes = _uiState.value.mistakes,
                    hintsUsed = _uiState.value.hintsUsed,
                    isWon = true
                )
            }
        } else {
            persistCurrentState()
        }
    }

    fun saveCheckpoint() {
        val state = _uiState.value
        if (state.puzzle == null || state.isCompleted || state.isGameOver) return
        savedCheckpoint = BoardCheckpoint(
            board = state.board.copyOf(),
            notes = state.notes.mapValues { it.value.toSet() },
            cellColors = state.cellColors.toMap()
        )
        _uiState.update {
            it.copy(
                hasCheckpoint = true,
                statusBanner = "Checkpoint saved"
            )
        }
        persistCurrentState()
    }

    fun restoreCheckpoint() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val cp = savedCheckpoint ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        val restoredBoard = cp.board.copyOf()
        val restoredNotes = cp.notes.mapValues { it.value.toSet() }
        val restoredColors = cp.cellColors.toMap()

        pushUndo(
            prevBoard = state.board,
            newBoard = restoredBoard,
            prevNotes = state.notes,
            newNotes = restoredNotes,
            prevColors = state.cellColors,
            newColors = restoredColors,
            focusCell = state.selectedCell
        )

        completedHouseKeys = QoLHelpers.findCompletedHouses(restoredBoard, puzzle.variant, puzzle.cages).keys
        val conflicts = BoardGeometry.findConflicts(restoredBoard, puzzle.variant, puzzle.cages)

        _uiState.update {
            it.copy(
                board = restoredBoard,
                notes = restoredNotes,
                cellColors = restoredColors,
                conflicts = conflicts,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                coachHint = null,
                statusBanner = "Restored saved checkpoint"
            )
        }
        persistCurrentState()
    }

    fun undo() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (undoStack.isEmpty() || state.isPaused || state.isCompleted || state.isGameOver) return

        val entry = undoStack.removeLast()
        redoStack.addLast(entry)

        val restoredBoard = entry.prevBoard.copyOf()
        val conflicts = BoardGeometry.findConflicts(restoredBoard, puzzle.variant, puzzle.cages)
        completedHouseKeys = QoLHelpers.findCompletedHouses(restoredBoard, puzzle.variant, puzzle.cages).keys

        _uiState.update {
            it.copy(
                board = restoredBoard,
                notes = entry.prevNotes,
                cellColors = entry.prevCellColors,
                conflicts = conflicts,
                selectedCell = entry.focusCell ?: it.selectedCell,
                selectedCells = entry.focusCell?.let { c -> setOf(c) } ?: emptySet(),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                coachHint = null
            )
        }
        persistCurrentState()
    }

    fun redo() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (redoStack.isEmpty() || state.isPaused || state.isCompleted || state.isGameOver) return

        val entry = redoStack.removeLast()
        undoStack.addLast(entry)

        val nextBoard = entry.newBoard.copyOf()
        val conflicts = BoardGeometry.findConflicts(nextBoard, puzzle.variant, puzzle.cages)
        completedHouseKeys = QoLHelpers.findCompletedHouses(nextBoard, puzzle.variant, puzzle.cages).keys

        _uiState.update {
            it.copy(
                board = nextBoard,
                notes = entry.newNotes,
                cellColors = entry.newCellColors,
                conflicts = conflicts,
                selectedCell = entry.focusCell ?: it.selectedCell,
                selectedCells = entry.focusCell?.let { c -> setOf(c) } ?: emptySet(),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                coachHint = null
            )
        }
        persistCurrentState()
    }

    private fun pushUndo(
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
        if (undoStack.size > 150) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun autoFillCandidates() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return
        val computed = BoardGeometry.computeAllCandidates(state.board, puzzle.variant, puzzle.cages)
        pushUndo(
            prevBoard = state.board,
            newBoard = state.board,
            prevNotes = state.notes,
            newNotes = computed,
            prevColors = state.cellColors,
            newColors = state.cellColors,
            focusCell = state.selectedCell
        )
        _uiState.update {
            it.copy(
                notes = computed,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                statusBanner = "Pencil marks filled for all empty cells"
            )
        }
        persistCurrentState()
    }

    fun requestCoachHint() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        val existing = state.coachHint
        if (existing != null && !existing.revealedStep2) {
            _uiState.update { it.copy(coachHint = existing.copy(revealedStep2 = true)) }
            return
        }

        val hint = LogicalCoachEngine.findNextHint(
            board = state.board,
            solution = puzzle.solution,
            variant = puzzle.variant,
            cages = puzzle.cages,
            userNotes = state.notes
        )
        if (hint != null) {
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
        _uiState.update { state ->
            state.coachHint?.let { state.copy(coachHint = it.copy(revealedStep2 = true)) } ?: state
        }
    }

    fun dismissCoachHint() {
        _uiState.update { it.copy(coachHint = null) }
    }

    fun applyCoachHint() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val hint = state.coachHint ?: return

        if (hint.placementCell != null && hint.targetDigit != null) {
            _uiState.update {
                it.copy(
                    selectedCell = hint.placementCell,
                    selectedCells = setOf(hint.placementCell),
                    isNotesMode = false,
                    coachHint = null
                )
            }
            inputDigit(hint.targetDigit)
        } else if (hint.eliminations.isNotEmpty()) {
            val baseNotes = if (state.notes.isEmpty()) {
                BoardGeometry.computeAllCandidates(state.board, puzzle.variant, puzzle.cages).toMutableMap()
            } else {
                state.notes.toMutableMap()
            }
            for ((cell, removedDigits) in hint.eliminations) {
                val current = baseNotes[cell] ?: BoardGeometry.candidatesForCell(state.board, cell, puzzle.variant, puzzle.cages)
                val remaining = current - removedDigits
                if (remaining.isEmpty()) baseNotes.remove(cell) else baseNotes[cell] = remaining
            }
            pushUndo(
                prevBoard = state.board,
                newBoard = state.board,
                prevNotes = state.notes,
                newNotes = baseNotes,
                prevColors = state.cellColors,
                newColors = state.cellColors,
                focusCell = state.selectedCell
            )
            _uiState.update {
                it.copy(
                    notes = baseNotes,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false,
                    coachHint = null,
                    statusBanner = "Eliminated candidates via ${hint.technique.displayName}"
                )
            }
            persistCurrentState()
        }
    }

    fun togglePause() {
        _uiState.update { it.copy(isPaused = !it.isPaused) }
        persistCurrentState()
    }

    fun continueUnlimitedAfterGameOver() {
        _uiState.update {
            it.copy(
                isGameOver = false,
                unlimitedMistakesOverride = true
            )
        }
        startTimer()
    }

    fun restartCurrentPuzzle() {
        val puzzle = _uiState.value.puzzle ?: return
        resetInternalState()
        val freshBoard = puzzle.givens.copyOf()
        completedHouseKeys = QoLHelpers.findCompletedHouses(freshBoard, puzzle.variant, puzzle.cages).keys
        _uiState.value = GameUiState(
            isLoading = false,
            puzzle = puzzle,
            board = freshBoard,
            statusBanner = "Puzzle restarted"
        )
        persistCurrentState()
        startTimer()
    }

    fun exportGivensString(): String? = _uiState.value.puzzle?.let { QoLHelpers.exportBoardString(it.givens) }

    fun exportCurrentBoardString(): String? {
        val board = _uiState.value.board
        return if (board.isEmpty()) null else QoLHelpers.exportBoardString(board)
    }

    fun buildShareResultText(): String? {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return null
        return QoLHelpers.buildShareResultText(
            puzzle = puzzle,
            elapsedSeconds = state.elapsedSeconds,
            mistakes = state.mistakes,
            hintsUsed = state.hintsUsed
        )
    }

    fun showTransientBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun persistCurrentState() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isCompleted || state.isGameOver) return
        viewModelScope.launch {
            repository.saveGame(
                puzzle = puzzle,
                currentBoard = state.board,
                notes = state.notes,
                cellColors = state.cellColors,
                checkpoint = savedCheckpoint,
                elapsedSeconds = state.elapsedSeconds,
                mistakes = state.mistakes,
                hintsUsed = state.hintsUsed
            )
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        pulseJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: SudokuRepository,
        private val prefsRepo: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(repository, prefsRepo) as T
        }
    }
}
