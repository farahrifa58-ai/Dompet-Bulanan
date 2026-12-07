package com.example.notification

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.domain.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlarmPlaybackService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var resolveJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var activeNotificationId: Int = DEFAULT_NOTIFICATION_ID
    private var activeTitle: String = ""
    private var activeBody: String = ""
    private var isRingActive: Boolean = false

    private val autoStopRunnable = Runnable {
        // After ringing for AUTO_STOP_DELAY_MS, stop the sound and leave a dismissible reminder notification.
        postDismissibleFollowUpNotification()
        stopAlarmAndService(cancelNotification = false)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                val cancelId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (cancelId > 0) {
                    activeNotificationId = cancelId
                }
                stopAlarmAndService(cancelNotification = true)
                return START_NOT_STICKY
            }

            ACTION_TRIGGER_DAILY_ALARM -> {
                // Must enter foreground synchronously before any async I/O so Android never freezes the process.
                acquireServiceWakeLock(AUTO_STOP_DELAY_MS + 15_000L)
                activeNotificationId = DAILY_NOTIFICATION_ID
                startForegroundWithType(DAILY_NOTIFICATION_ID, buildCheckingNotification())

                resolveJob?.cancel()
                resolveJob = serviceScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        val prefs = PreferencesManager(applicationContext).getSnapshot()
                        if (!prefs.reminderEnabled) {
                            null
                        } else {
                            DailyReminderScheduler.scheduleDaily(
                                context = applicationContext,
                                hour = prefs.reminderHour,
                                minute = prefs.reminderMinute,
                                minDelayMs = 60_000L
                            )
                            val soundUri = NotificationSoundHelper.resolveSoundUri(applicationContext, prefs)
                            Triple(
                                getString(R.string.reminder_notif_title),
                                getString(R.string.reminder_notif_body),
                                soundUri.toString()
                            )
                        }
                    }

                    if (result == null) {
                        stopAlarmAndService(cancelNotification = true)
                    } else {
                        val (title, body, soundUriStr) = result
                        beginRinging(
                            title = title,
                            body = body,
                            notificationId = DAILY_NOTIFICATION_ID,
                            soundUriStr = soundUriStr,
                            durationMs = AUTO_STOP_DELAY_MS
                        )
                    }
                }
                return START_NOT_STICKY
            }

            ACTION_TRIGGER_SCHEDULE_ALARM -> {
                val scheduleId = intent.getLongExtra(ScheduleAlarmReceiver.EXTRA_SCHEDULE_ID, -1L)
                val slot = intent.getStringExtra(ScheduleAlarmReceiver.EXTRA_SLOT)
                    ?: ScheduleAlarmReceiver.SLOT_MORNING
                val initialNotifId = if (scheduleId > 0L) {
                    if (slot == ScheduleAlarmReceiver.SLOT_EVENING) 6000 + scheduleId.toInt()
                    else 5000 + scheduleId.toInt()
                } else {
                    DEFAULT_NOTIFICATION_ID
                }

                // Enter foreground synchronously on line 1 before touching Room/DataStore.
                acquireServiceWakeLock(AUTO_STOP_DELAY_MS + 15_000L)
                activeNotificationId = initialNotifId
                startForegroundWithType(initialNotifId, buildCheckingNotification())

                if (scheduleId <= 0L) {
                    stopAlarmAndService(cancelNotification = true)
                    return START_NOT_STICKY
                }

                resolveJob?.cancel()
                resolveJob = serviceScope.launch {
                    val triggerData = withContext(Dispatchers.IO) {
                        val prefs = PreferencesManager(applicationContext).getSnapshot()
                        val db = AppDatabase.getInstance(applicationContext)
                        val schedule = db.monthlyScheduleDao().getAllSchedulesOnce()
                            .firstOrNull { it.id == scheduleId }

                        if (schedule == null || !schedule.isActive) {
                            null
                        } else {
                            DailyReminderScheduler.scheduleMonthlyBillAlarm(
                                context = applicationContext,
                                schedule = schedule,
                                minDelayMs = 60_000L
                            )
                            val currentMonth = Formatters.currentYearMonthKey()
                            if (schedule.lastPaidYearMonth == currentMonth) {
                                null
                            } else {
                                val amountText = if (schedule.estimatedAmount > 0L) {
                                    "perkiraan ${Formatters.formatRupiah(schedule.estimatedAmount)}"
                                } else {
                                    "nominal fleksibel"
                                }
                                val (title, body, notifId) = if (slot == ScheduleAlarmReceiver.SLOT_EVENING) {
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
                                val soundUri = NotificationSoundHelper.resolveSoundUri(applicationContext, prefs)
                                ScheduleRingPayload(title, body, notifId, soundUri.toString())
                            }
                        }
                    }

                    if (triggerData == null) {
                        stopAlarmAndService(cancelNotification = true)
                    } else {
                        beginRinging(
                            title = triggerData.title,
                            body = triggerData.body,
                            notificationId = triggerData.notificationId,
                            soundUriStr = triggerData.soundUriStr,
                            durationMs = AUTO_STOP_DELAY_MS
                        )
                    }
                }
                return START_NOT_STICKY
            }

            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE)
                    ?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.reminder_notif_title)
                val body = intent?.getStringExtra(EXTRA_BODY)
                    ?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.reminder_notif_body)
                val notificationId = intent?.getIntExtra(EXTRA_NOTIFICATION_ID, DEFAULT_NOTIFICATION_ID)
                    ?: DEFAULT_NOTIFICATION_ID
                val soundUriStr = intent?.getStringExtra(EXTRA_SOUND_URI)
                val durationMs = intent?.getLongExtra(EXTRA_DURATION_MS, AUTO_STOP_DELAY_MS)
                    ?: AUTO_STOP_DELAY_MS

                acquireServiceWakeLock(durationMs + 10_000L)
                beginRinging(
                    title = title,
                    body = body,
                    notificationId = notificationId,
                    soundUriStr = soundUriStr,
                    durationMs = durationMs
                )
                return START_NOT_STICKY
            }
        }
    }

    private data class ScheduleRingPayload(
        val title: String,
        val body: String,
        val notificationId: Int,
        val soundUriStr: String
    )

    private fun startForegroundWithType(notificationId: Int, notification: Notification) {
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, notificationId, notification, fgType)
    }

    private fun beginRinging(
        title: String,
        body: String,
        notificationId: Int,
        soundUriStr: String?,
        durationMs: Long
    ) {
        activeTitle = title
        activeBody = body
        activeNotificationId = notificationId
        val fgNotification = buildRingingNotification(
            title = title,
            body = body,
            notificationId = notificationId
        )
        startForegroundWithType(notificationId, fgNotification)
        acquireServiceWakeLock(durationMs + 10_000L)
        startLoopingAlarmSound(soundUriStr)
        scheduleAutoStop(durationMs)
    }

    private fun buildCheckingNotification(): Notification {
        val channelId = NotificationSoundHelper.ensureSilentAlarmServiceChannel(this)
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Memeriksa jadwal pengingat...")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSilent(true)
            .setOngoing(true)
            .build()
    }

    private fun buildRingingNotification(
        title: String,
        body: String,
        notificationId: Int
    ): Notification {
        val channelId = NotificationSoundHelper.ensureSilentAlarmServiceChannel(this)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_STOP_ON_OPEN, true)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fullScreenIntent = Intent(this, AlarmAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val fullScreenPending = PendingIntent.getActivity(
            this,
            notificationId + 20_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, StopAlarmSoundReceiver::class.java).apply {
            action = StopAlarmSoundReceiver.ACTION_STOP_ALARM_SOUND
            putExtra(StopAlarmSoundReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val stopPending = PendingIntent.getBroadcast(
            this,
            notificationId + 10_000,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 500))
            .setContentIntent(openAppPending)
            .setFullScreenIntent(fullScreenPending, true)
            .setDeleteIntent(stopPending)
            .addAction(
                android.R.drawable.ic_lock_silent_mode,
                "Matikan Suara",
                stopPending
            )
            .build()
    }

    private fun postDismissibleFollowUpNotification() {
        val channelId = NotificationSoundHelper.ensureSilentAlarmServiceChannel(this)
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            activeNotificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val missedNotification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(activeTitle.ifBlank { getString(R.string.reminder_notif_title) })
            .setContentText(activeBody.ifBlank { getString(R.string.reminder_notif_body) })
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(activeBody.ifBlank { getString(R.string.reminder_notif_body) })
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(false)
            .setSilent(true)
            .setContentIntent(openAppPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(activeNotificationId + 30_000, missedNotification)
        }
    }

    private fun acquireServiceWakeLock(timeoutMs: Long) {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = runCatching {
            pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DompetBulanan:AlarmPlaybackServiceWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(timeoutMs.coerceIn(15_000L, 120_000L))
            }
        }.getOrNull()
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun requestAlarmAudioFocus() {
        val am = (audioManager ?: getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            ?.also { audioManager = it } ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setWillPauseWhenDucked(false)
                .build()
            audioFocusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
    }

    private fun abandonAlarmAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req ->
                runCatching { am.abandonAudioFocusRequest(req) }
            }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }

    private fun startLoopingAlarmSound(soundUriStr: String?) {
        stopPlaybackInternal()
        NotificationSoundHelper.stopAlarmSound()
        NotificationSoundHelper.stopPreview()

        requestAlarmAudioFocus()

        val candidateUris = buildList {
            soundUriStr?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { Uri.parse(raw) }.getOrNull()?.let { add(it) }
            }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            add(NotificationSoundHelper.presetUri(this@AlarmPlaybackService, "alarm_tegas"))
        }

        for (uri in candidateUris) {
            if (tryStartMediaPlayer(uri)) {
                isRingActive = true
                return
            }
        }

        // Last resort fallback via Ringtone API
        for (uri in candidateUris) {
            val started = runCatching {
                val ringtone = RingtoneManager.getRingtone(applicationContext, uri)
                if (ringtone != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ringtone.isLooping = true
                    }
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    fallbackRingtone = ringtone
                    ringtone.play()
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (started) {
                isRingActive = true
                return
            }
        }
    }

    private fun tryStartMediaPlayer(uri: Uri): Boolean {
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                runCatching { setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK) }
                setDataSource(applicationContext, uri)
                isLooping = true
                setVolume(1.0f, 1.0f)
                setOnErrorListener { failed, _, _ ->
                    runCatching { failed.release() }
                    if (mediaPlayer === failed) mediaPlayer = null
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            true
        }.getOrDefault(false)
    }

    private fun scheduleAutoStop(durationMs: Long) {
        mainHandler.removeCallbacks(autoStopRunnable)
        mainHandler.postDelayed(autoStopRunnable, durationMs.coerceIn(10_000L, 60_000L))
    }

    private fun stopPlaybackInternal() {
        isRingActive = false
        mainHandler.removeCallbacks(autoStopRunnable)
        runCatching {
            mediaPlayer?.let { p ->
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
        mediaPlayer = null
        runCatching { fallbackRingtone?.stop() }
        fallbackRingtone = null
        abandonAlarmAudioFocus()
    }

    private fun stopAlarmAndService(cancelNotification: Boolean) {
        resolveJob?.cancel()
        stopPlaybackInternal()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (cancelNotification && activeNotificationId > 0) {
            runCatching {
                NotificationManagerCompat.from(this).cancel(activeNotificationId)
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        resolveJob?.cancel()
        serviceScope.cancel()
        stopPlaybackInternal()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALARM = "com.example.notification.ACTION_START_ALARM"
        const val ACTION_TRIGGER_DAILY_ALARM = "com.example.notification.ACTION_TRIGGER_DAILY_ALARM"
        const val ACTION_TRIGGER_SCHEDULE_ALARM = "com.example.notification.ACTION_TRIGGER_SCHEDULE_ALARM"
        const val ACTION_STOP_ALARM = "com.example.notification.ACTION_STOP_ALARM_SERVICE"
        const val EXTRA_TITLE = "extra_alarm_title"
        const val EXTRA_BODY = "extra_alarm_body"
        const val EXTRA_NOTIFICATION_ID = "extra_alarm_notification_id"
        const val EXTRA_SOUND_URI = "extra_alarm_sound_uri"
        const val EXTRA_DURATION_MS = "extra_alarm_duration_ms"
        const val EXTRA_STOP_ON_OPEN = "extra_stop_on_open"
        const val DAILY_NOTIFICATION_ID = 1001
        const val DEFAULT_NOTIFICATION_ID = 1001
        const val AUTO_STOP_DELAY_MS = 45_000L

        fun triggerDailyAlarm(context: Context): Boolean {
            val intent = Intent(context, AlarmPlaybackService::class.java).apply {
                action = ACTION_TRIGGER_DAILY_ALARM
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }

        fun triggerScheduleAlarm(
            context: Context,
            scheduleId: Long,
            slot: String
        ): Boolean {
            val intent = Intent(context, AlarmPlaybackService::class.java).apply {
                action = ACTION_TRIGGER_SCHEDULE_ALARM
                putExtra(ScheduleAlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(ScheduleAlarmReceiver.EXTRA_SLOT, slot)
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }

        fun startAlarm(
            context: Context,
            title: String,
            body: String,
            notificationId: Int,
            soundUri: Uri,
            durationMs: Long = AUTO_STOP_DELAY_MS
        ): Boolean {
            val intent = Intent(context, AlarmPlaybackService::class.java).apply {
                action = ACTION_START_ALARM
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SOUND_URI, soundUri.toString())
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }

        fun stopAlarm(context: Context, notificationId: Int = -1) {
            val stopIntent = Intent(context, AlarmPlaybackService::class.java).apply {
                action = ACTION_STOP_ALARM
                if (notificationId > 0) {
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                }
            }
            runCatching { context.stopService(stopIntent) }
        }
    }
}
