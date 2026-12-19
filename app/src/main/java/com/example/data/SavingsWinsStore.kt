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
 * strictly isolated per authenticated user ID and cleared on sign-out.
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

    private fun scopedKey(userId: String, key: String): String = "${userId}_$key"

    fun load(context: Context, userId: String): SavingsWinsSummary {
        if (userId.isBlank()) return SavingsWinsSummary(0L, 0, 0L, 0)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        scrubLegacyUnscopedKeys(prefs)
        val sameMonth = prefs.getString(scopedKey(userId, KEY_MONTH), null) == currentMonthKey()
        return SavingsWinsSummary(
            monthlySavedCents = if (sameMonth) prefs.getLong(scopedKey(userId, KEY_MONTH_CENTS), 0L) else 0L,
            monthlySkippedCount = if (sameMonth) prefs.getInt(scopedKey(userId, KEY_MONTH_COUNT), 0) else 0,
            totalSavedCents = prefs.getLong(scopedKey(userId, KEY_TOTAL_CENTS), 0L),
            totalSkippedCount = prefs.getInt(scopedKey(userId, KEY_TOTAL_COUNT), 0)
        )
    }

    fun recordSkippedPurchase(context: Context, userId: String, amountCents: Long): SavingsWinsSummary {
        if (userId.isBlank()) return SavingsWinsSummary(0L, 0, 0L, 0)
        val current = load(context, userId)
        val updated = SavingsWinsSummary(
            monthlySavedCents = current.monthlySavedCents + amountCents,
            monthlySkippedCount = current.monthlySkippedCount + 1,
            totalSavedCents = current.totalSavedCents + amountCents,
            totalSkippedCount = current.totalSkippedCount + 1
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(scopedKey(userId, KEY_MONTH), currentMonthKey())
            .putLong(scopedKey(userId, KEY_MONTH_CENTS), updated.monthlySavedCents)
            .putInt(scopedKey(userId, KEY_MONTH_COUNT), updated.monthlySkippedCount)
            .putLong(scopedKey(userId, KEY_TOTAL_CENTS), updated.totalSavedCents)
            .putInt(scopedKey(userId, KEY_TOTAL_COUNT), updated.totalSkippedCount)
            .apply()
        return updated
    }

    fun clearAll(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    private fun scrubLegacyUnscopedKeys(prefs: android.content.SharedPreferences) {
        if (prefs.contains(KEY_TOTAL_CENTS) || prefs.contains(KEY_MONTH_CENTS)) {
            prefs.edit()
                .remove(KEY_MONTH)
                .remove(KEY_MONTH_CENTS)
                .remove(KEY_MONTH_COUNT)
                .remove(KEY_TOTAL_CENTS)
                .remove(KEY_TOTAL_COUNT)
                .apply()
        }
    }
}
