package com.hugo.habitracker.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.hugo.habitracker.data.db.AppDatabase
import com.hugo.habitracker.data.repository.HabitRepository
import java.util.concurrent.TimeUnit

object HabitReminderScheduler {

    private const val DAILY_REMINDER_TAG = "daily_habit_reminder"

    fun scheduleDailyReminder(context: Context, hour: Int = 9, minute: Int = 0) {
        val workRequest = PeriodicWorkRequestBuilder<HabitReminderWorker>(
            24, TimeUnit.HOURS
        )
            .setInitialDelay(calculateDelay(hour, minute), TimeUnit.MILLISECONDS)
            .addTag(DAILY_REMINDER_TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_REMINDER_TAG,
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
    }

    fun cancelDailyReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_REMINDER_TAG)
    }

    fun rescheduleAllReminders(context: Context) {
        // Reschedule the daily reminder with default time
        scheduleDailyReminder(context)
    }

    private fun calculateDelay(hour: Int, minute: Int): Long {
        val now = java.util.Calendar.getInstance()
        val target = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
        }

        // If target time has passed today, schedule for tomorrow
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(java.util.Calendar.DAY_OF_YEAR, 1)
        }

        return target.timeInMillis - now.timeInMillis
    }
}
