package com.hugo.habitracker.wear.sync

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WatchHabitSyncService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        if (messageEvent.path == HabitSyncContract.PATH_HABITS) {
            WatchHabitSyncStore.applyHabitsPayload(messageEvent.data)
        }
    }
}
