package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.domain.FinanceAnalytics
import com.example.notifications.DailyDigestStore

class FinPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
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
        fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, FinPulseWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            for (id in ids) {
                updateWidget(appContext, manager, id)
            }

            // Also send an explicit APPWIDGET_UPDATE broadcast so OEM launchers (e.g., MIUI/HyperOS)
            // invalidate any cached RemoteViews promptly.
            val broadcast = Intent(appContext, FinPulseWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            appContext.sendBroadcast(broadcast)
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int
        ) {
            val snapshot = DailyDigestStore.loadSnapshot(context)
            val views = RemoteViews(context.packageName, R.layout.widget_quick_add)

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
            val todayStatusText = if (snapshot.dailyTargetCents > 0L) {
                "Today: ${
                    FinanceAnalytics.formatCompactCurrency(
                        snapshot.todaySpentCents,
                        snapshot.currencySymbol
                    )
                } / ${
                    FinanceAnalytics.formatCompactCurrency(
                        snapshot.dailyTargetCents,
                        snapshot.currencySymbol
                    )
                }"
            } else {
                "Today: ${
                    FinanceAnalytics.formatCompactCurrency(
                        snapshot.todaySpentCents,
                        snapshot.currencySymbol
                    )
                }"
            }

            views.setTextViewText(R.id.widget_monthly_balance, balanceText)
            views.setTextViewText(R.id.widget_monthly_spent, monthlySpentText)
            views.setTextViewText(R.id.widget_today_status, todayStatusText)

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
