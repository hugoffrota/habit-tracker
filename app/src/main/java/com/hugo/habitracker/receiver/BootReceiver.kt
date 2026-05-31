package com.hugo.habitracker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hugo.habitracker.worker.HabitReminderScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            HabitReminderScheduler.rescheduleAllReminders(context)
        }
    }
}
