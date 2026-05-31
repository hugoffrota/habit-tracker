package com.hugo.habitracker.sync

import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.hugo.habitracker.data.db.AppDatabase
import com.hugo.habitracker.data.repository.HabitRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class PhoneHabitSyncService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)

        when (messageEvent.path) {
            HabitSyncContract.PATH_REQUEST_HABITS -> sendSnapshot(messageEvent.sourceNodeId)
            HabitSyncContract.PATH_TOGGLE_HABIT -> handleToggle(messageEvent)
        }
    }

    private fun sendSnapshot(targetNodeId: String) {
        serviceScope.launch {
            runCatching {
                val dao = AppDatabase.getDatabase(applicationContext).habitDao()
                HabitWearSyncBroadcaster.sendTodayHabits(applicationContext, dao, targetNodeId)
            }.onFailure { error ->
                Log.w(TAG, "Failed to send habit snapshot to watch", error)
            }
        }
    }

    private fun handleToggle(messageEvent: MessageEvent) {
        serviceScope.launch {
            runCatching {
                val json = JSONObject(messageEvent.data.toString(Charsets.UTF_8))
                val habitId = json.getLong(HabitSyncContract.FIELD_ID)
                val date = json.optString(
                    HabitSyncContract.FIELD_DATE,
                    LocalDate.now().format(dateFmt)
                )

                val dao = AppDatabase.getDatabase(applicationContext).habitDao()
                val repository = HabitRepository(dao, applicationContext)
                repository.cycleCompletionStatus(habitId, date)
                HabitWearSyncBroadcaster.sendTodayHabits(applicationContext, dao, messageEvent.sourceNodeId)
            }.onFailure { error ->
                Log.w(TAG, "Failed to process habit toggle from watch", error)
            }
        }
    }

    companion object {
        private const val TAG = "PhoneHabitSyncService"
    }
}
