package com.example.ui.components

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DateTimeUtils
import com.example.model.RecurrenceType
import com.example.model.RoutineTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    initialTask: RoutineTask?,
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onSave: (RoutineTask, Int) -> Unit,
    onDelete: ((RoutineTask) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEdit = initialTask != null && initialTask.id.isNotBlank()

    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialTask?.description.orEmpty()) }
    var dateKey by remember { mutableStateOf(initialTask?.dateKey ?: defaultDateKey) }
    var startMin by remember { mutableIntStateOf(initialTask?.plannedStartMin ?: 540) }
    var endMin by remember { mutableIntStateOf(initialTask?.plannedEndMin ?: 600) }
    var actualMinText by remember { mutableStateOf((initialTask?.actualMinutes ?: 0).takeIf { it > 0 }?.toString().orEmpty()) }
    var category by remember { mutableStateOf(initialTask?.categoryEnum ?: TaskCategory.OFFICE) }
    var priority by remember { mutableStateOf(initialTask?.priorityEnum ?: TaskPriority.MEDIUM) }
    var status by remember { mutableStateOf(initialTask?.statusEnum ?: TaskStatus.PENDING) }
    var recurrence by remember { mutableStateOf(initialTask?.recurrenceEnum ?: RecurrenceType.NONE) }
    var reminderOffset by remember { mutableIntStateOf(initialTask?.reminderMinutesBefore ?: 10) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isEdit) "Edit Routine Task" else "New Routine Task",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isEdit && onDelete != null && initialTask != null) {
                    IconButton(onClick = { onDelete(initialTask); onDismiss() }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete task",
                            tint = MyDayColors.semantic.danger,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120); errorMsg = null },
                label = { Text("Task title *") },
                placeholder = { Text("e.g., Deep Work Sprint") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input"),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(500) },
                label = { Text("Description / Notes") },
                placeholder = { Text("Optional goal or checklist details") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            // Date selector row
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Date", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { dateKey = DateTimeUtils.offsetDateKey(dateKey, -1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous day")
                    }
                    Text(
                        text = DateTimeUtils.formatFullDate(dateKey),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { dateKey = DateTimeUtils.offsetDateKey(dateKey, 1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }
            }

            // Start & End Time Pickers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimeSlotButton(
                    label = "Start Time",
                    minutes = startMin,
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, m ->
                                val picked = (h * 60 + m).coerceIn(0, 1425)
                                startMin = picked
                                if (endMin <= startMin) endMin = (startMin + 45).coerceAtMost(1440)
                            },
                            startMin / 60,
                            startMin % 60,
                            false,
                        ).show()
                    },
                    modifier = Modifier.weight(1f),
                )
                TimeSlotButton(
                    label = "End Time",
                    minutes = endMin,
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, m ->
                                val picked = (h * 60 + m).coerceIn(15, 1440)
                                endMin = if (picked > startMin) picked else (startMin + 30).coerceAtMost(1440)
                            },
                            (endMin / 60).coerceAtMost(23),
                            endMin % 60,
                            false,
                        ).show()
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "Planned duration: ${DateTimeUtils.formatDuration((endMin - startMin).coerceAtLeast(1))}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = MonoFontFamily,
                color = MaterialTheme.colorScheme.secondary,
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = if (category == cat) cat.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }
            }

            // Priority chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Priority", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { prio ->
                        FilterChip(
                            selected = priority == prio,
                            onClick = { priority = prio },
                            label = { Text(prio.label) },
                        )
                    }
                }
            }

            // Recurrence chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Repeat", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecurrenceType.entries.forEach { rec ->
                        FilterChip(
                            selected = recurrence == rec,
                            onClick = { recurrence = rec },
                            label = { Text(rec.label) },
                        )
                    }
                }
            }

            // Reminder chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Reminder", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0 to "Off", 5 to "5m before", 10 to "10m before", 15 to "15m before", 30 to "30m before").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = reminderOffset == mins,
                            onClick = { reminderOffset = mins },
                            label = { Text(lbl) },
                        )
                    }
                }
            }

            if (isEdit) {
                // Status selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Status", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TaskStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = actualMinText,
                    onValueChange = { raw -> actualMinText = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("Logged actual minutes (optional)") },
                    placeholder = { Text("e.g., 55") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmed = title.trim()
                        if (trimmed.isEmpty()) {
                            errorMsg = "Please enter a task title."
                            return@Button
                        }
                        if (endMin <= startMin) {
                            errorMsg = "End time must be after start time."
                            return@Button
                        }
                        val parsedActual = actualMinText.toIntOrNull()?.coerceIn(0, 2880) ?: (initialTask?.actualMinutes ?: 0)
                        val task = (initialTask ?: RoutineTask()).copy(
                            title = trimmed,
                            description = description.trim(),
                            dateKey = dateKey,
                            plannedStartMin = startMin,
                            plannedEndMin = endMin,
                            estimatedMinutes = (endMin - startMin).coerceIn(1, 1440),
                            actualMinutes = parsedActual,
                            category = category.name,
                            priority = priority.name,
                            status = status.name,
                            recurrence = recurrence.name,
                            reminderMinutesBefore = reminderOffset,
                        )
                        val copyCount = when {
                            isEdit -> 0
                            recurrence == RecurrenceType.DAILY -> 4
                            recurrence == RecurrenceType.WEEKLY -> 2
                            else -> 0
                        }
                        onSave(task, copyCount)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_task_button"),
                ) {
                    Text(if (isEdit) "Save Changes" else "Add Task", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TimeSlotButton(
    label: String,
    minutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = DateTimeUtils.formatMinutesOfDay(minutes),
                style = MaterialTheme.typography.titleSmall,
                fontFamily = MonoFontFamily,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
