package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CategorySuggestion
import com.example.data.FinanceRepository
import com.example.data.SmartCategorizer
import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import com.example.data.model.IncomeFrequency
import com.example.data.model.InvestmentAssetClass
import com.example.data.model.InvestmentEntry
import com.example.data.model.InvestmentEntryType
import com.example.data.model.SavingsEntry
import com.example.data.model.SavingsEntryType
import com.example.data.model.SmartRule
import com.example.data.model.UiState
import com.example.data.model.UserSettings
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryBudgetSummary
import com.example.domain.DailyDigestReport
import com.example.domain.FinanceAnalytics
import com.example.domain.InvestmentPortfolioSummary
import com.example.domain.PeriodReport
import com.example.domain.ReportPeriodMode
import com.example.domain.SavingsIntelligence
import com.example.notifications.DailyDigestStore
import com.example.notifications.DailyReportScheduler
import com.example.widget.FinPulseWidgetProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReportFilterState(
    val mode: ReportPeriodMode = ReportPeriodMode.WEEKLY,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null
)

data class BudgetAlertPayload(
    val categoryId: String,
    val categoryName: String,
    val spentCents: Long,
    val limitCents: Long,
    val usagePercent: Float,
    val currencySymbol: String,
    val exceeded: Boolean
)

data class FinanceDashboardState(
    val settings: UserSettings,
    val incomes: List<IncomeEntry>,
    val categories: List<BudgetCategory>,
    val expenses: List<ExpenseEntry>,
    val smartRules: List<SmartRule>,
    val savingsEntries: List<SavingsEntry>,
    val savingsAccountBalanceCents: Long,
    val monthlyAutoSavedCents: Long,
    val monthlyAutoSaveCount: Int,
    val monthlyManualSavedCents: Long,
    val investmentEntries: List<InvestmentEntry>,
    val investmentSummary: InvestmentPortfolioSummary,
    val monthlyPlannedIncomeCents: Long,
    val monthlyTotalSpentCents: Long,
    val totalAllocatedPercent: Long,
    val categorySummaries: List<CategoryBudgetSummary>,
    val reportFilter: ReportFilterState,
    val periodReport: PeriodReport,
    val dailyDigest: DailyDigestReport,
    val savingsIntelligence: SavingsIntelligence
) {
    val currencySymbol: String get() = settings.currencySymbol.ifBlank { "$" }
    val combinedNetWealthCents: Long
        get() = savingsAccountBalanceCents + investmentSummary.totalFairValueCents
    val monthlyRemainingCents: Long
        get() = monthlyPlannedIncomeCents -
            monthlyTotalSpentCents -
            monthlyAutoSavedCents -
            investmentSummary.monthlyDirectAssetBuysCents
    val alertSummaries: List<CategoryBudgetSummary>
        get() = categorySummaries.filter { it.status != BudgetHealthStatus.HEALTHY }
}

class FinanceViewModel(
    private val appContext: Context,
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val initialDisplayName: String?
) : ViewModel() {

    private val _reportFilter = MutableStateFlow(ReportFilterState())
    val reportFilter: StateFlow<ReportFilterState> = _reportFilter.asStateFlow()

    private val _clockTick = MutableStateFlow(System.currentTimeMillis())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _budgetAlerts = MutableSharedFlow<BudgetAlertPayload>(extraBufferCapacity = 4)
    val budgetAlerts: SharedFlow<BudgetAlertPayload> = _budgetAlerts.asSharedFlow()

    private data class CoreStreams(
        val settings: UserSettings,
        val incomes: List<IncomeEntry>,
        val categories: List<BudgetCategory>,
        val expenses: List<ExpenseEntry>,
        val smartRules: List<SmartRule>
    )

    private val coreFlow = combine(
        repository.observeUserSettings(currentUserId),
        repository.observeIncomes(currentUserId),
        repository.observeCategories(currentUserId),
        repository.observeExpenses(currentUserId),
        repository.observeSmartRules(currentUserId)
    ) { settings, incomes, categories, expenses, rules ->
        CoreStreams(
            settings = settings ?: UserSettings(
                userId = currentUserId,
                displayName = initialDisplayName?.takeIf { it.isNotBlank() } ?: "FinPulse User"
            ),
            incomes = incomes,
            categories = categories,
            expenses = expenses,
            smartRules = rules
        )
    }

    val uiState: StateFlow<UiState<FinanceDashboardState>> = combine(
        coreFlow,
        repository.observeSavingsEntries(currentUserId),
        repository.observeInvestmentEntries(currentUserId),
        _reportFilter,
        _clockTick
    ) { core, savingsEntries, investmentEntries, filter, clockNow ->
        val now = maxOf(clockNow, System.currentTimeMillis())
        val monthlyIncome = FinanceAnalytics.computeMonthlyPlannedIncomeCents(core.incomes, now)
        val (monthStart, monthEnd) = FinanceAnalytics.currentMonthBounds(now)
        val monthlySpent = core.expenses
            .filter { it.dateEpochMillis in monthStart..monthEnd }
            .sumOf { it.amountCents }

        val savingsAccountBalance = savingsEntries.sumOf { it.signedAmountCents() }
        val monthSavingsEntries = savingsEntries.filter { it.dateEpochMillis in monthStart..monthEnd }
        val monthlyAutoSaves = monthSavingsEntries.filter { it.entryTypeEnum() == SavingsEntryType.AUTO_EXPENSE }
        val monthlyAutoSaved = monthlyAutoSaves.sumOf { it.amountCents }
        val monthlyManualSaved = monthSavingsEntries
            .filter { it.entryTypeEnum() != SavingsEntryType.AUTO_EXPENSE }
            .sumOf { it.signedAmountCents() }

        val investmentSummary = FinanceAnalytics.computeInvestmentSummary(
            entries = investmentEntries,
            nowMillis = now
        )

        val summaries = FinanceAnalytics.computeCategorySummaries(
            categories = core.categories,
            expenses = core.expenses,
            monthlyIncomeCents = monthlyIncome,
            alertThresholdPercent = core.settings.alertThresholdPercent,
            nowMillis = now
        )

        val report = FinanceAnalytics.computePeriodReport(
            mode = filter.mode,
            customStartMillis = filter.customStartMillis,
            customEndMillis = filter.customEndMillis,
            incomes = core.incomes,
            categories = core.categories,
            expenses = core.expenses,
            nowMillis = now
        )

        val digest = FinanceAnalytics.computeDailyDigest(
            incomes = core.incomes,
            categories = core.categories,
            expenses = core.expenses,
            alertThresholdPercent = core.settings.alertThresholdPercent,
            nowMillis = now
        )

        val savingsIntel = FinanceAnalytics.computeSavingsIntelligence(
            incomes = core.incomes,
            categories = core.categories,
            expenses = core.expenses,
            summaries = summaries,
            alertThresholdPercent = core.settings.alertThresholdPercent,
            currencySymbol = core.settings.currencySymbol.ifBlank { "$" },
            monthlyAutoSavedCents = monthlyAutoSaved,
            monthlyDirectAssetBuysCents = investmentSummary.monthlyDirectAssetBuysCents,
            nowMillis = now
        )

        UiState.Success(
            FinanceDashboardState(
                settings = core.settings,
                incomes = core.incomes,
                categories = core.categories,
                expenses = core.expenses,
                smartRules = core.smartRules,
                savingsEntries = savingsEntries,
                savingsAccountBalanceCents = savingsAccountBalance,
                monthlyAutoSavedCents = monthlyAutoSaved,
                monthlyAutoSaveCount = monthlyAutoSaves.size,
                monthlyManualSavedCents = monthlyManualSaved,
                investmentEntries = investmentEntries,
                investmentSummary = investmentSummary,
                monthlyPlannedIncomeCents = monthlyIncome,
                monthlyTotalSpentCents = monthlySpent,
                totalAllocatedPercent = core.categories.sumOf { it.allocationPercent },
                categorySummaries = summaries,
                reportFilter = filter,
                periodReport = report,
                dailyDigest = digest,
                savingsIntelligence = savingsIntel
            )
        ) as UiState<FinanceDashboardState>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing finance streams", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync finance data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            val result = repository.ensureUserInitialized(initialDisplayName)
            result.onFailure { error ->
                Log.w(TAG, "Initialization warning: ${error.message}")
            }
        }

        // Uncancellable widget & nightly digest synchronizer: uses conflate() instead of
        // Compose LaunchedEffect so rapid Firestore emissions or pressing Home immediately
        // after saving an expense/currency change NEVER cancels the widget update.
        viewModelScope.launch {
            uiState
                .filterIsInstance<UiState.Success<FinanceDashboardState>>()
                .conflate()
                .collect { success ->
                    persistAndRefreshWidget(success.data)
                }
        }
    }

    private suspend fun persistAndRefreshWidget(data: FinanceDashboardState) {
        withContext(Dispatchers.IO) {
            DailyDigestStore.saveSnapshot(
                context = appContext,
                ownerUid = currentUserId,
                digest = data.dailyDigest,
                safeToSpendTodayCents = data.savingsIntelligence.safeToSpendTodayCents,
                monthlyBalanceCents = data.monthlyRemainingCents,
                monthlySpentCents = data.monthlyTotalSpentCents,
                monthlyIncomeCents = data.monthlyPlannedIncomeCents,
                currencySymbol = data.currencySymbol,
                dailyReportEnabled = data.settings.dailyReportEnabled,
                dailyReportHour = data.settings.dailyReportHour.toInt(),
                dailyReportMinute = data.settings.dailyReportMinute.toInt()
            )
            DailyReportScheduler.scheduleDailyReport(
                context = appContext,
                enabled = data.settings.dailyReportEnabled,
                hour = data.settings.dailyReportHour.toInt(),
                minute = data.settings.dailyReportMinute.toInt()
            )
            FinPulseWidgetProvider.refreshAllWidgets(appContext)
        }
    }

    fun forceSyncWidgetNow() {
        val data = currentData()
        viewModelScope.launch {
            if (data != null) {
                persistAndRefreshWidget(data)
            } else {
                FinPulseWidgetProvider.refreshAllWidgets(appContext)
            }
            _snackbarMessage.value = "Home screen widget synced"
        }
    }

    private fun currentData(): FinanceDashboardState? =
        (uiState.value as? UiState.Success)?.data

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun refreshClock() {
        _clockTick.value = System.currentTimeMillis()
    }

    fun selectReportMode(mode: ReportPeriodMode) {
        _reportFilter.value = _reportFilter.value.copy(mode = mode)
    }

    fun selectCustomDateRange(startMillis: Long, endMillis: Long) {
        _reportFilter.value = ReportFilterState(
            mode = ReportPeriodMode.CUSTOM,
            customStartMillis = startMillis,
            customEndMillis = endMillis
        )
    }

    fun suggestCategoryFor(description: String): CategorySuggestion? {
        val data = currentData() ?: return null
        return SmartCategorizer.suggestCategory(
            description = description,
            categories = data.categories,
            rules = data.smartRules
        )
    }

    // --- Income Actions ---

    fun saveIncome(
        id: String?,
        title: String,
        amountCents: Long,
        recurring: Boolean,
        frequency: IncomeFrequency,
        active: Boolean,
        dateEpochMillis: Long,
        note: String?
    ) {
        viewModelScope.launch {
            val result = repository.saveIncome(
                id = id,
                title = title,
                amountCents = amountCents,
                recurring = recurring,
                frequency = frequency,
                active = active,
                dateEpochMillis = dateEpochMillis,
                note = note
            )
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = if (id == null) {
                        if (recurring) "Recurring income saved" else "Income added"
                    } else {
                        "Income updated"
                    }
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not save income" }
            )
        }
    }

    fun toggleIncomeActive(income: IncomeEntry, active: Boolean) {
        viewModelScope.launch {
            repository.toggleIncomeActive(income.id, active).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not update income"
            }
        }
    }

    fun deleteIncome(incomeId: String) {
        viewModelScope.launch {
            repository.deleteIncome(incomeId).fold(
                onSuccess = { _snackbarMessage.value = "Income removed" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete income" }
            )
        }
    }

    // --- Budget Category Actions ---

    fun saveCategory(
        id: String?,
        name: String,
        iconKey: String,
        colorHex: Long,
        allocationPercent: Long
    ) {
        val nextSortOrder = (currentData()?.categories?.size ?: 0).toLong().coerceAtMost(999L)
        viewModelScope.launch {
            val existingSort = currentData()?.categories?.firstOrNull { it.id == id }?.sortOrder
            repository.saveCategory(
                id = id,
                name = name,
                iconKey = iconKey,
                colorHex = colorHex,
                allocationPercent = allocationPercent,
                sortOrder = existingSort ?: nextSortOrder
            ).fold(
                onSuccess = {
                    _snackbarMessage.value = if (id == null) "Category created" else "Category updated"
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not save category" }
            )
        }
    }

    fun updateCategoryAllocation(categoryId: String, allocationPercent: Long) {
        viewModelScope.launch {
            repository.updateCategoryAllocations(mapOf(categoryId to allocationPercent.coerceIn(0L, 100L)))
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update allocation"
                }
        }
    }

    fun autoBalanceCategoriesTo100() {
        val categories = currentData()?.categories ?: return
        if (categories.isEmpty()) return
        val total = categories.sumOf { it.allocationPercent }
        val balanced = mutableMapOf<String, Long>()
        if (total == 0L) {
            val even = 100L / categories.size
            var remainder = 100L - (even * categories.size)
            categories.forEach { cat ->
                val bonus = if (remainder > 0L) { remainder--; 1L } else 0L
                balanced[cat.id] = even + bonus
            }
        } else {
            var running = 0L
            categories.forEachIndexed { index, cat ->
                val scaled = if (index == categories.lastIndex) {
                    (100L - running).coerceIn(0L, 100L)
                } else {
                    ((cat.allocationPercent * 100.0) / total).toLong().coerceIn(0L, 100L)
                }
                running += scaled
                balanced[cat.id] = scaled
            }
        }
        viewModelScope.launch {
            repository.updateCategoryAllocations(balanced).fold(
                onSuccess = { _snackbarMessage.value = "Allocations balanced to 100%" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not balance allocations" }
            )
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId).fold(
                onSuccess = { _snackbarMessage.value = "Category deleted" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete category" }
            )
        }
    }

    // --- Expense Actions + Budget Threshold Evaluation ---

    fun saveExpense(
        id: String?,
        title: String,
        amountCents: Long,
        category: BudgetCategory,
        dateEpochMillis: Long,
        note: String?,
        autoCategorized: Boolean,
        preferredAssetClass: InvestmentAssetClass? = null
    ) {
        val snapshot = currentData()
        val existingRules = snapshot?.smartRules.orEmpty()
        val autoSaveEnabled = snapshot?.settings?.autoSaveEnabled ?: true
        val autoSavePercent = snapshot?.settings?.autoSavePercent ?: 10L
        val symbol = snapshot?.currencySymbol ?: "$"
        val isSavingsCat = FinanceAnalytics.isSavingsCategory(category)
        val isInvestCat = FinanceAnalytics.isInvestmentCategory(category)
        viewModelScope.launch {
            val result = repository.saveExpense(
                id = id,
                title = title,
                amountCents = amountCents,
                categoryId = category.id,
                categoryName = category.name,
                dateEpochMillis = dateEpochMillis,
                note = note,
                autoCategorized = autoCategorized,
                existingRules = existingRules,
                autoSaveEnabled = autoSaveEnabled,
                autoSavePercent = autoSavePercent,
                isSavingsCategory = isSavingsCat,
                isInvestmentCategory = isInvestCat,
                preferredAssetClass = preferredAssetClass
            )
            result.fold(
                onSuccess = { autoSavedCents ->
                    evaluateBudgetAlertAfterExpense(
                        snapshot = snapshot,
                        editedExpenseId = id,
                        category = category,
                        newAmountCents = amountCents,
                        dateEpochMillis = dateEpochMillis
                    )
                    _snackbarMessage.value = when {
                        id == null && isInvestCat ->
                            "Capitalized into Investment Assets (${FinanceAnalytics.formatCurrency(amountCents, symbol)})"
                        id == null && autoSavedCents > 0L ->
                            "Logged ${category.name} • +${FinanceAnalytics.formatCurrency(autoSavedCents, symbol)} auto-saved (${autoSavePercent}%)"
                        id == null ->
                            "Logged ${category.name} expense • Smart rule learned"
                        isInvestCat ->
                            "Expense updated • Investment Asset synced"
                        autoSavedCents > 0L ->
                            "Expense updated • Auto-save synced (${FinanceAnalytics.formatCurrency(autoSavedCents, symbol)})"
                        else ->
                            "Expense updated"
                    }
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not save expense" }
            )
        }
    }

    private fun evaluateBudgetAlertAfterExpense(
        snapshot: FinanceDashboardState?,
        editedExpenseId: String?,
        category: BudgetCategory,
        newAmountCents: Long,
        dateEpochMillis: Long
    ) {
        if (snapshot == null) return
        val (monthStart, monthEnd) = FinanceAnalytics.currentMonthBounds()
        if (dateEpochMillis !in monthStart..monthEnd) return

        val monthlyIncome = snapshot.monthlyPlannedIncomeCents
        val limitCents = ((monthlyIncome * category.allocationPercent) / 100.0).toLong()
        if (limitCents <= 0L) return

        val previousMonthSpent = snapshot.expenses
            .filter {
                it.categoryId == category.id &&
                    it.id != editedExpenseId &&
                    it.dateEpochMillis in monthStart..monthEnd
            }
            .sumOf { it.amountCents }

        val projectedSpent = previousMonthSpent + newAmountCents
        val usagePercent = (projectedSpent.toFloat() / limitCents.toFloat()) * 100f
        val threshold = snapshot.settings.alertThresholdPercent.toFloat()

        if (usagePercent >= threshold) {
            _budgetAlerts.tryEmit(
                BudgetAlertPayload(
                    categoryId = category.id,
                    categoryName = category.name,
                    spentCents = projectedSpent,
                    limitCents = limitCents,
                    usagePercent = usagePercent,
                    currencySymbol = snapshot.currencySymbol,
                    exceeded = projectedSpent >= limitCents
                )
            )
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId).fold(
                onSuccess = { _snackbarMessage.value = "Expense deleted" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete expense" }
            )
        }
    }

    // --- Smart Rules Actions ---

    fun saveSmartRule(
        id: String?,
        keyword: String,
        category: BudgetCategory,
        autoLearned: Boolean = false,
        enabled: Boolean = true
    ) {
        viewModelScope.launch {
            repository.saveSmartRule(
                id = id,
                keyword = keyword,
                categoryId = category.id,
                categoryName = category.name,
                autoLearned = autoLearned,
                enabled = enabled
            ).fold(
                onSuccess = { _snackbarMessage.value = "Smart rule saved" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not save rule" }
            )
        }
    }

    fun toggleSmartRule(rule: SmartRule, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSmartRule(rule.id, enabled).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not update rule"
            }
        }
    }

    fun deleteSmartRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteSmartRule(ruleId).fold(
                onSuccess = { _snackbarMessage.value = "Smart rule removed" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete rule" }
            )
        }
    }

    // --- Savings Account Actions ---

    fun saveManualSavingsEntry(
        title: String,
        amountCents: Long,
        entryType: SavingsEntryType,
        dateEpochMillis: Long = System.currentTimeMillis()
    ) {
        val symbol = currentData()?.currencySymbol ?: "$"
        viewModelScope.launch {
            repository.saveManualSavingsEntry(
                title = title,
                amountCents = amountCents,
                entryType = entryType,
                dateEpochMillis = dateEpochMillis
            ).fold(
                onSuccess = {
                    val formatted = FinanceAnalytics.formatCurrency(amountCents, symbol)
                    _snackbarMessage.value = if (entryType == SavingsEntryType.WITHDRAWAL) {
                        "Withdrew $formatted from Savings Account"
                    } else {
                        "Added $formatted to Savings Account"
                    }
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not save savings entry" }
            )
        }
    }

    fun deleteSavingsEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteSavingsEntry(entryId).fold(
                onSuccess = { _snackbarMessage.value = "Savings entry removed" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete entry" }
            )
        }
    }

    // --- Investment Asset Account Actions (IFRS / IAS 7) ---

    fun saveInvestmentEntry(
        id: String?,
        title: String,
        assetClass: InvestmentAssetClass,
        entryType: InvestmentEntryType,
        amountCents: Long,
        currentValueCents: Long,
        dateEpochMillis: Long,
        note: String?,
        recordAsExpense: Boolean = false
    ) {
        val snapshot = currentData()
        val symbol = snapshot?.currencySymbol ?: "$"
        if (id == null && recordAsExpense && entryType == InvestmentEntryType.ASSET_BUY) {
            val investCategory = snapshot?.categories?.firstOrNull { FinanceAnalytics.isInvestmentCategory(it) }
            if (investCategory != null) {
                saveExpense(
                    id = null,
                    title = title,
                    amountCents = amountCents,
                    category = investCategory,
                    dateEpochMillis = dateEpochMillis,
                    note = note,
                    autoCategorized = false,
                    preferredAssetClass = assetClass
                )
                return
            }
        }
        viewModelScope.launch {
            repository.saveInvestmentEntry(
                id = id,
                title = title,
                assetClass = assetClass,
                entryType = entryType,
                amountCents = amountCents,
                currentValueCents = currentValueCents,
                dateEpochMillis = dateEpochMillis,
                note = note
            ).fold(
                onSuccess = {
                    val formatted = FinanceAnalytics.formatCurrency(currentValueCents, symbol)
                    _snackbarMessage.value = when {
                        id != null -> "Investment updated • Fair value $formatted"
                        entryType == InvestmentEntryType.DIVIDEND_GAIN -> "Logged dividend/yield (+$formatted)"
                        entryType == InvestmentEntryType.ASSET_SELL -> "Recorded asset disposal ($formatted)"
                        else -> "Added ${assetClass.label} asset ($formatted)"
                    }
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not save investment" }
            )
        }
    }

    fun deleteInvestmentEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteInvestmentEntry(entryId).fold(
                onSuccess = { _snackbarMessage.value = "Investment entry removed" },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not delete investment" }
            )
        }
    }

    // --- Settings Actions ---

    fun updateSettings(
        currencySymbol: String? = null,
        alertThresholdPercent: Long? = null,
        dailyReportEnabled: Boolean? = null,
        dailyReportHour: Long? = null,
        dailyReportMinute: Long? = null,
        autoSaveEnabled: Boolean? = null,
        autoSavePercent: Long? = null
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                currencySymbol = currencySymbol,
                alertThresholdPercent = alertThresholdPercent,
                dailyReportEnabled = dailyReportEnabled,
                dailyReportHour = dailyReportHour,
                dailyReportMinute = dailyReportMinute,
                autoSaveEnabled = autoSaveEnabled,
                autoSavePercent = autoSavePercent
            ).fold(
                onSuccess = {
                    _snackbarMessage.value = when {
                        autoSaveEnabled != null && autoSavePercent == null ->
                            if (autoSaveEnabled) "Auto-save enabled" else "Auto-save paused"
                        autoSavePercent != null ->
                            "Auto-save rule set to ${autoSavePercent}%"
                        else -> "Preferences saved"
                    }
                },
                onFailure = { _snackbarMessage.value = it.localizedMessage ?: "Could not update settings" }
            )
        }
    }

    private companion object {
        const val TAG = "FinanceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
