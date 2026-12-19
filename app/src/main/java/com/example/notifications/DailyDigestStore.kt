package com.example.notifications

import android.content.Context
import com.example.domain.DailyDigestReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CachedDailySnapshot(
    val todaySpentCents: Long,
    val dailyTargetCents: Long,
    val remainingDailyCents: Long,
    val todayTxCount: Int,
    val topCategoryName: String,
    val nearLimitCount: Int,
    val exceededCount: Int,
    val monthlyBalanceCents: Long,
    val monthlySpentCents: Long,
    val monthlyIncomeCents: Long,
    val currencySymbol: String,
    val dailyReportEnabled: Boolean,
    val dailyReportHour: Int,
    val dailyReportMinute: Int
)

/**
 * Local snapshot cache shared between the Compose UI, the 9 PM Daily Report BroadcastReceiver,
 * and the Home Screen Quick-Add Widget so background surfaces always render fresh totals.
 */
object DailyDigestStore {
    private const val PREFS_NAME = "finpulse_daily_snapshot"
    private const val KEY_TODAY_SPENT = "today_spent_cents"
    private const val KEY_DAILY_TARGET = "daily_target_cents"
    private const val KEY_REMAINING_DAILY = "remaining_daily_cents"
    private const val KEY_TX_COUNT = "today_tx_count"
    private const val KEY_TOP_CAT = "top_category_name"
    private const val KEY_NEAR_COUNT = "near_limit_count"
    private const val KEY_EXCEEDED_COUNT = "exceeded_count"
    private const val KEY_MONTHLY_BALANCE = "monthly_balance_cents"
    private const val KEY_MONTHLY_SPENT = "monthly_spent_cents"
    private const val KEY_MONTHLY_INCOME = "monthly_income_cents"
    private const val KEY_CURRENCY = "currency_symbol"
    private const val KEY_REPORT_ENABLED = "daily_report_enabled"
    private const val KEY_REPORT_HOUR = "daily_report_hour"
    private const val KEY_REPORT_MINUTE = "daily_report_minute"
    private const val KEY_LAST_NIGHTLY_SHOWN_DAY = "last_nightly_shown_day"
    private const val KEY_SNAPSHOT_DAY = "snapshot_day"
    private const val KEY_SNAPSHOT_MONTH = "snapshot_month"

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentMonthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    /**
     * Persists the latest synced totals. Uses synchronous commit() so calling this from
     * Dispatchers.IO guarantees disk visibility before refreshing Android AppWidgets.
     */
    fun saveSnapshot(
        context: Context,
        digest: DailyDigestReport,
        monthlyBalanceCents: Long,
        monthlySpentCents: Long,
        monthlyIncomeCents: Long,
        currencySymbol: String,
        dailyReportEnabled: Boolean,
        dailyReportHour: Int,
        dailyReportMinute: Int
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_TODAY_SPENT, digest.todaySpentCents)
            .putLong(KEY_DAILY_TARGET, digest.dailyTargetCents)
            .putLong(KEY_REMAINING_DAILY, digest.remainingDailyCents)
            .putInt(KEY_TX_COUNT, digest.todayExpenses.size)
            .putString(KEY_TOP_CAT, digest.topCategoryName)
            .putInt(KEY_NEAR_COUNT, digest.nearLimitCategories.size)
            .putInt(KEY_EXCEEDED_COUNT, digest.exceededCategories.size)
            .putLong(KEY_MONTHLY_BALANCE, monthlyBalanceCents)
            .putLong(KEY_MONTHLY_SPENT, monthlySpentCents)
            .putLong(KEY_MONTHLY_INCOME, monthlyIncomeCents)
            .putString(KEY_CURRENCY, currencySymbol)
            .putBoolean(KEY_REPORT_ENABLED, dailyReportEnabled)
            .putInt(KEY_REPORT_HOUR, dailyReportHour)
            .putInt(KEY_REPORT_MINUTE, dailyReportMinute)
            .putString(KEY_SNAPSHOT_DAY, todayKey())
            .putString(KEY_SNAPSHOT_MONTH, currentMonthKey())
            .commit()
    }

    fun loadSnapshot(context: Context): CachedDailySnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sameDay = prefs.getString(KEY_SNAPSHOT_DAY, null) == todayKey()
        val sameMonth = prefs.getString(KEY_SNAPSHOT_MONTH, null) == currentMonthKey()
        val dailyTarget = prefs.getLong(KEY_DAILY_TARGET, 0L)
        val monthlyIncome = prefs.getLong(KEY_MONTHLY_INCOME, 0L)
        val monthlySpent = if (sameMonth) prefs.getLong(KEY_MONTHLY_SPENT, 0L) else 0L
        val monthlyBalance = if (sameMonth) {
            prefs.getLong(KEY_MONTHLY_BALANCE, monthlyIncome - monthlySpent)
        } else {
            monthlyIncome
        }
        return CachedDailySnapshot(
            todaySpentCents = if (sameDay) prefs.getLong(KEY_TODAY_SPENT, 0L) else 0L,
            dailyTargetCents = dailyTarget,
            remainingDailyCents = if (sameDay) prefs.getLong(KEY_REMAINING_DAILY, dailyTarget) else dailyTarget,
            todayTxCount = if (sameDay) prefs.getInt(KEY_TX_COUNT, 0) else 0,
            topCategoryName = if (sameDay) (prefs.getString(KEY_TOP_CAT, "No spending yet") ?: "No spending yet") else "No spending yet",
            nearLimitCount = if (sameMonth) prefs.getInt(KEY_NEAR_COUNT, 0) else 0,
            exceededCount = if (sameMonth) prefs.getInt(KEY_EXCEEDED_COUNT, 0) else 0,
            monthlyBalanceCents = monthlyBalance,
            monthlySpentCents = monthlySpent,
            monthlyIncomeCents = monthlyIncome,
            currencySymbol = prefs.getString(KEY_CURRENCY, "$") ?: "$",
            dailyReportEnabled = prefs.getBoolean(KEY_REPORT_ENABLED, true),
            dailyReportHour = prefs.getInt(KEY_REPORT_HOUR, 21),
            dailyReportMinute = prefs.getInt(KEY_REPORT_MINUTE, 0)
        )
    }

    fun hasShownInAppNightlyReportToday(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_NIGHTLY_SHOWN_DAY, null) == todayKey()
    }

    fun markInAppNightlyReportShownToday(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_NIGHTLY_SHOWN_DAY, todayKey()).apply()
    }
}
