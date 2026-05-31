package com.hugo.habitracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.hugo.habitracker.MainActivity
import com.hugo.habitracker.R
import com.hugo.habitracker.data.db.AppDatabase
import com.hugo.habitracker.model.CompletionStatus
import com.hugo.habitracker.model.Habit
import com.hugo.habitracker.model.HabitCompletion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class HabitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        if (intent.action == ACTION_TOGGLE_HABIT) {
            val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
            if (habitId > 0L) {
                runBlocking(Dispatchers.IO) {
                    toggleToday(context.applicationContext, habitId)
                }
                refreshAllWidgets(context.applicationContext)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_HABIT = "com.hugo.habitracker.widget.TOGGLE_HABIT"
        const val EXTRA_HABIT_ID = "habit_id"
        private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE

        fun refreshAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, HabitWidgetProvider::class.java)
            val widgetIds = appWidgetManager.getAppWidgetIds(component)
            widgetIds.forEach { widgetId ->
                updateWidget(context, appWidgetManager, widgetId)
            }
            if (widgetIds.isNotEmpty()) {
                appWidgetManager.notifyAppWidgetViewDataChanged(widgetIds, R.id.widget_habit_list)
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.habit_widget)

            views.setTextViewText(R.id.widget_date, LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM")))
            views.setOnClickPendingIntent(R.id.widget_header, openAppIntent(context))

            val serviceIntent = Intent(context, HabitWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = android.net.Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_habit_list, serviceIntent)
            views.setEmptyView(R.id.widget_habit_list, R.id.widget_empty)
            views.setPendingIntentTemplate(R.id.widget_habit_list, toggleTemplateIntent(context))

            manager.updateAppWidget(widgetId, views)
            manager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_habit_list)
        }

        private suspend fun toggleToday(context: Context, habitId: Long) {
            val dao = AppDatabase.getDatabase(context).habitDao()
            val today = LocalDate.now().format(DATE_FMT)
            val current = dao.getCompletionStatus(habitId, today)?.let { CompletionStatus.fromValue(it) }
                ?: CompletionStatus.None
            val next = when (current) {
                CompletionStatus.None -> CompletionStatus.Completed
                CompletionStatus.Completed -> CompletionStatus.Skipped
                CompletionStatus.Skipped -> CompletionStatus.None
            }

            when (next) {
                CompletionStatus.None -> dao.deleteCompletion(habitId, today)
                CompletionStatus.Completed -> dao.insertCompletion(HabitCompletion(habitId = habitId, date = today, status = 1))
                CompletionStatus.Skipped -> {
                    if (current == CompletionStatus.None) {
                        dao.insertCompletion(HabitCompletion(habitId = habitId, date = today, status = 2))
                    } else {
                        dao.updateCompletionStatus(habitId, today, 2)
                    }
                }
            }
        }

        private fun toggleTemplateIntent(context: Context): PendingIntent {
            val intent = Intent(context, HabitWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_HABIT
            }
            return PendingIntent.getBroadcast(
                context,
                10_001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        }

        private fun openAppIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

class HabitWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = HabitRemoteViewsFactory(applicationContext)
}

private class HabitRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE
    private var rows: List<Pair<Habit, CompletionStatus>> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val today = LocalDate.now().format(dateFmt)
        rows = runBlocking(Dispatchers.IO) {
            val dao = AppDatabase.getDatabase(context).habitDao()
            dao.getAllHabitsSnapshot().map { habit ->
                val status = dao.getCompletionStatus(habit.id, today)?.let { CompletionStatus.fromValue(it) }
                    ?: CompletionStatus.None
                habit to status
            }
        }
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val (habit, status) = rows.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.habit_widget_row)
        val row = RemoteViews(context.packageName, R.layout.habit_widget_row)
        val marker = when (status) {
            CompletionStatus.Completed -> "✓"
            CompletionStatus.Skipped -> "✕"
            CompletionStatus.None -> "☐"
        }
        val color = when (status) {
            CompletionStatus.Completed -> Color.rgb(46, 125, 50)
            CompletionStatus.Skipped -> Color.rgb(198, 40, 40)
            CompletionStatus.None -> Color.rgb(66, 66, 66)
        }

        row.setTextViewText(R.id.widget_habit_name, "$marker ${habit.name}")
        row.setTextColor(R.id.widget_habit_name, color)
        row.setOnClickFillInIntent(
            R.id.widget_habit_row,
            Intent().putExtra(HabitWidgetProvider.EXTRA_HABIT_ID, habit.id)
        )
        return row
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = rows.getOrNull(position)?.first?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
