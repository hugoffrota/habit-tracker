package com.hugo.habitracker.wear.sync

data class SyncedHabit(
    val id: Long,
    val name: String,
    val todayStatus: Int
)

data class WatchSyncState(
    val habits: List<SyncedHabit> = emptyList(),
    val date: String = "",
    val isLoading: Boolean = true,
    val lastError: String? = null
)
