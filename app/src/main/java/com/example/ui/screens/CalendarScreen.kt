package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AnalyticsEngine
import com.example.model.DateTimeUtils
import com.example.model.FreeTimeSlot
import com.example.model.RoutineTask
import com.example.model.TaskStatus
import com.example.model.UserPreferences
import com.example.ui.components.EmptyScheduleCard
import com.example.ui.components.RoutineTaskCard
import com.example.ui.components.StyledCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors

private sealed interface TimelineItem {
    val sortMin: Int
    data class TaskBlock(val task: RoutineTask, val isOverlapping: Boolean) : TimelineItem {
        override val sortMin: Int get() = task.plannedStartMin
    }
    data class FreeGap(val slot: FreeTimeSlot) : TimelineItem {
        override val sortMin: Int get() = slot.startMin
    }
}

@Composable
fun CalendarScreen(
    selectedDateKey: String,
    allTasks: List<RoutineTask>,
    preferences: UserPreferences,
    nowEpochMs: Long,
    onSelectDate: (String) -> Unit,
    onAddTaskAt: (String, Int, Int) -> Unit,
    onEditTask: (RoutineTask) -> Unit,
    onDeleteTask: (RoutineTask) -> Unit,
    onStartTimer: (RoutineTask) -> Unit,
    onPauseTimer: (RoutineTask) -> Unit,
    onStatusChange: (RoutineTask, TaskStatus) -> Unit,
    onShiftTask: (RoutineTask, Int) -> Unit,
) {
    var modeIndex by remember { mutableIntStateOf(0) } // 0=Day, 1=Week, 2=Month
    val modes = listOf("Day", "Week", "Month")
    val dayTasks = remember(allTasks, selectedDateKey) {
        allTasks.filter { it.dateKey == selectedDateKey }.sortedBy { it.plannedStartMin }
    }
    val overlaps = remember(dayTasks) { AnalyticsEngine.findOverlappingTaskIds(dayTasks) }
    val freeSlots = remember(dayTasks, preferences) {
        AnalyticsEngine.findFreeTimeSlots(
            tasks = dayTasks,
            dayStartMin = preferences.workDayStartMin,
            dayEndMin = preferences.workDayEndMin,
            minSlotMinutes = 30,
        )
    }

    val timelineItems = remember(dayTasks, overlaps, freeSlots) {
        val list = mutableListOf<TimelineItem>()
        dayTasks.forEach { list.add(TimelineItem.TaskBlock(it, overlaps.contains(it.id))) }
        freeSlots.forEach { list.add(TimelineItem.FreeGap(it)) }
        list.sortedWith(compareBy<TimelineItem>({ it.sortMin }, { if (it is TimelineItem.TaskBlock) 0 else 1 }))
    }

    val weekKeys = remember(selectedDateKey) { DateTimeUtils.weekDateKeys(selectedDateKey) }
    val monthGrid = remember(selectedDateKey) { DateTimeUtils.monthGridDateKeys(selectedDateKey) }
    val todayKey = DateTimeUtils.todayKey()
    val semantics = MyDayColors.semantic

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = modeIndex == idx,
                        onClick = { modeIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }

        // Date / Month Navigation Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        val delta = when (modeIndex) {
                            0 -> -1
                            1 -> -7
                            else -> -30
                        }
                        onSelectDate(DateTimeUtils.offsetDateKey(selectedDateKey, delta))
                    }
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous period")
                }
                Text(
                    text = if (modeIndex == 2) DateTimeUtils.formatMonthYear(selectedDateKey)
                    else DateTimeUtils.formatFullDate(selectedDateKey),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = {
                        val delta = when (modeIndex) {
                            0 -> 1
                            1 -> 7
                            else -> 30
                        }
                        onSelectDate(DateTimeUtils.offsetDateKey(selectedDateKey, delta))
                    }
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next period")
                }
            }
        }

        if (modeIndex == 1) {
            // Week Strip Card
            item {
                StyledCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        weekKeys.forEach { dk ->
                            val isSelected = dk == selectedDateKey
                            val isNow = dk == todayKey
                            val sum = AnalyticsEngine.summarizeDay(dk, allTasks, nowEpochMs)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isNow -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDate(dk) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = DateTimeUtils.formatDayShort(dk).take(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = DateTimeUtils.dayNumber(dk).toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = MonoFontFamily,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                sum.totalPlanned == 0 -> Color.Transparent
                                                isSelected -> Color.White
                                                sum.productivityScore >= 75 -> semantics.success
                                                sum.missed > 0 -> semantics.danger
                                                else -> MaterialTheme.colorScheme.secondary
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (modeIndex == 2) {
            // Month Grid Card
            item {
                StyledCard {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        monthGrid.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                week.forEach { dk ->
                                    if (dk == null) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val isSelected = dk == selectedDateKey
                                        val isNow = dk == todayKey
                                        val count = allTasks.count { it.dateKey == dk && it.statusEnum != TaskStatus.CANCELLED }
                                        val sum = if (count > 0) AnalyticsEngine.summarizeDay(dk, allTasks, nowEpochMs) else null
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    when {
                                                        isSelected -> MaterialTheme.colorScheme.primary
                                                        isNow -> MaterialTheme.colorScheme.secondaryContainer
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable { onSelectDate(dk) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = DateTimeUtils.dayNumber(dk).toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontFamily = MonoFontFamily,
                                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                )
                                                if (sum != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when {
                                                                    isSelected -> Color.White
                                                                    sum.productivityScore >= 75 -> semantics.success
                                                                    sum.missed > 0 -> semantics.danger
                                                                    else -> MaterialTheme.colorScheme.secondary
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Day Timeline Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (modeIndex == 0) "Daily Timeline & Free Slots" else "Schedule on ${DateTimeUtils.formatShortDate(selectedDateKey)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (overlaps.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = semantics.danger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${overlaps.size} overlap",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantics.danger,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        if (dayTasks.isEmpty() && modeIndex != 0) {
            item {
                EmptyScheduleCard(
                    title = "Open day",
                    subtitle = "No tasks scheduled on ${DateTimeUtils.formatShortDate(selectedDateKey)}.",
                    actionLabel = "Schedule Task",
                    onAction = { onAddTaskAt(selectedDateKey, 540, 600) },
                )
            }
        } else {
            items(timelineItems) { entry ->
                when (entry) {
                    is TimelineItem.TaskBlock -> {
                        RoutineTaskCard(
                            task = entry.task,
                            nowEpochMs = nowEpochMs,
                            isOverlapping = entry.isOverlapping,
                            showRescheduleArrows = true,
                            onStartOrResume = { onStartTimer(entry.task) },
                            onPause = { onPauseTimer(entry.task) },
                            onStatusChange = { st -> onStatusChange(entry.task, st) },
                            onEdit = { onEditTask(entry.task) },
                            onDelete = { onDeleteTask(entry.task) },
                            onShiftEarlier = { onShiftTask(entry.task, -30) },
                            onShiftLater = { onShiftTask(entry.task, 30) },
                        )
                    }
                    is TimelineItem.FreeGap -> {
                        if (modeIndex == 0) {
                            FreeSlotCard(
                                slot = entry.slot,
                                onTapSchedule = {
                                    onAddTaskAt(
                                        selectedDateKey,
                                        entry.slot.startMin,
                                        minOf(entry.slot.startMin + 60, entry.slot.endMin),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FreeSlotCard(
    slot: FreeTimeSlot,
    onTapSchedule: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f))
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .clickable(onClick = onTapSchedule)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = "Free slot • ${DateTimeUtils.formatDuration(slot.durationMinutes)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = "${DateTimeUtils.formatMinutesOfDay(slot.startMin)} – ${DateTimeUtils.formatMinutesOfDay(slot.endMin)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Fill slot", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
