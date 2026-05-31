package com.hugo.habitracker.wear.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hugo.habitracker.wear.sync.SyncedHabit
import com.hugo.habitracker.wear.sync.WatchHabitSyncStore
import com.hugo.habitracker.wear.sync.WatchPhoneSyncClient
import com.hugo.habitracker.wear.sync.WatchSyncState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class WatchHabitViewModel(
    private val syncClient: WatchPhoneSyncClient
) : ViewModel() {

    val state: StateFlow<WatchSyncState> = WatchHabitSyncStore.state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            WatchHabitSyncStore.markLoading()
            runCatching { syncClient.requestHabits() }
                .onFailure { WatchHabitSyncStore.markError(it.message ?: "Could not reach phone") }
        }
    }

    fun cycle(habit: SyncedHabit) {
        WatchHabitSyncStore.optimisticCycle(habit.id)
        viewModelScope.launch {
            runCatching { syncClient.toggleHabit(habit.id) }
                .onFailure { error ->
                    WatchHabitSyncStore.markError(error.message ?: "Could not sync tap")
                    refresh()
                }
        }
    }
}

class WatchHabitViewModelFactory(
    private val syncClient: WatchPhoneSyncClient
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = WatchHabitViewModel(syncClient) as T
}
