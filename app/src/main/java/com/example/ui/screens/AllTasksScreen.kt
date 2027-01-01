package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.DateTimeUtils
import com.example.model.RoutineTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.ui.components.EmptyScheduleCard
import com.example.ui.components.RoutineTaskCard

@Composable
fun AllTasksScreen(
    allTasks: List<RoutineTask>,
    nowEpochMs: Long,
    onAddTask: () -> Unit,
    onEditTask: (RoutineTask) -> Unit,
    onDeleteTask: (RoutineTask) -> Unit,
    onStartTimer: (RoutineTask) -> Unit,
    onPauseTimer: (RoutineTask) -> Unit,
    onStatusChange: (RoutineTask, TaskStatus) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }
    var selectedStatus by remember { mutableStateOf<TaskStatus?>(null) }
    var selectedPriority by remember { mutableStateOf<TaskPriority?>(null) }

    val filtered = remember(allTasks, search, selectedCategory, selectedStatus, selectedPriority) {
        allTasks.filter { t ->
            val q = search.trim()
            val matchesSearch = q.isEmpty() || t.title.contains(q, true) || t.description.contains(q, true)
            val matchesCat = selectedCategory == null || t.categoryEnum == selectedCategory
            val matchesStatus = selectedStatus == null || t.statusEnum == selectedStatus
            val matchesPrio = selectedPriority == null || t.priorityEnum == selectedPriority
            matchesSearch && matchesCat && matchesStatus && matchesPrio
        }.sortedWith(compareByDescending<RoutineTask> { it.dateKey }.thenBy { it.plannedStartMin })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search tasks by title or notes...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Status filter strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedStatus == null,
                    onClick = { selectedStatus = null },
                    label = { Text("All (${allTasks.size})") },
                )
                TaskStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = if (selectedStatus == st) null else st },
                        label = { Text(st.label) },
                    )
                }
            }
        }

        // Category & Priority filter strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaskPriority.entries.forEach { prio ->
                    FilterChip(
                        selected = selectedPriority == prio,
                        onClick = { selectedPriority = if (selectedPriority == prio) null else prio },
                        label = { Text("${prio.label} prio") },
                    )
                }
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) },
                    )
                }
            }
        }

        item {
            Text(
                text = "Showing ${filtered.size} task${if (filtered.size == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyScheduleCard(
                    title = "No matching tasks",
                    subtitle = "Try clearing filters or add a new task to your planner.",
                    actionLabel = "Add Task",
                    onAction = onAddTask,
                )
            }
        } else {
            val grouped = filtered.groupBy { it.dateKey }
            grouped.forEach { (dateKey, dayList) ->
                item(key = "hdr_$dateKey") {
                    Text(
                        text = DateTimeUtils.formatFullDate(dateKey),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(dayList, key = { it.id }) { task ->
                    RoutineTaskCard(
                        task = task,
                        nowEpochMs = nowEpochMs,
                        onStartOrResume = { onStartTimer(task) },
                        onPause = { onPauseTimer(task) },
                        onStatusChange = { st -> onStatusChange(task, st) },
                        onEdit = { onEditTask(task) },
                        onDelete = { onDeleteTask(task) },
                    )
                }
            }
        }
    }
}
