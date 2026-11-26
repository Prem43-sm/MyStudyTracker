package com.mystudytracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mystudytracker.data.local.dao.*
import com.mystudytracker.data.local.entity.*

@Database(
    entities = [TrackingItem::class, DailyEntry::class, MoodEntry::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun items(): TrackingItemDao
    abstract fun entries(): DailyEntryDao
    abstract fun moods(): MoodEntryDao
    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "mystudytracker.db").build()
    }
}
