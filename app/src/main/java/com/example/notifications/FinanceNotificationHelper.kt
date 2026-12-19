package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.FinanceAnalytics
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

object FinanceNotificationHelper {

    const val CHANNEL_BUDGET_ALERTS = "finpulse_budget_alerts"
    const val CHANNEL_DAILY_REPORT = "finpulse_daily_report"

    private const val NOTIFICATION_ID_DAILY_REPORT = 9001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET_ALERTS,
                "Budget Limit Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a spending category approaches or exceeds its budget limit."
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }

            val dailyChannel = NotificationChannel(
                CHANNEL_DAILY_REPORT,
                "Nightly Daily Report",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Your 9 PM daily spending summary and budget health digest."
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }

            manager.createNotificationChannel(budgetChannel)
            manager.createNotificationChannel(dailyChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun cancelAllNotifications(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancelAll()
        }
    }

    fun sendBudgetAlertNotification(
        context: Context,
        categoryId: String,
        categoryName: String,
        spentCents: Long,
        limitCents: Long,
        usagePercent: Float,
        currencySymbol: String,
        exceeded: Boolean
    ) {
        if (Firebase.auth.currentUser == null) return
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val spentStr = FinanceAnalytics.formatCurrency(spentCents, currencySymbol)
        val limitStr = FinanceAnalytics.formatCurrency(limitCents, currencySymbol)
        val pctInt = usagePercent.roundToInt()

        val title = if (exceeded) {
            "Budget Exceeded: $categoryName ($pctInt%)"
        } else {
            "Near Budget Limit: $categoryName ($pctInt%)"
        }
        val body = if (exceeded) {
            "You've spent $spentStr of your $limitStr monthly $categoryName plan."
        } else {
            "You've used $spentStr of $limitStr ($pctInt%) in $categoryName. Keep an eye on spending!"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_BUDGET_TAB, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            categoryId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicLockScreenNotification = NotificationCompat.Builder(context, CHANNEL_BUDGET_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_finpulse)
            .setContentTitle("FinPulse Budget Alert")
            .setContentText("Unlock your device to view your private budget update.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_finpulse)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicLockScreenNotification)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(2000 + (categoryId.hashCode() and 0x7FFF), notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun sendDailyReportNotification(context: Context) {
        val currentUid = Firebase.auth.currentUser?.uid ?: return
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val snapshot = DailyDigestStore.loadSnapshotForUser(context, currentUid) ?: return
        val spentStr = FinanceAnalytics.formatCurrency(snapshot.todaySpentCents, snapshot.currencySymbol)
        val targetStr = FinanceAnalytics.formatCurrency(snapshot.dailyTargetCents, snapshot.currencySymbol)

        val alertNote = when {
            snapshot.exceededCount > 0 ->
                "${snapshot.exceededCount} category over budget."
            snapshot.nearLimitCount > 0 ->
                "${snapshot.nearLimitCount} category nearing budget limit."
            else ->
                "All categories are on track."
        }

        val summaryText = if (snapshot.todayTxCount == 0) {
            "Zero expenses logged today! Target: $targetStr/day. $alertNote Tap to review your daily report."
        } else {
            "Today: $spentStr across ${snapshot.todayTxCount} expense${if (snapshot.todayTxCount == 1) "" else "s"} " +
                "(Top: ${snapshot.topCategoryName}). $alertNote"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_DAILY_REPORT, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_DAILY_REPORT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicLockScreenNotification = NotificationCompat.Builder(context, CHANNEL_DAILY_REPORT)
            .setSmallIcon(R.drawable.ic_stat_finpulse)
            .setContentTitle("FinPulse Nightly Report")
            .setContentText("Unlock your device to review today's spending summary.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_REPORT)
            .setSmallIcon(R.drawable.ic_stat_finpulse)
            .setContentTitle("Your Nightly FinPulse Report")
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicLockScreenNotification)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_DAILY_REPORT, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
