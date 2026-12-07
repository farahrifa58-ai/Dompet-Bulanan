package com.example.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import com.example.R
import com.example.data.local.UserSettings
import com.example.domain.AppNotificationSound
import com.example.domain.SoundSource
import kotlin.math.abs

object NotificationSoundHelper {

    private var previewPlayer: MediaPlayer? = null
    private var alarmPlayer: MediaPlayer? = null
    private var activeRingtoneFallback: Ringtone? = null
    private const val CHANNEL_PREFIX = "atur_uang_high_alarm_"
    private const val SERVICE_CHANNEL_ID = "dompet_bulanan_alarm_service_v1"

    fun rawResForPreset(key: String): Int {
        return when (key) {
            AppNotificationSound.BELL_PENGINGAT.key -> R.raw.sound_bell_pengingat
            AppNotificationSound.TONE_LEMBUT.key -> R.raw.sound_tone_lembut
            AppNotificationSound.ALARM_TEGAS.key -> R.raw.sound_alarm_tegas
            else -> R.raw.sound_chime_keuangan
        }
    }

    fun resolveSoundUri(context: Context, settings: UserSettings): Uri {
        return when (settings.soundSource) {
            SoundSource.SYSTEM_RINGTONE -> {
                val parsed = settings.systemSoundUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                parsed ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: presetUri(context, AppNotificationSound.CHIME_KEUANGAN.key)
            }
            SoundSource.APP_PRESET -> {
                presetUri(context, settings.appSoundKey)
            }
        }
    }

    fun presetUri(context: Context, key: String): Uri {
        val resId = rawResForPreset(key)
        return Uri.parse("android.resource://${context.packageName}/$resId")
    }

    fun currentSoundDisplayName(settings: UserSettings): String {
        return when (settings.soundSource) {
            SoundSource.SYSTEM_RINGTONE -> settings.systemSoundTitle?.takeIf { it.isNotBlank() }
                ?: "Nada Bawaan HP"
            SoundSource.APP_PRESET -> {
                AppNotificationSound.entries.firstOrNull { it.key == settings.appSoundKey }?.label
                    ?: AppNotificationSound.CHIME_KEUANGAN.label
            }
        }
    }

    fun ensureSilentAlarmServiceChannel(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(SERVICE_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    SERVICE_CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminder_channel_desc)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 500)
                    enableLights(true)
                    setSound(null, null)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
        return SERVICE_CHANNEL_ID
    }

    fun ensureHighPriorityChannel(context: Context, settings: UserSettings): String {
        val soundUri = resolveSoundUri(context, settings)
        val signature = abs(soundUri.toString().hashCode())
        val channelId = "$CHANNEL_PREFIX$signature"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notificationChannels
                .filter { it.id.startsWith(CHANNEL_PREFIX) && it.id != channelId }
                .forEach { old -> manager.deleteNotificationChannel(old.id) }

            if (manager.getNotificationChannel(channelId) == null) {
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val channel = NotificationChannel(
                    channelId,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminder_channel_desc)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 300, 150, 350)
                    enableLights(true)
                    setSound(soundUri, audioAttrs)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
        return channelId
    }

    @Synchronized
    fun playAlarmSound(context: Context, uri: Uri) {
        stopAlarmSound()
        stopPreview()
        runCatching {
            val appCtx = context.applicationContext
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                runCatching { setWakeMode(appCtx, PowerManager.PARTIAL_WAKE_LOCK) }
                setDataSource(appCtx, uri)
                isLooping = false
                setOnCompletionListener { completed ->
                    runCatching { completed.release() }
                    synchronized(this@NotificationSoundHelper) {
                        if (alarmPlayer === completed) alarmPlayer = null
                    }
                }
                setOnErrorListener { failed, _, _ ->
                    runCatching { failed.release() }
                    synchronized(this@NotificationSoundHelper) {
                        if (alarmPlayer === failed) alarmPlayer = null
                    }
                    true
                }
                prepare()
                start()
            }
            alarmPlayer = player
        }.onFailure {
            runCatching {
                val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone?.isLooping = false
                }
                ringtone?.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                activeRingtoneFallback = ringtone
                ringtone?.play()
            }
        }
    }

    @Synchronized
    fun stopAlarmSound() {
        runCatching {
            alarmPlayer?.let { p ->
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
        alarmPlayer = null
        runCatching {
            activeRingtoneFallback?.stop()
        }
        activeRingtoneFallback = null
    }

    @Synchronized
    fun playPreview(context: Context, uri: Uri) {
        stopPreview()
        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context.applicationContext, uri)
                isLooping = false
                setOnCompletionListener {
                    it.release()
                    synchronized(this@NotificationSoundHelper) {
                        if (previewPlayer === it) previewPlayer = null
                    }
                }
                prepare()
                start()
            }
            previewPlayer = player
        }.onFailure {
            runCatching {
                val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
                ringtone?.play()
            }
        }
    }

    @Synchronized
    fun stopPreview() {
        runCatching {
            previewPlayer?.let { p ->
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
        previewPlayer = null
    }
}
