package com.hugo.habitracker.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hugo.habitracker.data.db.AppDatabase
import com.hugo.habitracker.data.repository.HabitRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class HabitReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val CHANNEL_ID = "habit_reminders"
        const val NOTIFICATION_ID = 1001
        private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE
    }

    override suspend fun doWork(): Result {
        val context = applicationContext
        createNotificationChannel(context)

        val db = AppDatabase.getDatabase(context)
        val repository = HabitRepository(db.habitDao())
        val habits = repository.allHabitsWithProgress.first()
        val today = LocalDate.now().format(DATE_FMT)

        if (habits.isNotEmpty()) {
            val pendingHabits = habits.filterNot {
                val status = db.habitDao().getCompletionStatus(it.habit.id, today)
                status == 1  // Only exclude if completed (green)
            }
            if (pendingHabits.isNotEmpty()) {
                val names = pendingHabits.take(3).map { it.habit.name }.joinToString(", ")
                val suffix = if (pendingHabits.size > 3) " and ${pendingHabits.size - 3} more" else ""
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
                    .setContentTitle("Time for your habits!")
                    .setContentText("You have ${pendingHabits.size} pending: $names$suffix")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()

                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, notification)
            }
        }

        return Result.success()
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Habit Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for habit reminders"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }
}
