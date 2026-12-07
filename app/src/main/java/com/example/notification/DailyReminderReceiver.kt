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

        // Start foreground service SYNCHRONOUSLY inside onReceive() before returning,
        // matching how the system Clock app wakes up under Doze / Battery Optimization.
        val startedSync = AlarmPlaybackService.triggerDailyAlarm(context)
        if (startedSync) {
            runCatching {
                if (wakeLock?.isHeld == true) wakeLock.release()
            }
            return
        }

        // Fallback path if FGS start wasn't permitted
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
                    DailyReminderScheduler.scheduleDaily(
                        context = context,
                        hour = prefs.reminderHour,
                        minute = prefs.reminderMinute,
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

            val startedService = AlarmPlaybackService.startAlarm(
                context = context,
                title = title,
                body = body,
                notificationId = notificationId,
                soundUri = soundUri
            )
            if (startedService) {
                return
            }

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
                putExtra(AlarmPlaybackService.EXTRA_STOP_ON_OPEN, true)
                putExtra(AlarmPlaybackService.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val tapPending = PendingIntent.getActivity(
                context,
                notificationId,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val fullScreenIntent = Intent(context, AlarmAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AlarmPlaybackService.EXTRA_TITLE, title)
                putExtra(AlarmPlaybackService.EXTRA_BODY, body)
                putExtra(AlarmPlaybackService.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val fullScreenPending = PendingIntent.getActivity(
                context,
                notificationId + 20_000,
                fullScreenIntent,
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
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(soundUri)
                .setVibrate(longArrayOf(0, 300, 150, 350))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setDeleteIntent(stopPending)
                .setContentIntent(tapPending)
                .setFullScreenIntent(fullScreenPending, true)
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
