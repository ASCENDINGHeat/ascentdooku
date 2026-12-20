package com.ascentdooku.sudoku.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey val slotKey: String,
    val puzzleId: String,
    val variantName: String,
    val difficultyName: String,
    val givensCsv: String,
    val solutionCsv: String,
    val currentBoardCsv: String,
    val notesEncoded: String,
    val cagesEncoded: String,
    val dailyDate: String?,
    val elapsedSeconds: Long,
    val mistakes: Int,
    val hintsUsed: Int,
    val updatedAt: Long,
    val cellColorsEncoded: String = "",
    val checkpointEncoded: String = ""
)

@Entity(tableName = "game_records")
data class GameRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val variantName: String,
    val difficultyName: String,
    val elapsedSeconds: Long,
    val mistakes: Int,
    val hintsUsed: Int,
    val isWon: Boolean,
    val isDaily: Boolean,
    val dailyDate: String?,
    val completedAt: Long
)

@Entity(tableName = "drill_progress")
data class DrillProgressEntity(
    @PrimaryKey val guideId: String,
    val completedAt: Long,
    val attempts: Int
)
