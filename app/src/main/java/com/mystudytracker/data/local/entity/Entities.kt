package com.mystudytracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tracking_items")
data class TrackingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val inputType: String = "CHECKBOX",
    val targetValue: Double = 1.0,
    val unit: String = "",
    val accent: Long = 0xFF4F46E5,
    val active: Boolean = true,
    val startDate: String,
    val endDate: String? = null
)

@Entity(
    tableName = "daily_entries",
    indices = [Index("entryDate"), Index(value = ["trackingItemId", "entryDate"], unique = true)]
)
data class DailyEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackingItemId: Long,
    val entryDate: String,
    val status: Boolean = false,
    val numericValue: Double = 0.0,
    val durationMinutes: Int = 0,
    val note: String = ""
)

@Entity(tableName = "mood_entries", indices = [Index(value = ["entryDate"], unique = true)])
data class MoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryDate: String,
    val mood: String,
    val score: Int,
    val note: String = ""
)
