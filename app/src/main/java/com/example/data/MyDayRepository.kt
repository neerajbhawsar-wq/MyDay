package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AnalyticsEngine
import com.example.model.DateTimeUtils
import com.example.model.Habit
import com.example.model.RecurrenceType
import com.example.model.RoutineTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MyDayRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing MyDay data.")
        }
        return uid
    }

    private fun tasksCol(uid: String) =
        db.collection("users").document(uid).collection("tasks")

    private fun habitsCol(uid: String) =
        db.collection("users").document(uid).collection("habits")

    private fun prefsDoc(uid: String) =
        db.collection("users").document(uid).collection("profile").document("settings")

    fun observeTasks(userId: String): Flow<List<RoutineTask>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/tasks"
        emitAll(
            tasksCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoutineTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<RoutineTask>({ it.dateKey }, { it.plannedStartMin }))
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHabits(userId: String): Flow<List<Habit>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/habits"
        emitAll(
            habitsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Habit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.title.lowercase() }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(userId: String): Flow<UserPreferences?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/profile/settings"
        emitAll(
            prefsDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTask(task: RoutineTask): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = task.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val cleanDesc = task.description.trim().take(500)
            val startMin = task.plannedStartMin.coerceIn(0, 1439)
            val endMin = task.plannedEndMin.coerceIn(startMin + 1, 1440)
            val estMin = (endMin - startMin).coerceIn(1, 1440)
            val reminder = task.reminderMinutesBefore.coerceIn(0, 120)

            val isNew = task.id.isBlank()
            val docId = if (isNew) "task_${UUID.randomUUID().toString().replace("-", "").take(16)}" else task.id
            val ref = tasksCol(uid).document(docId)
            docPath = ref.path

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "dateKey" to task.dateKey,
                    "plannedStartMin" to startMin,
                    "plannedEndMin" to endMin,
                    "actualStartEpochMs" to task.actualStartEpochMs.coerceAtLeast(0L),
                    "actualEndEpochMs" to task.actualEndEpochMs.coerceAtLeast(0L),
                    "estimatedMinutes" to estMin,
                    "actualMinutes" to task.actualMinutes.coerceIn(0, 2880),
                    "elapsedSeconds" to task.elapsedSeconds.coerceIn(0, 172800),
                    "timerRunningSinceMs" to task.timerRunningSinceMs.coerceAtLeast(0L),
                    "category" to TaskCategory.fromRaw(task.category).name,
                    "priority" to TaskPriority.fromRaw(task.priority).name,
                    "status" to TaskStatus.fromRaw(task.status).name,
                    "recurrence" to RecurrenceType.fromRaw(task.recurrence).name,
                    "reminderMinutesBefore" to reminder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            } else {
                val update = mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "dateKey" to task.dateKey,
                    "plannedStartMin" to startMin,
                    "plannedEndMin" to endMin,
                    "estimatedMinutes" to estMin,
                    "actualMinutes" to task.actualMinutes.coerceIn(0, 2880),
                    "category" to TaskCategory.fromRaw(task.category).name,
                    "priority" to TaskPriority.fromRaw(task.priority).name,
                    "status" to TaskStatus.fromRaw(task.status).name,
                    "recurrence" to RecurrenceType.fromRaw(task.recurrence).name,
                    "reminderMinutesBefore" to reminder,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(update).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (task.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTaskFields(taskId: String, updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val ref = tasksCol(uid).document(taskId)
            docPath = ref.path
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val ref = tasksCol(uid).document(taskId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveHabit(habit: Habit): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/habits"
        return try {
            val uid = requireUserId()
            val cleanTitle = habit.title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Habit title is required." }
            val targetDays = habit.targetDaysPerWeek.coerceIn(1, 7)
            val targetMins = habit.targetMinutesPerDay.coerceIn(1, 240)
            val boundedDates = habit.completedDateKeys.distinct().sorted().takeLast(180)
            val (curStreak, bestStreak) = AnalyticsEngine.computeHabitStreak(boundedDates)

            val isNew = habit.id.isBlank()
            val docId = if (isNew) "habit_${UUID.randomUUID().toString().replace("-", "").take(16)}" else habit.id
            val ref = habitsCol(uid).document(docId)
            docPath = ref.path

            if (isNew) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "category" to TaskCategory.fromRaw(habit.category).name,
                        "targetDaysPerWeek" to targetDays,
                        "targetMinutesPerDay" to targetMins,
                        "currentStreak" to curStreak.coerceIn(0, 3650),
                        "bestStreak" to maxOf(habit.bestStreak, bestStreak).coerceIn(0, 3650),
                        "completedDateKeys" to boundedDates,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to TaskCategory.fromRaw(habit.category).name,
                        "targetDaysPerWeek" to targetDays,
                        "targetMinutesPerDay" to targetMins,
                        "currentStreak" to curStreak.coerceIn(0, 3650),
                        "bestStreak" to maxOf(habit.bestStreak, bestStreak).coerceIn(0, 3650),
                        "completedDateKeys" to boundedDates,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (habit.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleHabitCompletion(habit: Habit, dateKey: String): Result<Unit> {
        val next = if (habit.completedDateKeys.contains(dateKey)) {
            habit.completedDateKeys - dateKey
        } else {
            (habit.completedDateKeys + dateKey).distinct().sorted().takeLast(180)
        }
        val (curStreak, bestStreak) = AnalyticsEngine.computeHabitStreak(next)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/habits/${habit.id}"
        return try {
            val uid = requireUserId()
            val ref = habitsCol(uid).document(habit.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "completedDateKeys" to next,
                    "currentStreak" to curStreak.coerceIn(0, 3650),
                    "bestStreak" to maxOf(habit.bestStreak, bestStreak).coerceIn(0, 3650),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(habitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/habits/$habitId"
        return try {
            val uid = requireUserId()
            val ref = habitsCol(uid).document(habitId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertPreferences(prefs: UserPreferences): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/profile/settings"
        return try {
            val uid = requireUserId()
            val ref = prefsDoc(uid)
            docPath = ref.path
            val snap = ref.get().await()
            val safeStart = prefs.workDayStartMin.coerceIn(0, 1380)
            val safeEnd = prefs.workDayEndMin.coerceIn(safeStart + 60, 1440)
            val base = mutableMapOf<String, Any>(
                "displayName" to prefs.displayName.trim().take(80),
                "dailyGoalMinutes" to prefs.dailyGoalMinutes.coerceIn(60, 960),
                "workDayStartMin" to safeStart,
                "workDayEndMin" to safeEnd,
                "remindersEnabled" to prefs.remindersEnabled,
                "themeMode" to ThemeMode.fromRaw(prefs.themeMode).name,
                "sampleSeeded" to prefs.sampleSeeded,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (snap.exists()) {
                ref.update(base).await()
            } else {
                base["userId"] = uid
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedInitialSampleDataIfNeeded(force: Boolean = false): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/profile/settings"
        return try {
            val uid = requireUserId()
            val prefRef = prefsDoc(uid)
            docPath = prefRef.path
            val prefSnap = prefRef.get().await()
            val alreadySeeded = prefSnap.exists() && (prefSnap.getBoolean("sampleSeeded") == true)
            if (alreadySeeded && !force) return Result.success(Unit)

            val today = DateTimeUtils.todayKey()
            val displayName = auth.currentUser?.displayName?.take(80).orEmpty()

            // Create realistic tasks across the past 7 days, today, and tomorrow
            val batch = db.batch()
            val sampleTasks = buildSampleTasks(uid, today)
            sampleTasks.forEach { (id, map) ->
                batch.set(tasksCol(uid).document(id), map)
            }
            val sampleHabits = buildSampleHabits(uid, today)
            sampleHabits.forEach { (id, map) ->
                batch.set(habitsCol(uid).document(id), map)
            }

            if (prefSnap.exists()) {
                batch.update(
                    prefRef,
                    mapOf(
                        "sampleSeeded" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    prefRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "dailyGoalMinutes" to 420,
                        "workDayStartMin" to 420,
                        "workDayEndMin" to 1290,
                        "remindersEnabled" to true,
                        "themeMode" to ThemeMode.SYSTEM.name,
                        "sampleSeeded" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun taskMap(
        uid: String,
        title: String,
        description: String,
        dateKey: String,
        startMin: Int,
        endMin: Int,
        actualMin: Int,
        category: TaskCategory,
        priority: TaskPriority,
        status: TaskStatus,
        recurrence: RecurrenceType = RecurrenceType.NONE,
        reminder: Int = 10,
    ): Map<String, Any> {
        val est = (endMin - startMin).coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val isDone = status == TaskStatus.COMPLETED
        return mapOf(
            "userId" to uid,
            "title" to title,
            "description" to description,
            "dateKey" to dateKey,
            "plannedStartMin" to startMin,
            "plannedEndMin" to endMin,
            "actualStartEpochMs" to if (actualMin > 0) (now - actualMin * 60_000L) else 0L,
            "actualEndEpochMs" to if (isDone) now else 0L,
            "estimatedMinutes" to est,
            "actualMinutes" to actualMin,
            "elapsedSeconds" to (actualMin * 60),
            "timerRunningSinceMs" to 0L,
            "category" to category.name,
            "priority" to priority.name,
            "status" to status.name,
            "recurrence" to recurrence.name,
            "reminderMinutesBefore" to reminder,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun buildSampleTasks(uid: String, today: String): List<Pair<String, Map<String, Any>>> {
        val out = mutableListOf<Pair<String, Map<String, Any>>>()
        // Today's rich schedule (including one deliberate overlap to showcase overlap warning!)
        out += "sample_today_1" to taskMap(uid, "Morning Mobility & Run", "5K outdoor run + dynamic stretching", today, 420, 480, 56, TaskCategory.EXERCISE, TaskPriority.HIGH, TaskStatus.COMPLETED, RecurrenceType.DAILY, 15)
        out += "sample_today_2" to taskMap(uid, "Healthy Breakfast & Review", "High-protein breakfast and scan daily priorities", today, 480, 525, 42, TaskCategory.HEALTH, TaskPriority.MEDIUM, TaskStatus.COMPLETED, RecurrenceType.DAILY, 0)
        out += "sample_today_3" to taskMap(uid, "Deep Work: Q1 Architecture", "Finalize design spec and database schema review", today, 540, 660, 145, TaskCategory.OFFICE, TaskPriority.HIGH, TaskStatus.COMPLETED, RecurrenceType.NONE, 10)
        out += "sample_today_4" to taskMap(uid, "Team Product Sync", "Weekly alignment with design and QA", today, 675, 720, 48, TaskCategory.OFFICE, TaskPriority.HIGH, TaskStatus.COMPLETED, RecurrenceType.WEEKLY, 10)
        out += "sample_today_5" to taskMap(uid, "Lunch & Short Walk", "Screen-free break outside", today, 750, 810, 0, TaskCategory.PERSONAL, TaskPriority.MEDIUM, TaskStatus.PENDING, RecurrenceType.DAILY, 5)
        out += "sample_today_6" to taskMap(uid, "Client Follow-up Emails", "Respond to proposals and update tickets", today, 840, 900, 0, TaskCategory.OFFICE, TaskPriority.MEDIUM, TaskStatus.PENDING, RecurrenceType.NONE, 10)
        // Deliberate subtle overlap with client follow-up? Better: 15-min overlap to highlight overlap detector visibly
        out += "sample_today_7" to taskMap(uid, "Kotlin Compose Study", "Finish Canvas charts and state performance module", today, 885, 960, 0, TaskCategory.LEARNING, TaskPriority.HIGH, TaskStatus.PENDING, RecurrenceType.DAILY, 10)
        out += "sample_today_8" to taskMap(uid, "Family Dinner & Call", "Catch up with family and plan weekend", today, 1110, 1170, 0, TaskCategory.FAMILY, TaskPriority.HIGH, TaskStatus.PENDING, RecurrenceType.DAILY, 15)
        out += "sample_today_9" to taskMap(uid, "Evening Reading", "Read 20 pages of Deep Work", today, 1230, 1275, 0, TaskCategory.LEARNING, TaskPriority.LOW, TaskStatus.PENDING, RecurrenceType.DAILY, 0)

        // Past 6 days realistic history for analytics & trends
        val historySpecs = listOf(
            // offset, list of (title, cat, prio, status, start, end, actual)
            -1 to listOf(
                Triple("Morning Run", TaskCategory.EXERCISE, TaskStatus.COMPLETED) to listOf(420, 470, 50),
                Triple("Sprint Planning", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(540, 630, 110),
                Triple("API Refactor Review", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(660, 750, 88),
                Triple("System Design Reading", TaskCategory.LEARNING, TaskStatus.COMPLETED) to listOf(960, 1020, 60),
                Triple("Family Walk", TaskCategory.FAMILY, TaskStatus.MISSED) to listOf(1110, 1170, 0),
            ),
            -2 to listOf(
                Triple("Strength Training", TaskCategory.EXERCISE, TaskStatus.COMPLETED) to listOf(420, 480, 60),
                Triple("Quarterly Budget Model", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(540, 660, 138),
                Triple("Inbox Zero & Admin", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(810, 870, 55),
                Triple("Spanish Practice", TaskCategory.LEARNING, TaskStatus.COMPLETED) to listOf(1020, 1065, 45),
                Triple("Meal Prep", TaskCategory.HEALTH, TaskStatus.COMPLETED) to listOf(1140, 1200, 52),
            ),
            -3 to listOf(
                Triple("Morning Yoga", TaskCategory.HEALTH, TaskStatus.COMPLETED) to listOf(435, 480, 45),
                Triple("Stakeholder Demo", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(540, 630, 95),
                Triple("Analytics Dashboard Build", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(660, 780, 135),
                Triple("Evening Run", TaskCategory.EXERCISE, TaskStatus.MISSED) to listOf(1050, 1110, 0),
                Triple("Journal Reflection", TaskCategory.PERSONAL, TaskStatus.COMPLETED) to listOf(1230, 1260, 25),
            ),
            -4 to listOf(
                Triple("Morning Run", TaskCategory.EXERCISE, TaskStatus.COMPLETED) to listOf(420, 470, 48),
                Triple("Code Review Block", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(540, 615, 70),
                Triple("Design Critique", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(630, 690, 65),
                Triple("Online Course Lab", TaskCategory.LEARNING, TaskStatus.SKIPPED) to listOf(960, 1020, 0),
                Triple("Family Dinner", TaskCategory.FAMILY, TaskStatus.COMPLETED) to listOf(1110, 1185, 75),
            ),
            -5 to listOf(
                Triple("HIIT Workout", TaskCategory.EXERCISE, TaskStatus.COMPLETED) to listOf(420, 465, 45),
                Triple("Deep Work Writing", TaskCategory.OFFICE, TaskStatus.COMPLETED) to listOf(510, 630, 122),
                Triple("Doctor Check-in", TaskCategory.HEALTH, TaskStatus.COMPLETED) to listOf(780, 840, 60),
                Triple("Weekly Financial Check", TaskCategory.PERSONAL, TaskStatus.MISSED) to listOf(1080, 1125, 0),
            ),
            -6 to listOf(
                Triple("Weekend Long Walk", TaskCategory.EXERCISE, TaskStatus.COMPLETED) to listOf(510, 600, 90),
                Triple("Home Organization", TaskCategory.PERSONAL, TaskStatus.COMPLETED) to listOf(660, 750, 85),
                Triple("Family Brunch", TaskCategory.FAMILY, TaskStatus.COMPLETED) to listOf(780, 870, 95),
                Triple("Weekly Planning Reset", TaskCategory.OTHER, TaskStatus.COMPLETED) to listOf(1020, 1080, 58),
            ),
        )

        var idx = 1
        historySpecs.forEach { (offset, items) ->
            val dk = DateTimeUtils.offsetDateKey(today, offset)
            items.forEach { (meta, times) ->
                val (title, cat, status) = meta
                out += "sample_hist_${idx++}" to taskMap(
                    uid = uid,
                    title = title,
                    description = "Sample routine item for performance history",
                    dateKey = dk,
                    startMin = times[0],
                    endMin = times[1],
                    actualMin = times[2],
                    category = cat,
                    priority = if (cat == TaskCategory.OFFICE) TaskPriority.HIGH else TaskPriority.MEDIUM,
                    status = status,
                    reminder = 10,
                )
            }
        }

        // Tomorrow preview
        val tomorrow = DateTimeUtils.offsetDateKey(today, 1)
        out += "sample_tmrw_1" to taskMap(uid, "Morning Run & Stretch", "Easy recovery pace", tomorrow, 420, 480, 0, TaskCategory.EXERCISE, TaskPriority.HIGH, TaskStatus.PENDING, RecurrenceType.DAILY, 15)
        out += "sample_tmrw_2" to taskMap(uid, "Weekly Metrics Review", "Analyze productivity trends and rebalance blocks", tomorrow, 540, 600, 0, TaskCategory.OFFICE, TaskPriority.HIGH, TaskStatus.PENDING, RecurrenceType.WEEKLY, 10)
        out += "sample_tmrw_3" to taskMap(uid, "Deep Focus: Milestone Delivery", "Ship final polish checklist", tomorrow, 630, 750, 0, TaskCategory.OFFICE, TaskPriority.HIGH, TaskStatus.PENDING, RecurrenceType.NONE, 10)

        return out
    }

    private fun buildSampleHabits(uid: String, today: String): List<Pair<String, Map<String, Any>>> {
        fun dates(offsets: List<Int>) = offsets.map { DateTimeUtils.offsetDateKey(today, it) }.distinct().sorted()
        val specs = listOf(
            Triple("sample_hab_1", "Morning Hydration & Mobility", TaskCategory.HEALTH) to Triple(7, 15, dates(listOf(-6, -5, -4, -3, -2, -1, 0))),
            Triple("sample_hab_2", "Daily Exercise (30m+)", TaskCategory.EXERCISE) to Triple(5, 45, dates(listOf(-6, -5, -4, -2, -1, 0))),
            Triple("sample_hab_3", "Focused Learning Session", TaskCategory.LEARNING) to Triple(5, 30, dates(listOf(-5, -4, -2, -1))),
            Triple("sample_hab_4", "Zero-Screen Wind-down", TaskCategory.PERSONAL) to Triple(6, 20, dates(listOf(-6, -4, -3, -2, -1))),
            Triple("sample_hab_5", "Family Check-in", TaskCategory.FAMILY) to Triple(6, 30, dates(listOf(-6, -5, -3, -2, -1))),
        )
        return specs.map { (meta, cfg) ->
            val (id, title, cat) = meta
            val (targetDays, targetMins, completedKeys) = cfg
            val (cur, best) = AnalyticsEngine.computeHabitStreak(completedKeys, today)
            id to mapOf(
                "userId" to uid,
                "title" to title,
                "category" to cat.name,
                "targetDaysPerWeek" to targetDays,
                "targetMinutesPerDay" to targetMins,
                "currentStreak" to cur,
                "bestStreak" to maxOf(best, cur),
                "completedDateKeys" to completedKeys,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        }
    }
}
