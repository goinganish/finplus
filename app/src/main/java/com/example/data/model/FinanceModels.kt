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

enum class IncomeFrequency(val label: String, val monthlyMultiplier: Double) {
    ONCE("One-time", 1.0),
    WEEKLY("Weekly", 52.0 / 12.0),
    BIWEEKLY("Bi-weekly", 26.0 / 12.0),
    MONTHLY("Monthly", 1.0),
    YEARLY("Yearly", 1.0 / 12.0);

    companion object {
        fun safeFrom(raw: String?): IncomeFrequency =
            entries.firstOrNull { it.name == raw } ?: ONCE
    }
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "FinPulse User",
    val currencySymbol: String = "$",
    val alertThresholdPercent: Long = 80L,
    val dailyReportEnabled: Boolean = true,
    val dailyReportHour: Long = 21L,
    val dailyReportMinute: Long = 0L,
    val seededDefaults: Boolean = true,
    val autoSaveEnabled: Boolean = true,
    val autoSavePercent: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IncomeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val recurring: Boolean = false,
    val frequency: String = IncomeFrequency.ONCE.name,
    val active: Boolean = true,
    val dateEpochMillis: Long = System.currentTimeMillis(),
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun frequencyEnum(): IncomeFrequency = IncomeFrequency.safeFrom(frequency)

    fun monthlyNormalizedCents(): Long {
        if (!active) return 0L
        return if (recurring) {
            (amountCents * frequencyEnum().monthlyMultiplier).toLong()
        } else {
            amountCents
        }
    }
}

@Keep
@IgnoreExtraProperties
data class BudgetCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconKey: String = "category",
    val colorHex: Long = 0xFF0B6E4FL,
    val allocationPercent: Long = 0L,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val categoryId: String = "",
    val categoryName: String = "",
    val dateEpochMillis: Long = System.currentTimeMillis(),
    val note: String? = null,
    val autoCategorized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SmartRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val keyword: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val autoLearned: Boolean = true,
    val matchCount: Long = 1L,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SavingsEntryType(val label: String) {
    AUTO_EXPENSE("Auto-Save"),
    MANUAL_DEPOSIT("Deposit"),
    WITHDRAWAL("Withdrawal");

    companion object {
        fun safeFrom(raw: String?): SavingsEntryType =
            entries.firstOrNull { it.name == raw } ?: MANUAL_DEPOSIT
    }
}

@Keep
@IgnoreExtraProperties
data class SavingsEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val entryType: String = SavingsEntryType.AUTO_EXPENSE.name,
    val percentApplied: Long = 0L,
    val sourceExpenseId: String? = null,
    val dateEpochMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun entryTypeEnum(): SavingsEntryType = SavingsEntryType.safeFrom(entryType)

    fun signedAmountCents(): Long = when (entryTypeEnum()) {
        SavingsEntryType.WITHDRAWAL -> -amountCents
        SavingsEntryType.AUTO_EXPENSE, SavingsEntryType.MANUAL_DEPOSIT -> amountCents
    }
}

data class DefaultCategorySeed(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val allocationPercent: Long,
    val sortOrder: Long
)

object DefaultFinanceData {
    val defaultCategories: List<DefaultCategorySeed> = listOf(
        DefaultCategorySeed("cat_housing", "Housing", "home", 0xFF0B6E4FL, 30L, 0L),
        DefaultCategorySeed("cat_food", "Food & Dining", "restaurant", 0xFFF59E0BL, 15L, 1L),
        DefaultCategorySeed("cat_transport", "Transport", "directions_car", 0xFF2563EBL, 10L, 2L),
        DefaultCategorySeed("cat_utilities", "Utilities", "bolt", 0xFF8B5CF6L, 10L, 3L),
        DefaultCategorySeed("cat_shopping", "Shopping", "shopping_bag", 0xFFEC4899L, 10L, 4L),
        DefaultCategorySeed("cat_entertainment", "Entertainment", "movie", 0xFF06B6D4L, 8L, 5L),
        DefaultCategorySeed("cat_health", "Health", "favorite", 0xFFEF4444L, 7L, 6L),
        DefaultCategorySeed("cat_savings", "Savings", "savings", 0xFF10B981L, 10L, 7L)
    )
}
