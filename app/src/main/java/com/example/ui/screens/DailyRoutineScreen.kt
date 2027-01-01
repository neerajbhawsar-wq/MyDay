package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AnalyticsEngine
import com.example.model.DateTimeUtils
import com.example.model.RoutineTask
import com.example.model.TaskStatus
import com.example.ui.components.EmptyScheduleCard
import com.example.ui.components.RoutineTaskCard
import com.example.ui.components.StyledCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors

@Composable
fun DailyRoutineScreen(
    selectedDateKey: String,
    allTasks: List<RoutineTask>,
    nowEpochMs: Long,
    onSelectDate: (String) -> Unit,
    onStepDate: (Int) -> Unit,
    onAddTask: () -> Unit,
    onEditTask: (RoutineTask) -> Unit,
    onDeleteTask: (RoutineTask) -> Unit,
    onStartTimer: (RoutineTask) -> Unit,
    onPauseTimer: (RoutineTask) -> Unit,
    onStatusChange: (RoutineTask, TaskStatus) -> Unit,
    onShiftTask: (RoutineTask, Int) -> Unit,
) {
    val dayTasks = remember(allTasks, selectedDateKey) {
        allTasks.filter { it.dateKey == selectedDateKey }.sortedBy { it.plannedStartMin }
    }
    val summary = remember(allTasks, selectedDateKey, nowEpochMs) {
        AnalyticsEngine.summarizeDay(selectedDateKey, allTasks, nowEpochMs)
    }
    var reorderMode by remember { mutableStateOf(false) }
    val semantics = MyDayColors.semantic
    val isToday = selectedDateKey == DateTimeUtils.todayKey()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Date Stepper Header
        item {
            StyledCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { onStepDate(-1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous day")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = DateTimeUtils.formatFullDate(selectedDateKey),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isToday) "Today's Routine" else "Scheduled Day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(onClick = { onStepDate(1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }
            }
        }

        // Day Metrics Strip + Reschedule toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricBadge("Score", "${summary.productivityScore}%")
                    MetricBadge("Planned", DateTimeUtils.formatDuration(summary.plannedMinutesMerged))
                    MetricBadge("Actual", DateTimeUtils.formatDuration(summary.actualMinutesTotal))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!isToday) {
                        AssistChip(
                            onClick = { onSelectDate(DateTimeUtils.todayKey()) },
                            label = { Text("Today") },
                        )
                    }
                    AssistChip(
                        onClick = { reorderMode = !reorderMode },
                        label = { Text(if (reorderMode) "Done" else "Shift") },
                        leadingIcon = {
                            Icon(Icons.Outlined.SwapVert, null, modifier = Modifier.size(16.dp))
                        },
                    )
                }
            }
        }

        if (summary.overlappingTaskIds.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantics.dangerContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = semantics.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${summary.overlappingTaskIds.size} overlapping tasks detected. Use Shift arrows to nudge blocks by 30m.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantics.danger,
                        )
                    }
                }
            }
        }

        if (reorderMode && dayTasks.isNotEmpty()) {
            item {
                Text(
                    text = "Tap the ↑ / ↓ arrows on any task card to reschedule it 30 minutes earlier or later.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        if (dayTasks.isEmpty()) {
            item {
                EmptyScheduleCard(
                    title = "No routine planned for this day",
                    subtitle = "Tap + below to schedule tasks with planned timings, priorities, and reminders.",
                    actionLabel = "Plan First Task",
                    onAction = onAddTask,
                )
            }
        } else {
            items(dayTasks, key = { it.id }) { task ->
                RoutineTaskCard(
                    task = task,
                    nowEpochMs = nowEpochMs,
                    isOverlapping = summary.overlappingTaskIds.contains(task.id),
                    showRescheduleArrows = reorderMode,
                    onStartOrResume = { onStartTimer(task) },
                    onPause = { onPauseTimer(task) },
                    onStatusChange = { st -> onStatusChange(task, st) },
                    onEdit = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) },
                    onShiftEarlier = { onShiftTask(task, -30) },
                    onShiftLater = { onShiftTask(task, 30) },
                )
            }
        }
    }
}

@Composable
private fun MetricBadge(label: String, value: String) {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
