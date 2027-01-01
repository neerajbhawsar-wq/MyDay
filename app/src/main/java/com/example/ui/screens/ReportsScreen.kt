package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AnalyticsEngine
import com.example.model.AnalyticsSnapshot
import com.example.model.DateTimeUtils
import com.example.model.RoutineTask
import com.example.model.TaskStatus
import com.example.ui.components.SectionHeader
import com.example.ui.components.StyledCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors

@Composable
fun ReportsScreen(
    allTasks: List<RoutineTask>,
    analytics: AnalyticsSnapshot,
) {
    val context = LocalContext.current
    var rangeIdx by remember { mutableIntStateOf(0) } // 0 = Weekly, 1 = Monthly
    val ranges = listOf("Weekly Report", "Monthly Report")
    val daysBack = if (rangeIdx == 0) 6 else 29
    val todayKey = DateTimeUtils.todayKey()
    val allowedKeys = remember(rangeIdx, todayKey) {
        (daysBack downTo 0).map { DateTimeUtils.offsetDateKey(todayKey, -it) }.toSet()
    }
    val reportTasks = remember(allTasks, allowedKeys) {
        allTasks.filter { allowedKeys.contains(it.dateKey) && it.statusEnum != TaskStatus.CANCELLED }
            .sortedByDescending { it.dateKey }
    }
    val completed = reportTasks.count { it.statusEnum == TaskStatus.COMPLETED }
    val missed = reportTasks.count { it.statusEnum == TaskStatus.MISSED }
    val skipped = reportTasks.count { it.statusEnum == TaskStatus.SKIPPED }
    val score = if (reportTasks.isEmpty()) 0 else ((completed.toDouble() / reportTasks.size) * 100).toInt()
    val plannedTotal = remember(reportTasks, allowedKeys) {
        allowedKeys.sumOf { dk ->
            AnalyticsEngine.mergedDurationMinutes(
                reportTasks.filter { it.dateKey == dk }.map { it.plannedStartMin to it.plannedEndMin }
            )
        }
    }
    val actualTotal = reportTasks.sumOf { it.effectiveActualMinutes() }
    val semantics = MyDayColors.semantic

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ranges.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = rangeIdx == idx,
                        onClick = { rangeIdx = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = ranges.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }

        // Executive Summary Card
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = if (rangeIdx == 0) "7-Day Executive Summary" else "30-Day Executive Summary",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Cancelled tasks excluded • Overlaps merged",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = {
                                val summaryText = buildString {
                                    appendLine("MyDay – ${ranges[rangeIdx]}")
                                    appendLine("Productivity Score: $score%")
                                    appendLine("Completed: $completed | Missed: $missed | Skipped: $skipped")
                                    appendLine("Planned (merged): ${DateTimeUtils.formatDuration(plannedTotal)}")
                                    appendLine("Actual Logged: ${DateTimeUtils.formatDuration(actualTotal)}")
                                    appendLine("Habit Consistency: ${analytics.habitConsistencyPercent}%")
                                    appendLine("Best Day: ${analytics.mostProductiveDay}")
                                    analytics.mostProductiveTimeWindow?.let {
                                        appendLine("Peak Window: ${it.rangeLabel} (${it.completionRate}%)")
                                    }
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "MyDay Performance Report")
                                    putExtra(Intent.EXTRA_TEXT, summaryText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Export Report"))
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ReportStat("Score", "$score%", semantics.accentPurple)
                        ReportStat("Done", "$completed", semantics.success)
                        ReportStat("Missed", "$missed", semantics.danger)
                        ReportStat("Skipped", "$skipped", semantics.warning)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Planned Hours", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(DateTimeUtils.formatHoursDecimal(plannedTotal), style = MaterialTheme.typography.titleMedium, fontFamily = MonoFontFamily)
                        }
                        Column {
                            Text("Actual Hours", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(DateTimeUtils.formatHoursDecimal(actualTotal), style = MaterialTheme.typography.titleMedium, fontFamily = MonoFontFamily)
                        }
                        Column {
                            Text("Habit Rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${analytics.habitConsistencyPercent}%", style = MaterialTheme.typography.titleMedium, fontFamily = MonoFontFamily)
                        }
                    }
                }
            }
        }

        // Historical Task Performance Table
        item {
            SectionHeader(
                title = "Task Performance Log",
                subtitle = "${reportTasks.size} non-cancelled task records",
            )
        }

        items(reportTasks.take(30), key = { it.id }) { task ->
            val actual = task.effectiveActualMinutes()
            val eff = task.timeEfficiencyPercent()
            val variance = actual - task.estimatedMinutes
            StyledCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${DateTimeUtils.formatShortDate(task.dateKey)} • ${task.categoryEnum.label} • ${task.statusEnum.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${task.estimatedMinutes}m → ${if (actual > 0) "${actual}m" else "—"}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                actual <= 0 -> "Not tracked"
                                variance > 0 -> "+${variance}m • ${eff ?: 0}% eff"
                                else -> "${variance}m • ${eff ?: 100}% eff"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = when {
                                actual <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                variance > 10 -> semantics.warning
                                else -> semantics.success
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
