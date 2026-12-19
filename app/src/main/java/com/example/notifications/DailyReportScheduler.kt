package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Calendar

object DailyReportScheduler {

    private const val REQUEST_CODE_DAILY_REPORT = 9021

    fun scheduleDailyReport(
        context: Context,
        enabled: Boolean,
        hour: Int = 21,
        minute: Int = 0
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DailyReportReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY_REPORT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val triggerCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Play-policy compliant inexact/idle-friendly scheduling (no SCHEDULE_EXACT_ALARM needed)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerCalendar.timeInMillis,
            pendingIntent
        )
    }
}

class DailyReportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        com.example.widget.FinPulseWidgetProvider.refreshAllWidgets(context)
        val currentUid = Firebase.auth.currentUser?.uid
        val snapshot = DailyDigestStore.loadSnapshotForUser(context, currentUid)
        if (currentUid == null || snapshot == null) {
            DailyReportScheduler.scheduleDailyReport(context, enabled = false)
            return
        }
        if (snapshot.dailyReportEnabled) {
            FinanceNotificationHelper.sendDailyReportNotification(context)
            // Schedule next day's 9 PM digest
            DailyReportScheduler.scheduleDailyReport(
                context = context,
                enabled = true,
                hour = snapshot.dailyReportHour,
                minute = snapshot.dailyReportMinute
            )
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            com.example.widget.FinPulseWidgetProvider.refreshAllWidgets(context)
            val currentUid = Firebase.auth.currentUser?.uid
            val snapshot = DailyDigestStore.loadSnapshotForUser(context, currentUid)
            if (currentUid != null && snapshot != null && snapshot.dailyReportEnabled) {
                DailyReportScheduler.scheduleDailyReport(
                    context = context,
                    enabled = true,
                    hour = snapshot.dailyReportHour,
                    minute = snapshot.dailyReportMinute
                )
            } else {
                DailyReportScheduler.scheduleDailyReport(context, enabled = false)
            }
        }
    }
}
