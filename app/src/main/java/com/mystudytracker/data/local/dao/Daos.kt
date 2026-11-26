package com.mystudytracker.data.local.dao

import androidx.room.*
import com.mystudytracker.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackingItemDao {
    @Query("SELECT * FROM tracking_items WHERE active = 1 ORDER BY id")
    fun observeActive(): Flow<List<TrackingItem>>
    @Insert fun insert(item: TrackingItem): Long
    @Update fun update(item: TrackingItem)
    @Delete fun delete(item: TrackingItem)
}

@Dao
interface DailyEntryDao {
    @Query("SELECT * FROM daily_entries WHERE entryDate = :date")
    fun observeForDate(date: String): Flow<List<DailyEntry>>
    @Query("SELECT * FROM daily_entries WHERE entryDate >= :from AND entryDate <= :to")
    fun observeRange(from: String, to: String): Flow<List<DailyEntry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DailyEntry)
}

@Dao
interface MoodEntryDao {
    @Query("SELECT * FROM mood_entries WHERE entryDate = :date")
    fun observeForDate(date: String): Flow<MoodEntry?>
    @Query("SELECT * FROM mood_entries WHERE entryDate >= :from AND entryDate <= :to")
    fun observeRange(from: String, to: String): Flow<List<MoodEntry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MoodEntry)
}
