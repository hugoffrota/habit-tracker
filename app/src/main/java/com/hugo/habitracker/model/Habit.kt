package com.hugo.habitracker.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "habit_categories")
data class HabitCategory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: String,  // ARGB hex like "#FF6750A4"
    val icon: String  // emoji or icon name
)

@Entity(
    tableName = "habits",
    foreignKeys = [
        ForeignKey(
            entity = HabitCategory::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId")]
)
data class Habit(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val categoryId: Long? = null,
    val reminderHour: Int? = null,     // 0-23, null = no reminder
    val reminderMinute: Int? = null,   // 0-59
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "completions",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("date")]
)
data class HabitCompletion(
    val habitId: Long,
    val date: String, // YYYY-MM-DD format
    val status: Int = 0 // 0=none, 1=completed (green), 2=skipped (red)
)

enum class CompletionStatus(val value: Int) {
    None(0),
    Completed(1),
    Skipped(2);

    companion object {
        fun fromValue(value: Int) = values().find { it.value == value } ?: None
    }
}

data class HabitWithProgress(
    val habit: Habit,
    val category: HabitCategory?,
    val currentStreak: Int,
    val bestStreak: Int,
    val completedToday: Boolean,
    val skippedToday: Boolean,
    val completionRate: Float  // 0.0 - 1.0, last 30 days (only completed counts)
)

data class DailyCompletions(
    val date: String,
    val count: Int
)

data class MonthlyStats(
    val month: String,        // YYYY-MM
    val totalCompletions: Int,
    val totalHabits: Int
)
