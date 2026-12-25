package com.ascentdooku.sudoku.ui.screens.guidebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascentdooku.sudoku.domain.guidebook.DrillMode
import com.ascentdooku.sudoku.domain.guidebook.GuidebookCatalog
import com.ascentdooku.sudoku.domain.guidebook.MiniDiagram
import com.ascentdooku.sudoku.domain.guidebook.StrategyGuide
import com.ascentdooku.sudoku.domain.guidebook.StrategyTier
import com.ascentdooku.sudoku.ui.theme.LocalBoardColors

@Composable
fun GuidebookScreen(
    completedDrillIds: Set<String>,
    initialGuideId: String? = null,
    onConsumeInitialGuide: () -> Unit = {},
    onDrillCompleted: (guideId: String, attempts: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeGuide by remember { mutableStateOf(initialGuideId?.let(GuidebookCatalog::byId)) }
    var runningDrill by remember(activeGuide?.id) { mutableStateOf(false) }

    LaunchedEffect(initialGuideId) {
        if (initialGuideId != null) {
            activeGuide = GuidebookCatalog.byId(initialGuideId)
            runningDrill = false
            onConsumeInitialGuide()
        }
    }

    val guide = activeGuide
    if (guide != null) {
        if (runningDrill) {
            PracticeDrillView(
                guide = guide,
                onBack = { runningDrill = false },
                onCompleted = { attempts -> onDrillCompleted(guide.id, attempts) },
                modifier = modifier
            )
        } else {
            StrategyDetailView(
                guide = guide,
                isDrillCompleted = guide.id in completedDrillIds,
                onBack = { activeGuide = null },
                onStartDrill = { runningDrill = true },
                modifier = modifier
            )
        }
        return
    }

    val total = GuidebookCatalog.allGuides.size
    val done = completedDrillIds.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Strategy Guidebook", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Learn human solving techniques from Fundamentals to XY-Wing & Killer Rule of 45, then test yourself with live interactive drills.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Drill Mastery", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("$done / $total completed", style = MaterialTheme.typography.labelMedium)
                        }
                        LinearProgressIndicator(
                            progress = { if (total > 0) done.toFloat() / total else 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        StrategyTier.entries.forEach { tier ->
            val guidesInTier = GuidebookCatalog.allGuides.filter { it.tier == tier }
            if (guidesInTier.isNotEmpty()) {
                item {
                    Text(
                        text = tier.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(guidesInTier, key = { it.id }) { item ->
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clickable { activeGuide = item }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = item.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            if (item.id in completedDrillIds) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Drill completed",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideSubHeader(eyebrow: String, title: String, eyebrowColor: Color, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Column {
            Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = eyebrowColor, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CandidateNoteRow(notes: Set<Int>, eliminated: Set<Int>, defaultColor: Color, conflictColor: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        notes.sorted().forEach { d ->
            val isElim = d in eliminated
            Text(
                text = d.toString(),
                fontSize = 11.sp,
                fontWeight = if (isElim) FontWeight.Bold else FontWeight.Medium,
                textDecoration = if (isElim) TextDecoration.LineThrough else TextDecoration.None,
                color = if (isElim) conflictColor else defaultColor
            )
        }
    }
}

@Composable
private fun StrategyDetailView(
    guide: StrategyGuide,
    isDrillCompleted: Boolean,
    onBack: () -> Unit,
    onStartDrill: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { GuideSubHeader(guide.tier.displayName.uppercase(), guide.title, MaterialTheme.colorScheme.primary, onBack) }
        item { Text(guide.summary, style = MaterialTheme.typography.bodyMedium) }
        item { MiniBoardDiagram(guide.diagram) }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("How to Spot It", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    guide.howToSpot.forEachIndexed { i, step ->
                        Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Button(
                onClick = onStartDrill,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Text(
                    text = if (isDrillCompleted) "Replay Practice Drill" else "Start Interactive Practice Drill",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MiniBoardDiagram(diagram: MiniDiagram) {
    val boardColors = LocalBoardColors.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(10.dp))
                .border(1.5.dp, boardColors.gridLineThick, RoundedCornerShape(10.dp))
                .background(boardColors.boardSurface)
        ) {
            for (r in 0 until diagram.rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until diagram.cols) {
                        val cell = diagram.cells[r * diagram.cols + c]
                        val bg = when {
                            cell.isHighlighted -> boardColors.coachPrimaryBg
                            cell.isSecondary -> boardColors.coachSecondaryBg
                            else -> boardColors.boardSurface
                        }
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f).background(bg).border(0.5.dp, boardColors.gridLineThin),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                cell.value != 0 -> Text(cell.value.toString(), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = boardColors.givenText)
                                cell.notes.isNotEmpty() -> CandidateNoteRow(cell.notes, cell.eliminatedNotes, boardColors.userText, boardColors.conflictText)
                            }
                        }
                    }
                }
            }
        }
        Text(diagram.caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PracticeDrillView(
    guide: StrategyGuide,
    onBack: () -> Unit,
    onCompleted: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val drill = guide.drill
    val boardColors = LocalBoardColors.current
    var selectedCell by remember { mutableStateOf<Int?>(null) }
    var attempts by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var solved by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GuideSubHeader("PRACTICE DRILL", guide.title, MaterialTheme.colorScheme.secondary, onBack)

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = drill.prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(14.dp)
            )
        }

        val n = drill.gridSize
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .border(2.dp, boardColors.gridLineThick, RoundedCornerShape(10.dp))
                .background(boardColors.boardSurface)
        ) {
            for (r in 0 until n) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    for (c in 0 until n) {
                        val idx = r * n + c
                        val given = drill.givens[idx]
                        val showAnswer = solved && drill.mode == DrillMode.PLACE_DIGIT && idx == drill.targetCell
                        val bg = when {
                            selectedCell == idx -> boardColors.selectedCell
                            idx in drill.highlightCells -> boardColors.coachPrimaryBg
                            else -> boardColors.boardSurface
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(bg)
                                .border(0.75.dp, boardColors.gridLineThin)
                                .clickable(enabled = !solved && given == 0) { selectedCell = idx; feedback = null },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                given != 0 -> Text(given.toString(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = boardColors.givenText)
                                showAnswer -> Text(drill.targetDigit.toString(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = boardColors.userText)
                                else -> {
                                    val cellNotes = drill.notes[idx].orEmpty()
                                    if (cellNotes.isNotEmpty()) {
                                        val elim = if (solved && drill.mode == DrillMode.ELIMINATE_CANDIDATE && idx == drill.targetCell) {
                                            setOf(drill.targetDigit)
                                        } else emptySet()
                                        CandidateNoteRow(cellNotes, elim, boardColors.noteText, boardColors.conflictText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (feedback != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (solved) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = feedback.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (solved) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!solved) {
            Text(
                text = if (drill.mode == DrillMode.PLACE_DIGIT) "Select the target cell, then tap the digit to place:"
                else "Select the target cell, then tap the candidate digit to eliminate:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (d in 1..n) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                val sel = selectedCell
                                if (sel == null) {
                                    feedback = "Tap an empty highlighted cell on the board first."
                                    return@clickable
                                }
                                attempts++
                                when {
                                    sel == drill.targetCell && d == drill.targetDigit -> {
                                        solved = true
                                        feedback = drill.successExplanation
                                        onCompleted(attempts)
                                    }
                                    sel != drill.targetCell -> feedback = "Not quite — double-check which cell the pattern targets."
                                    else -> feedback = "Right cell! Try a different digit."
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(d.toString(), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Back to Strategy Guide", fontWeight = FontWeight.Bold)
            }
        }
    }
}
