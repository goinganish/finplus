package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import com.example.data.model.InvestmentEntryType
import com.example.data.model.SavingsEntryType
import com.example.data.model.UserSettings
import com.example.domain.FinanceAnalytics
import com.example.notifications.DailyDigestStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class FinPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // 1. Render immediately from local cache for zero flicker
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }

        // 2. Also sync fresh totals directly from Firestore in the background so the widget
        // stays up to date automatically even when the user has not opened the app.
        val uid = Firebase.auth.currentUser?.uid ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val idsCopy = appWidgetIds.copyOf()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(10_000L) {
                    syncSnapshotFromFirestore(appContext, uid)
                }
                val manager = AppWidgetManager.getInstance(appContext)
                for (id in idsCopy) {
                    updateWidget(appContext, manager, id)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Background widget Firestore sync skipped: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        private const val TAG = "FinPulseWidget"

        fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, FinPulseWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            for (id in ids) {
                updateWidget(appContext, manager, id)
            }
        }

        private suspend fun syncSnapshotFromFirestore(context: Context, uid: String) {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val userDoc = db.collection("users").document(uid)

            val settingsSnap = userDoc.get().await()
            val settings = if (settingsSnap.exists()) {
                UserSettings(
                    userId = settingsSnap.getString("userId") ?: uid,
                    displayName = settingsSnap.getString("displayName") ?: "FinPulse User",
                    currencySymbol = settingsSnap.getString("currencySymbol") ?: "$",
                    alertThresholdPercent = settingsSnap.getLong("alertThresholdPercent") ?: 80L,
                    dailyReportEnabled = settingsSnap.getBoolean("dailyReportEnabled") ?: true,
                    dailyReportHour = settingsSnap.getLong("dailyReportHour") ?: 21L,
                    dailyReportMinute = settingsSnap.getLong("dailyReportMinute") ?: 0L,
                    seededDefaults = settingsSnap.getBoolean("seededDefaults") ?: true
                )
            } else {
                UserSettings(userId = uid)
            }

            val incomes = userDoc.collection("incomes").get().await().documents.map { doc ->
                IncomeEntry(
                    id = doc.id,
                    userId = doc.getString("userId") ?: uid,
                    title = doc.getString("title") ?: "Income",
                    amountCents = doc.getLong("amountCents") ?: 0L,
                    recurring = doc.getBoolean("recurring") ?: false,
                    frequency = doc.getString("frequency") ?: "ONCE",
                    active = doc.getBoolean("active") ?: true,
                    dateEpochMillis = doc.getLong("dateEpochMillis") ?: 0L,
                    note = doc.getString("note")
                )
            }

            val categories = userDoc.collection("categories").get().await().documents.map { doc ->
                BudgetCategory(
                    id = doc.id,
                    userId = doc.getString("userId") ?: uid,
                    name = doc.getString("name") ?: "Category",
                    iconKey = doc.getString("iconKey") ?: "category",
                    colorHex = doc.getLong("colorHex") ?: 0xFF14B8A6L,
                    allocationPercent = doc.getLong("allocationPercent") ?: 0L,
                    sortOrder = doc.getLong("sortOrder") ?: 0L
                )
            }

            val expenses = userDoc.collection("expenses").get().await().documents.map { doc ->
                ExpenseEntry(
                    id = doc.id,
                    userId = doc.getString("userId") ?: uid,
                    title = doc.getString("title") ?: "Expense",
                    amountCents = doc.getLong("amountCents") ?: 0L,
                    categoryId = doc.getString("categoryId") ?: "",
                    categoryName = doc.getString("categoryName") ?: "Other",
                    dateEpochMillis = doc.getLong("dateEpochMillis") ?: 0L,
                    note = doc.getString("note"),
                    autoCategorized = doc.getBoolean("autoCategorized") ?: false
                )
            }

            val now = System.currentTimeMillis()
            val symbol = settings.currencySymbol.ifBlank { "$" }
            val monthlyIncome = FinanceAnalytics.computeMonthlyPlannedIncomeCents(incomes, now)
            val (monthStart, monthEnd) = FinanceAnalytics.currentMonthBounds(now)
            val monthlySpent = expenses
                .filter { it.dateEpochMillis in monthStart..monthEnd }
                .sumOf { it.amountCents }

            val monthlyAutoSaved = userDoc.collection("savings_entries").get().await().documents.sumOf { doc ->
                val type = doc.getString("entryType")
                val dateMillis = doc.getLong("dateEpochMillis") ?: 0L
                val amount = doc.getLong("amountCents") ?: 0L
                if (type == SavingsEntryType.AUTO_EXPENSE.name && dateMillis in monthStart..monthEnd) {
                    amount
                } else {
                    0L
                }
            }

            val monthlyDirectAssetBuys = userDoc.collection("investment_entries").get().await().documents.sumOf { doc ->
                val type = doc.getString("entryType")
                val dateMillis = doc.getLong("dateEpochMillis") ?: 0L
                val amount = doc.getLong("amountCents") ?: 0L
                if (type == InvestmentEntryType.ASSET_BUY.name && dateMillis in monthStart..monthEnd) {
                    amount
                } else {
                    0L
                }
            }

            val summaries = FinanceAnalytics.computeCategorySummaries(
                categories = categories,
                expenses = expenses,
                monthlyIncomeCents = monthlyIncome,
                alertThresholdPercent = settings.alertThresholdPercent,
                nowMillis = now
            )
            val digest = FinanceAnalytics.computeDailyDigest(
                incomes = incomes,
                categories = categories,
                expenses = expenses,
                alertThresholdPercent = settings.alertThresholdPercent,
                nowMillis = now
            )
            val savingsIntel = FinanceAnalytics.computeSavingsIntelligence(
                incomes = incomes,
                categories = categories,
                expenses = expenses,
                summaries = summaries,
                alertThresholdPercent = settings.alertThresholdPercent,
                currencySymbol = symbol,
                monthlyAutoSavedCents = monthlyAutoSaved,
                monthlyDirectAssetBuysCents = monthlyDirectAssetBuys,
                nowMillis = now
            )

            DailyDigestStore.saveSnapshot(
                context = context,
                ownerUid = uid,
                digest = digest,
                safeToSpendTodayCents = savingsIntel.safeToSpendTodayCents,
                monthlyBalanceCents = monthlyIncome - monthlySpent - monthlyAutoSaved - monthlyDirectAssetBuys,
                monthlySpentCents = monthlySpent,
                monthlyIncomeCents = monthlyIncome,
                currencySymbol = symbol,
                dailyReportEnabled = settings.dailyReportEnabled,
                dailyReportHour = settings.dailyReportHour.toInt(),
                dailyReportMinute = settings.dailyReportMinute.toInt()
            )
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int
        ) {
            val currentUid = Firebase.auth.currentUser?.uid
            val snapshot = DailyDigestStore.loadSnapshotForUser(context, currentUid)
            val views = RemoteViews(context.packageName, R.layout.widget_quick_add)

            if (currentUid == null || snapshot == null) {
                views.setTextViewText(R.id.widget_monthly_balance, "Sign in")
                views.setTextViewText(R.id.widget_monthly_spent, "Private ledger")
                views.setTextViewText(R.id.widget_today_status, "Tap to unlock")
            } else {
                val balanceText = FinanceAnalytics.formatCurrency(
                    snapshot.monthlyBalanceCents,
                    snapshot.currencySymbol
                )
                val monthlySpentText = "Spent: ${
                    FinanceAnalytics.formatCurrency(
                        snapshot.monthlySpentCents,
                        snapshot.currencySymbol
                    )
                }"
                val todayStatusText = when {
                    snapshot.monthlyIncomeCents <= 0L ->
                        "Today: ${FinanceAnalytics.formatCompactCurrency(snapshot.todaySpentCents, snapshot.currencySymbol)}"
                    snapshot.safeToSpendTodayCents >= 0L ->
                        "Safe today: ${FinanceAnalytics.formatCompactCurrency(snapshot.safeToSpendTodayCents, snapshot.currencySymbol)}"
                    else ->
                        "Over today: ${FinanceAnalytics.formatCompactCurrency(-snapshot.safeToSpendTodayCents, snapshot.currencySymbol)}"
                }

                views.setTextViewText(R.id.widget_monthly_balance, balanceText)
                views.setTextViewText(R.id.widget_monthly_spent, monthlySpentText)
                views.setTextViewText(R.id.widget_today_status, todayStatusText)
            }

            // Main Quick Add Expense CTA
            views.setOnClickPendingIntent(
                R.id.widget_add_button,
                buildQuickAddIntent(context, requestCode = 1001, presetCategory = null)
            )
            // Quick Category Shortcuts
            views.setOnClickPendingIntent(
                R.id.widget_chip_food,
                buildQuickAddIntent(context, requestCode = 1002, presetCategory = "cat_food")
            )
            views.setOnClickPendingIntent(
                R.id.widget_chip_transport,
                buildQuickAddIntent(context, requestCode = 1003, presetCategory = "cat_transport")
            )
            views.setOnClickPendingIntent(
                R.id.widget_chip_shopping,
                buildQuickAddIntent(context, requestCode = 1004, presetCategory = "cat_shopping")
            )

            // Tap balance header to open FinPulse Overview
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                1006,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header_row, openAppPending)

            // Tap synced stats strip to open Daily Report
            val reportIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_DAILY_REPORT, true)
            }
            val reportPending = PendingIntent.getActivity(
                context,
                1005,
                reportIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_stats_row, reportPending)

            appWidgetManager.updateAppWidget(widgetId, views)
        }

        private fun buildQuickAddIntent(
            context: Context,
            requestCode: Int,
            presetCategory: String?
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
                if (presetCategory != null) {
                    putExtra(MainActivity.EXTRA_PRESET_CATEGORY_ID, presetCategory)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
