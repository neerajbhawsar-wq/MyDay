package com.example.model

import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

data class DailySummary(
    val dateKey: String,
    val totalPlanned: Int,
    val completed: Int,
    val pending: Int,
    val inProgress: Int,
    val missed: Int,
    val skipped: Int,
    val cancelled: Int,
    val productivityScore: Int,         // Completed planned / total non-cancelled planned
    val timeEfficiencyPercent: Int,     // Separate from completion (planned vs actual)
    val plannedMinutesMerged: Int,      // Union of non-overlapping planned intervals
    val actualMinutesTotal: Int,        // Actual logged minutes
    val overlappingTaskIds: Set<String>,
)

data class CategoryBreakdown(
    val category: TaskCategory,
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val taskCount: Int,
    val completedCount: Int,
) {
    val varianceMinutes: Int get() = actualMinutes - plannedMinutes
}

data class TimeWindowStat(
    val label: String,
    val rangeLabel: String,
    val startMin: Int,
    val endMin: Int,
    val completionRate: Int,
    val completedCount: Int,
    val totalCount: Int,
)

data class SmartInsight(
    val id: String,
    val title: String,
    val message: String,
    val suggestion: String,
    val tone: InsightTone,
)

enum class InsightTone { POSITIVE, WARNING, INFO, TIP }

data class FreeTimeSlot(
    val startMin: Int,
    val endMin: Int,
) {
    val durationMinutes: Int get() = (endMin - startMin).coerceAtLeast(0)
}

data class TrendPoint(
    val label: String,
    val dateKey: String,
    val score: Int,
    val plannedMinutes: Int,
    val actualMinutes: Int,
)

data class AnalyticsSnapshot(
    val todaySummary: DailySummary,
    val weekTrends: List<TrendPoint>,
    val monthTrends: List<TrendPoint>,
    val weeklyScoreAvg: Int,
    val monthlyScoreAvg: Int,
    val weeklyCompleted: Int,
    val weeklyMissed: Int,
    val weeklyPlannedMinutes: Int,
    val weeklyActualMinutes: Int,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val mostProductiveDay: String,
    val mostProductiveTimeWindow: TimeWindowStat?,
    val timeWindowStats: List<TimeWindowStat>,
    val smartInsights: List<SmartInsight>,
    val habitConsistencyPercent: Int,
)

object AnalyticsEngine {

    /**
     * Merges overlapping minute intervals [start, end) so overlapping tasks are NEVER double-counted.
     */
    fun mergedDurationMinutes(intervals: List<Pair<Int, Int>>): Int {
        val valid = intervals
            .mapNotNull { (s, e) ->
                val start = s.coerceIn(0, 1440)
                val end = e.coerceIn(0, 1440)
                if (end > start) start to end else null
            }
            .sortedBy { it.first }
        if (valid.isEmpty()) return 0
        var total = 0
        var curStart = valid[0].first
        var curEnd = valid[0].second
        for (i in 1 until valid.size) {
            val (s, e) = valid[i]
            if (s <= curEnd) {
                curEnd = maxOf(curEnd, e)
            } else {
                total += (curEnd - curStart)
                curStart = s
                curEnd = e
            }
        }
        total += (curEnd - curStart)
        return total
    }

    /**
     * Identifies every task ID whose planned block overlaps another non-cancelled task on the same day.
     */
    fun findOverlappingTaskIds(tasks: List<RoutineTask>): Set<String> {
        val active = tasks
            .filter { it.statusEnum != TaskStatus.CANCELLED }
            .sortedBy { it.plannedStartMin }
        val overlapping = mutableSetOf<String>()
        for (i in active.indices) {
            val a = active[i]
            for (j in i + 1 until active.size) {
                val b = active[j]
                if (b.plannedStartMin < a.plannedEndMin) {
                    overlapping.add(a.id)
                    overlapping.add(b.id)
                } else {
                    break
                }
            }
        }
        return overlapping
    }

    /**
     * Finds free gaps >= minSlotMinutes within [dayStartMin, dayEndMin] on a single date.
     */
    fun findFreeTimeSlots(
        tasks: List<RoutineTask>,
        dayStartMin: Int = 420,
        dayEndMin: Int = 1260,
        minSlotMinutes: Int = 30,
    ): List<FreeTimeSlot> {
        val busy = tasks
            .filter { it.statusEnum != TaskStatus.CANCELLED }
            .map { it.plannedStartMin.coerceIn(dayStartMin, dayEndMin) to it.plannedEndMin.coerceIn(dayStartMin, dayEndMin) }
            .filter { it.second > it.first }
            .sortedBy { it.first }

        val merged = mutableListOf<Pair<Int, Int>>()
        for ((s, e) in busy) {
            if (merged.isEmpty() || s > merged.last().second) {
                merged.add(s to e)
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged.add(last.first to maxOf(last.second, e))
            }
        }

        val free = mutableListOf<FreeTimeSlot>()
        var cursor = dayStartMin
        for ((s, e) in merged) {
            if (s - cursor >= minSlotMinutes) {
                free.add(FreeTimeSlot(cursor, s))
            }
            cursor = maxOf(cursor, e)
        }
        if (dayEndMin - cursor >= minSlotMinutes) {
            free.add(FreeTimeSlot(cursor, dayEndMin))
        }
        return free
    }

    fun summarizeDay(
        dateKey: String,
        allTasks: List<RoutineTask>,
        nowMs: Long = System.currentTimeMillis(),
    ): DailySummary {
        val dayTasks = allTasks.filter { it.dateKey == dateKey }
        val nonCancelled = dayTasks.filter { it.statusEnum != TaskStatus.CANCELLED }
        val completed = nonCancelled.count { it.statusEnum == TaskStatus.COMPLETED }
        val pending = nonCancelled.count { it.statusEnum == TaskStatus.PENDING }
        val inProgress = nonCancelled.count { it.statusEnum == TaskStatus.IN_PROGRESS }
        val missed = nonCancelled.count { it.statusEnum == TaskStatus.MISSED }
        val skipped = nonCancelled.count { it.statusEnum == TaskStatus.SKIPPED }
        val cancelled = dayTasks.count { it.statusEnum == TaskStatus.CANCELLED }

        val productivityScore = if (nonCancelled.isEmpty()) 0 else {
            ((completed.toDouble() / nonCancelled.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        }

        val plannedMinutesMerged = mergedDurationMinutes(
            nonCancelled.map { it.plannedStartMin to it.plannedEndMin }
        )

        val actualIntervals = nonCancelled.mapNotNull { t ->
            val mins = t.effectiveActualMinutes(nowMs)
            if (mins > 0) t.plannedStartMin to (t.plannedStartMin + mins).coerceAtMost(1440) else null
        }
        val actualMinutesTotal = mergedDurationMinutes(actualIntervals).let { merged ->
            val sum = nonCancelled.sumOf { it.effectiveActualMinutes(nowMs) }
            if (findOverlappingTaskIds(nonCancelled).isNotEmpty()) merged else sum
        }

        val trackedTasks = nonCancelled.filter { it.effectiveActualMinutes(nowMs) > 0 }
        val timeEfficiency = if (trackedTasks.isEmpty()) {
            0
        } else {
            val plannedTracked = trackedTasks.sumOf { it.estimatedMinutes.coerceAtLeast(1) }
            val actualTracked = trackedTasks.sumOf { it.effectiveActualMinutes(nowMs).coerceAtLeast(1) }
            ((plannedTracked.toDouble() / actualTracked.toDouble()) * 100.0).roundToInt().coerceIn(10, 100)
        }

        return DailySummary(
            dateKey = dateKey,
            totalPlanned = nonCancelled.size,
            completed = completed,
            pending = pending,
            inProgress = inProgress,
            missed = missed,
            skipped = skipped,
            cancelled = cancelled,
            productivityScore = productivityScore,
            timeEfficiencyPercent = timeEfficiency,
            plannedMinutesMerged = plannedMinutesMerged,
            actualMinutesTotal = actualMinutesTotal,
            overlappingTaskIds = findOverlappingTaskIds(dayTasks),
        )
    }

    fun computeHabitStreak(completedDateKeys: List<String>, todayKey: String = DateTimeUtils.todayKey()): Pair<Int, Int> {
        if (completedDateKeys.isEmpty()) return 0 to 0
        val distinctSorted = completedDateKeys.distinct().sorted()
        val set = distinctSorted.toSet()

        // Current streak: count backwards from today (or yesterday if today not checked yet)
        var current = 0
        var cursor = if (set.contains(todayKey)) todayKey else DateTimeUtils.offsetDateKey(todayKey, -1)
        while (set.contains(cursor)) {
            current++
            cursor = DateTimeUtils.offsetDateKey(cursor, -1)
        }

        // Best streak
        var best = 0
        var running = 0
        var prev: String? = null
        for (key in distinctSorted) {
            if (prev != null && DateTimeUtils.offsetDateKey(prev, 1) == key) {
                running++
            } else {
                running = 1
            }
            if (running > best) best = running
            prev = key
        }
        return current to best
    }

    fun computeAnalytics(
        allTasks: List<RoutineTask>,
        habits: List<Habit>,
        todayKey: String = DateTimeUtils.todayKey(),
        nowMs: Long = System.currentTimeMillis(),
    ): AnalyticsSnapshot {
        val todaySummary = summarizeDay(todayKey, allTasks, nowMs)

        // Past 7 days including today
        val weekKeys = (6 downTo 0).map { DateTimeUtils.offsetDateKey(todayKey, -it) }
        val weekTrends = weekKeys.map { dk ->
            val sum = summarizeDay(dk, allTasks, nowMs)
            TrendPoint(
                label = DateTimeUtils.formatDayShort(dk).take(3),
                dateKey = dk,
                score = sum.productivityScore,
                plannedMinutes = sum.plannedMinutesMerged,
                actualMinutes = sum.actualMinutesTotal,
            )
        }

        // Past 14 days for monthly/bi-weekly trend bars (and aggregate up to 30 days)
        val monthKeys = (29 downTo 0).map { DateTimeUtils.offsetDateKey(todayKey, -it) }
        val monthTrends = monthKeys.map { dk ->
            val sum = summarizeDay(dk, allTasks, nowMs)
            TrendPoint(
                label = DateTimeUtils.dayNumber(dk).toString(),
                dateKey = dk,
                score = sum.productivityScore,
                plannedMinutes = sum.plannedMinutesMerged,
                actualMinutes = sum.actualMinutesTotal,
            )
        }

        val activeWeekDays = weekTrends.filter { it.plannedMinutes > 0 }
        val weeklyScoreAvg = if (activeWeekDays.isEmpty()) 0 else activeWeekDays.map { it.score }.average().roundToInt()
        val activeMonthDays = monthTrends.filter { it.plannedMinutes > 0 }
        val monthlyScoreAvg = if (activeMonthDays.isEmpty()) 0 else activeMonthDays.map { it.score }.average().roundToInt()

        val weekTasks = allTasks.filter { weekKeys.contains(it.dateKey) && it.statusEnum != TaskStatus.CANCELLED }
        val weeklyCompleted = weekTasks.count { it.statusEnum == TaskStatus.COMPLETED }
        val weeklyMissed = weekTasks.count { it.statusEnum == TaskStatus.MISSED }
        val weeklyPlannedMinutes = weekTrends.sumOf { it.plannedMinutes }
        val weeklyActualMinutes = weekTrends.sumOf { it.actualMinutes }

        // Category breakdown across past 7 days + today
        val categoryBreakdowns = TaskCategory.entries.mapNotNull { cat ->
            val catTasks = weekTasks.filter { it.categoryEnum == cat }
            if (catTasks.isEmpty()) null else {
                CategoryBreakdown(
                    category = cat,
                    plannedMinutes = catTasks.sumOf { it.estimatedMinutes },
                    actualMinutes = catTasks.sumOf { it.effectiveActualMinutes(nowMs) },
                    taskCount = catTasks.size,
                    completedCount = catTasks.count { it.statusEnum == TaskStatus.COMPLETED },
                )
            }
        }.sortedByDescending { maxOf(it.plannedMinutes, it.actualMinutes) }

        // Most productive day of week
        val dayBuckets = allTasks
            .filter { it.statusEnum != TaskStatus.CANCELLED }
            .groupBy { DateTimeUtils.formatDayShort(it.dateKey) }
            .mapValues { (_, tasks) ->
                if (tasks.isEmpty()) 0 else ((tasks.count { it.statusEnum == TaskStatus.COMPLETED }.toDouble() / tasks.size) * 100.0).roundToInt()
            }
        val mostProductiveDay = dayBuckets.maxByOrNull { it.value }?.let { "${it.key} (${it.value}%)" } ?: "—"

        // Time window analysis
        val windows = listOf(
            Triple("Early Morning", "5 AM – 8 AM", 300 to 480),
            Triple("Morning Peak", "8 AM – 11 AM", 480 to 660),
            Triple("Midday", "11 AM – 2 PM", 660 to 840),
            Triple("Afternoon", "2 PM – 5 PM", 840 to 1020),
            Triple("Evening", "5 PM – 9 PM", 1020 to 1260),
            Triple("Night", "9 PM – 12 AM", 1260 to 1440),
        )
        val nonCancelledAll = allTasks.filter { it.statusEnum != TaskStatus.CANCELLED }
        val timeWindowStats = windows.map { (label, range, bounds) ->
            val bucket = nonCancelledAll.filter { it.plannedStartMin in bounds.first until bounds.second }
            val comp = bucket.count { it.statusEnum == TaskStatus.COMPLETED }
            val rate = if (bucket.isEmpty()) 0 else ((comp.toDouble() / bucket.size) * 100.0).roundToInt()
            TimeWindowStat(
                label = label,
                rangeLabel = range,
                startMin = bounds.first,
                endMin = bounds.second,
                completionRate = rate,
                completedCount = comp,
                totalCount = bucket.size,
            )
        }
        val mostProductiveTimeWindow = timeWindowStats
            .filter { it.totalCount >= 2 }
            .maxByOrNull { it.completionRate * 100 + it.completedCount }

        // Habit consistency across past 7 days
        val habitConsistency = if (habits.isEmpty()) 0 else {
            val totalTarget = habits.sumOf { it.targetDaysPerWeek.coerceIn(1, 7) }
            val totalDone = habits.sumOf { h -> weekKeys.count { h.completedDateKeys.contains(it) }.coerceAtMost(h.targetDaysPerWeek) }
            if (totalTarget == 0) 0 else ((totalDone.toDouble() / totalTarget.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        }

        val insights = generateInsights(
            todaySummary = todaySummary,
            weeklyCompleted = weeklyCompleted,
            weeklyMissed = weeklyMissed,
            categoryBreakdowns = categoryBreakdowns,
            mostProductiveWindow = mostProductiveTimeWindow,
            habitConsistency = habitConsistency,
        )

        return AnalyticsSnapshot(
            todaySummary = todaySummary,
            weekTrends = weekTrends,
            monthTrends = monthTrends,
            weeklyScoreAvg = weeklyScoreAvg,
            monthlyScoreAvg = monthlyScoreAvg,
            weeklyCompleted = weeklyCompleted,
            weeklyMissed = weeklyMissed,
            weeklyPlannedMinutes = weeklyPlannedMinutes,
            weeklyActualMinutes = weeklyActualMinutes,
            categoryBreakdowns = categoryBreakdowns,
            mostProductiveDay = mostProductiveDay,
            mostProductiveTimeWindow = mostProductiveTimeWindow,
            timeWindowStats = timeWindowStats,
            smartInsights = insights,
            habitConsistencyPercent = habitConsistency,
        )
    }

    private fun generateInsights(
        todaySummary: DailySummary,
        weeklyCompleted: Int,
        weeklyMissed: Int,
        categoryBreakdowns: List<CategoryBreakdown>,
        mostProductiveWindow: TimeWindowStat?,
        habitConsistency: Int,
    ): List<SmartInsight> {
        val list = mutableListOf<SmartInsight>()

        if (todaySummary.totalPlanned > 0) {
            list.add(
                SmartInsight(
                    id = "today_score",
                    title = "Daily Completion Score",
                    message = "You completed ${todaySummary.productivityScore}% of your planned tasks today (${todaySummary.completed}/${todaySummary.totalPlanned}).",
                    suggestion = if (todaySummary.productivityScore >= 75) {
                        "Strong momentum! Protect your morning focus blocks tomorrow."
                    } else {
                        "Consider trimming 1–2 low-priority items tomorrow for sharper completion."
                    },
                    tone = if (todaySummary.productivityScore >= 75) InsightTone.POSITIVE else InsightTone.INFO,
                )
            )
        }

        if (todaySummary.overlappingTaskIds.isNotEmpty()) {
            list.add(
                SmartInsight(
                    id = "overlaps",
                    title = "Schedule Overlap Detected",
                    message = "${todaySummary.overlappingTaskIds.size} tasks overlap on today's timeline. Overlapping hours are merged so totals aren't double-counted.",
                    suggestion = "Open Calendar view to shift conflicting blocks into open slots.",
                    tone = InsightTone.WARNING,
                )
            )
        }

        val worstOverrun = categoryBreakdowns
            .filter { it.varianceMinutes >= 15 }
            .maxByOrNull { it.varianceMinutes }
        if (worstOverrun != null) {
            list.add(
                SmartInsight(
                    id = "cat_overrun",
                    title = "${worstOverrun.category.label} Time Variance",
                    message = "You spent ${DateTimeUtils.formatDuration(worstOverrun.varianceMinutes)} more than planned on ${worstOverrun.category.label.lowercase()} work this week.",
                    suggestion = "Add a 15-minute buffer to future ${worstOverrun.category.label.lowercase()} blocks to improve time efficiency.",
                    tone = InsightTone.WARNING,
                )
            )
        }

        if (mostProductiveWindow != null) {
            list.add(
                SmartInsight(
                    id = "peak_window",
                    title = "Peak Productivity Window",
                    message = "Your most productive window is ${mostProductiveWindow.rangeLabel} (${mostProductiveWindow.completionRate}% completion rate).",
                    suggestion = "Schedule High-priority deep work during ${mostProductiveWindow.label.lowercase()}.",
                    tone = InsightTone.POSITIVE,
                )
            )
        }

        if (weeklyMissed > 0) {
            list.add(
                SmartInsight(
                    id = "weekly_missed",
                    title = "Missed Tasks This Week",
                    message = "You missed $weeklyMissed planned ${if (weeklyMissed == 1) "task" else "tasks"} while completing $weeklyCompleted this week.",
                    suggestion = "Review recurring slots that keep slipping and reschedule or split them into smaller blocks.",
                    tone = InsightTone.TIP,
                )
            )
        }

        if (habitConsistency > 0) {
            list.add(
                SmartInsight(
                    id = "habit_consistency",
                    title = "Habit Consistency",
                    message = "You hit $habitConsistency% of your weekly habit targets.",
                    suggestion = if (habitConsistency >= 80) "Keep anchoring habits to your existing morning routine." else "Pair one habit right after an office start block to boost consistency.",
                    tone = if (habitConsistency >= 80) InsightTone.POSITIVE else InsightTone.INFO,
                )
            )
        }

        return list
    }

    fun categoryColorForName(name: String): Color = TaskCategory.fromRaw(name).color
}
