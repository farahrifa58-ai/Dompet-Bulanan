package com.example.notification

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesManager
import com.example.data.local.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DompetBulanan:DailyReminderWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }.getOrNull()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(context).getSnapshot()
                if (prefs.reminderEnabled) {
                    showReminderNotification(
                        context = context,
                        settings = prefs,
                        title = context.getString(R.string.reminder_notif_title),
                        body = context.getString(R.string.reminder_notif_body),
                        notificationId = NOTIFICATION_ID
                    )
                    DailyReminderScheduler.scheduleDaily(context, prefs.reminderHour, prefs.reminderMinute)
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
        private const val NOTIFICATION_ID = 1001
        private const val TEST_NOTIFICATION_ID = 1099

        fun showTestNotification(context: Context, settings: UserSettings) {
            val soundLabel = NotificationSoundHelper.currentSoundDisplayName(settings)
            showReminderNotification(
                context = context,
                settings = settings,
                title = "Tes Alarm Pengingat • Dompet Bulanan",
                body = "Notifikasi & nada '$soundLabel' berfungsi dengan baik!",
                notificationId = TEST_NOTIFICATION_ID
            )
        }

        fun showReminderNotification(
            context: Context,
            settings: UserSettings,
            title: String,
            body: String,
            notificationId: Int
        ) {
            val soundUri = NotificationSoundHelper.resolveSoundUri(context, settings)
            // Directly trigger alarm-usage MediaPlayer so chosen tone plays reliably even when locked/standby
            NotificationSoundHelper.playAlarmSound(context, soundUri)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val channelId = NotificationSoundHelper.ensureHighPriorityChannel(context, settings)

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val tapPending = PendingIntent.getActivity(
                context,
                notificationId,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val stopIntent = Intent(context, StopAlarmSoundReceiver::class.java).apply {
                action = StopAlarmSoundReceiver.ACTION_STOP_ALARM_SOUND
                putExtra(StopAlarmSoundReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val stopPending = PendingIntent.getBroadcast(
                context,
                notificationId + 10_000,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_wallet)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(soundUri)
                .setVibrate(longArrayOf(0, 300, 150, 350))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setDeleteIntent(stopPending)
                .setContentIntent(tapPending)
                .addAction(
                    android.R.drawable.ic_lock_silent_mode,
                    "Matikan Suara",
                    stopPending
                )
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
