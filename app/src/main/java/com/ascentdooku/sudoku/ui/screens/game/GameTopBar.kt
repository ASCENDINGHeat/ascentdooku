package com.ascentdooku.sudoku.ui.screens.game

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.ascentdooku.sudoku.domain.model.SudokuPuzzle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GameTopBar(
    puzzle: SudokuPuzzle?,
    zenModeEnabled: Boolean,
    isPaused: Boolean,
    hasCheckpoint: Boolean,
    onBack: () -> Unit,
    onToggleZen: () -> Unit,
    onTogglePause: () -> Unit,
    onSaveCheckpoint: () -> Unit,
    onRestoreCheckpoint: () -> Unit,
    onCheckBoard: () -> Unit,
    onBacktrackSafe: () -> Unit,
    onCopyGivens: (Context) -> Unit,
    onCopyBoard: (Context) -> Unit,
    onRestart: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var showOverflowMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Column {
                Text(
                    text = if (puzzle?.isDaily == true) "Daily • ${puzzle.variant.shortName}"
                    else puzzle?.variant?.displayName ?: "AscentDooku",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (puzzle != null) {
                    Text(
                        text = if (zenModeEnabled) "${puzzle.difficulty.displayName} • Zen" else puzzle.difficulty.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            IconButton(onClick = onToggleZen) {
                Icon(
                    imageVector = Icons.Rounded.SelfImprovement,
                    contentDescription = "Toggle Zen Mode",
                    tint = if (zenModeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onTogglePause) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) "Resume" else "Pause"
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
                    OverflowItem("Check Board", Icons.AutoMirrored.Rounded.FactCheck) {
                        showOverflowMenu = false; onCheckBoard()
                    }
                    OverflowItem("Backtrack to Last Safe", Icons.Rounded.Restore) {
                        showOverflowMenu = false; onBacktrackSafe()
                    }
                    OverflowItem("Save Checkpoint", Icons.Rounded.BookmarkAdd) {
                        showOverflowMenu = false; onSaveCheckpoint()
                    }
                    OverflowItem("Restore Checkpoint", Icons.Rounded.History, enabled = hasCheckpoint) {
                        showOverflowMenu = false; onRestoreCheckpoint()
                    }
                    OverflowItem("Copy Puzzle (Givens)", Icons.Rounded.ContentCopy) {
                        showOverflowMenu = false; onCopyGivens(context)
                    }
                    OverflowItem("Copy Current Board", Icons.Rounded.ContentCopy) {
                        showOverflowMenu = false; onCopyBoard(context)
                    }
                    OverflowItem("Restart Puzzle", Icons.Rounded.RestartAlt) {
                        showOverflowMenu = false; onRestart()
                    }
                    OverflowItem("Settings", Icons.Rounded.Settings) {
                        showOverflowMenu = false; onOpenSettings()
                    }
                }
            }
        }
    )
}

@Composable
private fun OverflowItem(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick
    )
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun shareText(context: Context, text: String) {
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
