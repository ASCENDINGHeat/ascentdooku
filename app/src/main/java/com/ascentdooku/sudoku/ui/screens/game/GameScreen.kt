package com.ascentdooku.sudoku.ui.screens.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascentdooku.sudoku.data.preferences.KeypadLayout
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.audio.SoundEffectsPlayer
import com.ascentdooku.sudoku.ui.components.BoardErgonomicsConfig
import com.ascentdooku.sudoku.ui.components.SudokuBoard
import com.ascentdooku.sudoku.ui.screens.home.formatTime
import kotlinx.coroutines.flow.StateFlow

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val soundPlayer = remember { SoundEffectsPlayer() }

    var showToolsStrip by remember { mutableStateOf(false) }
    var showKillerCombosSheet by remember { mutableStateOf(false) }
    var showReplayDialog by remember { mutableStateOf(false) }
    var struckCombos by remember(state.puzzle?.id) { mutableStateOf<Map<Int, Set<String>>>(emptyMap()) }

    LaunchedEffect(Unit) {
        viewModel.ensurePuzzleLoaded()
    }

    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer.release() }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.onAppBackgrounded()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(prefs.keepScreenAwake) {
        val window = context.findActivity()?.window
        if (prefs.keepScreenAwake) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            viewModel.onLeaveGameScreen()
        }
    }

    LaunchedEffect(soundPlayer) {
        viewModel.soundEvents.collect { soundPlayer.play(it) }
    }

    val puzzle = state.puzzle
    val highlightedDigit = state.lockedDigit
        ?: state.selectedCell?.let { state.board.getOrNull(it)?.takeIf { d -> d != 0 } }
    val selectedKillerCage: KillerCage? = remember(puzzle, state.selectedCell) {
        if (puzzle?.variant == SudokuVariant.KILLER_9X9 && state.selectedCell != null) {
            puzzle.cages.firstOrNull { state.selectedCell in it.cells }
        } else null
    }

    Scaffold(
        topBar = {
            GameTopBar(
                puzzle = puzzle,
                zenModeEnabled = prefs.zenModeEnabled,
                isPaused = state.isPaused,
                hasCheckpoint = state.hasCheckpoint,
                onBack = { viewModel.onLeaveGameScreen(); onBack() },
                onToggleZen = viewModel::toggleZenMode,
                onTogglePause = viewModel::togglePause,
                onSaveCheckpoint = viewModel::saveCheckpoint,
                onRestoreCheckpoint = viewModel::restoreCheckpoint,
                onCheckBoard = viewModel::checkBoard,
                onBacktrackSafe = viewModel::backtrackToLastSafeState,
                onCopyGivens = { ctx ->
                    viewModel.exportGivensString()?.let { str ->
                        copyToClipboard(ctx, "AscentDooku Puzzle", str)
                        viewModel.showTransientBanner("Copied ${str.length}-char puzzle string")
                    }
                },
                onCopyBoard = { ctx ->
                    viewModel.exportCurrentBoardString()?.let { str ->
                        copyToClipboard(ctx, "AscentDooku Board", str)
                        viewModel.showTransientBanner("Copied current board string")
                    }
                },
                onRestart = { struckCombos = emptyMap(); viewModel.restartCurrentPuzzle() },
                onOpenSettings = onOpenSettings
            )
        }
    ) { innerPadding ->
        if (state.isLoading || puzzle == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Generating unique-solution puzzle…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = BoardErgonomicsConfig.boardHorizontalMargin, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!prefs.zenModeEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val mistakeText = if (prefs.mistakeLimitEnabled && !state.unlimitedMistakesOverride) {
                        "Mistakes: ${state.mistakes}/${state.maxMistakes}"
                    } else "Mistakes: ${state.mistakes}"
                    Text(
                        text = mistakeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (state.selectedCells.size > 1) "${state.selectedCells.size} cells selected"
                        else "Hints: ${state.hintsUsed}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.selectedCells.size > 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (prefs.showTimer) {
                        GameTimerText(viewModel.elapsedSeconds)
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (state.isPaused) {
                    Card(
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Game Paused", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = viewModel::togglePause) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Text("Resume")
                            }
                        }
                    }
                } else {
                    SudokuBoard(
                        variant = puzzle.variant,
                        givens = puzzle.givens,
                        board = state.board,
                        notes = state.notes,
                        cages = puzzle.cages,
                        selectedCell = state.selectedCell,
                        selectedCells = state.selectedCells,
                        cellColors = state.cellColors,
                        pulsingCells = state.pulsingCells,
                        checkedWrongCells = state.checkedWrongCells,
                        highlightedDigit = highlightedDigit,
                        conflicts = state.conflicts,
                        coachHint = state.coachHint,
                        showPeerHighlight = prefs.peerHighlight,
                        showSameDigitHighlight = prefs.sameDigitHighlight,
                        candidateDigitFilter = prefs.candidateDigitFilter,
                        showCrossHatching = prefs.crossHatching,
                        showColorblindMarkers = prefs.colorblindMarkers,
                        highContrastGrid = prefs.highContrastGrid,
                        showLiveConflicts = prefs.liveConflictHighlight,
                        showKillerRemaining = prefs.killerCageRemainingHelper,
                        fontScale = prefs.boardFontScale,
                        onCellClick = { idx ->
                            if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectCell(idx)
                        },
                        onDragSelectStart = viewModel::startDragSelection,
                        onDragSelectExtend = viewModel::extendDragSelection
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val coach = state.coachHint
            if (coach != null) {
                SmartCoachCard(
                    hint = coach,
                    onRevealStep2 = viewModel::revealCoachStep2,
                    onApply = viewModel::applyCoachHint,
                    onDismiss = viewModel::dismissCoachHint,
                    onLearnMore = coach.technique.guideId?.let { id -> { onOpenGuide(id) } }
                )
            } else if (state.statusBanner != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            GamePrimaryToolbar(
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                isEraseMode = state.isEraseMode,
                isNotesMode = state.isNotesMode,
                hasCoachHint = state.coachHint != null,
                zenModeEnabled = prefs.zenModeEnabled,
                showEraseInToolbar = prefs.keypadLayout != KeypadLayout.COMPACT_2_ROW,
                showToolsStrip = showToolsStrip,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onErase = viewModel::eraseSelected,
                onToggleNotes = viewModel::toggleNotesMode,
                onToggleTools = { showToolsStrip = !showToolsStrip },
                onCoach = viewModel::requestCoachHint
            )

            GameToolsStrip(
                visible = showToolsStrip,
                variant = puzzle.variant,
                hasCheckpoint = state.hasCheckpoint,
                showColorblindMarkers = prefs.colorblindMarkers,
                onApplyColor = viewModel::applyCellColor,
                onFillSingles = viewModel::fillNakedSingles,
                onAutoNotes = viewModel::autoFillCandidates,
                onCheckBoard = viewModel::checkBoard,
                onBacktrackSafe = viewModel::backtrackToLastSafeState,
                onClearAllNotes = viewModel::clearAllNotes,
                onClearAllColors = viewModel::clearAllColors,
                onSaveCheckpoint = viewModel::saveCheckpoint,
                onRestoreCheckpoint = viewModel::restoreCheckpoint,
                onOpenKillerCombos = { showKillerCombosSheet = true }
            )

            GameNumberPad(
                gridSize = puzzle.variant.gridSize,
                board = state.board,
                lockedDigit = state.lockedDigit,
                isEraseMode = state.isEraseMode,
                prefs = prefs,
                onDigitTap = viewModel::onDigitKeyTap,
                onDigitLongPress = viewModel::toggleDigitLock,
                onEraseTap = viewModel::eraseSelected
            )
        }
    }

    if (showKillerCombosSheet && puzzle?.variant == SudokuVariant.KILLER_9X9) {
        KillerCombosSheet(
            cage = selectedKillerCage ?: puzzle.cages.firstOrNull(),
            board = state.board,
            struckCombos = struckCombos,
            onToggleStrike = { cageId, nextSet -> struckCombos = struckCombos + (cageId to nextSet) },
            onDismiss = { showKillerCombosSheet = false }
        )
    }

    if (state.isCompleted && puzzle != null) {
        val replayFrames = remember(state.isCompleted) { viewModel.buildReplayFrames() }
        val finalElapsed by viewModel.elapsedSeconds.collectAsStateWithLifecycle()
        if (showReplayDialog) {
            SolveReplayDialog(
                puzzle = puzzle,
                frames = replayFrames,
                onDismiss = { showReplayDialog = false }
            )
        } else {
            VictoryDialog(
                puzzle = puzzle,
                elapsedSeconds = finalElapsed,
                mistakes = state.mistakes,
                hintsUsed = state.hintsUsed,
                challengeTarget = state.challengeTarget,
                canChallenge = puzzle.variant != SudokuVariant.KILLER_9X9,
                hasReplay = replayFrames.size > 1,
                onShare = { viewModel.buildShareResultText()?.let { shareText(context, it) } },
                onChallengeFriend = { viewModel.buildChallengeShareText()?.let { shareText(context, it) } },
                onWatchReplay = { showReplayDialog = true },
                onNewPuzzle = { showReplayDialog = false; viewModel.startNewGame(puzzle.variant, puzzle.difficulty) },
                onHome = { showReplayDialog = false; onBack() }
            )
        }
    }

    if (state.isGameOver) {
        GameOverDialog(
            onContinueUnlimited = viewModel::continueUnlimitedAfterGameOver,
            onRestart = { struckCombos = emptyMap(); viewModel.restartCurrentPuzzle() }
        )
    }
}

@Composable
private fun GameTimerText(elapsedFlow: StateFlow<Long>) {
    val elapsed by elapsedFlow.collectAsStateWithLifecycle()
    Text(formatTime(elapsed), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
