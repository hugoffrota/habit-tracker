package com.hugo.habitracker.sync

import android.content.Context
import com.google.android.gms.wearable.Wearable
import com.hugo.habitracker.data.db.HabitDao
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object HabitWearSyncBroadcaster {
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    suspend fun sendTodayHabits(context: Context, dao: HabitDao, targetNodeId: String? = null) {
        val payload = buildTodayPayload(dao).toByteArray(Charsets.UTF_8)
        val messageClient = Wearable.getMessageClient(context)
        val targetNodes = targetNodeId?.let { listOf(it) }
            ?: Wearable.getNodeClient(context).connectedNodes.await().map { it.id }

        targetNodes.forEach { nodeId ->
            runCatching {
                messageClient.sendMessage(nodeId, HabitSyncContract.PATH_HABITS, payload).await()
            }
        }
    }

    private suspend fun buildTodayPayload(dao: HabitDao): String {
        val today = LocalDate.now().format(dateFmt)
        val habits = dao.getAllHabitsSnapshot()
        val habitArray = JSONArray()

        habits.forEach { habit ->
            habitArray.put(
                JSONObject()
                    .put(HabitSyncContract.FIELD_ID, habit.id)
                    .put(HabitSyncContract.FIELD_NAME, habit.name)
                    .put(HabitSyncContract.FIELD_STATUS, dao.getCompletionStatus(habit.id, today) ?: 0)
            )
        }

        return JSONObject()
            .put(HabitSyncContract.FIELD_DATE, today)
            .put(HabitSyncContract.FIELD_HABITS, habitArray)
            .toString()
    }
}
