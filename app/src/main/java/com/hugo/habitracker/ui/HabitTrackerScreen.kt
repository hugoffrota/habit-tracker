package com.hugo.habitracker.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hugo.habitracker.data.db.AppDatabase
import com.hugo.habitracker.data.repository.HabitRepository
import com.hugo.habitracker.model.Habit
import com.hugo.habitracker.model.HabitCategory
import com.hugo.habitracker.model.HabitWithProgress
import java.io.OutputStreamWriter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HabitTrackerApp() {
    val context = LocalContext.current
    var database by remember { mutableStateOf<AppDatabase?>(null) }

    LaunchedEffect(Unit) {
        database = AppDatabase.getDatabase(context.applicationContext as Application)
    }

    if (database == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val db = database!!
    val repository = HabitRepository(db.habitDao(), context.applicationContext)
    val viewModel: HabitViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = HabitViewModelFactory(repository)
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    // Apply theme
    val colorScheme = if (uiState.darkTheme) {
        darkColorScheme()
    } else {
        lightColorScheme(
            primary = Color(0xFF6750A4),
            primaryContainer = Color(0xFFEADDFF),
            secondary = Color(0xFF625B71),
            tertiary = Color(0xFF7D5260)
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            when (uiState.currentScreen) {
                AppScreen.Home -> HomeScreen(
                    habits = habits,
                    categories = categories,
                    darkTheme = uiState.darkTheme,
                    onToggleTheme = { viewModel.toggleTheme() },
                    onNavigateStats = { viewModel.navigateTo(AppScreen.Statistics) },
                    onNavigateCategories = { viewModel.navigateTo(AppScreen.Categories) },
                    onToggleHabit = { viewModel.toggleToday(it) },
                    onDeleteHabit = { viewModel.deleteHabit(it) },
                    onEditHabit = { viewModel.updateHabit(it) },
                    onAddHabit = { name, catId, hour, min -> viewModel.addHabit(name, catId, hour, min) },
                    onExportCSV = { viewModel.exportAsCSV() },
                    onExportJSON = { viewModel.exportAsJSON() }
                )
                AppScreen.Statistics -> StatisticsScreen(
                    dailyStats = uiState.dailyStats,
                    monthlyStats = uiState.monthlyStats,
                    isLoading = uiState.isLoading,
                    habits = habits,
                    onBack = { viewModel.navigateTo(AppScreen.Home) }
                )
                AppScreen.Categories -> CategoriesScreen(
                    categories = categories,
                    habits = habits,
                    onBack = { viewModel.navigateTo(AppScreen.Home) },
                    onAddCategory = { name, color, icon -> viewModel.addCategory(name, color, icon) },
                    onDeleteCategory = { viewModel.deleteCategory(it) }
                )
            }
        }
    }
}

// ============================================================
// HOME SCREEN
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    habits: List<HabitWithProgress>,
    categories: List<HabitCategory>,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onNavigateStats: () -> Unit,
    onNavigateCategories: () -> Unit,
    onToggleHabit: (Long) -> Unit,
    onDeleteHabit: (Long) -> Unit,
    onEditHabit: (Habit) -> Unit,
    onAddHabit: (String, Long?, Int?, Int?) -> Unit,
    onExportCSV: suspend () -> String,
    onExportJSON: suspend () -> String
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var habitBeingEdited by remember { mutableStateOf<Habit?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habit Tracker", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onNavigateStats) {
                        Icon(Icons.Default.BarChart, contentDescription = "Statistics")
                    }
                    IconButton(onClick = onNavigateCategories) {
                        Icon(Icons.Default.Category, contentDescription = "Categories")
                    }
                    IconButton(onClick = { showExportDialog = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Export")
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Habit")
            }
        }
    ) { padding ->
        if (habits.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "No habits yet",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Tap + to start tracking",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(habits, key = { it.habit.id }) { item ->
                    HabitCard(
                        habitWithProgress = item,
                        onToggle = { onToggleHabit(item.habit.id) },
                        onDelete = { onDeleteHabit(item.habit.id) },
                        onEdit = { habitBeingEdited = item.habit }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddHabitDialog(
            categories = categories,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, catId, hour, min ->
                onAddHabit(name, catId, hour, min)
                showAddDialog = false
            }
        )
    }

    habitBeingEdited?.let { habit ->
        EditHabitDialog(
            habit = habit,
            onDismiss = { habitBeingEdited = null },
            onConfirm = { updatedHabit ->
                onEditHabit(updatedHabit)
                habitBeingEdited = null
            }
        )
    }

    if (showExportDialog) {
        ExportDialog(
            onDismiss = { showExportDialog = false },
            onExportCSV = { /* handled by parent */ },
            onExportJSON = { /* handled by parent */ }
        )
    }
}

// ============================================================
// HABIT CARD
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitCard(
    habitWithProgress: HabitWithProgress,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val category = habitWithProgress.category
    val categoryColor = category?.let { Color(android.graphics.Color.parseColor(it.colorHex)) }
        ?: MaterialTheme.colorScheme.secondary

    // Determine visual state
    val stateIcon = when {
        habitWithProgress.completedToday -> Icons.Default.Check
        habitWithProgress.skippedToday -> Icons.Default.Close
        else -> Icons.Default.Add
    }
    val stateIconDesc = when {
        habitWithProgress.completedToday -> "Completed"
        habitWithProgress.skippedToday -> "Skipped"
        else -> "Mark done"
    }
    val stateIconTint = when {
        habitWithProgress.completedToday -> Color(0xFF4CAF50)  // Green
        habitWithProgress.skippedToday -> Color(0xFFEF5350)    // Red
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val cardBg = when {
        habitWithProgress.completedToday -> Color(0xFF4CAF50).copy(alpha = 0.12f)
        habitWithProgress.skippedToday -> Color(0xFFEF5350).copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category indicator
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(categoryColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))

                // Check/Uncheck/Skip icon
                Icon(
                    imageVector = stateIcon,
                    contentDescription = stateIconDesc,
                    tint = stateIconTint,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habitWithProgress.habit.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (category != null) {
                            Text(
                                text = "${category.icon} ${category.name}",
                                fontSize = 12.sp,
                                color = categoryColor
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (habitWithProgress.currentStreak > 0) {
                            Text(
                                text = "\uD83D\uDD25 ${habitWithProgress.currentStreak}d",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (habitWithProgress.bestStreak > habitWithProgress.currentStreak) {
                            Text(
                                text = " (best: ${habitWithProgress.bestStreak}d)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (habitWithProgress.completionRate > 0) {
                        LinearProgressIndicator(
                            progress = habitWithProgress.completionRate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .height(4.dp),
                            color = categoryColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    android.util.Log.d("HabitTracker", "TextButton Edit onClick")
                    onEdit()
                }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit habit")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete habit", tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// ============================================================
// ADD HABIT DIALOG
// ============================================================
@Composable
fun AddHabitDialog(
    categories: List<HabitCategory>,
    onDismiss: () -> Unit,
    onConfirm: (String, Long?, Int?, Int?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<Long?>(null) }
    var enableReminder by remember { mutableStateOf(false) }
    var reminderHour by remember { mutableStateOf(9) }
    var reminderMinute by remember { mutableStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Category selector
                if (categories.isNotEmpty()) {
                    Text("Category", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
                            val color = Color(android.graphics.Color.parseColor(cat.colorHex))
                            val isSelected = selectedCategory == cat.id
                            Card(
                                modifier = Modifier.clickable { selectedCategory = if (isSelected) null else cat.id },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) color.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(cat.icon, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(cat.name, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                // Reminder toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reminder", fontSize = 14.sp)
                    }
                    Switch(checked = enableReminder, onCheckedChange = { enableReminder = it })
                }

                if (enableReminder) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = reminderHour.toString(),
                            onValueChange = { reminderHour = it.toIntOrNull() ?: 9 },
                            label = { Text("Hour") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = reminderMinute.toString(),
                            onValueChange = { reminderMinute = it.toIntOrNull() ?: 0 },
                            label = { Text("Minute") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        name,
                        selectedCategory,
                        if (enableReminder) reminderHour else null,
                        if (enableReminder) reminderMinute else null
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================
// EDIT HABIT DIALOG
// ============================================================
@Composable
fun EditHabitDialog(
    habit: Habit,
    onDismiss: () -> Unit,
    onConfirm: (Habit) -> Unit
) {
    var name by remember(habit.id) { mutableStateOf(habit.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Habit") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Habit name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(habit.copy(name = name.trim())) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================
// EXPORT DIALOG
// ============================================================
@Composable
fun ExportDialog(
    onDismiss: () -> Unit,
    onExportCSV: () -> Unit,
    onExportJSON: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Data") },
        text = { Text("Choose export format for your habit data") },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onExportCSV(); onDismiss() }) {
                    Text("CSV")
                }
                Button(onClick = { onExportJSON(); onDismiss() }) {
                    Text("JSON")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================
// STATISTICS SCREEN
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    dailyStats: List<Pair<LocalDate, Int>>,
    monthlyStats: List<com.hugo.habitracker.model.MonthlyStats>,
    isLoading: Boolean,
    habits: List<HabitWithProgress>,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistics") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Summary cards
            item {
                val totalHabits = habits.size
                val totalStreaks = habits.sumOf { it.currentStreak }
                val todayCompleted = habits.count { it.completedToday }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryCard(
                        title = "Total Habits",
                        value = totalHabits.toString(),
                        icon = "\uD83D\uDCCA",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCard(
                        title = "Today",
                        value = "$todayCompleted/$totalHabits",
                        icon = "\u2705",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCard(
                        title = "Active Streaks",
                        value = totalStreaks.toString(),
                        icon = "\uD83D\uDD25",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Calendar heatmap
            if (dailyStats.isNotEmpty()) {
                item {
                    Text("Last 30 Days", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    CalendarHeatmap(dailyStats = dailyStats)
                }
            }

            // Habit rankings
            item {
                Text("Habit Rankings", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))
            }

            itemsIndexed(habits.sortedByDescending { it.completionRate }) { index, h ->
                HabitRankingRow(rank = index + 1, habit = h)
            }

            // Monthly stats
            if (monthlyStats.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Monthly Overview", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                items(monthlyStats) { stat ->
                    MonthlyStatCard(stat)
                }
            }
        }
    }
}

@Composable
fun SummaryCard(title: String, value: String, icon: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CalendarHeatmap(dailyStats: List<Pair<LocalDate, Int>>) {
    val maxCount = dailyStats.maxOfOrNull { it.second } ?: 1
    val dateFmt = DateTimeFormatter.ofPattern("dd/MM")

    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(dailyStats) { (date, count) ->
            val intensity = if (maxCount > 0) count.toFloat() / maxCount else 0f
            val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f + intensity * 0.9f)

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    date.format(dateFmt),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 28.dp)
                        .background(color, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (count > 0) {
                        Text(count.toString(), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            color = if (intensity > 0.5f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
fun HabitRankingRow(rank: Int, habit: HabitWithProgress) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "#$rank",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(40.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    habit.habit.name,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Last 30 days • best streak ${habit.bestStreak}d",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "${String.format("%.0f%%", habit.completionRate * 100)}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            LinearProgressIndicator(
                progress = habit.completionRate,
                modifier = Modifier.width(60.dp).height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
fun MonthlyStatCard(stat: com.hugo.habitracker.model.MonthlyStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stat.month, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("${stat.totalCompletions} completions across ${stat.totalHabits} habits", fontSize = 12.sp)
            }
        }
    }
}

// ============================================================
// CATEGORIES SCREEN
// ============================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    categories: List<HabitCategory>,
    habits: List<HabitWithProgress>,
    onBack: () -> Unit,
    onAddCategory: (String, String, String) -> Unit,
    onDeleteCategory: (HabitCategory) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categories") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Category")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories, key = { it.id }) { cat ->
                val habitsInCategory = habits.count { it.category?.id == cat.id }
                CategoryCard(
                    category = cat,
                    habitCount = habitsInCategory,
                    onDelete = { onDeleteCategory(cat) }
                )
            }

            if (categories.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No categories yet", fontSize = 18.sp)
                            Text("Tap + to create one", fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCategoryDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, color, icon ->
                onAddCategory(name, color, icon)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun CategoryCard(
    category: HabitCategory,
    habitCount: Int,
    onDelete: () -> Unit
) {
    val color = Color(android.graphics.Color.parseColor(category.colorHex))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.12f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(category.icon, fontSize = 28.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(category.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("$habitCount habits", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("\uD83D\uDCCB") }
    var selectedColor by remember { mutableStateOf("#FF6750A4") }

    val presetIcons = listOf("\uD83C\uDFCB\uFE0F", "\uD83D\uDCAA", "\uD83E\uDDD8", "\uD83C\uDFC3", "\uD83D\uDCDA", "\uD83D\uDC65", "\uD83C\uDFB5", "\uD83C\uDFA8", "\uD83D\uDCBB", "\uD83C\uDF31")
    val presetColors = listOf(
        "#FF6750A4", "#FF4CAF50", "#FF2196F3", "#FFF44336",
        "#FFFF9800", "#FF00BCD4", "#FF9C27B0", "#FF795548",
        "#FF607D8B", "#FFE91E63"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Icon", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presetIcons) { icon ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { selectedIcon = icon }
                                .background(
                                    if (icon == selectedIcon) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else Color.Transparent,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(icon, fontSize = 20.sp)
                        }
                    }
                }

                Text("Color", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presetColors) { color ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clickable { selectedColor = color }
                                .background(Color(android.graphics.Color.parseColor(color)), CircleShape)
                                .then(
                                    if (color == selectedColor) Modifier.padding(2.dp)
                                    else Modifier
                                )
                                .then(
                                    if (color == selectedColor) Modifier.background(
                                        MaterialTheme.colorScheme.onSurface, CircleShape
                                    ).padding(2.dp)
                                    else Modifier
                                )
                        ) {
                            if (color == selectedColor) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(Color(android.graphics.Color.parseColor(color)), CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, selectedColor, selectedIcon) },
                enabled = name.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
