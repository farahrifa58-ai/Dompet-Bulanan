package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(context).getSnapshot()
                if (prefs.reminderEnabled) {
                    DailyReminderScheduler.scheduleDaily(context, prefs.reminderHour, prefs.reminderMinute)
                }
                val schedules = AppDatabase.getInstance(context).monthlyScheduleDao().getAllSchedulesOnce()
                schedules.filter { it.isActive }.forEach { schedule ->
                    DailyReminderScheduler.scheduleMonthlyBillAlarm(context, schedule)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
