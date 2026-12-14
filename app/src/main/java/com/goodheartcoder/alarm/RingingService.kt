package com.goodheartcoder.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat

class RingingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val activeAlarmIds = mutableSetOf<Long>()
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var originalVolume: Int? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        audioManager = getSystemService(AudioManager::class.java)
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:alarm").apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRinging()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        if (alarmId >= 0) activeAlarmIds += alarmId

        val displayTime = intent?.getStringExtra(EXTRA_DISPLAY_TIME) ?: getString(R.string.alarm_ringing)
        startForeground(NOTIFICATION_ID, buildNotification(displayTime))

        if (mediaPlayer == null) {
            val soundUri = intent?.getStringExtra(EXTRA_SOUND_URI)?.let(Uri::parse)
            val gentleWake = intent?.getBooleanExtra(EXTRA_GENTLE_WAKE, true) ?: true
            val startVolume = intent?.getIntExtra(EXTRA_START_VOLUME, DEFAULT_START_VOLUME_PERCENT)
                ?: DEFAULT_START_VOLUME_PERCENT
            val loudDuration = intent?.getLongExtra(EXTRA_LOUD_DURATION, LOUD_START_SECONDS)
                ?: LOUD_START_SECONDS
            val quietVolume = intent?.getIntExtra(EXTRA_QUIET_VOLUME, QUIET_VOLUME_PERCENT)
                ?: QUIET_VOLUME_PERCENT
            val quietDuration = intent?.getLongExtra(EXTRA_QUIET_DURATION, QUIET_DURATION_SECONDS)
                ?: QUIET_DURATION_SECONDS
            val finalVolume = intent?.getIntExtra(EXTRA_FINAL_VOLUME, DEFAULT_FINAL_VOLUME_PERCENT)
                ?: DEFAULT_FINAL_VOLUME_PERCENT
            startPlayback(soundUri, gentleWake, startVolume, loudDuration, quietVolume, quietDuration, finalVolume)
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(
        soundUri: Uri?,
        gentleWake: Boolean,
        startVolumePercent: Int,
        loudDurationSeconds: Long,
        quietVolumePercent: Int,
        quietDurationSeconds: Long,
        finalVolumePercent: Int
    ) {
        val manager = audioManager ?: return
        originalVolume = manager.getStreamVolume(AudioManager.STREAM_ALARM)
        setAlarmVolume(if (gentleWake) startVolumePercent else 100)

        val player = MediaPlayer()
        try {
            player.setAudioStreamType(AudioManager.STREAM_ALARM)
            player.isLooping = true
            val uri = soundUri ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            if (uri != null) {
                player.setDataSource(this, uri)
            } else {
                player.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            }
            player.prepare()
            player.start()
            mediaPlayer = player
        } catch (_: Exception) {
            player.release()
            playFallback()
        }

        if (gentleWake) {
            val loudSeconds = if (TEST_MODE) LOUD_START_SECONDS else loudDurationSeconds.coerceAtLeast(1L)
            val quietSeconds = if (TEST_MODE) TEST_QUIET_SECONDS else quietDurationSeconds.coerceAtLeast(1L)
            handler.postDelayed({ setAlarmVolume(quietVolumePercent) }, loudSeconds * 1000L)
            handler.postDelayed(
                { setAlarmVolume(finalVolumePercent) },
                (loudSeconds + quietSeconds) * 1000L
            )
        }
    }

    private fun playFallback() {
        val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioStreamType(AudioManager.STREAM_ALARM)
                isLooping = true
                setDataSource(this@RingingService, fallback)
                prepare()
                start()
            }
        } catch (_: Exception) {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    private fun setAlarmVolume(percent: Int) {
        val manager = audioManager ?: return
        val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val target = (maximum * percent.coerceIn(0, 100) / 100f).toInt().coerceIn(0, maximum)
        manager.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)
    }

    private fun stopRinging() {
        handler.removeCallbacksAndMessages(null)
        mediaPlayer?.run {
            stopSafely()
            release()
        }
        mediaPlayer = null
        originalVolume?.let { audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) }
        originalVolume = null
        activeAlarmIds.clear()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun MediaPlayer.stopSafely() {
        try {
            if (isPlaying) stop()
        } catch (_: IllegalStateException) {
            // The player may already have stopped after an audio error.
        }
    }

    private fun buildNotification(displayTime: String): Notification {
        val ringingIntent = Intent(this, RingingActivity::class.java)
            .putExtra(EXTRA_DISPLAY_TIME, displayTime)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val fullScreenIntent = PendingIntent.getActivity(
            this,
            RINGING_REQUEST_CODE,
            ringingIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            Intent(this, RingingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(getString(R.string.alarm_ringing))
            .setContentText(displayTime)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .addAction(R.drawable.ic_delete, getString(R.string.stop), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alarm_channel_description)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopRinging()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_DISPLAY_TIME = "display_time"
        const val EXTRA_SOUND_URI = "sound_uri"
        const val EXTRA_GENTLE_WAKE = "gentle_wake"
        const val EXTRA_START_VOLUME = "start_volume"
        const val EXTRA_LOUD_DURATION = "loud_duration"
        const val EXTRA_QUIET_VOLUME = "quiet_volume"
        const val EXTRA_QUIET_DURATION = "quiet_duration"
        const val EXTRA_FINAL_VOLUME = "final_volume"
        const val ACTION_STOP = "com.goodheartcoder.alarm.STOP"

        const val DEFAULT_START_VOLUME_PERCENT = 100
        const val LOUD_START_SECONDS = 15L
        const val QUIET_VOLUME_PERCENT = 35
        const val QUIET_DURATION_SECONDS = 7L * 60L
        const val DEFAULT_FINAL_VOLUME_PERCENT = 100
        const val TEST_MODE = false
        private const val TEST_QUIET_SECONDS = 20L
        private const val CHANNEL_ID = "alarm_ringing"
        private const val NOTIFICATION_ID = 4200
        private const val RINGING_REQUEST_CODE = 4201
        private const val STOP_REQUEST_CODE = 4202
        private const val WAKE_LOCK_TIMEOUT_MS = 30 * 60 * 1000L
    }
}
