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

enum class InvestmentAssetClass(
    val label: String,
    val ifrsTag: String,
    val colorHex: Long
) {
    EQUITIES("Stocks & ETFs", "IFRS 9 Equity", 0xFF6366F1L),
    MUTUAL_FUNDS("Mutual Funds / SIP", "Managed Fund", 0xFF0EA5E9L),
    FIXED_INCOME("Bonds & FD", "Amortized Cost", 0xFF10B981L),
    COMMODITIES("Gold & Commodities", "Commodity Asset", 0xFFF59E0BL),
    REAL_ESTATE("Real Estate / REIT", "IAS 40 Property", 0xFFEC4899L),
    RETIREMENT("Retirement / Pension", "Long-Term Fund", 0xFF8B5CF6L),
    CRYPTO("Digital Assets", "Intangible Asset", 0xFF06B6D4L),
    OTHER_ASSET("Other Asset", "Financial Asset", 0xFF14B8A6L);

    companion object {
        fun safeFrom(raw: String?): InvestmentAssetClass =
            entries.firstOrNull { it.name == raw } ?: EQUITIES
    }
}

enum class InvestmentEntryType(
    val label: String,
    val accountingBadge: String
) {
    ASSET_BUY("Asset Purchase", "Asset • IAS 7"),
    EXPENSE_LINKED("Invested via Expense", "Capitalized Expense"),
    DIVIDEND_GAIN("Dividend / Yield", "Return • IFRS 9"),
    ASSET_SELL("Asset Disposal", "Disposal • IAS 7");

    companion object {
        fun safeFrom(raw: String?): InvestmentEntryType =
            entries.firstOrNull { it.name == raw } ?: ASSET_BUY
    }
}

@Keep
@IgnoreExtraProperties
data class InvestmentEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val assetClass: String = InvestmentAssetClass.EQUITIES.name,
    val entryType: String = InvestmentEntryType.ASSET_BUY.name,
    val amountCents: Long = 0L,
    val currentValueCents: Long = 0L,
    val sourceExpenseId: String? = null,
    val note: String? = null,
    val dateEpochMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun assetClassEnum(): InvestmentAssetClass = InvestmentAssetClass.safeFrom(assetClass)

    fun entryTypeEnum(): InvestmentEntryType = InvestmentEntryType.safeFrom(entryType)

    fun signedCostBasisCents(): Long = when (entryTypeEnum()) {
        InvestmentEntryType.ASSET_BUY, InvestmentEntryType.EXPENSE_LINKED -> amountCents
        InvestmentEntryType.DIVIDEND_GAIN -> 0L
        InvestmentEntryType.ASSET_SELL -> -amountCents
    }

    fun signedFairValueCents(): Long = when (entryTypeEnum()) {
        InvestmentEntryType.ASSET_BUY, InvestmentEntryType.EXPENSE_LINKED, InvestmentEntryType.DIVIDEND_GAIN ->
            currentValueCents
        InvestmentEntryType.ASSET_SELL -> -currentValueCents
    }

    fun unrealizedGainCents(): Long = when (entryTypeEnum()) {
        InvestmentEntryType.ASSET_BUY, InvestmentEntryType.EXPENSE_LINKED ->
            currentValueCents - amountCents
        InvestmentEntryType.DIVIDEND_GAIN -> currentValueCents
        InvestmentEntryType.ASSET_SELL -> 0L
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
        DefaultCategorySeed("cat_housing", "Housing", "home", 0xFF0B6E4FL, 25L, 0L),
        DefaultCategorySeed("cat_food", "Food & Dining", "restaurant", 0xFFF59E0BL, 15L, 1L),
        DefaultCategorySeed("cat_transport", "Transport", "directions_car", 0xFF2563EBL, 10L, 2L),
        DefaultCategorySeed("cat_utilities", "Utilities", "bolt", 0xFF8B5CF6L, 10L, 3L),
        DefaultCategorySeed("cat_shopping", "Shopping", "shopping_bag", 0xFFEC4899L, 8L, 4L),
        DefaultCategorySeed("cat_entertainment", "Entertainment", "movie", 0xFF06B6D4L, 6L, 5L),
        DefaultCategorySeed("cat_health", "Health", "favorite", 0xFFEF4444L, 6L, 6L),
        DefaultCategorySeed("cat_savings", "Savings", "savings", 0xFF10B981L, 10L, 7L),
        DefaultCategorySeed("cat_investments", "Investments", "trending_up", 0xFF6366F1L, 10L, 8L)
    )
}
