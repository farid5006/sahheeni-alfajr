package com.farid.sahheenialfajr.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.ui.AlarmChallengeActivity

class AlarmForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private val handler = Handler(Looper.getMainLooper())

    private var currentLabel: String = "منبه صلاة الفجر"
    private var currentPrayerKey: String? = null
    private var currentRequireMath: Boolean = true
    private var isPausedForDecision: Boolean = false
    private var isDucked: Boolean = false

    private var initialAlarmVolume: Int = -1
    private var initialMusicVolume: Int = -1
    private var ignoreVolumeChangesUntilMs: Long = 0L
    private var volumeReceiverRegistered: Boolean = false

    private val restoreAudioRunnable = Runnable {
        if (!isPausedForDecision) {
            restoreFullVolumeAndVibration()
        }
    }

    private val volumeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_SYSTEM_VOLUME_CHANGED) return
            if (SystemClock.elapsedRealtime() < ignoreVolumeChangesUntilMs) return
            if (isPausedForDecision || isDucked) return

            val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
            if (streamType == AudioManager.STREAM_ALARM || streamType == AudioManager.STREAM_MUSIC) {
                restoreSystemStreamVolumes()
                duckAudioTemporarily()
                notifyActivityDuckTriggered()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DUCK_AUDIO -> duckAudioTemporarily()
            ACTION_RESTORE_AUDIO -> {
                if (!isPausedForDecision) {
                    handler.removeCallbacks(restoreAudioRunnable)
                    restoreFullVolumeAndVibration()
                }
            }
            ACTION_PAUSE_FOR_DECISION -> pauseForDecision()
            ACTION_STOP -> stopAlarmAndService()
            else -> {
                isPausedForDecision = false
                isDucked = false
                currentLabel = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
                    ?: getString(R.string.challenge_default_title)
                currentPrayerKey = intent?.getStringExtra(AlarmScheduler.EXTRA_PRAYER_KEY)
                currentRequireMath = intent?.getBooleanExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, true) ?: true
                startAlarmPlayback()
            }
        }
        return START_STICKY
    }

    private fun startAlarmPlayback() {
        createChannelIfNeeded()
        acquireWakeLock()
        captureInitialVolumesAndListen()

        val challengeIntent = Intent(this, AlarmChallengeActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, currentLabel)
            putExtra(AlarmScheduler.EXTRA_PRAYER_KEY, currentPrayerKey)
            putExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, currentRequireMath)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            501,
            challengeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(currentLabel)
            .setContentText(getString(R.string.alarm_notif_text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)

        startMediaPlayer()
        startVibration()

        try {
            startActivity(challengeIntent)
        } catch (_: Exception) {
            // Full-screen intent handles locked/background launches on modern Android
        }
    }

    private fun captureInitialVolumesAndListen() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager = am
        initialAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
        initialMusicVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)

        if (!volumeReceiverRegistered) {
            val filter = IntentFilter(ACTION_SYSTEM_VOLUME_CHANGED)
            ContextCompat.registerReceiver(
                this,
                volumeChangeReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            volumeReceiverRegistered = true
        }
    }

    private fun unregisterVolumeListener() {
        if (volumeReceiverRegistered) {
            try {
                unregisterReceiver(volumeChangeReceiver)
            } catch (_: Exception) {
            }
            volumeReceiverRegistered = false
        }
    }

    private fun restoreSystemStreamVolumes() {
        val am = audioManager ?: return
        ignoreVolumeChangesUntilMs = SystemClock.elapsedRealtime() + 800L
        try {
            if (initialAlarmVolume > 0 && am.getStreamVolume(AudioManager.STREAM_ALARM) != initialAlarmVolume) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, initialAlarmVolume, 0)
            }
            if (initialMusicVolume >= 0 && am.getStreamVolume(AudioManager.STREAM_MUSIC) != initialMusicVolume) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, initialMusicVolume, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun notifyActivityDuckTriggered() {
        val broadcast = Intent(ACTION_DUCK_TRIGGERED).apply {
            setPackage(packageName)
        }
        sendBroadcast(broadcast)
    }

    private fun startMediaPlayer() {
        stopMediaPlayer()
        val prefs = AppPreferences(this)
        val savedUriString = prefs.ringtoneUri
        val candidateUris = buildList<Uri> {
            if (!savedUriString.isNullOrBlank()) {
                add(Uri.parse(savedUriString))
            }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let { add(it) }
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        for (uri in candidateUris) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(attrs)
                player.setDataSource(this, uri)
                player.isLooping = true
                player.prepare()
                player.setVolume(1.0f, 1.0f)
                player.start()
                mediaPlayer = player
                return
            } catch (_: Exception) {
                try {
                    player.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun startVibration() {
        val prefs = AppPreferences(this)
        if (!prefs.vibrateEnabled) return

        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        vibrator = vib
        val pattern = longArrayOf(0, 700, 500, 700, 900)
        val effect = VibrationEffect.createWaveform(pattern, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = android.os.VibrationAttributes.createForUsage(
                android.os.VibrationAttributes.USAGE_ALARM
            )
            vib.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            @Suppress("DEPRECATION")
            vib.vibrate(effect, audioAttrs)
        }
    }

    private fun duckAudioTemporarily() {
        if (isPausedForDecision) return
        isDucked = true
        val prefs = AppPreferences(this)
        val duckSeconds = prefs.duckDurationSeconds
        handler.removeCallbacks(restoreAudioRunnable)
        mediaPlayer?.setVolume(0.05f, 0.05f)
        vibrator?.cancel()
        handler.postDelayed(restoreAudioRunnable, duckSeconds * 1_000L)
    }

    private fun restoreFullVolumeAndVibration() {
        isDucked = false
        mediaPlayer?.let {
            if (!it.isPlaying) {
                try {
                    it.start()
                } catch (_: Exception) {
                }
            }
            it.setVolume(1.0f, 1.0f)
        }
        startVibration()
    }

    private fun pauseForDecision() {
        isPausedForDecision = true
        isDucked = false
        handler.removeCallbacks(restoreAudioRunnable)
        mediaPlayer?.let {
            if (it.isPlaying) {
                try {
                    it.pause()
                } catch (_: Exception) {
                }
            }
        }
        vibrator?.cancel()
    }

    private fun stopAlarmAndService() {
        isDucked = false
        handler.removeCallbacks(restoreAudioRunnable)
        unregisterVolumeListener()
        stopMediaPlayer()
        vibrator?.cancel()
        vibrator = null
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopMediaPlayer() {
        mediaPlayer?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: Exception) {
            }
            try {
                it.release()
            } catch (_: Exception) {
            }
        }
        mediaPlayer = null
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SahheeniAlFajr::AlarmWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(30 * 60 * 1_000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                try {
                    it.release()
                } catch (_: Exception) {
                }
            }
        }
        wakeLock = null
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alarm_channel_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(restoreAudioRunnable)
        unregisterVolumeListener()
        stopMediaPlayer()
        vibrator?.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "sahheeni_alarm_channel"
        private const val NOTIFICATION_ID = 7001

        private const val ACTION_SYSTEM_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"

        const val ACTION_START = "com.farid.sahheenialfajr.action.START"
        const val ACTION_DUCK_AUDIO = "com.farid.sahheenialfajr.action.DUCK"
        const val ACTION_RESTORE_AUDIO = "com.farid.sahheenialfajr.action.RESTORE"
        const val ACTION_PAUSE_FOR_DECISION = "com.farid.sahheenialfajr.action.PAUSE_DECISION"
        const val ACTION_STOP = "com.farid.sahheenialfajr.action.STOP"
        const val ACTION_DUCK_TRIGGERED = "com.farid.sahheenialfajr.action.DUCK_TRIGGERED"

        fun sendCommand(context: Context, action: String) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
