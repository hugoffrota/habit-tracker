package com.hugo.habitracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hugo.habitracker.data.db.HabitDao
import com.hugo.habitracker.data.repository.HabitRepository
import com.hugo.habitracker.model.Habit
import com.hugo.habitracker.model.HabitCategory
import com.hugo.habitracker.model.HabitWithProgress
import com.hugo.habitracker.model.MonthlyStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed class AppScreen {
    object Home : AppScreen()
    object Statistics : AppScreen()
    object Categories : AppScreen()
}

data class UiState(
    val habits: List<HabitWithProgress> = emptyList(),
    val categories: List<HabitCategory> = emptyList(),
    val currentScreen: AppScreen = AppScreen.Home,
    val isLoading: Boolean = true,
    val darkTheme: Boolean = false,
    val dailyStats: List<Pair<LocalDate, Int>> = emptyList(),
    val monthlyStats: List<MonthlyStats> = emptyList(),
    val exportProgress: String? = null
)

class HabitViewModel(private val repository: HabitRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _refreshTrigger = MutableStateFlow(0)

    val habits: StateFlow<List<HabitWithProgress>> = _refreshTrigger
        .combine(repository.allHabitsWithProgress) { _, habits -> habits }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val categories: StateFlow<List<HabitCategory>> = repository.categories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun navigateTo(screen: AppScreen) {
        viewModelScope.launch {
            _uiState.update { it.copy(currentScreen = screen) }
            if (screen == AppScreen.Statistics) {
                loadStatistics()
            }
        }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun addHabit(name: String, categoryId: Long? = null, reminderHour: Int? = null, reminderMinute: Int? = null) {
        if (name.isNotBlank()) {
            viewModelScope.launch {
                repository.addHabit(name, categoryId, reminderHour, reminderMinute)
            }
        }
    }

    fun updateHabit(habit: Habit) {
        viewModelScope.launch {
            repository.updateHabit(habit)
        }
    }

    fun deleteHabit(id: Long) {
        viewModelScope.launch {
            repository.deleteHabit(id)
        }
    }

    fun toggleToday(habitId: Long) {
        viewModelScope.launch {
            val today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE)
            repository.toggleCompletion(habitId, today)
            _refreshTrigger.value++
        }
    }

    fun addCategory(name: String, colorHex: String, icon: String) {
        if (name.isNotBlank()) {
            viewModelScope.launch {
                repository.addCategory(name, colorHex, icon)
            }
        }
    }

    fun deleteCategory(category: HabitCategory) {
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }

    private suspend fun loadStatistics() {
        _uiState.update { it.copy(isLoading = true) }
        val daily = repository.getDailyCompletions(30)
        val monthly = repository.getMonthlyStats()
        _uiState.update {
            it.copy(
                dailyStats = daily,
                monthlyStats = monthly,
                isLoading = false
            )
        }
    }

    // Export data as CSV
    suspend fun exportAsCSV(): String {
        val habitsList = habits.value
        val sb = StringBuilder()
        sb.appendLine("Habit,Category,Current Streak,Best Streak,Completion Rate (30d),Created At")
        habitsList.forEach { h ->
            val pct = String.format("%.0f%%", h.completionRate * 100)
            val created = java.text.SimpleDateFormat("yyyy-MM-dd").format(h.habit.createdAt)
            sb.appendLine("\"${h.habit.name}\",\"${h.category?.name ?: "None"}\",${h.currentStreak},${h.bestStreak},$pct,$created")
        }
        return sb.toString()
    }

    // Export data as JSON
    suspend fun exportAsJSON(): String {
        val habitsList = habits.value.map { h ->
            val cat = h.category?.name ?: "None"
            val rate = String.format("%.2f", h.completionRate)
            "{\"name\":\"${h.habit.name}\",\"category\":\"$cat\",\"streak\":${h.currentStreak},\"bestStreak\":${h.bestStreak},\"completionRate\":$rate}"
        }
        return "[${habitsList.joinToString(",")}]"
    }
}

class HabitViewModelFactory(private val repository: HabitRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return HabitViewModel(repository) as T
    }
}
