package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class StopAlarmSoundReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        AlarmPlaybackService.stopAlarm(context, notificationId)
        NotificationSoundHelper.stopAlarmSound()
        NotificationSoundHelper.stopPreview()
        if (notificationId > 0) {
            runCatching {
                NotificationManagerCompat.from(context).cancel(notificationId)
                NotificationManagerCompat.from(context).cancel(notificationId + 30_000)
            }
        }
    }

    companion object {
        const val ACTION_STOP_ALARM_SOUND = "com.example.notification.ACTION_STOP_ALARM_SOUND"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
