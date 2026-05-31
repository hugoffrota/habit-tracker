package com.hugo.habitracker.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.material.items
import androidx.wear.compose.material.rememberScalingLazyListState
import com.hugo.habitracker.wear.sync.SyncedCompletionStatus
import com.hugo.habitracker.wear.sync.SyncedHabit
import com.hugo.habitracker.wear.sync.WatchHabitSyncStore
import com.hugo.habitracker.wear.sync.WatchPhoneSyncClient
import com.hugo.habitracker.wear.sync.WatchSyncState
import com.hugo.habitracker.wear.ui.WatchHabitViewModel
import com.hugo.habitracker.wear.ui.WatchHabitViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Init tile SharedPreferences so sync data is available to the tile
        WatchHabitSyncStore.initTilePrefs(applicationContext)
        setContent { HabitWatchApp() }
    }
}

@Composable
fun HabitWatchApp() {
    val context = LocalContext.current
    val syncClient = remember {
        WatchPhoneSyncClient(context.applicationContext)
    }
    val viewModel: WatchHabitViewModel = viewModel(
        factory = WatchHabitViewModelFactory(syncClient)
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    HabitWatchTheme {
        TodayScreen(
            state = state,
            onHabitTap = viewModel::cycle
        )
    }
}

@Composable
private fun HabitWatchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = androidx.wear.compose.material.Colors(
            primary = Color(0xFF80CBC4),
            primaryVariant = Color(0xFF4DB6AC),
            secondary = Color(0xFFFFD54F),
            secondaryVariant = Color(0xFFFFCA28),
            background = Color.Black,
            surface = Color(0xFF151515),
            error = Color(0xFFFF6B6B),
            onPrimary = Color.Black,
            onSecondary = Color.Black,
            onBackground = Color.White,
            onSurface = Color.White,
            onError = Color.Black
        ),
        content = content
    )
}

@Composable
private fun TodayScreen(
    state: WatchSyncState,
    onHabitTap: (SyncedHabit) -> Unit
) {
    val habits = state.habits
    val listState = rememberScalingLazyListState()
    val done = habits.count { it.todayStatus == SyncedCompletionStatus.Completed.value }
    val total = habits.size

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 40.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Header(done = done, total = total, isLoading = state.isLoading, error = state.lastError)
            }
            items(habits, key = { it.id }) { habit ->
                HabitChip(habit = habit, onClick = { onHabitTap(habit) })
            }
            item {
                Text(
                    text = "Tap syncs to phone",
                    style = MaterialTheme.typography.caption3,
                    color = Color(0xFF9E9E9E),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun Header(done: Int, total: Int, isLoading: Boolean, error: String?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Today",
            style = MaterialTheme.typography.title2,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = when {
                error != null -> "Phone offline"
                isLoading && total == 0 -> "Syncing..."
                total == 0 -> "Open phone app"
                else -> "$done/$total done"
            },
            style = MaterialTheme.typography.caption1,
            color = if (error != null) Color(0xFFFFD54F) else Color(0xFF80CBC4),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun HabitChip(habit: SyncedHabit, onClick: () -> Unit) {
    val status = SyncedCompletionStatus.fromValue(habit.todayStatus)
    val marker = when (status) {
        SyncedCompletionStatus.Completed -> "✓"
        SyncedCompletionStatus.Skipped -> "✕"
        SyncedCompletionStatus.None -> "○"
    }
    val markerColor = when (status) {
        SyncedCompletionStatus.Completed -> Color(0xFF66BB6A)
        SyncedCompletionStatus.Skipped -> Color(0xFFEF5350)
        SyncedCompletionStatus.None -> Color(0xFF9E9E9E)
    }
    val chipColor = when (status) {
        SyncedCompletionStatus.Completed -> Color(0xFF11351E)
        SyncedCompletionStatus.Skipped -> Color(0xFF3A1717)
        SyncedCompletionStatus.None -> Color(0xFF1E1E1E)
    }

    Chip(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = ChipDefaults.chipColors(backgroundColor = chipColor),
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(markerColor.copy(alpha = 0.2f))
                        .clickable(onClick = onClick),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = marker, color = markerColor, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = habit.name,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White
                )
            }
        }
    )
}
