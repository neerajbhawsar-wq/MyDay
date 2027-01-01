package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MyDayRepository
import com.example.model.AnalyticsEngine
import com.example.model.AnalyticsSnapshot
import com.example.model.DateTimeUtils
import com.example.model.Habit
import com.example.model.RecurrenceType
import com.example.model.RoutineTask
import com.example.model.TaskStatus
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.model.UserPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MyDayViewModel(
    private val repository: MyDayRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(DateTimeUtils.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _nowEpochMs = MutableStateFlow(System.currentTimeMillis())
    val nowEpochMs: StateFlow<Long> = _nowEpochMs.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val tasksState: StateFlow<UiState<List<RoutineTask>>> = repository.observeTasks(currentUserId)
        .map<List<RoutineTask>, UiState<List<RoutineTask>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val rootError = fsError ?: error
            Log.w(TAG, "Error observing tasks", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to load routine tasks."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val habitsState: StateFlow<UiState<List<Habit>>> = repository.observeHabits(currentUserId)
        .map<List<Habit>, UiState<List<Habit>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val rootError = fsError ?: error
            Log.w(TAG, "Error observing habits", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to load habits."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val preferencesState: StateFlow<UserPreferences> = repository.observePreferences(currentUserId)
        .map { it ?: UserPreferences(userId = currentUserId) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UserPreferences(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences(userId = currentUserId),
        )

    val analyticsState: StateFlow<AnalyticsSnapshot> = combine(
        tasksState,
        habitsState,
        nowEpochMs,
    ) { tState, hState, now ->
        val tasks = (tState as? UiState.Success)?.data.orEmpty()
        val habits = (hState as? UiState.Success)?.data.orEmpty()
        AnalyticsEngine.computeAnalytics(
            allTasks = tasks,
            habits = habits,
            todayKey = DateTimeUtils.todayKey(),
            nowMs = now,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AnalyticsEngine.computeAnalytics(emptyList(), emptyList()),
    )

    val activeTimerTask: StateFlow<RoutineTask?> = tasksState
        .map { state ->
            (state as? UiState.Success)?.data?.firstOrNull { it.timerRunningSinceMs > 0L }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null,
        )

    init {
        // Seed realistic initial demonstration data once per new user account
        viewModelScope.launch {
            repository.seedInitialSampleDataIfNeeded(force = false)
                .onFailure { Log.w(TAG, "Sample seed skipped/failed: ${it.message}") }
        }
        // Lightweight 1-second ticker that only updates when a task timer is actively running
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
                if (tasks.any { it.timerRunningSinceMs > 0L }) {
                    _nowEpochMs.value = System.currentTimeMillis()
                }
            }
        }
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun stepDate(days: Int) {
        _selectedDateKey.value = DateTimeUtils.offsetDateKey(_selectedDateKey.value, days)
    }

    fun saveTask(task: RoutineTask, createRecurringCopyCount: Int = 0) {
        viewModelScope.launch {
            val isNew = task.id.isBlank()
            val result = repository.saveTask(task)
            result.onSuccess {
                // If user creates a new recurring task, also materialize the next few occurrences
                if (isNew && createRecurringCopyCount > 0 && task.recurrenceEnum != RecurrenceType.NONE) {
                    val stepDays = if (task.recurrenceEnum == RecurrenceType.DAILY) 1 else 7
                    for (i in 1..createRecurringCopyCount) {
                        val nextDate = DateTimeUtils.offsetDateKey(task.dateKey, i * stepDays)
                        repository.saveTask(
                            task.copy(
                                id = "",
                                dateKey = nextDate,
                                status = TaskStatus.PENDING.name,
                                actualMinutes = 0,
                                elapsedSeconds = 0,
                                actualStartEpochMs = 0L,
                                actualEndEpochMs = 0L,
                                timerRunningSinceMs = 0L,
                            )
                        )
                    }
                }
                _events.tryEmit(if (isNew) "Task added to schedule" else "Task updated")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to save task")
            }
        }
    }

    fun deleteTask(task: RoutineTask) {
        viewModelScope.launch {
            repository.deleteTask(task.id)
                .onSuccess { _events.tryEmit("Deleted \"${task.title}\"") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to delete task") }
        }
    }

    fun updateTaskStatus(task: RoutineTask, newStatus: TaskStatus) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val totalSecs = task.liveElapsedSeconds(now)
            val loggedMins = if (newStatus == TaskStatus.COMPLETED) {
                val fromTimer = (totalSecs / 60).coerceAtLeast(if (totalSecs >= 20) 1 else 0)
                if (fromTimer > 0) fromTimer else maxOf(task.actualMinutes, task.estimatedMinutes)
            } else {
                task.actualMinutes
            }

            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "timerRunningSinceMs" to 0L,
                "elapsedSeconds" to totalSecs.coerceIn(0, 172800),
                "actualMinutes" to loggedMins.coerceIn(0, 2880),
            )
            if (newStatus == TaskStatus.COMPLETED) {
                updates["actualEndEpochMs"] = now
                if (task.actualStartEpochMs == 0L) {
                    updates["actualStartEpochMs"] = (now - loggedMins * 60_000L).coerceAtLeast(0L)
                }
            }
            if (newStatus == TaskStatus.PENDING) {
                updates["actualEndEpochMs"] = 0L
            }

            repository.updateTaskFields(task.id, updates)
                .onSuccess { _events.tryEmit("Marked as ${newStatus.label}") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to update status") }
        }
    }

    fun startOrResumeTimer(task: RoutineTask) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            // Automatically pause any other currently running timer so time isn't double-counted
            val all = (tasksState.value as? UiState.Success)?.data.orEmpty()
            all.filter { it.id != task.id && it.timerRunningSinceMs > 0L }.forEach { other ->
                val secs = other.liveElapsedSeconds(now)
                repository.updateTaskFields(
                    other.id,
                    mapOf(
                        "elapsedSeconds" to secs.coerceIn(0, 172800),
                        "actualMinutes" to (secs / 60).coerceIn(0, 2880),
                        "timerRunningSinceMs" to 0L,
                    )
                )
            }

            val updates = mutableMapOf<String, Any>(
                "timerRunningSinceMs" to now,
                "status" to TaskStatus.IN_PROGRESS.name,
            )
            if (task.actualStartEpochMs == 0L) {
                updates["actualStartEpochMs"] = now
            }
            _nowEpochMs.value = now
            repository.updateTaskFields(task.id, updates)
                .onSuccess { _events.tryEmit("Timer started for \"${task.title}\"") }
                .onFailure { _events.tryEmit(it.message ?: "Unable to start timer") }
        }
    }

    fun pauseTimer(task: RoutineTask) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val secs = task.liveElapsedSeconds(now)
            val mins = (secs / 60).coerceAtLeast(if (secs >= 30) 1 else task.actualMinutes)
            repository.updateTaskFields(
                task.id,
                mapOf(
                    "elapsedSeconds" to secs.coerceIn(0, 172800),
                    "actualMinutes" to mins.coerceIn(0, 2880),
                    "timerRunningSinceMs" to 0L,
                )
            ).onSuccess {
                _events.tryEmit("Timer paused at ${DateTimeUtils.formatClockTimer(secs)}")
            }.onFailure {
                _events.tryEmit(it.message ?: "Unable to pause timer")
            }
        }
    }

    fun completeWithTimer(task: RoutineTask) {
        updateTaskStatus(task, TaskStatus.COMPLETED)
    }

    fun rescheduleTask(task: RoutineTask, newDateKey: String, newStartMin: Int) {
        viewModelScope.launch {
            val duration = task.plannedDurationMinutes
            val clampedStart = newStartMin.coerceIn(0, 1440 - duration.coerceAtLeast(15))
            val clampedEnd = (clampedStart + duration).coerceIn(clampedStart + 1, 1440)
            repository.updateTaskFields(
                task.id,
                mapOf(
                    "dateKey" to newDateKey,
                    "plannedStartMin" to clampedStart,
                    "plannedEndMin" to clampedEnd,
                )
            ).onSuccess {
                _events.tryEmit("Rescheduled to ${DateTimeUtils.formatMinutesOfDay(clampedStart)}")
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to reschedule task")
            }
        }
    }

    fun shiftTaskTime(task: RoutineTask, deltaMinutes: Int) {
        rescheduleTask(task, task.dateKey, task.plannedStartMin + deltaMinutes)
    }

    fun saveHabit(habit: Habit) {
        viewModelScope.launch {
            repository.saveHabit(habit)
                .onSuccess { _events.tryEmit(if (habit.id.isBlank()) "Habit created" else "Habit updated") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to save habit") }
        }
    }

    fun toggleHabit(habit: Habit, dateKey: String) {
        viewModelScope.launch {
            repository.toggleHabitCompletion(habit, dateKey)
                .onFailure { _events.tryEmit(it.message ?: "Failed to update habit") }
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            repository.deleteHabit(habit.id)
                .onSuccess { _events.tryEmit("Habit deleted") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to delete habit") }
        }
    }

    fun updatePreferences(updated: UserPreferences) {
        viewModelScope.launch {
            repository.upsertPreferences(updated.copy(userId = currentUserId))
                .onSuccess { _events.tryEmit("Settings saved") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to save settings") }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        updatePreferences(preferencesState.value.copy(themeMode = mode.name))
    }

    fun reloadSampleData() {
        viewModelScope.launch {
            repository.seedInitialSampleDataIfNeeded(force = true)
                .onSuccess { _events.tryEmit("Sample demonstration data loaded") }
                .onFailure { _events.tryEmit(it.message ?: "Failed to load sample data") }
        }
    }

    private companion object {
        const val TAG = "MyDayViewModel"
    }
}
