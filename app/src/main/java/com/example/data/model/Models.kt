package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense")
}

enum class PriorityLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val university: String = "",
    val department: String = "",
    val currency: String = "ETB",
    val timezone: String = "Africa/Addis_Ababa",
    val darkModeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TransactionType.EXPENSE.name,
    val category: String = "",
    val date: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transactionType: TransactionType
        get() = enumValues<TransactionType>().firstOrNull { it.name == type } ?: TransactionType.EXPENSE
}

@Keep
@IgnoreExtraProperties
data class BudgetRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "",
    val amount: Double = 0.0,
    val startDate: String = "",
    val endDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "",
    val date: String = "",
    val startMinutes: Long = 0L,
    val endMinutes: Long = 60L,
    val priority: String = PriorityLevel.MEDIUM.name,
    val description: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val durationMinutes: Long
        get() = (endMinutes - startMinutes).coerceAtLeast(0L)

    val priorityLevel: PriorityLevel
        get() = enumValues<PriorityLevel>().firstOrNull { it.name == priority } ?: PriorityLevel.MEDIUM
}

data class BudgetProgress(
    val budget: BudgetRecord,
    val spent: Double,
    val remaining: Double,
    val percentageUsed: Float,
    val isWarning80: Boolean,
    val isExceeded: Boolean
)

data class CategoryHours(
    val category: String,
    val minutes: Long
)

data class TimeAllocationSummary(
    val totalMinutes: Long,
    val studyMinutes: Long,
    val classMinutes: Long,
    val personalMinutes: Long,
    val completedCount: Int,
    val pendingCount: Int,
    val categoryBreakdown: List<CategoryHours>
)

object AppCategories {
    val incomeCategories = listOf(
        "Monthly allowance",
        "Family support",
        "Scholarship",
        "Part-time work",
        "Freelancing",
        "Other income"
    )

    val expenseCategories = listOf(
        "Food",
        "Transportation",
        "Accommodation",
        "Education",
        "Internet and mobile data",
        "Clothing",
        "Personal care",
        "Entertainment",
        "Other expenses"
    )

    val activityCategories = listOf(
        "Class",
        "Personal study",
        "Assignment",
        "Project work",
        "Reading",
        "Exercise",
        "Personal activities",
        "Other"
    )

    val studyBucketCategories = setOf(
        "Personal study",
        "Assignment",
        "Project work",
        "Reading"
    )

    val personalBucketCategories = setOf(
        "Exercise",
        "Personal activities",
        "Other"
    )
}
