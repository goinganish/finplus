package com.example.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavingsWinsSummary(
    val monthlySavedCents: Long,
    val monthlySkippedCount: Int,
    val totalSavedCents: Long,
    val totalSkippedCount: Int
)

/**
 * Tracks impulse purchases the user intentionally skipped via the "Can I Afford?" advisor,
 * reinforcing smart spending habits and quantifying money kept in savings.
 */
object SavingsWinsStore {
    private const val PREFS_NAME = "finpulse_savings_wins"
    private const val KEY_MONTH = "wins_month"
    private const val KEY_MONTH_CENTS = "wins_month_cents"
    private const val KEY_MONTH_COUNT = "wins_month_count"
    private const val KEY_TOTAL_CENTS = "wins_total_cents"
    private const val KEY_TOTAL_COUNT = "wins_total_count"

    private fun currentMonthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun load(context: Context): SavingsWinsSummary {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sameMonth = prefs.getString(KEY_MONTH, null) == currentMonthKey()
        return SavingsWinsSummary(
            monthlySavedCents = if (sameMonth) prefs.getLong(KEY_MONTH_CENTS, 0L) else 0L,
            monthlySkippedCount = if (sameMonth) prefs.getInt(KEY_MONTH_COUNT, 0) else 0,
            totalSavedCents = prefs.getLong(KEY_TOTAL_CENTS, 0L),
            totalSkippedCount = prefs.getInt(KEY_TOTAL_COUNT, 0)
        )
    }

    fun recordSkippedPurchase(context: Context, amountCents: Long): SavingsWinsSummary {
        val current = load(context)
        val updated = SavingsWinsSummary(
            monthlySavedCents = current.monthlySavedCents + amountCents,
            monthlySkippedCount = current.monthlySkippedCount + 1,
            totalSavedCents = current.totalSavedCents + amountCents,
            totalSkippedCount = current.totalSkippedCount + 1
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_MONTH, currentMonthKey())
            .putLong(KEY_MONTH_CENTS, updated.monthlySavedCents)
            .putInt(KEY_MONTH_COUNT, updated.monthlySkippedCount)
            .putLong(KEY_TOTAL_CENTS, updated.totalSavedCents)
            .putInt(KEY_TOTAL_COUNT, updated.totalSkippedCount)
            .apply()
        return updated
    }
}
