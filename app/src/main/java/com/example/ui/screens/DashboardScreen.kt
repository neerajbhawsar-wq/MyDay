package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AnalyticsSnapshot
import com.example.model.DateTimeUtils
import com.example.model.RoutineTask
import com.example.model.TaskStatus
import com.example.ui.components.EmptyScheduleCard
import com.example.ui.components.InsightCard
import com.example.ui.components.KpiStatCard
import com.example.ui.components.ProductivityScoreRing
import com.example.ui.components.RoutineTaskCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StyledCard
import com.example.ui.components.WeeklyTrendChart
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyDayColors
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950

@Composable
fun DashboardScreen(
    displayName: String,
    tasks: List<RoutineTask>,
    analytics: AnalyticsSnapshot,
    nowEpochMs: Long,
    onAddTask: () -> Unit,
    onEditTask: (RoutineTask) -> Unit,
    onDeleteTask: (RoutineTask) -> Unit,
    onStartTimer: (RoutineTask) -> Unit,
    onPauseTimer: (RoutineTask) -> Unit,
    onStatusChange: (RoutineTask, TaskStatus) -> Unit,
    onOpenRoutine: () -> Unit,
    onOpenAnalytics: () -> Unit,
) {
    val todayKey = DateTimeUtils.todayKey()
    val today = analytics.todaySummary
    val semantics = MyDayColors.semantic
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "there" }
    val upcomingTasks = tasks
        .filter { it.dateKey == todayKey && (it.statusEnum == TaskStatus.PENDING || it.statusEnum == TaskStatus.IN_PROGRESS) }
        .sortedBy { it.plannedStartMin }
        .take(4)

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_planner_hero_1798300013605)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Greeting & Date Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = DateTimeUtils.formatFullDate(todayKey).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${DateTimeUtils.greetingForHour()}, $firstName",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Hero Productivity Score Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Navy950),
            ) {
                AsyncImage(
                    model = R.drawable.img_planner_hero_1798300013605,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Navy950.copy(alpha = 0.90f),
                                    Navy900.copy(alpha = 0.78f),
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Daily Productivity",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "${today.completed} of ${today.totalPlanned} planned tasks completed today",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroPill(
                                icon = Icons.Outlined.Schedule,
                                text = "${DateTimeUtils.formatHoursDecimal(today.actualMinutesTotal)} / ${DateTimeUtils.formatHoursDecimal(today.plannedMinutesMerged)}",
                            )
                            HeroPill(
                                icon = Icons.Outlined.Speed,
                                text = if (today.timeEfficiencyPercent > 0) "${today.timeEfficiencyPercent}% eff" else "Track time",
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    ProductivityScoreRing(
                        scorePercent = today.productivityScore,
                        size = 104.dp,
                        strokeWidth = 10.dp,
                        subLabel = "TODAY",
                    )
                }
            }
        }

        // 2x2 KPI Summary Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiStatCard(
                        title = "Total Planned",
                        value = "${today.totalPlanned}",
                        subtitle = "${DateTimeUtils.formatDuration(today.plannedMinutesMerged)} focus",
                        icon = Icons.Outlined.EventAvailable,
                        tint = MaterialTheme.colorScheme.primary,
                        containerTint = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        title = "Completed",
                        value = "${today.completed}",
                        subtitle = "${today.productivityScore}% done",
                        icon = Icons.Outlined.CheckCircle,
                        tint = semantics.success,
                        containerTint = semantics.successContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiStatCard(
                        title = "Pending",
                        value = "${today.pending + today.inProgress}",
                        subtitle = if (today.inProgress > 0) "${today.inProgress} in progress" else "Ready to start",
                        icon = Icons.Outlined.HourglassTop,
                        tint = semantics.accentPurple,
                        containerTint = semantics.accentPurpleContainer,
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        title = "Missed",
                        value = "${today.missed}",
                        subtitle = if (today.skipped > 0) "+${today.skipped} skipped" else "Zero slippage goal",
                        icon = Icons.Outlined.EventBusy,
                        tint = semantics.danger,
                        containerTint = semantics.dangerContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Weekly Performance Graph
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = "Performance Trend",
                        subtitle = "Weekly avg ${analytics.weeklyScoreAvg}% • Tap any day to inspect",
                        actionLabel = "Analytics",
                        onActionClick = onOpenAnalytics,
                    )
                    WeeklyTrendChart(points = analytics.weekTrends)
                }
            }
        }

        // Weekly Summary Strip
        item {
            StyledCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SummaryMetric("Weekly Score", "${analytics.weeklyScoreAvg}%")
                    SummaryMetric("Completed", "${analytics.weeklyCompleted}")
                    SummaryMetric("Missed", "${analytics.weeklyMissed}")
                    SummaryMetric("Actual Hrs", DateTimeUtils.formatHoursDecimal(analytics.weeklyActualMinutes))
                }
            }
        }

        // Upcoming Tasks
        item {
            SectionHeader(
                title = "Upcoming Today",
                subtitle = if (upcomingTasks.isEmpty()) "All clear for today" else "Start a timer or mark completed",
                actionLabel = "Full Routine",
                onActionClick = onOpenRoutine,
            )
        }

        if (upcomingTasks.isEmpty()) {
            item {
                EmptyScheduleCard(
                    title = "No pending tasks left today",
                    subtitle = "Add a new routine block or enjoy your free time.",
                    actionLabel = "Add Task",
                    onAction = onAddTask,
                )
            }
        } else {
            items(upcomingTasks, key = { it.id }) { task ->
                RoutineTaskCard(
                    task = task,
                    nowEpochMs = nowEpochMs,
                    isOverlapping = today.overlappingTaskIds.contains(task.id),
                    onStartOrResume = { onStartTimer(task) },
                    onPause = { onPauseTimer(task) },
                    onStatusChange = { st -> onStatusChange(task, st) },
                    onEdit = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) },
                )
            }
        }

        // Smart Insights Preview
        if (analytics.smartInsights.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Smart Insights",
                    subtitle = "Calculated from your planned vs. actual history",
                )
            }
            items(analytics.smartInsights.take(2), key = { it.id }) { insight ->
                InsightCard(insight = insight)
            }
        }
    }
}

@Composable
private fun HeroPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = Modifier.border(
            1.dp,
            Color.White.copy(alpha = 0.18f),
            RoundedCornerShape(10.dp),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFFD5CCFF), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
