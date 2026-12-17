package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.BudgetCategory
import com.example.data.model.DefaultFinanceData
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import com.example.data.model.IncomeFrequency
import com.example.data.model.SmartRule
import com.example.data.model.UserSettings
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

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Real-time Observers ---

    fun observeUserSettings(userId: String): Flow<UserSettings?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeIncomes(userId: String): Flow<List<IncomeEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/incomes"
        emitAll(
            userDoc(userId).collection("incomes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IncomeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateEpochMillis }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<List<BudgetCategory>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/categories"
        emitAll(
            userDoc(userId).collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BudgetCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortOrder }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeExpenses(userId: String): Flow<List<ExpenseEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/expenses"
        emitAll(
            userDoc(userId).collection("expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateEpochMillis }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeSmartRules(userId: String): Flow<List<SmartRule>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/smart_rules"
        emitAll(
            userDoc(userId).collection("smart_rules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SmartRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<SmartRule> { it.autoLearned }
                            .thenByDescending { it.matchCount }
                            .thenBy { it.keyword }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- Initialization (First Sign-In Default Seeding) ---

    suspend fun ensureUserInitialized(displayName: String?): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val profileRef = userDoc(uid)
            path = profileRef.path
            val snapshot = profileRef.get().await()
            val safeName = (displayName?.trim()?.take(80)).takeUnless { it.isNullOrBlank() }
                ?: "FinPulse User"

            if (!snapshot.exists()) {
                val batch = db.batch()
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "currencySymbol" to "$",
                    "alertThresholdPercent" to 80L,
                    "dailyReportEnabled" to true,
                    "dailyReportHour" to 21L,
                    "dailyReportMinute" to 0L,
                    "seededDefaults" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(profileRef, profilePayload)

                val categoriesCol = profileRef.collection("categories")
                DefaultFinanceData.defaultCategories.forEach { seed ->
                    val catRef = categoriesCol.document(seed.id)
                    batch.set(
                        catRef,
                        mapOf(
                            "userId" to uid,
                            "name" to seed.name,
                            "iconKey" to seed.iconKey,
                            "colorHex" to seed.colorHex,
                            "allocationPercent" to seed.allocationPercent,
                            "sortOrder" to seed.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                // Ensure categories exist if user cleared them and hasn't seeded
                val catsSnap = profileRef.collection("categories").limit(1).get().await()
                val seeded = snapshot.getBoolean("seededDefaults") ?: false
                if (catsSnap.isEmpty && !seeded) {
                    val batch = db.batch()
                    val categoriesCol = profileRef.collection("categories")
                    DefaultFinanceData.defaultCategories.forEach { seed ->
                        batch.set(
                            categoriesCol.document(seed.id),
                            mapOf(
                                "userId" to uid,
                                "name" to seed.name,
                                "iconKey" to seed.iconKey,
                                "colorHex" to seed.colorHex,
                                "allocationPercent" to seed.allocationPercent,
                                "sortOrder" to seed.sortOrder,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.update(
                        profileRef,
                        mapOf(
                            "seededDefaults" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- UserSettings Mutations ---

    suspend fun updateSettings(
        currencySymbol: String? = null,
        alertThresholdPercent: Long? = null,
        dailyReportEnabled: Boolean? = null,
        dailyReportHour: Long? = null,
        dailyReportMinute: Long? = null
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            currencySymbol?.let { sym ->
                val clean = sym.trim().take(5)
                require(clean.isNotEmpty()) { "Currency symbol cannot be empty" }
                updates["currencySymbol"] = clean
            }
            alertThresholdPercent?.let { pct ->
                require(pct in 50L..99L) { "Alert threshold must be between 50% and 99%" }
                updates["alertThresholdPercent"] = pct
            }
            dailyReportEnabled?.let { updates["dailyReportEnabled"] = it }
            dailyReportHour?.let { hr ->
                require(hr in 0L..23L) { "Hour must be 0..23" }
                updates["dailyReportHour"] = hr
            }
            dailyReportMinute?.let { min ->
                require(min in 0L..59L) { "Minute must be 0..59" }
                updates["dailyReportMinute"] = min
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Income CRUD ---

    suspend fun saveIncome(
        id: String?,
        title: String,
        amountCents: Long,
        recurring: Boolean,
        frequency: IncomeFrequency,
        active: Boolean,
        dateEpochMillis: Long,
        note: String?
    ): Result<Unit> {
        var path = "users/unauthenticated/incomes"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Income title is required" }
            require(amountCents in 1L..100_000_000_000L) { "Amount must be greater than 0" }
            require(dateEpochMillis > 0L) { "Valid date is required" }
            val resolvedFreq = if (recurring && frequency == IncomeFrequency.ONCE) {
                IncomeFrequency.MONTHLY
            } else if (!recurring) {
                IncomeFrequency.ONCE
            } else {
                frequency
            }
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }

            val col = userDoc(uid).collection("incomes")
            if (id.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "amountCents" to amountCents,
                    "recurring" to recurring,
                    "frequency" to resolvedFreq.name,
                    "active" to active,
                    "dateEpochMillis" to dateEpochMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote != null) payload["note"] = cleanNote
                docRef.set(payload).await()
            } else {
                val docRef = col.document(id)
                path = docRef.path
                val updates = mutableMapOf<String, Any?>(
                    "title" to cleanTitle,
                    "amountCents" to amountCents,
                    "recurring" to recurring,
                    "frequency" to resolvedFreq.name,
                    "active" to active,
                    "dateEpochMillis" to dateEpochMillis,
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleIncomeActive(incomeId: String, active: Boolean): Result<Unit> {
        var path = "users/unauthenticated/incomes/$incomeId"
        return try {
            val uid = requireUserId()
            require(incomeId.isNotBlank()) { "Income ID required" }
            val docRef = userDoc(uid).collection("incomes").document(incomeId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "active" to active,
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

    suspend fun deleteIncome(incomeId: String): Result<Unit> {
        var path = "users/unauthenticated/incomes/$incomeId"
        return try {
            val uid = requireUserId()
            require(incomeId.isNotBlank()) { "Income ID required" }
            val docRef = userDoc(uid).collection("incomes").document(incomeId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Budget Categories & Percentage Allocation CRUD ---

    suspend fun saveCategory(
        id: String?,
        name: String,
        iconKey: String,
        colorHex: Long,
        allocationPercent: Long,
        sortOrder: Long
    ): Result<Unit> {
        var path = "users/unauthenticated/categories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            val cleanIcon = iconKey.trim().take(40).ifEmpty { "category" }
            require(cleanName.isNotEmpty()) { "Category name is required" }
            require(allocationPercent in 0L..100L) { "Allocation must be 0% to 100%" }
            require(sortOrder in 0L..1000L) { "Sort order out of bounds" }

            val col = userDoc(uid).collection("categories")
            if (id.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "iconKey" to cleanIcon,
                        "colorHex" to colorHex,
                        "allocationPercent" to allocationPercent,
                        "sortOrder" to sortOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "iconKey" to cleanIcon,
                        "colorHex" to colorHex,
                        "allocationPercent" to allocationPercent,
                        "sortOrder" to sortOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCategoryAllocations(allocations: Map<String, Long>): Result<Unit> {
        var path = "users/unauthenticated/categories"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("categories")
            path = col.path
            val batch = db.batch()
            allocations.forEach { (catId, pct) ->
                if (catId.isNotBlank() && pct in 0L..100L) {
                    batch.update(
                        col.document(catId),
                        mapOf(
                            "allocationPercent" to pct,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        var path = "users/unauthenticated/categories/$categoryId"
        return try {
            val uid = requireUserId()
            require(categoryId.isNotBlank()) { "Category ID required" }
            val docRef = userDoc(uid).collection("categories").document(categoryId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Expense CRUD & Automatic Smart Rule Learning ---

    suspend fun saveExpense(
        id: String?,
        title: String,
        amountCents: Long,
        categoryId: String,
        categoryName: String,
        dateEpochMillis: Long,
        note: String?,
        autoCategorized: Boolean,
        existingRules: List<SmartRule>
    ): Result<Unit> {
        var path = "users/unauthenticated/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanCatName = categoryName.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Description is required" }
            require(amountCents in 1L..100_000_000_000L) { "Amount must be greater than 0" }
            require(categoryId.isNotBlank()) { "Category is required" }
            require(cleanCatName.isNotEmpty()) { "Category name is required" }
            require(dateEpochMillis > 0L) { "Valid date is required" }
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }

            val col = userDoc(uid).collection("expenses")
            if (id.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "amountCents" to amountCents,
                    "categoryId" to categoryId,
                    "categoryName" to cleanCatName,
                    "dateEpochMillis" to dateEpochMillis,
                    "autoCategorized" to autoCategorized,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote != null) payload["note"] = cleanNote
                docRef.set(payload).await()
            } else {
                val docRef = col.document(id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "amountCents" to amountCents,
                        "categoryId" to categoryId,
                        "categoryName" to cleanCatName,
                        "dateEpochMillis" to dateEpochMillis,
                        "note" to cleanNote,
                        "autoCategorized" to autoCategorized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Train smart rule automatically from this categorized expense
            learnFromExpenseInternal(
                uid = uid,
                description = cleanTitle,
                categoryId = categoryId,
                categoryName = cleanCatName,
                existingRules = existingRules
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun learnFromExpenseInternal(
        uid: String,
        description: String,
        categoryId: String,
        categoryName: String,
        existingRules: List<SmartRule>
    ) {
        val keyword = SmartCategorizer.extractLearnableKeyword(description) ?: return
        val rulesCol = userDoc(uid).collection("smart_rules")
        val existingRule = existingRules.firstOrNull {
            it.keyword.equals(keyword, ignoreCase = true)
        }

        try {
            if (existingRule != null) {
                // Do not overwrite disabled user-crafted rules; update learned count or category
                if (!existingRule.autoLearned && existingRule.categoryId != categoryId) {
                    return
                }
                val nextCount = if (existingRule.categoryId == categoryId) {
                    (existingRule.matchCount + 1L).coerceAtMost(1_000_000L)
                } else {
                    1L
                }
                rulesCol.document(existingRule.id).update(
                    mapOf(
                        "categoryId" to categoryId,
                        "categoryName" to categoryName,
                        "matchCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = rulesCol.document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "keyword" to keyword,
                        "categoryId" to categoryId,
                        "categoryName" to categoryName,
                        "autoLearned" to true,
                        "matchCount" to 1L,
                        "enabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Learning is secondary to saving the expense; log cleanly without failing the save
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/smart_rules")
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var path = "users/unauthenticated/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank()) { "Expense ID required" }
            val docRef = userDoc(uid).collection("expenses").document(expenseId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Smart Rules CRUD ---

    suspend fun saveSmartRule(
        id: String?,
        keyword: String,
        categoryId: String,
        categoryName: String,
        autoLearned: Boolean,
        enabled: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated/smart_rules"
        return try {
            val uid = requireUserId()
            val cleanKeyword = SmartCategorizer.normalizeInput(keyword).take(80)
            val cleanCatName = categoryName.trim().take(60)
            require(cleanKeyword.isNotEmpty()) { "Keyword is required" }
            require(categoryId.isNotBlank()) { "Category is required" }
            require(cleanCatName.isNotEmpty()) { "Category name is required" }

            val col = userDoc(uid).collection("smart_rules")
            if (id.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "keyword" to cleanKeyword,
                        "categoryId" to categoryId,
                        "categoryName" to cleanCatName,
                        "autoLearned" to autoLearned,
                        "matchCount" to 1L,
                        "enabled" to enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "keyword" to cleanKeyword,
                        "categoryId" to categoryId,
                        "categoryName" to cleanCatName,
                        "autoLearned" to autoLearned,
                        "enabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSmartRule(ruleId: String, enabled: Boolean): Result<Unit> {
        var path = "users/unauthenticated/smart_rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank()) { "Rule ID required" }
            val docRef = userDoc(uid).collection("smart_rules").document(ruleId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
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

    suspend fun deleteSmartRule(ruleId: String): Result<Unit> {
        var path = "users/unauthenticated/smart_rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank()) { "Rule ID required" }
            val docRef = userDoc(uid).collection("smart_rules").document(ruleId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
