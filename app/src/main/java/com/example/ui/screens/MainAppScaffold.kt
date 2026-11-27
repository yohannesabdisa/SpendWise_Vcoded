package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.BudgetRecord
import com.example.data.model.ScheduleRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.BudgetEditorDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ScheduleEditorDialog
import com.example.ui.components.TransactionEditorDialog
import com.example.ui.viewmodel.StudentManagerViewModel
import com.example.util.DateTimeUtils

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val FINANCE = "finance"
    const val SCHEDULE = "schedule"
    const val BUDGETS = "budgets"
    const val PROFILE = "profile"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTabItem(AppRoutes.DASHBOARD, "Dashboard", Icons.Filled.Home, Icons.Outlined.Home),
    NavTabItem(AppRoutes.FINANCE, "Finance", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavTabItem(AppRoutes.SCHEDULE, "Schedule", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavTabItem(AppRoutes.BUDGETS, "Budgets", Icons.Filled.PieChart, Icons.Outlined.PieChart),
    NavTabItem(AppRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

private sealed interface ActiveEditorDialog {
    data class TransactionEditor(
        val existing: TransactionRecord? = null,
        val defaultType: TransactionType = TransactionType.EXPENSE
    ) : ActiveEditorDialog

    data class BudgetEditor(val existing: BudgetRecord? = null) : ActiveEditorDialog

    data class ScheduleEditor(
        val existing: ScheduleRecord? = null,
        val defaultDate: String = DateTimeUtils.todayIsoDate()
    ) : ActiveEditorDialog
}

private sealed interface DeleteTarget {
    data class Transaction(val item: TransactionRecord) : DeleteTarget
    data class Budget(val item: BudgetRecord) : DeleteTarget
    data class Schedule(val item: ScheduleRecord) : DeleteTarget
}

@Composable
fun MainAppScaffold(
    viewModel: StudentManagerViewModel,
    userEmail: String,
    isDarkMode: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val budgetsState by viewModel.budgetsState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val budgetProgressList by viewModel.budgetProgressState.collectAsStateWithLifecycle()
    val financeMetrics by viewModel.financeMetricsState.collectAsStateWithLifecycle()
    val todayScheduleMetrics by viewModel.todayScheduleMetricsState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedScheduleDate by remember { mutableStateOf(DateTimeUtils.todayIsoDate()) }
    var activeEditor by remember { mutableStateOf<ActiveEditorDialog?>(null) }
    var pendingDelete by remember { mutableStateOf<DeleteTarget?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (currentRoute) {
                    AppRoutes.FINANCE -> FloatingActionButton(
                        onClick = { activeEditor = ActiveEditorDialog.TransactionEditor() },
                        modifier = Modifier.testTag("fab_add_transaction")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add transaction")
                    }
                    AppRoutes.BUDGETS -> FloatingActionButton(
                        onClick = { activeEditor = ActiveEditorDialog.BudgetEditor() },
                        modifier = Modifier.testTag("fab_add_budget")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create budget")
                    }
                    AppRoutes.SCHEDULE -> FloatingActionButton(
                        onClick = {
                            activeEditor = ActiveEditorDialog.ScheduleEditor(defaultDate = selectedScheduleDate)
                        },
                        modifier = Modifier.testTag("fab_add_schedule")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add schedule")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.DASHBOARD,
                        modifier = Modifier.widthIn(max = 840.dp)
                    ) {
                        composable(AppRoutes.DASHBOARD) {
                            DashboardScreen(
                                profileState = profileState,
                                transactionsState = transactionsState,
                                schedulesState = schedulesState,
                                financeMetrics = financeMetrics,
                                todayScheduleMetrics = todayScheduleMetrics,
                                onAddIncome = {
                                    activeEditor = ActiveEditorDialog.TransactionEditor(
                                        defaultType = TransactionType.INCOME
                                    )
                                },
                                onAddExpense = {
                                    activeEditor = ActiveEditorDialog.TransactionEditor(
                                        defaultType = TransactionType.EXPENSE
                                    )
                                },
                                onCreateBudget = {
                                    activeEditor = ActiveEditorDialog.BudgetEditor()
                                },
                                onAddSchedule = {
                                    activeEditor = ActiveEditorDialog.ScheduleEditor(
                                        defaultDate = DateTimeUtils.todayIsoDate()
                                    )
                                },
                                onToggleScheduleComplete = viewModel::toggleScheduleCompleted,
                                onNavigateToFinance = { navigateToTab(AppRoutes.FINANCE) },
                                onNavigateToSchedule = { navigateToTab(AppRoutes.SCHEDULE) },
                                onNavigateToProfile = { navigateToTab(AppRoutes.PROFILE) }
                            )
                        }
                        composable(AppRoutes.FINANCE) {
                            FinanceScreen(
                                transactionsState = transactionsState,
                                financeMetrics = financeMetrics,
                                onAddIncome = {
                                    activeEditor = ActiveEditorDialog.TransactionEditor(
                                        defaultType = TransactionType.INCOME
                                    )
                                },
                                onAddExpense = {
                                    activeEditor = ActiveEditorDialog.TransactionEditor(
                                        defaultType = TransactionType.EXPENSE
                                    )
                                },
                                onEditTransaction = { tx ->
                                    activeEditor = ActiveEditorDialog.TransactionEditor(existing = tx)
                                },
                                onDeleteTransaction = { tx ->
                                    pendingDelete = DeleteTarget.Transaction(tx)
                                }
                            )
                        }
                        composable(AppRoutes.SCHEDULE) {
                            ScheduleScreen(
                                schedulesState = schedulesState,
                                selectedDate = selectedScheduleDate,
                                onSelectedDateChange = { selectedScheduleDate = it },
                                onAddSchedule = { date ->
                                    activeEditor = ActiveEditorDialog.ScheduleEditor(defaultDate = date)
                                },
                                onEditSchedule = { sched ->
                                    activeEditor = ActiveEditorDialog.ScheduleEditor(existing = sched)
                                },
                                onDeleteSchedule = { sched ->
                                    pendingDelete = DeleteTarget.Schedule(sched)
                                },
                                onToggleComplete = viewModel::toggleScheduleCompleted
                            )
                        }
                        composable(AppRoutes.BUDGETS) {
                            BudgetsScreen(
                                budgetsState = budgetsState,
                                budgetProgressList = budgetProgressList,
                                onCreateBudget = {
                                    activeEditor = ActiveEditorDialog.BudgetEditor()
                                },
                                onEditBudget = { budget ->
                                    activeEditor = ActiveEditorDialog.BudgetEditor(existing = budget)
                                },
                                onDeleteBudget = { budget ->
                                    pendingDelete = DeleteTarget.Budget(budget)
                                }
                            )
                        }
                        composable(AppRoutes.PROFILE) {
                            ProfileScreen(
                                profileState = profileState,
                                fallbackEmail = userEmail,
                                isDarkMode = isDarkMode,
                                isSubmitting = isSubmitting,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onSaveProfile = { name, uni, dept, onSuccess ->
                                    viewModel.updateProfile(
                                        fullName = name,
                                        university = uni,
                                        department = dept,
                                        darkModeEnabled = isDarkMode,
                                        onSuccess = onSuccess
                                    )
                                },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    // Active Editor Dialogs
    when (val editor = activeEditor) {
        is ActiveEditorDialog.TransactionEditor -> {
            TransactionEditorDialog(
                initialTransaction = editor.existing,
                initialType = editor.defaultType,
                isSubmitting = isSubmitting,
                onDismiss = { activeEditor = null },
                onSave = { id, title, amount, type, category, date, description ->
                    viewModel.saveTransaction(
                        existingId = id,
                        title = title,
                        amount = amount,
                        type = type,
                        category = category,
                        date = date,
                        description = description,
                        onSuccess = { activeEditor = null }
                    )
                }
            )
        }
        is ActiveEditorDialog.BudgetEditor -> {
            BudgetEditorDialog(
                initialBudget = editor.existing,
                isSubmitting = isSubmitting,
                onDismiss = { activeEditor = null },
                onSave = { id, name, category, amount, startDate, endDate ->
                    viewModel.saveBudget(
                        existingId = id,
                        name = name,
                        category = category,
                        amount = amount,
                        startDate = startDate,
                        endDate = endDate,
                        onSuccess = { activeEditor = null }
                    )
                }
            )
        }
        is ActiveEditorDialog.ScheduleEditor -> {
            ScheduleEditorDialog(
                initialSchedule = editor.existing,
                defaultDate = editor.defaultDate,
                isSubmitting = isSubmitting,
                findOverlaps = viewModel::findOverlappingSchedules,
                onDismiss = { activeEditor = null },
                onSave = { id, title, category, date, startMinutes, endMinutes, priority, description, completed ->
                    viewModel.saveSchedule(
                        existingId = id,
                        title = title,
                        category = category,
                        date = date,
                        startMinutes = startMinutes,
                        endMinutes = endMinutes,
                        priority = priority,
                        description = description,
                        completed = completed,
                        onSuccess = { activeEditor = null }
                    )
                }
            )
        }
        null -> {}
    }

    // Confirmation Dialogs before Delete
    when (val del = pendingDelete) {
        is DeleteTarget.Transaction -> {
            ConfirmDeleteDialog(
                title = "Delete Transaction",
                message = "Are you sure you want to delete \"${del.item.title}\" (${DateTimeUtils.formatEtb(del.item.amount)})?",
                onConfirm = {
                    viewModel.deleteTransaction(del.item.id)
                    pendingDelete = null
                },
                onDismiss = { pendingDelete = null }
            )
        }
        is DeleteTarget.Budget -> {
            ConfirmDeleteDialog(
                title = "Delete Budget",
                message = "Are you sure you want to delete the \"${del.item.name}\" budget?",
                onConfirm = {
                    viewModel.deleteBudget(del.item.id)
                    pendingDelete = null
                },
                onDismiss = { pendingDelete = null }
            )
        }
        is DeleteTarget.Schedule -> {
            ConfirmDeleteDialog(
                title = "Delete Activity",
                message = "Are you sure you want to delete \"${del.item.title}\" from your schedule?",
                onConfirm = {
                    viewModel.deleteSchedule(del.item.id)
                    pendingDelete = null
                },
                onDismiss = { pendingDelete = null }
            )
        }
        null -> {}
    }
}
