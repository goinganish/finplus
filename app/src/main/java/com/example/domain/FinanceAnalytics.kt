package com.example.domain

import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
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
