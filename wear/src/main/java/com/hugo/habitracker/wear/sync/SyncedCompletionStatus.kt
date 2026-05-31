package com.hugo.habitracker.wear.sync

enum class SyncedCompletionStatus(val value: Int) {
    None(0),
    Completed(1),
    Skipped(2);

    companion object {
        fun fromValue(value: Int) = entries.find { it.value == value } ?: None
    }
}
