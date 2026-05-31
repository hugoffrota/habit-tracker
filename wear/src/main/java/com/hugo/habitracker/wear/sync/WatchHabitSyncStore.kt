package com.hugo.habitracker.wear.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

object WatchHabitSyncStore {
    private val _state = MutableStateFlow(WatchSyncState())
    val state: StateFlow<WatchSyncState> = _state

    /** SharedPreferences for tile access — set via init from ViewModel or service. */
    private var tilePrefs: SharedPreferences? = null

    fun initTilePrefs(context: Context) {
        if (tilePrefs == null) {
            tilePrefs = context.getSharedPreferences("tile_habit_data", Context.MODE_PRIVATE)
        }
    }

    private fun saveToTilePrefs() {
        val prefs = tilePrefs ?: return
        val currentState = _state.value
        val habitsJson = org.json.JSONArray().apply {
            currentState.habits.forEach { habit ->
                put(org.json.JSONObject().apply {
                    put("id", habit.id)
                    put("name", habit.name)
                    put("todayStatus", habit.todayStatus)
                })
            }
        }.toString()

        prefs.edit()
            .putString("habits_json", habitsJson)
            .putString("date", currentState.date)
            .putBoolean("is_loading", currentState.isLoading)
            .putString("error_msg", currentState.lastError)
            .apply()
    }

    fun applyHabitsPayload(payload: ByteArray) {
        runCatching {
            val json = JSONObject(payload.toString(Charsets.UTF_8))
            val habitsJson = json.getJSONArray(HabitSyncContract.FIELD_HABITS)
            val habits = buildList {
                for (index in 0 until habitsJson.length()) {
                    val item = habitsJson.getJSONObject(index)
                    add(
                        SyncedHabit(
                            id = item.getLong(HabitSyncContract.FIELD_ID),
                            name = item.getString(HabitSyncContract.FIELD_NAME),
                            todayStatus = item.optInt(HabitSyncContract.FIELD_STATUS, 0)
                        )
                    )
                }
            }

            _state.value = WatchSyncState(
                habits = habits,
                date = json.optString(HabitSyncContract.FIELD_DATE),
                isLoading = false
            )
            saveToTilePrefs()
        }.onFailure { error ->
            _state.update { it.copy(isLoading = false, lastError = error.message ?: "Sync parse failed") }
            saveToTilePrefs()
        }
    }

    fun optimisticCycle(habitId: Long) {
        _state.update { current ->
            current.copy(
                habits = current.habits.map { habit ->
                    if (habit.id == habitId) {
                        habit.copy(todayStatus = (habit.todayStatus + 1) % 3)
                    } else {
                        habit
                    }
                },
                lastError = null
            )
        }
        saveToTilePrefs()
    }

    fun markLoading() {
        _state.update { it.copy(isLoading = true, lastError = null) }
        saveToTilePrefs()
    }

    fun markError(message: String) {
        _state.update { it.copy(isLoading = false, lastError = message) }
        saveToTilePrefs()
    }
}
