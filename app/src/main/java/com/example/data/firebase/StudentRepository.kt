package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.BudgetRecord
import com.example.data.model.PriorityLevel
import com.example.data.model.ScheduleRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.util.DateTimeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class StudentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun ensureSameUser(userId: String): String {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in account changed. Refusing cross-user operation." }
        return uid
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            ensureSameUser(uid)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = (user.displayName?.trim()?.take(80))
                    ?.takeIf { it.isNotBlank() } ?: "Student"
                val safeEmail = (user.email?.trim()?.take(120))
                    ?.takeIf { it.length >= 3 } ?: "student@university.edu"
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to safeEmail,
                    "university" to "",
                    "department" to "",
                    "currency" to "ETB",
                    "timezone" to "Africa/Addis_Ababa",
                    "darkModeEnabled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = ensureSameUser(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun updateUserProfile(
        userId: String,
        fullName: String,
        university: String,
        department: String,
        darkModeEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = ensureSameUser(userId)
            val cleanName = fullName.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 80) {
                "Full name must be between 1 and 80 characters."
            }
            val cleanUni = university.trim()
            val cleanDept = department.trim()
            require(cleanUni.length <= 100 && cleanDept.length <= 100) {
                "University and department must be 100 characters or less."
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to cleanName,
                    "university" to cleanUni,
                    "department" to cleanDept,
                    "darkModeEnabled" to darkModeEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDarkMode(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = ensureSameUser(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "darkModeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Transactions ---

    fun observeTransactions(userId: String): Flow<List<TransactionRecord>> = flow {
        val uid = ensureSameUser(userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveTransaction(
        userId: String,
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: String,
        date: String,
        description: String
    ): Result<Unit> {
        val collectionPath = "users/$userId/transactions"
        var targetPath = collectionPath
        return try {
            val uid = ensureSameUser(userId)
            val cleanTitle = title.trim()
            val cleanCategory = category.trim()
            val cleanDate = date.trim()
            val cleanDescription = description.trim()

            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 100) {
                "Please enter a title (1 to 100 characters)."
            }
            require(amount > 0.0 && amount <= 100_000_000.0) {
                "Amount must be greater than zero."
            }
            require(cleanCategory.isNotEmpty() && cleanCategory.length <= 50) {
                "Please select a valid category."
            }
            require(DateTimeUtils.isValidIsoDate(cleanDate)) {
                "Please enter a valid date (YYYY-MM-DD)."
            }
            require(cleanDescription.length <= 300) {
                "Description cannot exceed 300 characters."
            }

            val colRef = db.collection("users").document(uid).collection("transactions")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                targetPath = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "amount" to amount,
                    "type" to type.name,
                    "category" to cleanCategory,
                    "date" to cleanDate,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDescription.isNotEmpty()) {
                    payload["description"] = cleanDescription
                }
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(existingId)
                targetPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "amount" to amount,
                        "type" to type.name,
                        "category" to cleanCategory,
                        "date" to cleanDate,
                        "description" to cleanDescription,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                targetPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = ensureSameUser(userId)
            require(transactionId.isNotBlank()) { "Transaction ID cannot be blank." }
            db.collection("users").document(uid).collection("transactions")
                .document(transactionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Budgets ---

    fun observeBudgets(userId: String): Flow<List<BudgetRecord>> = flow {
        val uid = ensureSameUser(userId)
        val path = "users/$uid/budgets"
        emitAll(
            db.collection("users").document(uid).collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BudgetRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveBudget(
        userId: String,
        existingId: String?,
        name: String,
        category: String,
        amount: Double,
        startDate: String,
        endDate: String
    ): Result<Unit> {
        val collectionPath = "users/$userId/budgets"
        var targetPath = collectionPath
        return try {
            val uid = ensureSameUser(userId)
            val cleanName = name.trim()
            val cleanCategory = category.trim()
            val cleanStart = startDate.trim()
            val cleanEnd = endDate.trim()

            require(cleanName.isNotEmpty() && cleanName.length <= 80) {
                "Budget name must be between 1 and 80 characters."
            }
            require(cleanCategory.isNotEmpty() && cleanCategory.length <= 50) {
                "Please select an expense category."
            }
            require(amount > 0.0 && amount <= 100_000_000.0) {
                "Budget amount must be greater than zero."
            }
            require(DateTimeUtils.isValidIsoDate(cleanStart) && DateTimeUtils.isValidIsoDate(cleanEnd)) {
                "Please select valid start and end dates."
            }
            require(cleanEnd >= cleanStart) {
                "End date must be on or after the start date."
            }

            val colRef = db.collection("users").document(uid).collection("budgets")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                targetPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "category" to cleanCategory,
                        "amount" to amount,
                        "startDate" to cleanStart,
                        "endDate" to cleanEnd,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = colRef.document(existingId)
                targetPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "category" to cleanCategory,
                        "amount" to amount,
                        "startDate" to cleanStart,
                        "endDate" to cleanEnd,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                targetPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        val path = "users/$userId/budgets/$budgetId"
        return try {
            val uid = ensureSameUser(userId)
            require(budgetId.isNotBlank()) { "Budget ID cannot be blank." }
            db.collection("users").document(uid).collection("budgets")
                .document(budgetId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Schedules ---

    fun observeSchedules(userId: String): Flow<List<ScheduleRecord>> = flow {
        val uid = ensureSameUser(userId)
        val path = "users/$uid/schedules"
        emitAll(
            db.collection("users").document(uid).collection("schedules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveSchedule(
        userId: String,
        existingId: String?,
        title: String,
        category: String,
        date: String,
        startMinutes: Long,
        endMinutes: Long,
        priority: PriorityLevel,
        description: String,
        completed: Boolean
    ): Result<Unit> {
        val collectionPath = "users/$userId/schedules"
        var targetPath = collectionPath
        return try {
            val uid = ensureSameUser(userId)
            val cleanTitle = title.trim()
            val cleanCategory = category.trim()
            val cleanDate = date.trim()
            val cleanDescription = description.trim()

            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 100) {
                "Activity title must be between 1 and 100 characters."
            }
            require(cleanCategory.isNotEmpty() && cleanCategory.length <= 50) {
                "Please select an activity category."
            }
            require(DateTimeUtils.isValidIsoDate(cleanDate)) {
                "Please choose a valid date."
            }
            require(startMinutes in 0L until 1440L) {
                "Start time is out of range."
            }
            require(endMinutes in (startMinutes + 1)..1440L) {
                "End time must be later than start time."
            }
            require(cleanDescription.length <= 300) {
                "Description cannot exceed 300 characters."
            }

            val colRef = db.collection("users").document(uid).collection("schedules")
            if (existingId.isNullOrBlank()) {
                val docRef = colRef.document()
                targetPath = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to cleanCategory,
                    "date" to cleanDate,
                    "startMinutes" to startMinutes,
                    "endMinutes" to endMinutes,
                    "priority" to priority.name,
                    "completed" to completed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDescription.isNotEmpty()) {
                    payload["description"] = cleanDescription
                }
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(existingId)
                targetPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "date" to cleanDate,
                        "startMinutes" to startMinutes,
                        "endMinutes" to endMinutes,
                        "priority" to priority.name,
                        "description" to cleanDescription,
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                targetPath
            )
            Result.failure(e)
        }
    }

    suspend fun toggleScheduleCompleted(
        userId: String,
        scheduleId: String,
        completed: Boolean
    ): Result<Unit> {
        val path = "users/$userId/schedules/$scheduleId"
        return try {
            val uid = ensureSameUser(userId)
            require(scheduleId.isNotBlank()) { "Schedule ID cannot be blank." }
            db.collection("users").document(uid).collection("schedules")
                .document(scheduleId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSchedule(userId: String, scheduleId: String): Result<Unit> {
        val path = "users/$userId/schedules/$scheduleId"
        return try {
            val uid = ensureSameUser(userId)
            require(scheduleId.isNotBlank()) { "Schedule ID cannot be blank." }
            db.collection("users").document(uid).collection("schedules")
                .document(scheduleId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
