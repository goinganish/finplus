package com.example.domain

import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import com.example.data.model.InvestmentAssetClass
import com.example.data.model.InvestmentEntry
import com.example.data.model.InvestmentEntryType
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt

enum class BudgetHealthStatus {
    HEALTHY,
    NEAR_LIMIT,
    EXCEEDED
}

data class CategoryBudgetSummary(
    val category: BudgetCategory,
    val plannedLimitCents: Long,
    val spentCents: Long,
    val usagePercent: Float,
    val status: BudgetHealthStatus
) {
    val remainingCents: Long get() = plannedLimitCents - spentCents
}

enum class ReportPeriodMode {
    WEEKLY,
    MONTHLY,
    CUSTOM
}

data class TrendBarPoint(
    val label: String,
    val amountCents: Long,
    val isToday: Boolean = false
)

data class CategorySpendSlice(
    val categoryId: String,
    val categoryName: String,
    val colorHex: Long,
    val iconKey: String,
    val spentCents: Long,
    val sharePercent: Float,
    val plannedLimitCents: Long
)

data class PeriodReport(
    val startMillis: Long,
    val endMillis: Long,
    val rangeLabel: String,
    val totalSpentCents: Long,
    val totalIncomeCents: Long,
    val netCents: Long,
    val dailyAverageCents: Long,
    val transactionCount: Int,
    val categorySlices: List<CategorySpendSlice>,
    val trendPoints: List<TrendBarPoint>,
    val topExpenses: List<ExpenseEntry>
)

data class DailyDigestReport(
    val dateLabel: String,
    val todaySpentCents: Long,
    val dailyTargetCents: Long,
    val remainingDailyCents: Long,
    val todayExpenses: List<ExpenseEntry>,
    val topCategoryName: String,
    val topCategorySpentCents: Long,
    val nearLimitCategories: List<CategoryBudgetSummary>,
    val exceededCategories: List<CategoryBudgetSummary>,
    val monthlySpentCents: Long,
    val monthlyBudgetCents: Long
)

enum class TipTone {
    POSITIVE,
    CAUTION,
    WARNING
}

data class SmartSavingsTip(
    val title: String,
    val detail: String,
    val tone: TipTone
)

data class SavingsIntelligence(
    val plannedSavingsTargetCents: Long,
    val spendableMonthlyBudgetCents: Long,
    val safeToSpendTodayCents: Long,
    val projectedMonthEndSpendCents: Long,
    val projectedMonthEndSavingsCents: Long,
    val projectedSavingsRatePercent: Float,
    val daysElapsedInMonth: Int,
    val daysRemainingInMonth: Int,
    val noSpendDaysThisMonth: Int,
    val healthScore: Int,
    val healthLabel: String,
    val tips: List<SmartSavingsTip>
)

enum class PurchaseVerdict {
    SMART_BUY,
    CAUTION,
    RECONSIDER
}

data class PurchaseEvaluation(
    val verdict: PurchaseVerdict,
    val headline: String,
    val explanation: String,
    val categoryName: String,
    val categoryLimitCents: Long,
    val categorySpentBeforeCents: Long,
    val categorySpentAfterCents: Long,
    val categoryUsageBeforePercent: Float,
    val categoryUsageAfterPercent: Float,
    val daysOfSafeSpendConsumed: Float,
    val projectedSavingsBeforeCents: Long,
    val projectedSavingsAfterCents: Long
)

data class AssetClassAllocation(
    val assetClass: InvestmentAssetClass,
    val fairValueCents: Long,
    val costBasisCents: Long,
    val sharePercent: Float
)

data class InvestmentPortfolioSummary(
    val totalFairValueCents: Long,
    val totalCostBasisCents: Long,
    val unrealizedGainCents: Long,
    val totalDividendsCents: Long,
    val roiPercent: Float,
    val monthlyDirectAssetBuysCents: Long,
    val monthlyExpenseLinkedInvestCents: Long,
    val monthlyTotalInvestedCents: Long,
    val monthlyDisposalsCents: Long,
    val allocations: List<AssetClassAllocation>
)

object FinanceAnalytics {

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDay(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    /**
     * Converts a Material 3 DatePicker UTC midnight timestamp into local timezone noon
     * for the exact same calendar year/month/day so expenses never shift across day boundaries.
     */
    fun utcPickerMillisToLocalNoon(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    /**
     * Converts a local timestamp to UTC midnight for initializing Material 3 DatePicker state.
     */
    fun localMillisToUtcPickerMillis(localMillis: Long): Long {
        val localCal = Calendar.getInstance().apply {
            timeInMillis = localMillis
        }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, localCal.get(Calendar.YEAR))
            set(Calendar.MONTH, localCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    fun currentMonthBounds(nowMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        cal.add(Calendar.MILLISECOND, -1)
        return start to cal.timeInMillis
    }

    fun currentWeekBounds(nowMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val end = endOfDay(nowMillis)
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(nowMillis)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        return cal.timeInMillis to end
    }

    fun computeMonthlyPlannedIncomeCents(
        incomes: List<IncomeEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val (monthStart, monthEnd) = currentMonthBounds(nowMillis)
        return incomes.filter { it.active }.sumOf { entry ->
            if (entry.recurring) {
                entry.monthlyNormalizedCents()
            } else {
                if (entry.dateEpochMillis in monthStart..monthEnd) entry.amountCents else 0L
            }
        }
    }

    fun computeCategorySummaries(
        categories: List<BudgetCategory>,
        expenses: List<ExpenseEntry>,
        monthlyIncomeCents: Long,
        alertThresholdPercent: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): List<CategoryBudgetSummary> {
        val (monthStart, monthEnd) = currentMonthBounds(nowMillis)
        val monthExpenses = expenses.filter { it.dateEpochMillis in monthStart..monthEnd }
        val spentByCategory = monthExpenses.groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }

        return categories.sortedBy { it.sortOrder }.map { cat ->
            val limit = ((monthlyIncomeCents * cat.allocationPercent) / 100.0).toLong()
            val spent = spentByCategory[cat.id] ?: 0L
            val ratio = when {
                limit > 0L -> (spent.toFloat() / limit.toFloat()) * 100f
                spent > 0L -> 100f
                else -> 0f
            }
            val status = when {
                limit > 0L && spent >= limit -> BudgetHealthStatus.EXCEEDED
                limit > 0L && ratio >= alertThresholdPercent.toFloat() -> BudgetHealthStatus.NEAR_LIMIT
                limit == 0L && spent > 0L -> BudgetHealthStatus.EXCEEDED
                else -> BudgetHealthStatus.HEALTHY
            }
            CategoryBudgetSummary(
                category = cat,
                plannedLimitCents = limit,
                spentCents = spent,
                usagePercent = ratio,
                status = status
            )
        }
    }

    fun computePeriodReport(
        mode: ReportPeriodMode,
        customStartMillis: Long?,
        customEndMillis: Long?,
        incomes: List<IncomeEntry>,
        categories: List<BudgetCategory>,
        expenses: List<ExpenseEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodReport {
        val (start, end) = when (mode) {
            ReportPeriodMode.WEEKLY -> currentWeekBounds(nowMillis)
            ReportPeriodMode.MONTHLY -> currentMonthBounds(nowMillis)
            ReportPeriodMode.CUSTOM -> {
                val s = startOfDay(customStartMillis ?: currentWeekBounds(nowMillis).first)
                val e = endOfDay(customEndMillis ?: nowMillis)
                if (s <= e) s to e else e to s
            }
        }

        val dayCount = max(1, (((end - start) / 86_400_000L) + 1L).toInt())
        val filteredExpenses = expenses.filter { it.dateEpochMillis in start..end }
        val totalSpent = filteredExpenses.sumOf { it.amountCents }

        val recurringMonthly = incomes.filter { it.active && it.recurring }
            .sumOf { it.monthlyNormalizedCents() }
        val oneTimeInRange = incomes.filter {
            it.active && !it.recurring && it.dateEpochMillis in start..end
        }.sumOf { it.amountCents }
        val proratedRecurring = ((recurringMonthly / 30.0) * dayCount).toLong()
        val totalIncome = proratedRecurring + oneTimeInRange

        val catMap = categories.associateBy { it.id }
        val monthlyIncome = computeMonthlyPlannedIncomeCents(incomes, nowMillis)
        val periodScale = dayCount / 30.0

        val slices = filteredExpenses
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val cat = catMap[catId]
                val sum = list.sumOf { it.amountCents }
                val share = if (totalSpent > 0L) (sum.toFloat() / totalSpent.toFloat()) * 100f else 0f
                val limitForPeriod = if (cat != null) {
                    ((monthlyIncome * (cat.allocationPercent / 100.0)) * periodScale).toLong()
                } else 0L
                CategorySpendSlice(
                    categoryId = catId,
                    categoryName = cat?.name ?: list.firstOrNull()?.categoryName ?: "Other",
                    colorHex = cat?.colorHex ?: 0xFF14B8A6L,
                    iconKey = cat?.iconKey ?: "category",
                    spentCents = sum,
                    sharePercent = share,
                    plannedLimitCents = limitForPeriod
                )
            }
            .sortedByDescending { it.spentCents }

        val trendPoints = buildTrendPoints(start, end, dayCount, filteredExpenses, nowMillis)
        val rangeLabel = formatRangeLabel(mode, start, end)

        return PeriodReport(
            startMillis = start,
            endMillis = end,
            rangeLabel = rangeLabel,
            totalSpentCents = totalSpent,
            totalIncomeCents = totalIncome,
            netCents = totalIncome - totalSpent,
            dailyAverageCents = totalSpent / dayCount,
            transactionCount = filteredExpenses.size,
            categorySlices = slices,
            trendPoints = trendPoints,
            topExpenses = filteredExpenses.sortedByDescending { it.amountCents }.take(10)
        )
    }

    private fun buildTrendPoints(
        start: Long,
        end: Long,
        dayCount: Int,
        expenses: List<ExpenseEntry>,
        nowMillis: Long
    ): List<TrendBarPoint> {
        val todayStart = startOfDay(nowMillis)
        return if (dayCount <= 10) {
            val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
            val shortFmt = SimpleDateFormat("M/d", Locale.getDefault())
            val cal = Calendar.getInstance().apply { timeInMillis = start }
            (0 until dayCount).map {
                val bucketStart = startOfDay(cal.timeInMillis)
                val bucketEnd = endOfDay(cal.timeInMillis)
                val sum = expenses.filter { e -> e.dateEpochMillis in bucketStart..bucketEnd }
                    .sumOf { e -> e.amountCents }
                val label = if (dayCount <= 7) dayFmt.format(Date(bucketStart)) else shortFmt.format(Date(bucketStart))
                val pt = TrendBarPoint(
                    label = label,
                    amountCents = sum,
                    isToday = bucketStart == todayStart
                )
                cal.add(Calendar.DAY_OF_YEAR, 1)
                pt
            }
        } else {
            // Group into 5–6 balanced buckets (e.g. Week 1..5 for monthly/custom ranges)
            val bucketCount = if (dayCount <= 35) 5 else 6
            val span = max(1L, end - start)
            val step = span / bucketCount
            val shortFmt = SimpleDateFormat("MMM d", Locale.getDefault())
            (0 until bucketCount).map { idx ->
                val bStart = start + (idx * step)
                val bEnd = if (idx == bucketCount - 1) end else (start + ((idx + 1) * step) - 1L)
                val sum = expenses.filter { e -> e.dateEpochMillis in bStart..bEnd }
                    .sumOf { e -> e.amountCents }
                TrendBarPoint(
                    label = shortFmt.format(Date(bStart)),
                    amountCents = sum,
                    isToday = nowMillis in bStart..bEnd
                )
            }
        }
    }

    fun computeDailyDigest(
        incomes: List<IncomeEntry>,
        categories: List<BudgetCategory>,
        expenses: List<ExpenseEntry>,
        alertThresholdPercent: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyDigestReport {
        val todayStart = startOfDay(nowMillis)
        val todayEnd = endOfDay(nowMillis)
        val todayExpenses = expenses.filter { it.dateEpochMillis in todayStart..todayEnd }
            .sortedByDescending { it.dateEpochMillis }
        val todaySpent = todayExpenses.sumOf { it.amountCents }

        val monthlyIncome = computeMonthlyPlannedIncomeCents(incomes, nowMillis)
        val totalAllocPct = categories.sumOf { it.allocationPercent }.coerceAtMost(100L)
        val monthlyBudget = if (monthlyIncome > 0L) {
            ((monthlyIncome * totalAllocPct) / 100.0).toLong()
        } else 0L

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val dailyTarget = monthlyBudget / daysInMonth

        val summaries = computeCategorySummaries(
            categories = categories,
            expenses = expenses,
            monthlyIncomeCents = monthlyIncome,
            alertThresholdPercent = alertThresholdPercent,
            nowMillis = nowMillis
        )
        val (monthStart, monthEnd) = currentMonthBounds(nowMillis)
        val monthlySpent = expenses.filter { it.dateEpochMillis in monthStart..monthEnd }
            .sumOf { it.amountCents }

        val topCatGroup = todayExpenses.groupBy { it.categoryName }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
            .maxByOrNull { it.value }

        val dateFmt = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        return DailyDigestReport(
            dateLabel = dateFmt.format(Date(nowMillis)),
            todaySpentCents = todaySpent,
            dailyTargetCents = dailyTarget,
            remainingDailyCents = dailyTarget - todaySpent,
            todayExpenses = todayExpenses,
            topCategoryName = topCatGroup?.key ?: "No spending yet",
            topCategorySpentCents = topCatGroup?.value ?: 0L,
            nearLimitCategories = summaries.filter { it.status == BudgetHealthStatus.NEAR_LIMIT },
            exceededCategories = summaries.filter { it.status == BudgetHealthStatus.EXCEEDED },
            monthlySpentCents = monthlySpent,
            monthlyBudgetCents = monthlyBudget
        )
    }

    fun isInvestmentCategory(category: BudgetCategory): Boolean {
        val lower = category.name.lowercase(Locale.US)
        return category.id == "cat_investments" ||
            category.iconKey == "trending_up" ||
            lower.contains("invest") ||
            lower.contains("asset") ||
            lower.contains("stock") ||
            lower.contains("equity") ||
            lower.contains("etf") ||
            lower.contains("mutual") ||
            lower.contains("sip") ||
            lower.contains("portfolio") ||
            lower.contains("crypto") ||
            lower.contains("retirement")
    }

    fun isSavingsCategory(category: BudgetCategory): Boolean {
        val lower = category.name.lowercase(Locale.US)
        return category.iconKey == "savings" ||
            lower.contains("saving") ||
            lower.contains("emergency") ||
            lower.contains("reserve") ||
            isInvestmentCategory(category)
    }

    fun inferInvestmentAssetClass(text: String): InvestmentAssetClass {
        val lower = text.lowercase(Locale.US)
        return when {
            listOf("sip", "mutual fund", "index fund", "unit trust", "nav").any { lower.contains(it) } ->
                InvestmentAssetClass.MUTUAL_FUNDS
            listOf("bond", "fixed deposit", "term deposit", "debenture", "treasury", "t-bill", "fd ", "cd ").any { lower.contains(it) } ->
                InvestmentAssetClass.FIXED_INCOME
            listOf("gold", "silver", "commodity", "bullion", "sovereign gold").any { lower.contains(it) } ->
                InvestmentAssetClass.COMMODITIES
            listOf("real estate", "reit", "property", "land", "rental asset").any { lower.contains(it) } ->
                InvestmentAssetClass.REAL_ESTATE
            listOf("401k", "ira", "roth", "nps", "pension", "provident", "epf", "ppf", "cit", "ssf", "retirement").any { lower.contains(it) } ->
                InvestmentAssetClass.RETIREMENT
            listOf("crypto", "bitcoin", "btc", "eth", "ethereum", "solana", "usdt").any { lower.contains(it) } ->
                InvestmentAssetClass.CRYPTO
            listOf("stock", "share", "etf", "voo", "spy", "qqq", "nasdaq", "nyse", "nepse", "meroshare", "demat", "equity", "broker").any { lower.contains(it) } ->
                InvestmentAssetClass.EQUITIES
            else -> InvestmentAssetClass.EQUITIES
        }
    }

    fun computeInvestmentSummary(
        entries: List<InvestmentEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): InvestmentPortfolioSummary {
        val (monthStart, monthEnd) = currentMonthBounds(nowMillis)
        val totalFairValue = entries.sumOf { it.signedFairValueCents() }.coerceAtLeast(0L)
        val totalCostBasis = entries.sumOf { it.signedCostBasisCents() }.coerceAtLeast(0L)
        val totalDividends = entries
            .filter { it.entryTypeEnum() == InvestmentEntryType.DIVIDEND_GAIN }
            .sumOf { it.currentValueCents }
        val unrealizedGain = totalFairValue - totalCostBasis
        val roiPercent = if (totalCostBasis > 0L) {
            (unrealizedGain.toFloat() / totalCostBasis.toFloat()) * 100f
        } else 0f

        val monthEntries = entries.filter { it.dateEpochMillis in monthStart..monthEnd }
        val monthlyDirectBuys = monthEntries
            .filter { it.entryTypeEnum() == InvestmentEntryType.ASSET_BUY }
            .sumOf { it.amountCents }
        val monthlyExpenseLinked = monthEntries
            .filter { it.entryTypeEnum() == InvestmentEntryType.EXPENSE_LINKED }
            .sumOf { it.amountCents }
        val monthlyDisposals = monthEntries
            .filter { it.entryTypeEnum() == InvestmentEntryType.ASSET_SELL }
            .sumOf { it.currentValueCents }

        val byClass = entries.groupBy { it.assetClassEnum() }
            .mapNotNull { (assetClass, list) ->
                val fair = list.sumOf { it.signedFairValueCents() }.coerceAtLeast(0L)
                val cost = list.sumOf { it.signedCostBasisCents() }.coerceAtLeast(0L)
                if (fair <= 0L && cost <= 0L) return@mapNotNull null
                val share = if (totalFairValue > 0L) (fair.toFloat() / totalFairValue.toFloat()) * 100f else 0f
                AssetClassAllocation(
                    assetClass = assetClass,
                    fairValueCents = fair,
                    costBasisCents = cost,
                    sharePercent = share
                )
            }
            .sortedByDescending { it.fairValueCents }

        return InvestmentPortfolioSummary(
            totalFairValueCents = totalFairValue,
            totalCostBasisCents = totalCostBasis,
            unrealizedGainCents = unrealizedGain,
            totalDividendsCents = totalDividends,
            roiPercent = roiPercent,
            monthlyDirectAssetBuysCents = monthlyDirectBuys,
            monthlyExpenseLinkedInvestCents = monthlyExpenseLinked,
            monthlyTotalInvestedCents = monthlyDirectBuys + monthlyExpenseLinked,
            monthlyDisposalsCents = monthlyDisposals,
            allocations = byClass
        )
    }

    fun computeAutoSaveCents(
        amountCents: Long,
        autoSaveEnabled: Boolean,
        autoSavePercent: Long,
        isSavingsCategory: Boolean
    ): Long {
        if (!autoSaveEnabled || isSavingsCategory || amountCents <= 0L || autoSavePercent <= 0L) {
            return 0L
        }
        val clampedPercent = autoSavePercent.coerceIn(0L, 50L)
        return round((amountCents * clampedPercent) / 100.0).toLong().coerceAtLeast(0L)
    }

    fun computeSavingsIntelligence(
        incomes: List<IncomeEntry>,
        categories: List<BudgetCategory>,
        expenses: List<ExpenseEntry>,
        summaries: List<CategoryBudgetSummary>,
        alertThresholdPercent: Long,
        currencySymbol: String,
        monthlyAutoSavedCents: Long = 0L,
        monthlyDirectAssetBuysCents: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): SavingsIntelligence {
        val monthlyIncome = computeMonthlyPlannedIncomeCents(incomes, nowMillis)
        val (monthStart, monthEnd) = currentMonthBounds(nowMillis)
        val todayStart = startOfDay(nowMillis)
        val todayEnd = endOfDay(nowMillis)

        val monthExpenses = expenses.filter { it.dateEpochMillis in monthStart..monthEnd }
        val savingsCatIds = categories.filter { isSavingsCategory(it) }.map { it.id }.toSet()

        // Non-savings/non-investment spending counts against spendable budget; transfers into savings/investments build wealth
        val spendingExpenses = monthExpenses.filter { it.categoryId !in savingsCatIds }
        val monthlySpentAll = monthExpenses.sumOf { it.amountCents }
        val monthlySpendingExclSavings = spendingExpenses.sumOf { it.amountCents }
        val todaySpending = spendingExpenses
            .filter { it.dateEpochMillis in todayStart..todayEnd }
            .sumOf { it.amountCents }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val daysRemainingIncludingToday = (daysInMonth - dayOfMonth + 1).coerceAtLeast(1)

        // Planned wealth = explicit Savings + Investments categories + any unallocated % of income
        val savingsCatPercent = categories.filter { isSavingsCategory(it) }.sumOf { it.allocationPercent }
        val totalAllocPercent = categories.sumOf { it.allocationPercent }
        val unallocatedPercent = (100L - totalAllocPercent).coerceAtLeast(0L)
        val plannedSavingsPercent = (savingsCatPercent + unallocatedPercent).coerceIn(0L, 100L)
        val plannedSavingsTarget = ((monthlyIncome * plannedSavingsPercent) / 100.0).toLong()
        val spendableMonthlyBudget = (monthlyIncome - plannedSavingsTarget - monthlyAutoSavedCents - monthlyDirectAssetBuysCents).coerceAtLeast(0L)

        // Dynamic Safe-to-Spend Today: remaining spendable budget before today divided across remaining days, minus today's spend
        val spentBeforeToday = (monthlySpendingExclSavings - todaySpending).coerceAtLeast(0L)
        val remainingSpendableBeforeToday = spendableMonthlyBudget - spentBeforeToday
        val dynamicDailyAllowance = if (spendableMonthlyBudget > 0L) {
            (remainingSpendableBeforeToday / daysRemainingIncludingToday).coerceAtLeast(0L)
        } else {
            0L
        }
        val safeToSpendToday = dynamicDailyAllowance - todaySpending

        // Project month-end spend conservatively using elapsed pace
        val dailyAvgSpend = if (dayOfMonth > 0) monthlySpendingExclSavings / dayOfMonth else 0L
        val projectedSpend = max(monthlySpendingExclSavings, dailyAvgSpend * daysInMonth)
        val projectedSavings = monthlyIncome - projectedSpend
        val projectedSavingsRate = if (monthlyIncome > 0L) {
            (projectedSavings.toFloat() / monthlyIncome.toFloat()) * 100f
        } else 0f

        // Count no-spend days so far this month (up to today)
        val daysWithSpend = spendingExpenses.map { startOfDay(it.dateEpochMillis) }.toSet()
        var noSpendDays = 0
        val iterCal = Calendar.getInstance().apply {
            timeInMillis = monthStart
        }
        repeat(dayOfMonth) {
            val dStart = startOfDay(iterCal.timeInMillis)
            if (dStart !in daysWithSpend) noSpendDays++
            iterCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Compute Savings Health Score (0-100)
        val spendSummaries = summaries.filter { it.category.id !in savingsCatIds }
        val exceededCount = spendSummaries.count { it.status == BudgetHealthStatus.EXCEEDED }
        val nearCount = spendSummaries.count { it.status == BudgetHealthStatus.NEAR_LIMIT }
        val rawScore = if (monthlyIncome <= 0L) {
            50
        } else {
            val savingsBonus = when {
                projectedSavings >= plannedSavingsTarget && projectedSavingsRate >= 20f -> 45
                projectedSavings >= plannedSavingsTarget -> 38
                projectedSavings > 0L -> 25
                else -> 5
            }
            val paceRatio = if (spendableMonthlyBudget > 0L) {
                monthlySpendingExclSavings.toFloat() / spendableMonthlyBudget.toFloat()
            } else 1f
            val expectedRatio = dayOfMonth.toFloat() / daysInMonth.toFloat()
            val paceBonus = when {
                paceRatio <= expectedRatio -> 35
                paceRatio <= expectedRatio + 0.12f -> 24
                paceRatio <= 1f -> 14
                else -> 0
            }
            val disciplineBonus = (20 - (exceededCount * 10) - (nearCount * 4)).coerceIn(0, 20)
            (savingsBonus + paceBonus + disciplineBonus).coerceIn(0, 100)
        }

        val healthLabel = when {
            monthlyIncome <= 0L -> "Add Income to Track"
            rawScore >= 85 -> "Wealth Builder"
            rawScore >= 68 -> "On Track"
            rawScore >= 45 -> "Watch Pace"
            else -> "Savings at Risk"
        }

        // Build real, actionable tips from the user's own numbers
        val tips = mutableListOf<SmartSavingsTip>()

        if (monthlyIncome <= 0L) {
            tips += SmartSavingsTip(
                title = "Set your monthly income first",
                detail = "Adding your salary lets FinPulse protect your savings target and calculate a daily safe-to-spend cap.",
                tone = TipTone.CAUTION
            )
        } else {
            val hottestCategory = spendSummaries
                .filter { it.plannedLimitCents > 0L && it.usagePercent >= alertThresholdPercent.toFloat() }
                .maxByOrNull { it.usagePercent }

            if (hottestCategory != null) {
                val remain = hottestCategory.remainingCents
                val detail = if (remain > 0L) {
                    "Keep ${hottestCategory.category.name} under ${formatCompactCurrency(remain / daysRemainingIncludingToday, currencySymbol)}/day for the next $daysRemainingIncludingToday days to stay within budget."
                } else {
                    "Over by ${formatCurrency(-remain, currencySymbol)}. Pausing non-essential ${hottestCategory.category.name} spend protects your savings."
                }
                tips += SmartSavingsTip(
                    title = "${hottestCategory.category.name} is at ${hottestCategory.usagePercent.roundToInt()}%",
                    detail = detail,
                    tone = if (remain <= 0L) TipTone.WARNING else TipTone.CAUTION
                )
            }

            if (projectedSavings >= plannedSavingsTarget && plannedSavingsTarget > 0L) {
                val surplus = projectedSavings - plannedSavingsTarget
                tips += SmartSavingsTip(
                    title = "Savings goal protected (${projectedSavingsRate.roundToInt()}% rate)",
                    detail = if (surplus > 0L) {
                        "You're pacing ${formatCurrency(surplus, currencySymbol)} ahead of your ${formatCurrency(plannedSavingsTarget, currencySymbol)} target—consider sweeping it into savings."
                    } else {
                        "Your spending pace keeps your ${formatCurrency(plannedSavingsTarget, currencySymbol)} monthly savings intact."
                    },
                    tone = TipTone.POSITIVE
                )
            } else if (monthlySpentAll > 0L && plannedSavingsTarget > 0L) {
                val shortfall = (plannedSavingsTarget - projectedSavings).coerceAtLeast(0L)
                val dailyTrim = (shortfall / daysRemainingIncludingToday).coerceAtLeast(100L)
                tips += SmartSavingsTip(
                    title = "Trim ${formatCompactCurrency(dailyTrim, currencySymbol)}/day to hit your goal",
                    detail = "Current pace is ${formatCurrency(shortfall, currencySymbol)} short of your ${formatCurrency(plannedSavingsTarget, currencySymbol)} savings target.",
                    tone = TipTone.WARNING
                )
            }

            val topSpendCat = spendSummaries.filter { it.spentCents > 0L }.maxByOrNull { it.spentCents }
            if (topSpendCat != null && monthlySpendingExclSavings > 0L && tips.size < 2) {
                val share = ((topSpendCat.spentCents.toFloat() / monthlySpendingExclSavings.toFloat()) * 100f).roundToInt()
                tips += SmartSavingsTip(
                    title = "${topSpendCat.category.name} leads spending ($share%)",
                    detail = "Spent ${formatCurrency(topSpendCat.spentCents, currencySymbol)} so far this month. Use 'Can I Afford?' before your next purchase.",
                    tone = if (share >= 50) TipTone.CAUTION else TipTone.POSITIVE
                )
            }
        }

        return SavingsIntelligence(
            plannedSavingsTargetCents = plannedSavingsTarget,
            spendableMonthlyBudgetCents = spendableMonthlyBudget,
            safeToSpendTodayCents = safeToSpendToday,
            projectedMonthEndSpendCents = projectedSpend,
            projectedMonthEndSavingsCents = projectedSavings,
            projectedSavingsRatePercent = projectedSavingsRate,
            daysElapsedInMonth = dayOfMonth,
            daysRemainingInMonth = daysRemainingIncludingToday,
            noSpendDaysThisMonth = noSpendDays,
            healthScore = rawScore,
            healthLabel = healthLabel,
            tips = tips.take(2)
        )
    }

    fun evaluatePurchase(
        amountCents: Long,
        category: BudgetCategory,
        summaries: List<CategoryBudgetSummary>,
        savingsIntel: SavingsIntelligence,
        monthlyIncomeCents: Long,
        alertThresholdPercent: Long,
        currencySymbol: String,
        editingExpenseId: String? = null,
        existingExpenseAmountCents: Long = 0L,
        existingExpenseCategoryId: String? = null
    ): PurchaseEvaluation {
        val summary = summaries.firstOrNull { it.category.id == category.id }
        val limitCents = summary?.plannedLimitCents
            ?: ((monthlyIncomeCents * category.allocationPercent) / 100.0).toLong()
        val rawBefore = summary?.spentCents ?: 0L
        val spentBefore = if (editingExpenseId != null && existingExpenseCategoryId == category.id) {
            (rawBefore - existingExpenseAmountCents).coerceAtLeast(0L)
        } else {
            rawBefore
        }
        val spentAfter = spentBefore + amountCents
        val beforePct = if (limitCents > 0L) (spentBefore.toFloat() / limitCents.toFloat()) * 100f else 0f
        val afterPct = if (limitCents > 0L) (spentAfter.toFloat() / limitCents.toFloat()) * 100f else 100f

        val netDelta = if (editingExpenseId != null) {
            (amountCents - existingExpenseAmountCents).coerceAtLeast(0L)
        } else {
            amountCents
        }
        val dailyCap = savingsIntel.safeToSpendTodayCents.coerceAtLeast(100L)
        val daysConsumed = amountCents.toFloat() / dailyCap.toFloat()
        val savingsBefore = savingsIntel.projectedMonthEndSavingsCents
        val savingsAfter = savingsBefore - netDelta
        val hurtsSavingsGoal = savingsIntel.plannedSavingsTargetCents > 0L &&
            savingsAfter < savingsIntel.plannedSavingsTargetCents

        val verdict = when {
            isSavingsCategory(category) -> PurchaseVerdict.SMART_BUY
            limitCents > 0L && spentAfter > limitCents -> PurchaseVerdict.RECONSIDER
            hurtsSavingsGoal && amountCents > savingsIntel.safeToSpendTodayCents -> PurchaseVerdict.RECONSIDER
            limitCents > 0L && afterPct >= alertThresholdPercent.toFloat() -> PurchaseVerdict.CAUTION
            savingsIntel.safeToSpendTodayCents > 0L && amountCents > savingsIntel.safeToSpendTodayCents -> PurchaseVerdict.CAUTION
            else -> PurchaseVerdict.SMART_BUY
        }

        val (headline, explanation) = when (verdict) {
            PurchaseVerdict.SMART_BUY -> {
                if (isSavingsCategory(category)) {
                    "Smart Savings Move" to "This contributes directly to your savings target."
                } else {
                    "Smart Buy — Fits Your Budget" to
                        "Leaves ${formatCurrency((limitCents - spentAfter).coerceAtLeast(0L), currencySymbol)} in ${category.name} while keeping your monthly savings safe."
                }
            }
            PurchaseVerdict.CAUTION -> {
                "Proceed with Caution" to
                    "Uses ${afterPct.roundToInt()}% of ${category.name} and equals ${String.format(Locale.US, "%.1f", daysConsumed)} days of your safe daily spend."
            }
            PurchaseVerdict.RECONSIDER -> {
                val over = (spentAfter - limitCents).coerceAtLeast(0L)
                if (over > 0L) {
                    "Reconsider — Exceeds ${category.name}" to
                        "Pushes ${category.name} over budget by ${formatCurrency(over, currencySymbol)}. Skipping saves ${formatCurrency(amountCents, currencySymbol)} toward your goal."
                } else {
                    "Reconsider — Cuts Into Savings" to
                        "Drops projected savings below your ${formatCurrency(savingsIntel.plannedSavingsTargetCents, currencySymbol)} target. Wait 24 hours before buying."
                }
            }
        }

        return PurchaseEvaluation(
            verdict = verdict,
            headline = headline,
            explanation = explanation,
            categoryName = category.name,
            categoryLimitCents = limitCents,
            categorySpentBeforeCents = spentBefore,
            categorySpentAfterCents = spentAfter,
            categoryUsageBeforePercent = beforePct,
            categoryUsageAfterPercent = afterPct,
            daysOfSafeSpendConsumed = daysConsumed,
            projectedSavingsBeforeCents = savingsBefore,
            projectedSavingsAfterCents = savingsAfter
        )
    }

    fun formatCurrency(amountCents: Long, symbol: String = "$", includeSign: Boolean = false): String {
        val absValue = abs(amountCents) / 100.0
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val formatted = nf.format(absValue)
        return when {
            amountCents < 0L -> "-$symbol$formatted"
            includeSign && amountCents > 0L -> "+$symbol$formatted"
            else -> "$symbol$formatted"
        }
    }

    fun formatCompactCurrency(amountCents: Long, symbol: String = "$"): String {
        val dollars = abs(amountCents) / 100.0
        val sign = if (amountCents < 0L) "-" else ""
        return when {
            dollars >= 10_000 -> "$sign$symbol${(dollars / 1000.0).roundToInt()}k"
            dollars >= 1_000 -> "$sign$symbol${String.format(Locale.US, "%.1fk", dollars / 1000.0)}"
            else -> "$sign$symbol${dollars.roundToInt()}"
        }
    }

    fun formatShortDate(millis: Long): String {
        val now = System.currentTimeMillis()
        val todayStart = startOfDay(now)
        val todayEnd = endOfDay(now)
        val yesterdayStart = todayStart - 86_400_000L
        return when {
            millis in todayStart..todayEnd -> "Today"
            millis in yesterdayStart until todayStart -> "Yesterday"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatTime12Hour(hour: Int, minute: Int): String {
        val amPm = if (hour < 12) "AM" else "PM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, minute, amPm)
    }

    private fun formatRangeLabel(mode: ReportPeriodMode, start: Long, end: Long): String {
        val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
        return when (mode) {
            ReportPeriodMode.WEEKLY -> "Last 7 Days (${fmt.format(Date(start))} – ${fmt.format(Date(end))})"
            ReportPeriodMode.MONTHLY -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(start))
            ReportPeriodMode.CUSTOM -> "${fmt.format(Date(start))} – ${fmt.format(Date(end))}"
        }
    }
}
