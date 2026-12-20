package com.ascentdooku.sudoku.ui.screens.game

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.data.preferences.KeypadLayout
import com.ascentdooku.sudoku.domain.engine.QoLHelpers
import com.ascentdooku.sudoku.domain.model.CoachHint
import com.ascentdooku.sudoku.domain.model.KillerCage
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.audio.SoundEffectsPlayer
import com.ascentdooku.sudoku.ui.components.CellHighlightPalette
import com.ascentdooku.sudoku.ui.components.SudokuBoard
import com.ascentdooku.sudoku.ui.screens.home.formatTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val soundPlayer = remember { SoundEffectsPlayer() }

    var showToolsStrip by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showKillerCombosSheet by remember { mutableStateOf(false) }
    var struckCombos by remember { mutableStateOf<Map<Int, Set<String>>>(emptyMap()) }

    // Keep screen awake while actively on GameScreen
    DisposableEffect(prefs.keepScreenAwake) {
        val window = context.findActivity()?.window
        if (prefs.keepScreenAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            viewModel.persistCurrentState()
        }
    }

    // Play subtle synthesized tactile sound effects
    LaunchedEffect(soundPlayer) {
        viewModel.soundEvents.collect { event ->
            soundPlayer.play(event)
        }
    }

    val puzzle = state.puzzle
    val highlightedDigit = state.lockedDigit
        ?: state.selectedCell?.let { idx -> state.board.getOrNull(idx)?.takeIf { it != 0 } }

    val selectedKillerCage: KillerCage? = remember(puzzle, state.selectedCell) {
        if (puzzle?.variant == SudokuVariant.KILLER_9X9 && state.selectedCell != null) {
            puzzle.cages.firstOrNull { state.selectedCell in it.cells }
        } else null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (puzzle?.isDaily == true) {
                                "Daily • ${puzzle.variant.shortName}"
                            } else {
                                puzzle?.variant?.displayName ?: "AscentDooku"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (puzzle != null) {
                            Text(
                                text = if (prefs.zenModeEnabled) {
                                    "${puzzle.difficulty.displayName} • Zen"
                                } else {
                                    puzzle.difficulty.displayName
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.persistCurrentState()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleZenMode() }) {
                        Icon(
                            imageVector = Icons.Rounded.SelfImprovement,
                            contentDescription = "Toggle Zen Mode",
                            tint = if (prefs.zenModeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.togglePause() }) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (state.isPaused) "Resume" else "Pause"
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save Checkpoint") },
                                leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.saveCheckpoint()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Restore Checkpoint") },
                                enabled = state.hasCheckpoint,
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.restoreCheckpoint()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy Puzzle (Givens)") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.exportGivensString()?.let { str ->
                                        copyToClipboard(context, "AscentDooku Puzzle", str)
                                        viewModel.showTransientBanner("Copied ${str.length}-char puzzle string")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy Current Board") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.exportCurrentBoardString()?.let { str ->
                                        copyToClipboard(context, "AscentDooku Board", str)
                                        viewModel.showTransientBanner("Copied current board string")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Restart Puzzle") },
                                leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.restartCurrentPuzzle()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoading || puzzle == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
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
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Status strip (hidden in Zen Mode)
            if (!prefs.zenModeEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val mistakeText = if (prefs.mistakeLimitEnabled && !state.unlimitedMistakesOverride) {
                        "Mistakes: ${state.mistakes}/${state.maxMistakes}"
                    } else {
                        "Mistakes: ${state.mistakes}"
                    }
                    Text(
                        text = mistakeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (state.selectedCells.size > 1) {
                            "${state.selectedCells.size} cells selected"
                        } else {
                            "Hints: ${state.hintsUsed}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.selectedCells.size > 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (prefs.showTimer) {
                        Text(
                            text = formatTime(state.elapsedSeconds),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Board or Pause Shield
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.isPaused) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Game Paused",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { viewModel.togglePause() }) {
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
                        highlightedDigit = highlightedDigit,
                        conflicts = state.conflicts,
                        coachHint = state.coachHint,
                        showPeerHighlight = prefs.peerHighlight,
                        showSameDigitHighlight = prefs.sameDigitHighlight,
                        candidateDigitFilter = prefs.candidateDigitFilter,
                        showLiveConflicts = prefs.liveConflictHighlight,
                        showKillerRemaining = prefs.killerCageRemainingHelper,
                        fontScale = prefs.boardFontScale,
                        onCellClick = { idx ->
                            if (prefs.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            viewModel.selectCell(idx)
                        },
                        onDragSelectStart = { idx ->
                            viewModel.startDragSelection(idx)
                        },
                        onDragSelectExtend = { idx ->
                            viewModel.extendDragSelection(idx)
                        }
                    )
                }
            }

            // 2-Step Live Smart Coach Banner or Status Banner
            val coach = state.coachHint
            if (coach != null) {
                SmartCoachCard(
                    hint = coach,
                    onRevealStep2 = { viewModel.revealCoachStep2() },
                    onApply = { viewModel.applyCoachHint() },
                    onDismiss = { viewModel.dismissCoachHint() },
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

            // Primary Action Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo",
                    enabled = state.canUndo,
                    onClick = { viewModel.undo() }
                )
                ToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = "Redo",
                    enabled = state.canRedo,
                    onClick = { viewModel.redo() }
                )
                ToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Backspace,
                    label = if (state.isEraseMode) "Erase ON" else "Erase",
                    active = state.isEraseMode,
                    onClick = { viewModel.eraseSelected() }
                )
                ToolbarButton(
                    icon = Icons.Rounded.Edit,
                    label = if (state.isNotesMode) "Notes ON" else "Notes",
                    active = state.isNotesMode,
                    onClick = { viewModel.toggleNotesMode() }
                )
                ToolbarButton(
                    icon = Icons.Rounded.Tune,
                    label = "Tools",
                    active = showToolsStrip,
                    onClick = { showToolsStrip = !showToolsStrip }
                )
                if (!prefs.zenModeEnabled) {
                    ToolbarButton(
                        icon = Icons.Rounded.Lightbulb,
                        label = "Coach",
                        active = state.coachHint != null,
                        onClick = { viewModel.requestCoachHint() }
                    )
                }
            }

            // Collapsible Power-User Tools Strip (Cell Colors, Checkpoint, Fill Singles, Auto-Notes, Killer Combos)
            AnimatedVisibility(visible = showToolsStrip) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Row 1: Cell highlight colors
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Cell Color",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CellHighlightPalette.forEachIndexed { i, swatch ->
                                val colorIdx = i + 1
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                                        .clickable { viewModel.applyCellColor(colorIdx) }
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .size(24.dp)
                                    .clickable { viewModel.applyCellColor(0) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear color",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "Drag to multi-select",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Row 2: Action pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(
                                onClick = { viewModel.fillNakedSingles() },
                                label = { Text("Fill Singles", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            AssistChip(
                                onClick = { viewModel.autoFillCandidates() },
                                label = { Text("Auto-Notes", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            AssistChip(
                                onClick = { viewModel.saveCheckpoint() },
                                label = { Text("Bookmark", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            if (state.hasCheckpoint) {
                                AssistChip(
                                    onClick = { viewModel.restoreCheckpoint() },
                                    label = { Text("Restore", fontSize = 12.sp) },
                                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            if (puzzle.variant == SudokuVariant.KILLER_9X9) {
                                AssistChip(
                                    onClick = { showKillerCombosSheet = true },
                                    label = { Text("Cage Combos", fontSize = 12.sp) },
                                    leadingIcon = { Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
            }

            // Number Pad (Single Row OR 3×3 Numpad based on preference)
            val n = puzzle.variant.gridSize
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (prefs.keypadLayout == KeypadLayout.NUMPAD_3X3) {
                    val cols = 3
                    val rows = if (n == 6) 2 else 3
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (c in 0 until cols) {
                                    val d = r * cols + c + 1
                                    DigitKeyButton(
                                        digit = d,
                                        gridSize = n,
                                        board = state.board,
                                        lockedDigit = state.lockedDigit,
                                        hideCompleted = prefs.hideCompletedDigits,
                                        showRemaining = prefs.showRemainingCounts,
                                        heightDp = 46,
                                        modifier = Modifier.weight(1f),
                                        onTap = {
                                            if (prefs.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            viewModel.onDigitKeyTap(d)
                                        },
                                        onLongPress = {
                                            if (prefs.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            viewModel.toggleDigitLock(d)
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (d in 1..n) {
                            DigitKeyButton(
                                digit = d,
                                gridSize = n,
                                board = state.board,
                                lockedDigit = state.lockedDigit,
                                hideCompleted = prefs.hideCompletedDigits,
                                showRemaining = prefs.showRemainingCounts,
                                heightDp = 54,
                                modifier = Modifier.weight(1f),
                                onTap = {
                                    if (prefs.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    viewModel.onDigitKeyTap(d)
                                },
                                onLongPress = {
                                    if (prefs.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    viewModel.toggleDigitLock(d)
                                }
                            )
                        }
                    }
                }

                if (!prefs.zenModeEnabled) {
                    Text(
                        text = when {
                            state.isEraseMode -> "Erase mode active — tap cells to clear, or tap Erase / a digit to exit"
                            state.lockedDigit != null -> "Digit ${state.lockedDigit} active — tap cells to fill/toggle, or tap ${state.lockedDigit} again to clear"
                            prefs.digitFirstDefault -> "Tap a number to highlight & fill • Tap again to clear • Drag to multi-select"
                            else -> "Cell-First mode — tap cell then digit • Long-press digit to lock"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }
    }

    // Killer Cage Combinations Interactive Bottom Sheet
    if (showKillerCombosSheet && puzzle?.variant == SudokuVariant.KILLER_9X9) {
        ModalBottomSheet(onDismissRequest = { showKillerCombosSheet = false }) {
            val cage = selectedKillerCage ?: puzzle.cages.firstOrNull()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (cage == null) {
                    Text("Select a cage on the board to see its sum combinations.")
                } else {
                    val placedDigits = cage.cells.mapNotNull { idx ->
                        state.board.getOrNull(idx)?.takeIf { it != 0 }
                    }.toSet()
                    val combos = remember(cage, placedDigits) {
                        QoLHelpers.killerCageCombinations(
                            targetSum = cage.sum,
                            cellCount = cage.cells.size,
                            mustInclude = placedDigits
                        )
                    }
                    val cageStruck = struckCombos[cage.id].orEmpty()

                    Text(
                        text = "Cage Sum ${cage.sum} (${cage.cells.size} cells)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (placedDigits.isNotEmpty()) {
                            "Already placed: ${placedDigits.sorted().joinToString(", ")} • Tap any combination to strike it out."
                        } else {
                            "Valid unique-digit combinations • Tap any combination to strike it out."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (combos.isEmpty()) {
                        Text(
                            text = "No valid combinations match the current digits in this cage.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            combos.forEach { combo ->
                                val key = combo.joinToString("+")
                                val isStruck = key in cageStruck
                                FilterChip(
                                    selected = !isStruck,
                                    onClick = {
                                        val nextSet = if (isStruck) cageStruck - key else cageStruck + key
                                        struckCombos = struckCombos + (cage.id to nextSet)
                                    },
                                    label = {
                                        Text(
                                            text = combo.joinToString(" · "),
                                            textDecoration = if (isStruck) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Victory Dialog with Spoiler-Free Share Result
    if (state.isCompleted && puzzle != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Puzzle Solved!", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${puzzle.variant.displayName} • ${puzzle.difficulty.displayName}")
                    Text("Time: ${formatTime(state.elapsedSeconds)}")
                    Text("Mistakes: ${state.mistakes} • Coach Hints: ${state.hintsUsed}")
                    if (state.mistakes == 0) {
                        Text(
                            text = "Flawless victory — zero mistakes!",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.buildShareResultText()?.let { text ->
                                shareText(context, text)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Spoiler-Free Result")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.startNewGame(puzzle.variant, puzzle.difficulty) }) {
                    Text("New Puzzle")
                }
            },
            dismissButton = {
                TextButton(onClick = onBack) {
                    Text("Home")
                }
            }
        )
    }

    // Game Over Dialog (3-mistake limit)
    if (state.isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("3 Mistakes Reached", fontWeight = FontWeight.Bold) },
            text = {
                Text("You reached the 3-mistake limit. Continue this board in unlimited mode or restart from the beginning?")
            },
            confirmButton = {
                Button(onClick = { viewModel.continueUnlimitedAfterGameOver() }) {
                    Text("Continue Unlimited")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.restartCurrentPuzzle() }) {
                    Text("Restart")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DigitKeyButton(
    digit: Int,
    gridSize: Int,
    board: IntArray,
    lockedDigit: Int?,
    hideCompleted: Boolean,
    showRemaining: Boolean,
    heightDp: Int,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val placedCount = board.count { it == digit }
    val remaining = (gridSize - placedCount).coerceAtLeast(0)
    val isLocked = lockedDigit == digit
    val isHidden = hideCompleted && remaining == 0 && !isLocked

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isLocked -> MaterialTheme.colorScheme.primary
            isHidden -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        border = if (isLocked) BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimaryContainer) else null,
        modifier = modifier
            .height(heightDp.dp)
            .combinedClickable(
                enabled = !isHidden,
                onClick = onTap,
                onLongClick = onLongPress
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isHidden) {
                Text(
                    text = digit.toString(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                if (showRemaining) {
                    Text(
                        text = remaining.toString(),
                        fontSize = 10.sp,
                        fontWeight = if (isLocked) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isLocked) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartCoachCard(
    hint: CoachHint,
    onRevealStep2: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    onLearnMore: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Coach: ${hint.technique.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = if (hint.revealedStep2) hint.step2Explanation else hint.step1Nudge,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hint.revealedStep2) {
                    FilledTonalButton(onClick = onRevealStep2) {
                        Text("Explain Step")
                    }
                } else {
                    Button(onClick = onApply) {
                        Text(if (hint.placementCell != null) "Apply Digit" else "Apply Elimination")
                    }
                }
                if (onLearnMore != null) {
                    OutlinedButton(onClick = onLearnMore) {
                        Text("Guidebook")
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 2.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(42.dp)
        ) {
            IconButton(onClick = onClick, enabled = enabled) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        active -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share AscentDooku Result"))
    }.onFailure {
        copyToClipboard(context, "AscentDooku Result", text)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
