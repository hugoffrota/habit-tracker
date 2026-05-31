package com.hugo.habitracker.wear.sync

import android.content.Context
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class WatchPhoneSyncClient(private val context: Context) {
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    suspend fun requestHabits() {
        sendToAllPhoneNodes(HabitSyncContract.PATH_REQUEST_HABITS, ByteArray(0))
    }

    suspend fun toggleHabit(habitId: Long) {
        val payload = JSONObject()
            .put(HabitSyncContract.FIELD_ID, habitId)
            .put(HabitSyncContract.FIELD_DATE, LocalDate.now().format(dateFmt))
            .toString()
            .toByteArray(Charsets.UTF_8)

        sendToAllPhoneNodes(HabitSyncContract.PATH_TOGGLE_HABIT, payload)
    }

    private suspend fun sendToAllPhoneNodes(path: String, payload: ByteArray) {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        if (nodes.isEmpty()) error("Phone not connected")

        val messageClient = Wearable.getMessageClient(context)
        nodes.forEach { node ->
            messageClient.sendMessage(node.id, path, payload).await()
        }
    }
}
