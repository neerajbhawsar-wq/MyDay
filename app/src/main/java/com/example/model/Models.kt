package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatExercise
import com.example.ui.theme.CatFamily
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatLearning
import com.example.ui.theme.CatOffice
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatPersonal
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TaskCategory(val label: String, val color: Color, val icon: ImageVector) {
    OFFICE("Office", CatOffice, Icons.Outlined.BusinessCenter),
    LEARNING("Learning", CatLearning, Icons.Outlined.MenuBook),
    EXERCISE("Exercise", CatExercise, Icons.Outlined.FitnessCenter),
    FAMILY("Family", CatFamily, Icons.Outlined.Groups),
    PERSONAL("Personal", CatPersonal, Icons.Outlined.PersonOutline),
    HEALTH("Health", CatHealth, Icons.Outlined.FavoriteBorder),
    OTHER("Other", CatOther, Icons.Outlined.Category);

    companion object {
        fun fromRaw(raw: String): TaskCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    SKIPPED("Skipped"),
    MISSED("Missed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): TaskStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class RecurrenceType(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly");

    companion object {
        fun fromRaw(raw: String): RecurrenceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class RoutineTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val dateKey: String = DateTimeUtils.todayKey(),
    val plannedStartMin: Int = 540,
    val plannedEndMin: Int = 600,
    val actualStartEpochMs: Long = 0L,
    val actualEndEpochMs: Long = 0L,
    val estimatedMinutes: Int = 60,
    val actualMinutes: Int = 0,
    val elapsedSeconds: Int = 0,
    val timerRunningSinceMs: Long = 0L,
    val category: String = TaskCategory.OFFICE.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val status: String = TaskStatus.PENDING.name,
    val recurrence: String = RecurrenceType.NONE.name,
    val reminderMinutesBefore: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: TaskCategory get() = TaskCategory.fromRaw(category)
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
    val statusEnum: TaskStatus get() = TaskStatus.fromRaw(status)
    val recurrenceEnum: RecurrenceType get() = RecurrenceType.fromRaw(recurrence)
    val plannedDurationMinutes: Int get() = (plannedEndMin - plannedStartMin).coerceAtLeast(1)

    fun liveElapsedSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        val extra = if (timerRunningSinceMs > 0L) {
            ((nowMs - timerRunningSinceMs).coerceAtLeast(0L) / 1000L).toInt()
        } else 0
        return (elapsedSeconds + extra).coerceAtMost(172800)
    }

    fun effectiveActualMinutes(nowMs: Long = System.currentTimeMillis()): Int {
        val fromTimer = if (timerRunningSinceMs > 0L || elapsedSeconds > 0) {
            (liveElapsedSeconds(nowMs) / 60).coerceAtLeast(if (elapsedSeconds >= 30 || timerRunningSinceMs > 0L) 1 else 0)
        } else 0
        return maxOf(actualMinutes, fromTimer)
    }

    /**
     * Separate time efficiency calculation:
     * 100% when finished on or under planned time; scales down smoothly when overrunning.
     */
    fun timeEfficiencyPercent(nowMs: Long = System.currentTimeMillis()): Int? {
        val actual = effectiveActualMinutes(nowMs)
        if (actual <= 0 || statusEnum == TaskStatus.CANCELLED) return null
        val planned = estimatedMinutes.coerceAtLeast(1)
        val ratio = (planned.toDouble() / actual.toDouble()) * 100.0
        return ratio.toInt().coerceIn(10, 100)
    }

    /**
     * Task performance percentage combining completion status and time accuracy.
     */
    fun performancePercent(): Int {
        return when (statusEnum) {
            TaskStatus.COMPLETED -> {
                val eff = timeEfficiencyPercent() ?: 100
                ((70.0) + (eff * 0.30)).toInt().coerceIn(0, 100)
            }
            TaskStatus.IN_PROGRESS -> 45
            TaskStatus.PENDING -> 0
            TaskStatus.SKIPPED, TaskStatus.MISSED -> 0
            TaskStatus.CANCELLED -> 0
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Habit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = TaskCategory.HEALTH.name,
    val targetDaysPerWeek: Int = 5,
    val targetMinutesPerDay: Int = 20,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val completedDateKeys: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: TaskCategory get() = TaskCategory.fromRaw(category)

    fun completedOn(dateKey: String): Boolean = completedDateKeys.contains(dateKey)
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val displayName: String = "",
    val dailyGoalMinutes: Int = 360,
    val workDayStartMin: Int = 420,   // 7:00 AM
    val workDayEndMin: Int = 1260,    // 9:00 PM
    val remindersEnabled: Boolean = true,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val sampleSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val themeModeEnum: ThemeMode get() = ThemeMode.fromRaw(themeMode)
}

object DateTimeUtils {
    private fun keyFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun displayFullFormat() = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
    private fun displayShortFormat() = SimpleDateFormat("MMM d", Locale.getDefault())
    private fun dayNameShortFormat() = SimpleDateFormat("EEE", Locale.getDefault())
    private fun monthYearFormat() = SimpleDateFormat("MMMM yyyy", Locale.getDefault())

    fun todayKey(): String = keyFormat().format(Date())

    fun offsetDateKey(baseKey: String, offsetDays: Int): String {
        val cal = calendarForKey(baseKey)
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return keyFormat().format(cal.time)
    }

    fun calendarForKey(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parsed = try { keyFormat().parse(dateKey) } catch (_: Exception) { null }
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun formatFullDate(dateKey: String): String =
        displayFullFormat().format(calendarForKey(dateKey).time)

    fun formatShortDate(dateKey: String): String =
        displayShortFormat().format(calendarForKey(dateKey).time)

    fun formatDayShort(dateKey: String): String =
        dayNameShortFormat().format(calendarForKey(dateKey).time)

    fun formatMonthYear(dateKey: String): String =
        monthYearFormat().format(calendarForKey(dateKey).time)

    fun dayNumber(dateKey: String): Int =
        calendarForKey(dateKey).get(Calendar.DAY_OF_MONTH)

    fun dayOfWeekIndex(dateKey: String): Int =
        calendarForKey(dateKey).get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat

    fun weekDateKeys(anchorKey: String): List<String> {
        val cal = calendarForKey(anchorKey)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
        cal.add(Calendar.DAY_OF_YEAR, daysFromMonday)
        return List(7) { idx ->
            val key = keyFormat().format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            key
        }
    }

    fun monthGridDateKeys(anchorKey: String): List<String?> {
        val cal = calendarForKey(anchorKey)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDow = cal.get(Calendar.DAY_OF_WEEK)
        val leadingEmpty = if (firstDow == Calendar.SUNDAY) 6 else firstDow - Calendar.MONDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val result = mutableListOf<String?>()
        repeat(leadingEmpty) { result.add(null) }
        repeat(daysInMonth) {
            result.add(keyFormat().format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        while (result.size % 7 != 0) result.add(null)
        return result
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1440)
        val h24 = if (clamped == 1440) 24 else clamped / 60
        val m = clamped % 60
        val amPm = if (h24 < 12 || h24 == 24) "AM" else "PM"
        val h12 = when {
            h24 == 0 || h24 == 24 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatHoursDecimal(minutes: Int): String =
        String.format(Locale.US, "%.1fh", minutes.coerceAtLeast(0) / 60.0)

    fun formatClockTimer(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun greetingForHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..20 -> "Good evening"
            else -> "Good night"
        }
    }
}
