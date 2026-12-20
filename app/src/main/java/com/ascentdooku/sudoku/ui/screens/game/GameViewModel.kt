package com.ascentdooku.sudoku.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ascentdooku.sudoku.data.preferences.UserPreferences
import com.ascentdooku.sudoku.data.preferences.UserPreferencesRepository
import com.ascentdooku.sudoku.data.repository.SudokuRepository
import com.ascentdooku.sudoku.domain.engine.BoardGeometry
import com.ascentdooku.sudoku.domain.engine.LogicalCoachEngine
import com.ascentdooku.sudoku.domain.engine.SudokuGenerator
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.Difficulty
import com.ascentdooku.sudoku.domain.model.MoveRecord
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GameUiState(
    val isLoading: Boolean = true,
    val puzzle: SudokuPuzzle? = null,
    val board: IntArray = IntArray(0),
    val notes: Map<Int, Set<Int>> = emptyMap(),
    val conflicts: Set<Int> = emptySet(),
    val selectedCell: Int? = null,
    val lockedDigit: Int? = null,
    val isNotesMode: Boolean = false,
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

    private val undoStack = ArrayDeque<MoveRecord>()
    private val redoStack = ArrayDeque<MoveRecord>()
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.preferences.collect { p ->
                _prefs.value = p
            }
        }
    }

    fun startNewGame(variant: SudokuVariant, difficulty: Difficulty) {
        timerJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        _uiState.value = GameUiState(isLoading = true)
        viewModelScope.launch {
            val currentPrefs = prefsRepo.preferences.first()
            val puzzle = withContext(Dispatchers.Default) {
                SudokuGenerator.generate(variant = variant, difficulty = difficulty)
            }
            val board = puzzle.givens.copyOf()
            _uiState.value = GameUiState(
                isLoading = false,
                puzzle = puzzle,
                board = board,
                lockedDigit = if (currentPrefs.digitFirstDefault) 1 else null
            )
            persistCurrentState()
            startTimer()
        }
    }

    fun startDailyGame(isoDate: String) {
        timerJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        _uiState.value = GameUiState(isLoading = true)
        viewModelScope.launch {
            val slotKey = "DAILY_$isoDate"
            val saved = repository.loadSavedGame(slotKey)
            if (saved != null) {
                loadSnapshot(saved.puzzle, saved.currentBoard, saved.notes, saved.elapsedSeconds, saved.mistakes, saved.hintsUsed)
            } else {
                val puzzle = withContext(Dispatchers.Default) {
                    SudokuGenerator.generateDaily(isoDate)
                }
                loadSnapshot(puzzle, puzzle.givens.copyOf(), emptyMap(), 0L, 0, 0)
                persistCurrentState()
            }
        }
    }

    fun resumeGame(slotKey: String) {
        timerJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        _uiState.value = GameUiState(isLoading = true)
        viewModelScope.launch {
            val saved = repository.loadSavedGame(slotKey)
            if (saved != null) {
                loadSnapshot(saved.puzzle, saved.currentBoard, saved.notes, saved.elapsedSeconds, saved.mistakes, saved.hintsUsed)
            } else {
                startNewGame(SudokuVariant.CLASSIC_9X9, Difficulty.MEDIUM)
            }
        }
    }

    private fun loadSnapshot(
        puzzle: SudokuPuzzle,
        board: IntArray,
        notes: Map<Int, Set<Int>>,
        elapsed: Long,
        mistakes: Int,
        hintsUsed: Int
    ) {
        val conflicts = BoardGeometry.findConflicts(board, puzzle.variant, puzzle.cages)
        _uiState.value = GameUiState(
            isLoading = false,
            puzzle = puzzle,
            board = board,
            notes = notes,
            conflicts = conflicts,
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

    fun selectCell(index: Int) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return

        // If digit-first lock is active and cell is editable, apply digit directly
        val locked = state.lockedDigit
        if (locked != null && puzzle.givens[index] == 0) {
            _uiState.update { it.copy(selectedCell = index) }
            inputDigit(locked)
        } else {
            _uiState.update { it.copy(selectedCell = index, statusBanner = null) }
        }
    }

    fun toggleDigitLock(digit: Int) {
        _uiState.update { state ->
            state.copy(lockedDigit = if (state.lockedDigit == digit) null else digit)
        }
    }

    fun toggleNotesMode() {
        _uiState.update { it.copy(isNotesMode = !it.isNotesMode) }
    }

    fun inputDigit(digit: Int) {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val cell = state.selectedCell ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return
        if (puzzle.givens[cell] != 0) return

        if (state.isNotesMode) {
            if (state.board[cell] != 0) return
            val oldNotes = state.notes[cell].orEmpty()
            val newNotes = if (digit in oldNotes) oldNotes - digit else oldNotes + digit
            val updatedMap = state.notes.toMutableMap()
            if (newNotes.isEmpty()) updatedMap.remove(cell) else updatedMap[cell] = newNotes

            undoStack.addLast(
                MoveRecord(
                    index = cell,
                    prevValue = 0,
                    newValue = 0,
                    prevNotes = oldNotes,
                    newNotes = newNotes
                )
            )
            redoStack.clear()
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

        val prevValue = state.board[cell]
        if (prevValue == digit) return

        val newBoard = state.board.copyOf()
        newBoard[cell] = digit
        val prevNotes = state.notes[cell].orEmpty()
        val updatedNotes = state.notes.toMutableMap()
        updatedNotes.remove(cell)

        val clearedPeers = HashMap<Int, Int>()
        if (_prefs.value.autoRemoveNotes) {
            for (peer in BoardGeometry.peersOf(cell, puzzle.variant, puzzle.cages)) {
                val peerNotes = updatedNotes[peer]
                if (peerNotes != null && digit in peerNotes) {
                    clearedPeers[peer] = digit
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

        undoStack.addLast(
            MoveRecord(
                index = cell,
                prevValue = prevValue,
                newValue = digit,
                prevNotes = prevNotes,
                newNotes = emptySet(),
                clearedPeerNotes = clearedPeers
            )
        )
        redoStack.clear()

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

    fun eraseSelected() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        val cell = state.selectedCell ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return
        if (puzzle.givens[cell] != 0) return

        val prevValue = state.board[cell]
        val prevNotes = state.notes[cell].orEmpty()
        if (prevValue == 0 && prevNotes.isEmpty()) return

        val newBoard = state.board.copyOf()
        newBoard[cell] = 0
        val updatedNotes = state.notes.toMutableMap().apply { remove(cell) }
        val conflicts = BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)

        undoStack.addLast(
            MoveRecord(
                index = cell,
                prevValue = prevValue,
                newValue = 0,
                prevNotes = prevNotes,
                newNotes = emptySet()
            )
        )
        redoStack.clear()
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

    fun undo() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (undoStack.isEmpty() || state.isPaused || state.isCompleted || state.isGameOver) return

        val move = undoStack.removeLast()
        redoStack.addLast(move)

        val newBoard = state.board.copyOf()
        newBoard[move.index] = move.prevValue
        val updatedNotes = state.notes.toMutableMap()
        if (move.prevNotes.isEmpty()) updatedNotes.remove(move.index) else updatedNotes[move.index] = move.prevNotes
        for ((peer, digit) in move.clearedPeerNotes) {
            updatedNotes[peer] = updatedNotes[peer].orEmpty() + digit
        }
        val conflicts = BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)

        _uiState.update {
            it.copy(
                board = newBoard,
                notes = updatedNotes,
                conflicts = conflicts,
                selectedCell = move.index,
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

        val move = redoStack.removeLast()
        undoStack.addLast(move)

        val newBoard = state.board.copyOf()
        newBoard[move.index] = move.newValue
        val updatedNotes = state.notes.toMutableMap()
        if (move.newNotes.isEmpty()) updatedNotes.remove(move.index) else updatedNotes[move.index] = move.newNotes
        for ((peer, digit) in move.clearedPeerNotes) {
            val next = updatedNotes[peer].orEmpty() - digit
            if (next.isEmpty()) updatedNotes.remove(peer) else updatedNotes[peer] = next
        }
        val conflicts = BoardGeometry.findConflicts(newBoard, puzzle.variant, puzzle.cages)

        _uiState.update {
            it.copy(
                board = newBoard,
                notes = updatedNotes,
                conflicts = conflicts,
                selectedCell = move.index,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                coachHint = null
            )
        }
        persistCurrentState()
    }

    fun autoFillCandidates() {
        val state = _uiState.value
        val puzzle = state.puzzle ?: return
        if (state.isPaused || state.isCompleted || state.isGameOver) return
        val computed = BoardGeometry.computeAllCandidates(state.board, puzzle.variant, puzzle.cages)
        _uiState.update {
            it.copy(
                notes = computed,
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
            _uiState.update {
                it.copy(
                    coachHint = hint,
                    hintsUsed = it.hintsUsed + 1,
                    selectedCell = hint.primaryCells.firstOrNull() ?: it.selectedCell,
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
                    isNotesMode = false,
                    coachHint = null
                )
            }
            inputDigit(hint.targetDigit)
        } else if (hint.eliminations.isNotEmpty()) {
            // Ensure candidates exist on affected cells, then eliminate the deduced candidates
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
            _uiState.update {
                it.copy(
                    notes = baseNotes,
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
        undoStack.clear()
        redoStack.clear()
        _uiState.value = GameUiState(
            isLoading = false,
            puzzle = puzzle,
            board = puzzle.givens.copyOf()
        )
        persistCurrentState()
        startTimer()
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
                elapsedSeconds = state.elapsedSeconds,
                mistakes = state.mistakes,
                hintsUsed = state.hintsUsed
            )
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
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
