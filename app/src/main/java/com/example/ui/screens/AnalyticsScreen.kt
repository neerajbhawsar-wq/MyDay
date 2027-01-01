package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.AnalyticsSnapshot
import com.example.model.DateTimeUtils
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.InsightCard
import com.example.ui.components.KpiStatCard
import com.example.ui.components.MonthlyBarsChart
import com.example.ui.components.PlannedVsActualChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StyledCard
import com.example.ui.components.TimeWindowBarChart
import com.example.ui.components.WeeklyTrendChart
import com.example.ui.theme.MyDayColors

@Composable
fun AnalyticsScreen(
    analytics: AnalyticsSnapshot,
) {
    val semantics = MyDayColors.semantic

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiStatCard(
                        title = "Weekly Avg",
                        value = "${analytics.weeklyScoreAvg}%",
                        subtitle = "${analytics.weeklyCompleted} done / ${analytics.weeklyMissed} missed",
                        icon = Icons.Outlined.TrendingUp,
                        tint = semantics.accentPurple,
                        containerTint = semantics.accentPurpleContainer,
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        title = "Monthly Avg",
                        value = "${analytics.monthlyScoreAvg}%",
                        subtitle = "Last 30 days",
                        icon = Icons.Outlined.CalendarMonth,
                        tint = MaterialTheme.colorScheme.primary,
                        containerTint = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiStatCard(
                        title = "Best Day",
                        value = analytics.mostProductiveDay.substringBefore(" "),
                        subtitle = analytics.mostProductiveDay.substringAfter(" ", "—"),
                        icon = Icons.Outlined.CheckCircle,
                        tint = semantics.success,
                        containerTint = semantics.successContainer,
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        title = "Peak Window",
                        value = analytics.mostProductiveTimeWindow?.let { "${it.completionRate}%" } ?: "—",
                        subtitle = analytics.mostProductiveTimeWindow?.rangeLabel ?: "Log more tasks",
                        icon = Icons.Outlined.Bolt,
                        tint = semantics.warning,
                        containerTint = semantics.warningContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Weekly trend
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = "Weekly Performance Trend",
                        subtitle = "Completed planned ÷ total planned (cancelled excluded)",
                    )
                    WeeklyTrendChart(points = analytics.weekTrends)
                }
            }
        }

        // Planned vs Actual Category Bars
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionHeader(
                        title = "Planned vs. Actual Time",
                        subtitle = "${DateTimeUtils.formatHoursDecimal(analytics.weeklyPlannedMinutes)} planned vs ${DateTimeUtils.formatHoursDecimal(analytics.weeklyActualMinutes)} actual this week",
                    )
                    if (analytics.categoryBreakdowns.isEmpty()) {
                        Text(
                            text = "Track tasks this week to compare planned vs. actual hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        PlannedVsActualChart(items = analytics.categoryBreakdowns)
                    }
                }
            }
        }

        // Category Distribution Donut
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionHeader(
                        title = "Category Distribution",
                        subtitle = "Time allocation across focus areas",
                    )
                    CategoryDonutChart(items = analytics.categoryBreakdowns)
                }
            }
        }

        // 30-day Monthly Bars
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = "30-Day Consistency",
                        subtitle = "Daily productivity score bars over the past month",
                    )
                    MonthlyBarsChart(points = analytics.monthTrends)
                }
            }
        }

        // Most Productive Time of Day
        item {
            StyledCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionHeader(
                        title = "Productive Time Windows",
                        subtitle = "Completion rate grouped by start hour",
                    )
                    TimeWindowBarChart(windows = analytics.timeWindowStats)
                }
            }
        }

        // Full Smart Insights List
        if (analytics.smartInsights.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Smart Insights",
                    subtitle = "Practical recommendations based on your history",
                )
            }
            items(analytics.smartInsights, key = { it.id }) { insight ->
                InsightCard(insight = insight)
            }
        }
    }
}
