package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.Habit
import com.example.model.TaskCategory
import com.example.ui.theme.MyDayColors
import kotlin.math.roundToInt

@Composable
fun HabitEditorDialog(
    initialHabit: Habit?,
    onDismiss: () -> Unit,
    onSave: (Habit) -> Unit,
    onDelete: ((Habit) -> Unit)? = null,
) {
    val isEdit = initialHabit != null && initialHabit.id.isNotBlank()
    var title by remember { mutableStateOf(initialHabit?.title.orEmpty()) }
    var category by remember { mutableStateOf(initialHabit?.categoryEnum ?: TaskCategory.HEALTH) }
    var targetDays by remember { mutableFloatStateOf((initialHabit?.targetDaysPerWeek ?: 5).toFloat()) }
    var targetMinutes by remember { mutableFloatStateOf((initialHabit?.targetMinutesPerDay ?: 20).toFloat()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Habit" else "New Habit / Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100); error = null },
                    label = { Text("Habit title *") },
                    placeholder = { Text("e.g., Morning Reading") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                                Icon(cat.icon, null, tint = cat.color, modifier = Modifier.size(16.dp))
                            },
                        )
                    }
                }
                Column {
                    Text(
                        text = "Weekly target: ${targetDays.roundToInt()} days / week",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = targetDays,
                        onValueChange = { targetDays = it },
                        valueRange = 1f..7f,
                        steps = 5,
                    )
                }
                Column {
                    Text(
                        text = "Session target: ${targetMinutes.roundToInt()} min / day",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = targetMinutes,
                        onValueChange = { targetMinutes = it },
                        valueRange = 5f..120f,
                        steps = 22,
                    )
                }
                if (error != null) {
                    Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (isEdit && onDelete != null && initialHabit != null) {
                    TextButton(onClick = { onDelete(initialHabit); onDismiss() }) {
                        Text("Delete habit", color = MyDayColors.semantic.danger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isEmpty()) {
                        error = "Please enter a habit name."
                        return@Button
                    }
                    onSave(
                        (initialHabit ?: Habit()).copy(
                            title = clean,
                            category = category.name,
                            targetDaysPerWeek = targetDays.roundToInt().coerceIn(1, 7),
                            targetMinutesPerDay = targetMinutes.roundToInt().coerceIn(1, 240),
                        )
                    )
                    onDismiss()
                }
            ) {
                Text(if (isEdit) "Save" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
