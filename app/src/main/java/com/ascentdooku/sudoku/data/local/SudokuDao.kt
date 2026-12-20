package com.ascentdooku.sudoku.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SudokuDao {

    // Saved Games
    @Query("SELECT * FROM saved_games ORDER BY updatedAt DESC")
    fun observeSavedGames(): Flow<List<SavedGameEntity>>

    @Query("SELECT * FROM saved_games WHERE slotKey = :slotKey LIMIT 1")
    suspend fun getSavedGame(slotKey: String): SavedGameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedGame(entity: SavedGameEntity)

    @Query("DELETE FROM saved_games WHERE slotKey = :slotKey")
    suspend fun deleteSavedGame(slotKey: String)

    // Game Records / Stats
    @Query("SELECT * FROM game_records ORDER BY completedAt DESC")
    fun observeAllRecords(): Flow<List<GameRecordEntity>>

    @Insert
    suspend fun insertRecord(record: GameRecordEntity)

    @Query("SELECT DISTINCT dailyDate FROM game_records WHERE isDaily = 1 AND isWon = 1 AND dailyDate IS NOT NULL")
    fun observeCompletedDailyDates(): Flow<List<String>>

    // Guidebook Drill Progress
    @Query("SELECT * FROM drill_progress")
    fun observeDrillProgress(): Flow<List<DrillProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrillProgress(progress: DrillProgressEntity)
}
