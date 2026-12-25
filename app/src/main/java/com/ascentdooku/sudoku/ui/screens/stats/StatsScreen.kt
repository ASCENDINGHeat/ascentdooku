package com.ascentdooku.sudoku.ui.screens.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ascentdooku.sudoku.data.local.GameRecordEntity
import com.ascentdooku.sudoku.domain.model.SudokuVariant
import com.ascentdooku.sudoku.ui.screens.home.formatTime
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun StatsScreen(
    records: List<GameRecordEntity>,
    completedDailyDates: Set<String>,
    onPlayDailyDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedVariant by remember { mutableStateOf(SudokuVariant.CLASSIC_9X9) }
    val today = remember { LocalDate.now() }
    val currentMonth = remember(today) { YearMonth.from(today) }

    val variantRecords = remember(records, selectedVariant) { records.filter { it.variantName == selectedVariant.name } }
    val wonRecords = remember(variantRecords) { variantRecords.filter { it.isWon } }
    val wonByDiff = remember(wonRecords) { wonRecords.groupBy { it.difficultyName } }
    val flawlessCount = remember(wonRecords) { wonRecords.count { it.mistakes == 0 } }
    val bestTime = remember(wonRecords) { wonRecords.minOfOrNull { it.elapsedSeconds } }
    val avgTime = remember(wonRecords) { wonRecords.takeIf { it.isNotEmpty() }?.map { it.elapsedSeconds }?.average()?.toLong() }
    val winRate = if (variantRecords.isEmpty()) 0 else (wonRecords.size * 100) / variantRecords.size
    val (currentStreak, bestStreak) = remember(variantRecords) {
        var cur = 0
        var best = 0
        for (rec in variantRecords.sortedBy { it.completedAt }) {
            if (rec.isWon) {
                cur++
                if (cur > best) best = cur
            } else {
                cur = 0
            }
        }
        cur to best
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("Statistics & Daily Calendar", style = MaterialTheme.typography.headlineSmall)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Tap any day to play", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DailyMonthGrid(currentMonth, today, completedDailyDates, onPlayDailyDate)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SudokuVariant.entries) { variant ->
                    FilterChip(
                        selected = selectedVariant == variant,
                        onClick = { selectedVariant = variant },
                        label = { Text(variant.shortName) }
                    )
                }
            }
        }

        if (variantRecords.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("No ${selectedVariant.shortName} games yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Finish a ${selectedVariant.displayName} puzzle to start tracking solve times, win rate, and streaks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PrimaryMetric("Won", "${wonRecords.size}", Modifier.weight(1f))
                        VerticalDivider(modifier = Modifier.height(34.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        PrimaryMetric("Win Rate", "$winRate%", Modifier.weight(1f))
                        VerticalDivider(modifier = Modifier.height(34.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        PrimaryMetric("Flawless", "$flawlessCount", Modifier.weight(1f))
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SecondaryMetric("Best", bestTime?.let(::formatTime) ?: "--:--", Modifier.weight(1f))
                        VerticalDivider(modifier = Modifier.height(26.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        SecondaryMetric("Average", avgTime?.let(::formatTime) ?: "--:--", Modifier.weight(1f))
                        VerticalDivider(modifier = Modifier.height(26.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        SecondaryMetric("Streak", "$currentStreak", Modifier.weight(1f))
                        VerticalDivider(modifier = Modifier.height(26.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        SecondaryMetric("Best Streak", "$bestStreak", Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Text("By Difficulty (${selectedVariant.shortName})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    selectedVariant.supportedDifficulties.forEachIndexed { index, diff ->
                        val diffWon = wonByDiff[diff.name].orEmpty()
                        val diffBest = diffWon.minOfOrNull { it.elapsedSeconds }
                        val diffFlawless = diffWon.count { it.mistakes == 0 }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (diffFlawless > 0) "${diff.displayName} ★" else diff.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${diffWon.size} solved • $diffFlawless flawless",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = diffBest?.let { "Best ${formatTime(it)}" } ?: "No record",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (index < selectedVariant.supportedDifficulties.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SecondaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun DailyMonthGrid(
    month: YearMonth,
    today: LocalDate,
    completedIsoDates: Set<String>,
    onSelectDate: (String) -> Unit
) {
    val daysInMonth = month.lengthOfMonth()
    val firstDayOffset = month.atDay(1).dayOfWeek.value % 7
    val rows = (firstDayOffset + daysInMonth + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNum = r * 7 + c - firstDayOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val date = month.atDay(dayNum)
                        val iso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val isFuture = date.isAfter(today)
                        val isDone = iso in completedIsoDates
                        val isToday = date == today

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isDone -> MaterialTheme.colorScheme.primary
                                        isToday -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                                    }
                                )
                                .clickable(enabled = !isFuture) { onSelectDate(iso) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isToday || isDone) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isDone -> MaterialTheme.colorScheme.onPrimary
                                    isFuture -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
    }
}
