package com.hugo.habitracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hugo.habitracker.model.DailyCompletions
import com.hugo.habitracker.model.Habit
import com.hugo.habitracker.model.HabitCategory
import com.hugo.habitracker.model.HabitCompletion
import com.hugo.habitracker.model.MonthlyStats
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {

    // --- HABITS ---
    @Query("SELECT * FROM habits ORDER BY createdAt DESC")
    fun getAllHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY createdAt DESC")
    suspend fun getAllHabitsSnapshot(): List<Habit>

    @Query("SELECT COALESCE(SUM(status), 0) FROM completions")
    fun getCompletionVersion(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabitById(id: Long)

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabitById(id: Long): Habit?

    @Query("SELECT COUNT(*) FROM habits")
    suspend fun getHabitCount(): Int

    // --- CATEGORIES ---
    @Query("SELECT * FROM habit_categories ORDER BY name")
    fun getAllCategories(): Flow<List<HabitCategory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: HabitCategory): Long

    @Update
    suspend fun updateCategory(category: HabitCategory)

    @Delete
    suspend fun deleteCategory(category: HabitCategory)

    @Query("SELECT * FROM habit_categories WHERE id = :id")
    suspend fun getCategoryById(id: Long): HabitCategory?

    // --- COMPLETIONS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(completion: HabitCompletion)

    @Query("UPDATE completions SET status = :status WHERE habitId = :habitId AND date = :date")
    suspend fun updateCompletionStatus(habitId: Long, date: String, status: Int)

    @Query("DELETE FROM completions WHERE habitId = :habitId AND date = :date")
    suspend fun deleteCompletion(habitId: Long, date: String)

    @Query("SELECT status FROM completions WHERE habitId = :habitId AND date = :date LIMIT 1")
    suspend fun getCompletionStatus(habitId: Long, date: String): Int?

    @Query("SELECT EXISTS(SELECT 1 FROM completions WHERE habitId = :habitId AND date = :date AND status = 1)")
    suspend fun isCompletedToday(habitId: Long, date: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM completions WHERE habitId = :habitId AND date = :date AND status = 2)")
    suspend fun isSkippedToday(habitId: Long, date: String): Boolean

    @Query("SELECT date FROM completions WHERE habitId = :habitId AND status = 1 ORDER BY date DESC")
    suspend fun getCompletionDates(habitId: Long): List<String>

    // --- STATISTICS ---
    @Query("""
        SELECT date, COUNT(*) as count
        FROM completions
        WHERE date >= :startDate AND date <= :endDate AND status = 1
        GROUP BY date
        ORDER BY date
    """)
    suspend fun getDailyCompletionsInRange(startDate: String, endDate: String): List<DailyCompletions>

    @Query("""
        SELECT substr(date, 1, 7) as month,
               COUNT(*) as totalCompletions,
               COUNT(DISTINCT habitId) as totalHabits
        FROM completions
        WHERE date >= :startDate AND status = 1
        GROUP BY substr(date, 1, 7)
        ORDER BY substr(date, 1, 7) DESC
    """)
    suspend fun getMonthlyStats(startDate: String): List<MonthlyStats>

    @Query("""
        SELECT CAST(COUNT(DISTINCT date) AS REAL) / :totalDays as rate
        FROM completions
        WHERE habitId = :habitId AND date >= :startDate AND status = 1
    """)
    suspend fun getCompletionRateForHabit(habitId: Long, startDate: String, totalDays: Int): Float?

    // --- REMINDERS ---
    @Query("SELECT * FROM habits WHERE reminderHour IS NOT NULL AND reminderMinute IS NOT NULL")
    suspend fun getHabitsWithReminders(): List<Habit>
}
