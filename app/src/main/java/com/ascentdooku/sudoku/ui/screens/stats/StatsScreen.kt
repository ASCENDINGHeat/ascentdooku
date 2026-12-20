package com.ascentdooku.sudoku.ui.screens.stats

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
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

    val variantRecords = remember(records, selectedVariant) {
        records.filter { it.variantName == selectedVariant.name }
    }
    val wonRecords = remember(variantRecords) { variantRecords.filter { it.isWon } }
    val flawlessCount = remember(wonRecords) { wonRecords.count { it.mistakes == 0 } }
    val bestTime = remember(wonRecords) { wonRecords.minOfOrNull { it.elapsedSeconds } }
    val avgTime = remember(wonRecords) {
        if (wonRecords.isEmpty()) null else wonRecords.map { it.elapsedSeconds }.average().toLong()
    }
    val winRate = if (variantRecords.isEmpty()) 0 else (wonRecords.size * 100) / variantRecords.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Statistics & Daily Calendar",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Daily Calendar Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap any day to play",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DailyMonthGrid(
                        month = currentMonth,
                        today = today,
                        completedIsoDates = completedDailyDates,
                        onSelectDate = onPlayDailyDate
                    )
                }
            }
        }

        // Variant Filter Chips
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

        // Overview Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard("Won", "${wonRecords.size}", Modifier.weight(1f))
                StatMetricCard("Win Rate", "$winRate%", Modifier.weight(1f))
                StatMetricCard("Flawless", "$flawlessCount", Modifier.weight(1f))
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard("Best Time", bestTime?.let { formatTime(it) } ?: "—", Modifier.weight(1f))
                StatMetricCard("Avg Time", avgTime?.let { formatTime(it) } ?: "—", Modifier.weight(1f))
            }
        }

        // Breakdown by Difficulty
        item {
            Text(
                text = "By Difficulty (${selectedVariant.shortName})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(selectedVariant.supportedDifficulties) { diff ->
            val diffWon = wonRecords.filter { it.difficultyName == diff.name }
            val diffBest = diffWon.minOfOrNull { it.elapsedSeconds }
            OutlinedCard(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(diff.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${diffWon.size} solved • ${diffWon.count { it.mistakes == 0 }} flawless",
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
            }
        }
    }
}

@Composable
private fun StatMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    OutlinedCard(shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    val firstDayOffset = (month.atDay(1).dayOfWeek.value % 7) // Sunday = 0
    val headers = listOf("S", "M", "T", "W", "T", "F", "S")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        val totalSlots = firstDayOffset + daysInMonth
        val rows = (totalSlots + 6) / 7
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
                                    isFuture -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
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
