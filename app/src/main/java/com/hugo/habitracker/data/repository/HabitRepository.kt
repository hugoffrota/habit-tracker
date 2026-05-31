package com.hugo.habitracker.data.repository

import android.content.Context
import com.hugo.habitracker.data.db.HabitDao
import com.hugo.habitracker.model.CompletionStatus
import com.hugo.habitracker.model.Habit
import com.hugo.habitracker.model.HabitCategory
import com.hugo.habitracker.model.HabitCompletion
import com.hugo.habitracker.model.HabitWithProgress
import com.hugo.habitracker.sync.HabitWearSyncBroadcaster
import com.hugo.habitracker.widget.HabitWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE
private val wearSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

class HabitRepository(
    private val dao: HabitDao,
    private val appContext: Context? = null
) {

    val allHabitsWithProgress: Flow<List<HabitWithProgress>> =
        combine(
            dao.getAllHabits(),
            dao.getAllCategories(),
            dao.getCompletionVersion()
        ) { habits, categories, _ ->
            val categoryMap = categories.associateBy { it.id }
            val today = todayStr()
            val thirtyDaysAgo = LocalDate.now().minusDays(30).format(DATE_FMT)
            val totalDays = 30

            habits.map { habit ->
                val completions = dao.getCompletionDates(habit.id)
                val streak = calculateStreak(completions)
                val bestStreak = calculateBestStreak(completions)
                val completedToday = dao.isCompletedToday(habit.id, today)
                val skippedToday = dao.isSkippedToday(habit.id, today)
                val completionRate = dao.getCompletionRateForHabit(habit.id, thirtyDaysAgo, totalDays) ?: 0f

                HabitWithProgress(
                    habit = habit,
                    category = habit.categoryId?.let { categoryMap[it] },
                    currentStreak = streak,
                    bestStreak = bestStreak,
                    completedToday = completedToday,
                    skippedToday = skippedToday,
                    completionRate = completionRate.coerceIn(0f, 1f)
                )
            }
        }

    val categories: Flow<List<HabitCategory>> = dao.getAllCategories()

    suspend fun addHabit(name: String, categoryId: Long? = null, reminderHour: Int? = null, reminderMinute: Int? = null): Long {
        return dao.insertHabit(Habit(name = name, categoryId = categoryId, reminderHour = reminderHour, reminderMinute = reminderMinute))
            .also { refreshWidgets() }
    }

    suspend fun updateHabit(habit: Habit) {
        dao.updateHabit(habit)
        refreshWidgets()
    }

    suspend fun deleteHabit(id: Long) {
        dao.deleteHabitById(id)
        refreshWidgets()
    }

    suspend fun cycleCompletionStatus(habitId: Long, date: String) {
        val currentStatus = dao.getCompletionStatus(habitId, date)?.let { CompletionStatus.fromValue(it) } ?: CompletionStatus.None
        val nextStatus = when (currentStatus) {
            CompletionStatus.None -> CompletionStatus.Completed  // None → Green (completed)
            CompletionStatus.Completed -> CompletionStatus.Skipped  // Green → Red (skipped)
            CompletionStatus.Skipped -> CompletionStatus.None  // Red → None (clear)
        }

        when (nextStatus) {
            CompletionStatus.None -> dao.deleteCompletion(habitId, date)
            CompletionStatus.Completed -> dao.insertCompletion(HabitCompletion(habitId = habitId, date = date, status = 1))
            CompletionStatus.Skipped -> {
                // If exists, update; if not, insert
                if (currentStatus == CompletionStatus.None) {
                    dao.insertCompletion(HabitCompletion(habitId = habitId, date = date, status = 2))
                } else {
                    dao.updateCompletionStatus(habitId, date, 2)
                }
            }
        }
        refreshWidgets()
    }

    // Keep old name for backward compat in ViewModel
    suspend fun toggleCompletion(habitId: Long, date: String) = cycleCompletionStatus(habitId, date)

    suspend fun getCompletionDates(habitId: Long): List<String> {
        return dao.getCompletionDates(habitId)
    }

    // --- Category management ---
    suspend fun addCategory(name: String, colorHex: String, icon: String): Long {
        return dao.insertCategory(HabitCategory(name = name, colorHex = colorHex, icon = icon))
    }

    suspend fun deleteCategory(category: HabitCategory) {
        dao.deleteCategory(category)
    }

    // --- Statistics ---
    suspend fun getDailyCompletions(days: Int = 30): List<Pair<LocalDate, Int>> {
        val endDate = LocalDate.now()
        val startDate = endDate.minusDays(days.toLong() - 1)
        val data = dao.getDailyCompletionsInRange(startDate.format(DATE_FMT), endDate.format(DATE_FMT))
        val map = data.associate { it.date to it.count }
        return (0 until days).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            date to (map[date.format(DATE_FMT)] ?: 0)
        }
    }

    suspend fun getMonthlyStats(): List<com.hugo.habitracker.model.MonthlyStats> {
        val sixMonthsAgo = LocalDate.now().minusMonths(6).format(DATE_FMT)
        return dao.getMonthlyStats(sixMonthsAgo)
    }

    // --- Streak calculations ---
    private fun calculateStreak(completions: List<String>): Int {
        if (completions.isEmpty()) return 0
        val sorted = completions.sortedDescending().toSet()
        var streak = 0
        var day = LocalDate.now()

        // If today isn't completed, start checking from yesterday
        if (!sorted.contains(todayStr())) {
            day = day.minusDays(1)
        }

        while (sorted.contains(day.format(DATE_FMT))) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    private fun calculateBestStreak(completions: List<String>): Int {
        if (completions.isEmpty()) return 0
        val sorted = completions.sorted().map { LocalDate.parse(it, DATE_FMT) }
        var best = 1
        var current = 1
        for (i in 1 until sorted.size) {
            if (ChronoUnit.DAYS.between(sorted[i - 1], sorted[i]) == 1L) {
                current++
                best = maxOf(best, current)
            } else {
                current = 1
            }
        }
        return best
    }

    private fun todayStr(): String = LocalDate.now().format(DATE_FMT)

    private fun refreshWidgets() {
        appContext?.let { context ->
            HabitWidgetProvider.refreshAllWidgets(context)
            wearSyncScope.launch {
                HabitWearSyncBroadcaster.sendTodayHabits(context, dao)
            }
        }
    }
}
