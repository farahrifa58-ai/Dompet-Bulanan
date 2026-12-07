package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.domain.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return
        val slot = intent.getStringExtra(EXTRA_SLOT) ?: SLOT_MORNING

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DompetBulanan:ScheduleAlarmWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }.getOrNull()

        // Start foreground service SYNCHRONOUSLY inside onReceive() before Room/DataStore I/O
        val startedSync = AlarmPlaybackService.triggerScheduleAlarm(context, scheduleId, slot)
        if (startedSync) {
            runCatching {
                if (wakeLock?.isHeld == true) wakeLock.release()
            }
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(context).getSnapshot()
                val db = AppDatabase.getInstance(context)
                val schedule = db.monthlyScheduleDao().getAllSchedulesOnce()
                    .firstOrNull { it.id == scheduleId }

                if (schedule != null && schedule.isActive) {
                    val currentMonth = Formatters.currentYearMonthKey()
                    if (schedule.lastPaidYearMonth != currentMonth) {
                        val amountText = if (schedule.estimatedAmount > 0L) {
                            "perkiraan ${Formatters.formatRupiah(schedule.estimatedAmount)}"
                        } else {
                            "nominal fleksibel"
                        }
                        val (title, body, notifId) = if (slot == SLOT_EVENING) {
                            Triple(
                                "Pengingat Malam (20:00): ${schedule.title}",
                                "Tagihan jatuh tempo tanggal ${schedule.dueDayOfMonth} ($amountText • ${schedule.walletName}) belum ditandai lunas bulan ini. Segera bayar atau tandai lunas!",
                                6000 + schedule.id.toInt()
                            )
                        } else {
                            Triple(
                                "Pengingat Pagi (07:00): ${schedule.title}",
                                "Hari ini jatuh tempo tanggal ${schedule.dueDayOfMonth} ($amountText • ${schedule.walletName}). Jangan lupa catat atau tandai lunas!",
                                5000 + schedule.id.toInt()
                            )
                        }
                        DailyReminderReceiver.showReminderNotification(
                            context = context,
                            settings = prefs,
                            title = title,
                            body = body,
                            notificationId = notifId
                        )
                    }
                    DailyReminderScheduler.scheduleMonthlyBillAlarm(
                        context = context,
                        schedule = schedule,
                        minDelayMs = 60_000L
                    )
                }
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_AMOUNT = "extra_amount"
        const val EXTRA_DUE_DAY = "extra_due_day"
        const val EXTRA_SLOT = "extra_slot"
        const val SLOT_MORNING = "MORNING"
        const val SLOT_EVENING = "EVENING"
    }
}
