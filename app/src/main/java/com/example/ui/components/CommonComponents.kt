package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.DateTimeUtils
import com.example.model.InsightTone
import com.example.model.RecurrenceType
import com.example.model.RoutineTask
import com.example.model.SmartInsight
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors
import com.example.ui.theme.Navy900

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun StyledCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        content()
    }
}

@Composable
fun KpiStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    containerTint: Color,
    modifier: Modifier = Modifier,
) {
    StyledCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(containerTint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ActiveTimerBanner(
    task: RoutineTask,
    nowEpochMs: Long,
    onPause: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val elapsed = task.liveElapsedSeconds(nowEpochMs)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_timer_banner"),
        shape = RoundedCornerShape(18.dp),
        color = Navy900,
        contentColor = Color.White,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF34D399))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "FOCUS TIMER ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD5CCFF),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${DateTimeUtils.formatClockTimer(elapsed)} / ${DateTimeUtils.formatDuration(task.estimatedMinutes)} planned",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = MonoFontFamily,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onPause,
                    modifier = Modifier.testTag("active_timer_pause_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Pause,
                        contentDescription = "Pause timer",
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("active_timer_complete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Complete task",
                        tint = Color(0xFF34D399),
                    )
                }
            }
        }
    }
}

@Composable
fun RoutineTaskCard(
    task: RoutineTask,
    nowEpochMs: Long,
    isOverlapping: Boolean = false,
    showRescheduleArrows: Boolean = false,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStatusChange: (TaskStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShiftEarlier: (() -> Unit)? = null,
    onShiftLater: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isRunning = task.timerRunningSinceMs > 0L
    val cat = task.categoryEnum
    val status = task.statusEnum
    val prio = task.priorityEnum
    val semantics = MyDayColors.semantic
    var menuExpanded by remember { mutableStateOf(false) }

    val statusColors = when (status) {
        TaskStatus.COMPLETED -> semantics.success to semantics.successContainer
        TaskStatus.IN_PROGRESS -> semantics.accentPurple to semantics.accentPurpleContainer
        TaskStatus.MISSED -> semantics.danger to semantics.dangerContainer
        TaskStatus.SKIPPED -> semantics.warning to semantics.warningContainer
        TaskStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceContainerHigh
        TaskStatus.PENDING -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
    }

    val effPct = task.timeEfficiencyPercent(nowEpochMs)
    val liveSecs = task.liveElapsedSeconds(nowEpochMs)
    val actualMins = task.effectiveActualMinutes(nowEpochMs)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isOverlapping) 1.5.dp else 1.dp,
                color = if (isOverlapping) semantics.danger.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isRunning) 3.dp else 1.dp,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Left category accent bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(if (task.description.isNotBlank()) 128.dp else 108.dp)
                    .background(if (status == TaskStatus.CANCELLED) Color.Gray else cat.color)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Top Row: Time + Status + Overflow
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "${DateTimeUtils.formatMinutesOfDay(task.plannedStartMin)} – ${DateTimeUtils.formatMinutesOfDay(task.plannedEndMin)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (task.recurrenceEnum != RecurrenceType.NONE) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.Repeat,
                                contentDescription = "Recurring ${task.recurrenceEnum.label}",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (task.reminderMinutesBefore > 0) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = "Reminder set",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColors.second)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.first,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("task_menu_${task.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "Task options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit task") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                    onClick = { menuExpanded = false; onEdit() },
                                )
                                if (status != TaskStatus.COMPLETED) {
                                    DropdownMenuItem(
                                        text = { Text("Mark Completed") },
                                        leadingIcon = { Icon(Icons.Outlined.CheckCircle, null) },
                                        onClick = { menuExpanded = false; onStatusChange(TaskStatus.COMPLETED) },
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Reopen as Pending") },
                                        leadingIcon = { Icon(Icons.Outlined.Restore, null) },
                                        onClick = { menuExpanded = false; onStatusChange(TaskStatus.PENDING) },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Mark Skipped") },
                                    leadingIcon = { Icon(Icons.Outlined.SkipNext, null) },
                                    onClick = { menuExpanded = false; onStatusChange(TaskStatus.SKIPPED) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Mark Missed") },
                                    leadingIcon = { Icon(Icons.Outlined.EventBusy, null) },
                                    onClick = { menuExpanded = false; onStatusChange(TaskStatus.MISSED) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Cancel (exclude from score)") },
                                    leadingIcon = { Icon(Icons.Outlined.Cancel, null) },
                                    onClick = { menuExpanded = false; onStatusChange(TaskStatus.CANCELLED) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = semantics.danger) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = semantics.danger) },
                                    onClick = { menuExpanded = false; onDelete() },
                                )
                            }
                        }
                    }
                }

                // Title & Description
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (status == TaskStatus.CANCELLED || status == TaskStatus.COMPLETED) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp),
                )
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }

                // Overlap alert pill if needed
                if (isOverlapping) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(semantics.dangerContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = semantics.danger,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Overlaps another task",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantics.danger,
                        )
                    }
                }

                // Bottom row: Metadata chips + Timer / Complete / Shift controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        MiniChip(text = cat.label, color = cat.color, bg = cat.color.copy(alpha = 0.12f))
                        MiniChip(
                            text = prio.label,
                            color = when (prio) {
                                TaskPriority.HIGH -> semantics.danger
                                TaskPriority.MEDIUM -> semantics.warning
                                TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            bg = when (prio) {
                                TaskPriority.HIGH -> semantics.dangerContainer
                                TaskPriority.MEDIUM -> semantics.warningContainer
                                TaskPriority.LOW -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        )
                        if (actualMins > 0 || isRunning) {
                            Text(
                                text = if (isRunning) DateTimeUtils.formatClockTimer(liveSecs)
                                else "${DateTimeUtils.formatDuration(actualMins)}${effPct?.let { " · $it%" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = if (isRunning) semantics.accentPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showRescheduleArrows && onShiftEarlier != null && onShiftLater != null) {
                            IconButton(onClick = onShiftEarlier) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = "Move 30 minutes earlier",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = onShiftLater) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowDownward,
                                    contentDescription = "Move 30 minutes later",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (status != TaskStatus.COMPLETED && status != TaskStatus.CANCELLED) {
                            IconButton(
                                onClick = if (isRunning) onPause else onStartOrResume,
                                modifier = Modifier.testTag("task_timer_button_${task.id}"),
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isRunning) "Pause timer" else "Start timer",
                                    tint = semantics.accentPurple,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = { onStatusChange(TaskStatus.COMPLETED) },
                                modifier = Modifier.testTag("task_complete_button_${task.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Complete task",
                                    tint = semantics.success,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiniChip(text: String, color: Color, bg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun InsightCard(
    insight: SmartInsight,
    modifier: Modifier = Modifier,
) {
    val semantics = MyDayColors.semantic
    val (icon, tint, bg) = when (insight.tone) {
        InsightTone.POSITIVE -> Triple(Icons.Outlined.TrendingUp, semantics.success, semantics.successContainer)
        InsightTone.WARNING -> Triple(Icons.Outlined.ErrorOutline, semantics.warning, semantics.warningContainer)
        InsightTone.INFO -> Triple(Icons.Outlined.Lightbulb, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        InsightTone.TIP -> Triple(Icons.Outlined.Lightbulb, semantics.accentPurple, semantics.accentPurpleContainer)
    }

    StyledCard(modifier = modifier) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = insight.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = insight.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = insight.suggestion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun EmptyScheduleCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_schedule_1798299971602)
    } else null

    StyledCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_empty_schedule_1798299971602,
                contentDescription = "Empty schedule illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
