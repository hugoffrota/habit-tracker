package com.hugo.habitracker.wear.tile

import android.content.Context
import android.content.SharedPreferences
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.tiles.ActionBuilders
import androidx.wear.tiles.ColorBuilders.argb
import androidx.wear.tiles.DeviceParametersBuilders
import androidx.wear.tiles.LayoutElementBuilders
import androidx.wear.tiles.ModifiersBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.ResourceBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.tiles.TimelineBuilders
import androidx.wear.tiles.material.ChipColors
import androidx.wear.tiles.material.CompactChip
import androidx.wear.tiles.material.Text
import androidx.wear.tiles.material.Typography
import androidx.wear.tiles.DimensionBuilders
import androidx.wear.tiles.material.layouts.PrimaryLayout
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray

/**
 * Wear OS Tile showing today's habits with tap-to-toggle.
 * Uses native CompactChip components for consistent sizing and a polished look.
 *
 * Note: Wear OS Tiles do NOT support scrolling. We fit up to 5 habits
 * using CompactChips and show overflow as a "+N more" chip.
 */
class HabitTrackerTileService : TileService() {

    private companion object {
        private const val PREFS_NAME = "tile_habit_data"
        private const val KEY_HABITS = "habits_json"
        private const val KEY_LOADING = "is_loading"
        private const val KEY_ERROR = "error_msg"
        private const val TOGGLE_PREFIX = "toggle_"

        // Status colors matching the app
        val DONE_CHIP = ChipColors(
            argb(0xFF11351E.toInt()),
            argb(0xFF66BB6A.toInt()),
            argb(0xFFFFFFFF.toInt()),
            argb(0xFFFFFFFF.toInt())
        )
        val SKIP_CHIP = ChipColors(
            argb(0xFF3A1717.toInt()),
            argb(0xFFEF5350.toInt()),
            argb(0xFFFFFFFF.toInt()),
            argb(0xFFFFFFFF.toInt())
        )
        val NONE_CHIP = ChipColors(
            argb(0xFF1E1E1E.toInt()),
            argb(0xFF9E9E9E.toInt()),
            argb(0xFFFFFFFF.toInt()),
            argb(0xFFFFFFFF.toInt())
        )
    }

    private val prefs: SharedPreferences
        get() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val tileScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var syncClient: com.hugo.habitracker.wear.sync.WatchPhoneSyncClient

    override fun onCreate() {
        super.onCreate()
        syncClient = com.hugo.habitracker.wear.sync.WatchPhoneSyncClient(applicationContext)
    }

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        return CallbackToFutureAdapter.getFuture { callback ->
            val clickableId = requestParams.state?.lastClickableId

            if (clickableId != null && clickableId.startsWith(TOGGLE_PREFIX)) {
                val habitId = clickableId.substring(TOGGLE_PREFIX.length).toLongOrNull()
                if (habitId != null) {
                    cycleHabitLocal(habitId)
                    tileScope.launch {
                        runCatching { syncClient.toggleHabit(habitId) }
                    }
                }
            }

            val deviceParams = requestParams.deviceParameters
                ?: DeviceParametersBuilders.DeviceParameters.Builder().build()

            callback.set(buildTile(deviceParams))
            null
        }
    }

    override fun onResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> {
        return CallbackToFutureAdapter.getFuture { callback ->
            callback.set(ResourceBuilders.Resources.Builder().setVersion("1").build())
            null
        }
    }

    private fun buildTile(deviceParams: DeviceParametersBuilders.DeviceParameters): TileBuilders.Tile {
        val isLoading = prefs.getBoolean(KEY_LOADING, true)
        val errorMsg = prefs.getString(KEY_ERROR, null)
        val habitsJson = prefs.getString(KEY_HABITS, "[]")
        val habits = parseHabits(habitsJson)

        val root = when {
            isLoading -> buildLoadingLayout(deviceParams)
            errorMsg != null -> buildErrorLayout(deviceParams, errorMsg)
            habits.isEmpty() -> buildEmptyLayout(deviceParams)
            else -> buildHabitsLayout(deviceParams, habits)
        }

        return TileBuilders.Tile.Builder()
            .setResourcesVersion("1")
            .setFreshnessIntervalMillis(60_000)
            .setTimeline(
                TimelineBuilders.Timeline.Builder()
                    .addTimelineEntry(
                        TimelineBuilders.TimelineEntry.Builder()
                            .setLayout(
                                LayoutElementBuilders.Layout.Builder()
                                    .setRoot(root)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun buildLoadingLayout(deviceParams: DeviceParametersBuilders.DeviceParameters): LayoutElementBuilders.LayoutElement {
        return PrimaryLayout.Builder(deviceParams)
            .setContent(
                Text.Builder(this, "Loading...")
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .build()
            )
            .build()
    }

    private fun buildErrorLayout(
        deviceParams: DeviceParametersBuilders.DeviceParameters,
        error: String
    ): LayoutElementBuilders.LayoutElement {
        return PrimaryLayout.Builder(deviceParams)
            .setContent(
                Text.Builder(this, error)
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .build()
            )
            .build()
    }

    private fun buildEmptyLayout(deviceParams: DeviceParametersBuilders.DeviceParameters): LayoutElementBuilders.LayoutElement {
        return PrimaryLayout.Builder(deviceParams)
            .setContent(
                Text.Builder(this, "No habits yet")
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .build()
            )
            .build()
    }

    private fun buildHabitsLayout(
        deviceParams: DeviceParametersBuilders.DeviceParameters,
        habits: List<HabitData>
    ): LayoutElementBuilders.LayoutElement {
        val content = LayoutElementBuilders.Column.Builder()

        for (habit in habits.take(5)) {
            content.addContent(buildCompactChip(habit, deviceParams))
        }

        if (habits.size > 5) {
            content.addContent(
                Text.Builder(this, "+${habits.size - 5} more")
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .setColor(argb(0xFF9E9E9E.toInt()))
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setPadding(
                                ModifiersBuilders.Padding.Builder()
                                    .setTop(DimensionBuilders.DpProp.Builder().setValue(4f).build())
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
        }

        return PrimaryLayout.Builder(deviceParams)
            .setContent(content.build())
            .build()
    }

    private fun buildCompactChip(
        habit: HabitData,
        deviceParams: DeviceParametersBuilders.DeviceParameters
    ): LayoutElementBuilders.LayoutElement {
        val chipColors = when (habit.todayStatus) {
            1 -> DONE_CHIP  // Completed
            2 -> SKIP_CHIP  // Skipped
            else -> NONE_CHIP  // None
        }

        val statusIcon = when (habit.todayStatus) {
            1 -> "✓ "
            2 -> "✕ "
            else -> "○ "
        }

        return CompactChip.Builder(
            this,
            "$statusIcon${habit.name}",
            ModifiersBuilders.Clickable.Builder()
                .setId("${TOGGLE_PREFIX}${habit.id}")
                .setOnClick(ActionBuilders.LoadAction.Builder().build())
                .build(),
            deviceParams
        )
            .setChipColors(chipColors)
            .build()
    }

    private fun parseHabits(json: String?): List<HabitData> {
        if (json == null) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                HabitData(
                    id = obj.getLong("id"),
                    name = obj.getString("name"),
                    todayStatus = obj.optInt("todayStatus", 0)
                )
            }
        }.getOrNull() ?: emptyList()
    }

    private fun cycleHabitLocal(habitId: Long) {
        val habitsJson = prefs.getString(KEY_HABITS, "[]") ?: "[]"
        val array = JSONArray(habitsJson)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            if (obj.getLong("id") == habitId) {
                obj.put("todayStatus", (obj.optInt("todayStatus", 0) + 1) % 3)
                array.put(i, obj)
                break
            }
        }
        prefs.edit()
            .putString(KEY_HABITS, array.toString())
            .apply()
    }

    private data class HabitData(
        val id: Long,
        val name: String,
        val todayStatus: Int
    )
}
