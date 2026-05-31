package com.hugo.habitracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hugo.habitracker.model.Habit
import com.hugo.habitracker.model.HabitCategory
import com.hugo.habitracker.model.HabitCompletion

@Database(
    entities = [HabitCategory::class, Habit::class, HabitCompletion::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add category_id column to habits
                database.execSQL("ALTER TABLE habits ADD COLUMN categoryId INTEGER")

                // Add reminder columns to habits
                database.execSQL("ALTER TABLE habits ADD COLUMN reminderHour INTEGER")
                database.execSQL("ALTER TABLE habits ADD COLUMN reminderMinute INTEGER")

                // Create categories table
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS habit_categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        icon TEXT NOT NULL
                    )
                """)

                // Create index on categoryId
                database.execSQL("CREATE INDEX IF NOT EXISTS index_habits_categoryId ON habits(categoryId)")

                // Create index on date in completions
                database.execSQL("CREATE INDEX IF NOT EXISTS index_completions_date ON completions(date)")

                // Insert default categories
                val defaults = listOf(
                    Triple("Health", "#FF4CAF50", "\uD83C\uDFCB\uFE0F"),
                    Triple("Productivity", "#FF2196F3", "\uD83D\uDCAA"),
                    Triple("Mindfulness", "#FF9C27B0", "\uD83E\uDDD8"),
                    Triple("Fitness", "#FFF44336", "\uD83C\uDFC3"),
                    Triple("Learning", "#FFFF9800", "\uD83D\uDCDA"),
                    Triple("Social", "#FF00BCD4", "\uD83D\uDC65")
                )
                for (d in defaults) {
                    database.execSQL(
                        "INSERT INTO habit_categories (name, colorHex, icon) VALUES ('${d.first}', '${d.second}', '${d.third}')"
                    )
                }
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "habit_tracker_db"
                )
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
                .also { INSTANCE = it }
            }
        }
    }
}
