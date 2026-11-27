package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.StudentRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.AppCategories
import com.example.data.model.BudgetProgress
import com.example.data.model.BudgetRecord
import com.example.data.model.CategoryHours
import com.example.data.model.PriorityLevel
import com.example.data.model.ScheduleRecord
import com.example.data.model.TimeAllocationSummary
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.util.DateTimeUtils
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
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

data class FinanceDashboardMetrics(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val availableBalance: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val remainingMonthlyBudget: Double = 0.0,
    val hasActiveBudgets: Boolean = false
)

data class TodayScheduleMetrics(
    val todayActivities: List<ScheduleRecord> = emptyList(),
    val nextUpcomingActivity: ScheduleRecord? = null,
    val completedCount: Int = 0,
    val remainingCount: Int = 0
)

class StudentManagerViewModel(
    private val repository: StudentRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("Failed to load profile")

    val transactionsState: StateFlow<UiState<List<TransactionRecord>>> =
        repository.observeTransactions(currentUserId)
            .map { list ->
                list.sortedWith(
                    compareByDescending<TransactionRecord> { it.date }
                        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                )
            }
            .toUiState("Failed to load transactions")

    val budgetsState: StateFlow<UiState<List<BudgetRecord>>> =
        repository.observeBudgets(currentUserId)
            .map { list -> list.sortedByDescending { it.startDate } }
            .toUiState("Failed to load budgets")

    val schedulesState: StateFlow<UiState<List<ScheduleRecord>>> =
        repository.observeSchedules(currentUserId)
            .map { list ->
                list.sortedWith(
                    compareBy<ScheduleRecord> { it.date }
                        .thenBy { it.startMinutes }
                )
            }
            .toUiState("Failed to load schedules")

    val budgetProgressState: StateFlow<List<BudgetProgress>> =
        combine(budgetsState, transactionsState) { bState, tState ->
            val budgets = (bState as? UiState.Success)?.data ?: emptyList()
            val transactions = (tState as? UiState.Success)?.data ?: emptyList()
            calculateBudgetProgress(budgets, transactions)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val financeMetricsState: StateFlow<FinanceDashboardMetrics> =
        combine(transactionsState, budgetProgressState) { tState, budgetProgress ->
            val transactions = (tState as? UiState.Success)?.data ?: emptyList()
            calculateFinanceMetrics(transactions, budgetProgress, DateTimeUtils.todayIsoDate())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FinanceDashboardMetrics()
        )

    val todayScheduleMetricsState: StateFlow<TodayScheduleMetrics> =
        schedulesState.map { sState ->
            val schedules = (sState as? UiState.Success)?.data ?: emptyList()
            calculateTodayScheduleMetrics(
                schedules = schedules,
                todayIso = DateTimeUtils.todayIsoDate(),
                currentMinutes = DateTimeUtils.currentMinutesOfDay()
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TodayScheduleMetrics()
        )

    fun ensureProfileInitialized(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureUserProfile(user).onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err, "Could not initialize profile."))
            }
        }
    }

    fun updateProfile(
        fullName: String,
        university: String,
        department: String,
        darkModeEnabled: Boolean,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = repository.updateUserProfile(
                    userId = currentUserId,
                    fullName = fullName,
                    university = university,
                    department = department,
                    darkModeEnabled = darkModeEnabled
                )
                result.fold(
                    onSuccess = {
                        _events.tryEmit("Profile updated.")
                        onSuccess()
                    },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to update profile."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDarkMode(currentUserId, enabled).onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err, "Could not save theme preference."))
            }
        }
    }

    fun saveTransaction(
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: String,
        date: String,
        description: String,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = repository.saveTransaction(
                    userId = currentUserId,
                    existingId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    date = date,
                    description = description
                )
                result.fold(
                    onSuccess = {
                        _events.tryEmit(
                            if (existingId == null) "${type.label} saved." else "${type.label} updated."
                        )
                        onSuccess()
                    },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to save transaction."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.deleteTransaction(currentUserId, transactionId).fold(
                    onSuccess = { _events.tryEmit("Transaction deleted.") },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to delete transaction."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun saveBudget(
        existingId: String?,
        name: String,
        category: String,
        amount: Double,
        startDate: String,
        endDate: String,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = repository.saveBudget(
                    userId = currentUserId,
                    existingId = existingId,
                    name = name,
                    category = category,
                    amount = amount,
                    startDate = startDate,
                    endDate = endDate
                )
                result.fold(
                    onSuccess = {
                        _events.tryEmit(
                            if (existingId == null) "Budget created." else "Budget updated."
                        )
                        onSuccess()
                    },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to save budget."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteBudget(budgetId: String) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.deleteBudget(currentUserId, budgetId).fold(
                    onSuccess = { _events.tryEmit("Budget deleted.") },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to delete budget."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun findOverlappingSchedules(
        date: String,
        startMinutes: Long,
        endMinutes: Long,
        excludeId: String?
    ): List<ScheduleRecord> {
        val current = (schedulesState.value as? UiState.Success)?.data ?: return emptyList()
        return current.filter { item ->
            item.id != excludeId &&
                item.date == date &&
                startMinutes < item.endMinutes &&
                endMinutes > item.startMinutes
        }
    }

    fun saveSchedule(
        existingId: String?,
        title: String,
        category: String,
        date: String,
        startMinutes: Long,
        endMinutes: Long,
        priority: PriorityLevel,
        description: String,
        completed: Boolean,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = repository.saveSchedule(
                    userId = currentUserId,
                    existingId = existingId,
                    title = title,
                    category = category,
                    date = date,
                    startMinutes = startMinutes,
                    endMinutes = endMinutes,
                    priority = priority,
                    description = description,
                    completed = completed
                )
                result.fold(
                    onSuccess = {
                        _events.tryEmit(
                            if (existingId == null) "Activity scheduled." else "Activity updated."
                        )
                        onSuccess()
                    },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to save schedule."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun toggleScheduleCompleted(schedule: ScheduleRecord) {
        viewModelScope.launch {
            repository.toggleScheduleCompleted(
                userId = currentUserId,
                scheduleId = schedule.id,
                completed = !schedule.completed
            ).onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err, "Could not update activity status."))
            }
        }
    }

    fun deleteSchedule(scheduleId: String) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.deleteSchedule(currentUserId, scheduleId).fold(
                    onSuccess = { _events.tryEmit("Activity deleted.") },
                    onFailure = { err ->
                        _events.tryEmit(friendlyFirestoreMessage(err, "Failed to delete activity."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    companion object {
        private const val TAG = "StudentManagerVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun calculateBudgetProgress(
            budgets: List<BudgetRecord>,
            transactions: List<TransactionRecord>
        ): List<BudgetProgress> {
            return budgets.map { budget ->
                val spent = transactions
                    .asSequence()
                    .filter { tx ->
                        tx.transactionType == TransactionType.EXPENSE &&
                            tx.category.equals(budget.category, ignoreCase = true) &&
                            tx.date >= budget.startDate &&
                            tx.date <= budget.endDate
                    }
                    .sumOf { it.amount }
                val remaining = budget.amount - spent
                val pct = if (budget.amount > 0.0) ((spent / budget.amount) * 100.0).toFloat() else 0f
                BudgetProgress(
                    budget = budget,
                    spent = spent,
                    remaining = remaining,
                    percentageUsed = pct,
                    isWarning80 = pct >= 80f && spent <= budget.amount,
                    isExceeded = spent > budget.amount
                )
            }
        }

        fun calculateFinanceMetrics(
            transactions: List<TransactionRecord>,
            budgetProgress: List<BudgetProgress>,
            todayIso: String
        ): FinanceDashboardMetrics {
            val monthPrefix = if (todayIso.length >= 7) todayIso.substring(0, 7) else ""
            val totalIncome = transactions
                .filter { it.transactionType == TransactionType.INCOME }
                .sumOf { it.amount }
            val totalExpense = transactions
                .filter { it.transactionType == TransactionType.EXPENSE }
                .sumOf { it.amount }
            val monthlyIncome = transactions
                .filter { it.transactionType == TransactionType.INCOME && it.date.startsWith(monthPrefix) }
                .sumOf { it.amount }
            val monthlyExpense = transactions
                .filter { it.transactionType == TransactionType.EXPENSE && it.date.startsWith(monthPrefix) }
                .sumOf { it.amount }

            val activeBudgets = budgetProgress.filter {
                todayIso >= it.budget.startDate && todayIso <= it.budget.endDate
            }
            val remainingBudget = activeBudgets.sumOf { it.remaining }

            return FinanceDashboardMetrics(
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                availableBalance = totalIncome - totalExpense,
                monthlyIncome = monthlyIncome,
                monthlyExpense = monthlyExpense,
                remainingMonthlyBudget = remainingBudget,
                hasActiveBudgets = activeBudgets.isNotEmpty()
            )
        }

        fun calculateTodayScheduleMetrics(
            schedules: List<ScheduleRecord>,
            todayIso: String,
            currentMinutes: Long
        ): TodayScheduleMetrics {
            val todayList = schedules
                .filter { it.date == todayIso }
                .sortedBy { it.startMinutes }
            val completed = todayList.count { it.completed }
            val remaining = todayList.count { !it.completed }
            val nextUpcoming = todayList.firstOrNull { !it.completed && it.endMinutes > currentMinutes }
                ?: todayList.firstOrNull { !it.completed }

            return TodayScheduleMetrics(
                todayActivities = todayList,
                nextUpcomingActivity = nextUpcoming,
                completedCount = completed,
                remainingCount = remaining
            )
        }

        fun calculateTimeAllocationSummary(schedules: List<ScheduleRecord>): TimeAllocationSummary {
            val total = schedules.sumOf { it.durationMinutes }
            val study = schedules
                .filter { it.category in AppCategories.studyBucketCategories }
                .sumOf { it.durationMinutes }
            val classMins = schedules
                .filter { it.category == "Class" }
                .sumOf { it.durationMinutes }
            val personal = schedules
                .filter { it.category in AppCategories.personalBucketCategories }
                .sumOf { it.durationMinutes }
            val completed = schedules.count { it.completed }
            val pending = schedules.count { !it.completed }

            val breakdown = schedules
                .groupBy { it.category }
                .map { (cat, list) -> CategoryHours(cat, list.sumOf { it.durationMinutes }) }
                .sortedByDescending { it.minutes }

            return TimeAllocationSummary(
                totalMinutes = total,
                studyMinutes = study,
                classMinutes = classMins,
                personalMinutes = personal,
                completedCount = completed,
                pendingCount = pending,
                categoryBreakdown = breakdown
            )
        }
    }
}
