package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.MonthlyScheduleEntity
import java.util.Calendar

object DailyReminderScheduler {
    private const val DAILY_REQUEST_CODE = 2026
    private const val DAILY_SHOW_REQUEST_CODE = 2027
    private const val SCHEDULE_MORNING_REQ_BASE = 40000
    private const val SCHEDULE_EVENING_REQ_BASE = 50000
    const val MORNING_HOUR = 7
    const val EVENING_HOUR = 20

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    private fun buildShowAppPendingIntent(context: Context): PendingIntent {
        val showIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            DAILY_SHOW_REQUEST_CODE,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAlarmClockOrFallback(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                val showPending = buildShowAppPendingIntent(context)
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showPending)
                alarmManager.setAlarmClock(info, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DailyReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val now = Calendar.getInstance()
        val trigger = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        scheduleAlarmClockOrFallback(context, alarmManager, trigger.timeInMillis, pendingIntent)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DailyReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleMonthlyBillAlarm(context: Context, schedule: MonthlyScheduleEntity) {
        if (!schedule.isActive) {
            cancelMonthlyBillAlarm(context, schedule.id)
            return
        }
        scheduleSlotAlarm(
            context = context,
            schedule = schedule,
            hour = MORNING_HOUR,
            minute = 0,
            slot = ScheduleAlarmReceiver.SLOT_MORNING,
            requestCode = SCHEDULE_MORNING_REQ_BASE + schedule.id.toInt()
        )
        scheduleSlotAlarm(
            context = context,
            schedule = schedule,
            hour = EVENING_HOUR,
            minute = 0,
            slot = ScheduleAlarmReceiver.SLOT_EVENING,
            requestCode = SCHEDULE_EVENING_REQ_BASE + schedule.id.toInt()
        )
    }

    private fun scheduleSlotAlarm(
        context: Context,
        schedule: MonthlyScheduleEntity,
        hour: Int,
        minute: Int,
        slot: String,
        requestCode: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            putExtra(ScheduleAlarmReceiver.EXTRA_SCHEDULE_ID, schedule.id)
            putExtra(ScheduleAlarmReceiver.EXTRA_TITLE, schedule.title)
            putExtra(ScheduleAlarmReceiver.EXTRA_AMOUNT, schedule.estimatedAmount)
            putExtra(ScheduleAlarmReceiver.EXTRA_DUE_DAY, schedule.dueDayOfMonth)
            putExtra(ScheduleAlarmReceiver.EXTRA_SLOT, slot)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerMillis = nextMonthlyTriggerMillis(
            dueDayOfMonth = schedule.dueDayOfMonth,
            hour = hour,
            minute = minute
        )
        scheduleAlarmClockOrFallback(context, alarmManager, triggerMillis, pendingIntent)
    }

    fun cancelMonthlyBillAlarm(context: Context, scheduleId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(
            SCHEDULE_MORNING_REQ_BASE + scheduleId.toInt(),
            SCHEDULE_EVENING_REQ_BASE + scheduleId.toInt()
        ).forEach { requestCode ->
            val intent = Intent(context, ScheduleAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
    }

    fun nextMonthlyTriggerMillis(
        dueDayOfMonth: Int,
        hour: Int = MORNING_HOUR,
        minute: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.MONTH, 1)
            val maxDayNext = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDayNext))
        }
        return cal.timeInMillis
    }
}
