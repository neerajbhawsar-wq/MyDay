package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.DateTimeUtils
import com.example.model.Habit
import com.example.model.RoutineTask
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.ui.components.ActiveTimerBanner
import com.example.ui.components.HabitEditorDialog
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.AllTasksScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DailyRoutineScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HabitsGoalsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.viewmodel.MyDayViewModel
import kotlinx.coroutines.launch

enum class AppSection(
    val title: String,
    val shortLabel: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
) {
    DASHBOARD("Dashboard", "Home", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
    ROUTINE("My Daily Routine", "Routine", Icons.Outlined.Checklist, Icons.Filled.Checklist),
    CALENDAR("Calendar", "Calendar", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    ALL_TASKS("All Tasks", "Tasks", Icons.Outlined.ListAlt),
    HABITS("Habits & Goals", "Habits", Icons.Outlined.TrackChanges),
    ANALYTICS("Performance Analytics", "Analytics", Icons.Outlined.Analytics, Icons.Filled.Analytics),
    REPORTS("Reports", "Reports", Icons.Outlined.Assessment),
    SETTINGS("Settings", "Settings", Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDayApp(
    viewModel: MyDayViewModel,
    userEmail: String,
    userName: String,
    userPhotoUrl: String?,
    currentThemeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
) {
    var currentSection by remember { mutableStateOf(AppSection.DASHBOARD) }
    var editingTask by remember { mutableStateOf<RoutineTask?>(null) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showHabitDialog by remember { mutableStateOf(false) }

    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val analytics by viewModel.analyticsState.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()
    val activeTimerTask by viewModel.activeTimerTask.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back press navigates from secondary sections back to Dashboard
    BackHandler(enabled = currentSection != AppSection.DASHBOARD) {
        currentSection = AppSection.DASHBOARD
    }

    val allTasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val allHabits = (habitsState as? UiState.Success)?.data.orEmpty()
    val bottomBarTabs = listOf(AppSection.DASHBOARD, AppSection.ROUTINE, AppSection.CALENDAR, AppSection.ANALYTICS)

    val openNewTask: (String, Int, Int) -> Unit = { dk, start, end ->
        editingTask = RoutineTask(
            dateKey = dk,
            plannedStartMin = start,
            plannedEndMin = end,
            estimatedMinutes = (end - start).coerceAtLeast(15),
        )
        showTaskSheet = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isWide,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(292.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "MyDay",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Smart Life Planner",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        AppSection.entries.forEach { section ->
                            NavigationDrawerItem(
                                label = { Text(section.title) },
                                selected = currentSection == section,
                                onClick = {
                                    currentSection = section
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentSection == section) section.selectedIcon else section.icon,
                                        contentDescription = null,
                                    )
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                modifier = Modifier
                                    .padding(vertical = 2.dp)
                                    .testTag("drawer_${section.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        AppSection.entries.forEach { section ->
                            NavigationRailItem(
                                selected = currentSection == section,
                                onClick = { currentSection = section },
                                icon = {
                                    Icon(
                                        imageVector = if (currentSection == section) section.selectedIcon else section.icon,
                                        contentDescription = section.title,
                                    )
                                },
                                label = { Text(section.shortLabel) },
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                            ),
                            navigationIcon = {
                                if (!isWide) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_drawer_button"),
                                    ) {
                                        Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                                    }
                                }
                            },
                            title = {
                                Text(
                                    text = if (currentSection == AppSection.DASHBOARD) "MyDay" else currentSection.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = { currentSection = AppSection.SETTINGS },
                                    modifier = Modifier.testTag("top_settings_button"),
                                ) {
                                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                                }
                            },
                        )
                    },
                    floatingActionButton = {
                        if (currentSection in listOf(
                                AppSection.DASHBOARD,
                                AppSection.ROUTINE,
                                AppSection.CALENDAR,
                                AppSection.ALL_TASKS,
                                AppSection.HABITS,
                            )
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    if (currentSection == AppSection.HABITS) {
                                        editingHabit = null
                                        showHabitDialog = true
                                    } else {
                                        openNewTask(selectedDateKey, 540, 600)
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("primary_add_fab"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = if (currentSection == AppSection.HABITS) "Add habit" else "Add task")
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                bottomBarTabs.forEach { tab ->
                                    val selected = currentSection == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentSection = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.icon,
                                                contentDescription = tab.title,
                                            )
                                        },
                                        label = { Text(tab.shortLabel) },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        when (val state = tasksState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "Could not load your planner",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            is UiState.Success -> {
                                when (currentSection) {
                                    AppSection.DASHBOARD -> DashboardScreen(
                                        displayName = userName,
                                        tasks = allTasks,
                                        analytics = analytics,
                                        nowEpochMs = nowEpochMs,
                                        onAddTask = { openNewTask(DateTimeUtils.todayKey(), 540, 600) },
                                        onEditTask = { editingTask = it; showTaskSheet = true },
                                        onDeleteTask = viewModel::deleteTask,
                                        onStartTimer = viewModel::startOrResumeTimer,
                                        onPauseTimer = viewModel::pauseTimer,
                                        onStatusChange = viewModel::updateTaskStatus,
                                        onOpenRoutine = { currentSection = AppSection.ROUTINE },
                                        onOpenAnalytics = { currentSection = AppSection.ANALYTICS },
                                    )
                                    AppSection.ROUTINE -> DailyRoutineScreen(
                                        selectedDateKey = selectedDateKey,
                                        allTasks = allTasks,
                                        nowEpochMs = nowEpochMs,
                                        onSelectDate = viewModel::selectDate,
                                        onStepDate = viewModel::stepDate,
                                        onAddTask = { openNewTask(selectedDateKey, 540, 600) },
                                        onEditTask = { editingTask = it; showTaskSheet = true },
                                        onDeleteTask = viewModel::deleteTask,
                                        onStartTimer = viewModel::startOrResumeTimer,
                                        onPauseTimer = viewModel::pauseTimer,
                                        onStatusChange = viewModel::updateTaskStatus,
                                        onShiftTask = viewModel::shiftTaskTime,
                                    )
                                    AppSection.CALENDAR -> CalendarScreen(
                                        selectedDateKey = selectedDateKey,
                                        allTasks = allTasks,
                                        preferences = preferences,
                                        nowEpochMs = nowEpochMs,
                                        onSelectDate = viewModel::selectDate,
                                        onAddTaskAt = openNewTask,
                                        onEditTask = { editingTask = it; showTaskSheet = true },
                                        onDeleteTask = viewModel::deleteTask,
                                        onStartTimer = viewModel::startOrResumeTimer,
                                        onPauseTimer = viewModel::pauseTimer,
                                        onStatusChange = viewModel::updateTaskStatus,
                                        onShiftTask = viewModel::shiftTaskTime,
                                    )
                                    AppSection.ALL_TASKS -> AllTasksScreen(
                                        allTasks = allTasks,
                                        nowEpochMs = nowEpochMs,
                                        onAddTask = { openNewTask(selectedDateKey, 540, 600) },
                                        onEditTask = { editingTask = it; showTaskSheet = true },
                                        onDeleteTask = viewModel::deleteTask,
                                        onStartTimer = viewModel::startOrResumeTimer,
                                        onPauseTimer = viewModel::pauseTimer,
                                        onStatusChange = viewModel::updateTaskStatus,
                                    )
                                    AppSection.HABITS -> HabitsGoalsScreen(
                                        habits = allHabits,
                                        analytics = analytics,
                                        preferences = preferences,
                                        onAddHabit = { editingHabit = null; showHabitDialog = true },
                                        onEditHabit = { editingHabit = it; showHabitDialog = true },
                                        onToggleHabitDate = viewModel::toggleHabit,
                                    )
                                    AppSection.ANALYTICS -> AnalyticsScreen(analytics = analytics)
                                    AppSection.REPORTS -> ReportsScreen(allTasks = allTasks, analytics = analytics)
                                    AppSection.SETTINGS -> SettingsScreen(
                                        userEmail = userEmail,
                                        userName = userName,
                                        userPhotoUrl = userPhotoUrl,
                                        preferences = preferences,
                                        currentThemeMode = currentThemeMode,
                                        onChangeThemeMode = { mode ->
                                            onChangeThemeMode(mode)
                                            viewModel.updateThemeMode(mode)
                                        },
                                        onUpdatePreferences = viewModel::updatePreferences,
                                        onReloadSampleData = viewModel::reloadSampleData,
                                        onSignOut = onSignOut,
                                    )
                                }
                            }
                        }

                        // Persistent live focus timer bar above FAB/bottom nav
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeTimerTask != null,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(start = 16.dp, end = 88.dp, bottom = 14.dp),
                        ) {
                            activeTimerTask?.let { running ->
                                ActiveTimerBanner(
                                    task = running,
                                    nowEpochMs = nowEpochMs,
                                    onPause = { viewModel.pauseTimer(running) },
                                    onComplete = { viewModel.completeWithTimer(running) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskSheet) {
        TaskEditorSheet(
            initialTask = editingTask,
            defaultDateKey = selectedDateKey,
            onDismiss = { showTaskSheet = false; editingTask = null },
            onSave = { task, copies -> viewModel.saveTask(task, copies) },
            onDelete = viewModel::deleteTask,
        )
    }

    if (showHabitDialog) {
        HabitEditorDialog(
            initialHabit = editingHabit,
            onDismiss = { showHabitDialog = false; editingHabit = null },
            onSave = viewModel::saveHabit,
            onDelete = viewModel::deleteHabit,
        )
    }
}
