package com.farid.sahheenialfajr.alarm

import android.app.ActivityOptions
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
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
    private var audioFocusRequest: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())

    private var currentLabel: String = ""
    private var currentPrayerKey: String? = null
    private var currentRequireMath: Boolean = true
    private var currentInstanceId: Long = 0L
    private var isServiceActive: Boolean = false
    private var isPausedForDecision: Boolean = false
    private var isDucked: Boolean = false

    private var initialAlarmVolume: Int = -1
    private var ignoreVolumeChangesUntilMs: Long = 0L
    private var volumeReceiverRegistered: Boolean = false

    private val restoreAudioRunnable = Runnable {
        if (!isPausedForDecision && isServiceActive) {
            restoreFullVolumeAndVibration()
        }
    }

    private val volumeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_SYSTEM_VOLUME_CHANGED) return
            if (SystemClock.elapsedRealtime() < ignoreVolumeChangesUntilMs) return
            if (!isServiceActive || isPausedForDecision || isDucked) return

            val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
            if (isDuckTriggerStream(streamType)) {
                if (streamType == AudioManager.STREAM_ALARM) {
                    restoreSystemAlarmVolume()
                }
                duckAudioTemporarily(broadcastUiNotice = true)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent.action) {
            ACTION_START -> {
                isServiceActive = true
                isPausedForDecision = false
                isDucked = false
                currentLabel = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
                    ?: getString(R.string.challenge_default_title)
                currentPrayerKey = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_KEY)
                currentRequireMath = intent.getBooleanExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, true)
                currentInstanceId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_INSTANCE_ID, System.currentTimeMillis())
                startAlarmPlayback()
            }
            ACTION_DUCK_AUDIO -> {
                if (!isServiceActive) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                duckAudioTemporarily(broadcastUiNotice = true)
            }
            ACTION_RESTORE_AUDIO -> {
                if (!isServiceActive) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!isPausedForDecision) {
                    handler.removeCallbacks(restoreAudioRunnable)
                    restoreFullVolumeAndVibration()
                }
            }
            ACTION_PAUSE_FOR_DECISION -> {
                if (!isServiceActive) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                pauseForDecision()
            }
            ACTION_STOP -> stopAlarmAndService()
            else -> {
                if (!isServiceActive) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startAlarmPlayback() {
        createChannelIfNeeded()

        val challengeIntent = Intent(this, AlarmChallengeActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, currentLabel)
            putExtra(AlarmScheduler.EXTRA_PRAYER_KEY, currentPrayerKey)
            putExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, currentRequireMath)
            putExtra(AlarmScheduler.EXTRA_ALARM_INSTANCE_ID, currentInstanceId)
        }

        val fullScreenPendingIntent = buildFullScreenPendingIntent(challengeIntent)

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        try {
            nm?.cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(currentLabel)
            .setContentText(getString(R.string.alarm_notif_text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)

        acquireWakeLock()
        captureInitialAlarmVolumeAndListen()
        requestAlarmAudioFocus()
        startMediaPlayer()
        startVibration()

        try {
            startActivity(challengeIntent)
        } catch (_: Exception) {
            // Full-screen intent handles locked launches on modern Android
        }
    }

    private fun buildFullScreenPendingIntent(challengeIntent: Intent): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val optionsBundle: Bundle = ActivityOptions.makeBasic()
                    .setPendingIntentCreatorBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
                return PendingIntent.getActivity(this, 501, challengeIntent, flags, optionsBundle)
            } catch (_: Exception) {
            }
        }
        return PendingIntent.getActivity(this, 501, challengeIntent, flags)
    }

    private fun captureInitialAlarmVolumeAndListen() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager = am
        if (initialAlarmVolume < 0) {
            try {
                initialAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
            } catch (_: Exception) {
            }
        }

        if (!volumeReceiverRegistered) {
            ignoreVolumeChangesUntilMs = SystemClock.elapsedRealtime() + 600L
            val filter = IntentFilter(ACTION_SYSTEM_VOLUME_CHANGED)
            try {
                ContextCompat.registerReceiver(
                    this,
                    volumeChangeReceiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                volumeReceiverRegistered = true
            } catch (_: Exception) {
            }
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

    private fun restoreSystemAlarmVolume() {
        val am = audioManager ?: return
        ignoreVolumeChangesUntilMs = SystemClock.elapsedRealtime() + 800L
        try {
            if (initialAlarmVolume > 0 && am.getStreamVolume(AudioManager.STREAM_ALARM) != initialAlarmVolume) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, initialAlarmVolume, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun requestAlarmAudioFocus() {
        val am = audioManager ?: (getSystemService(Context.AUDIO_SERVICE) as? AudioManager) ?: return
        audioManager = am
        if (audioFocusRequest != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .build()
        try {
            am.requestAudioFocus(req)
            audioFocusRequest = req
        } catch (_: Exception) {
        }
    }

    private fun abandonAlarmAudioFocus() {
        val am = audioManager ?: return
        val req = audioFocusRequest ?: return
        try {
            am.abandonAudioFocusRequest(req)
        } catch (_: Exception) {
        }
        audioFocusRequest = null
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
        tryStartCandidateUri(candidateUris, 0)
    }

    private fun tryStartCandidateUri(uris: List<Uri>, index: Int) {
        if (index >= uris.size || !isServiceActive) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val player = MediaPlayer()
        try {
            player.setAudioAttributes(attrs)
            player.setDataSource(this, uris[index])
            player.isLooping = true
            player.setOnPreparedListener { mp ->
                if (!isServiceActive || isPausedForDecision) {
                    try {
                        mp.release()
                    } catch (_: Exception) {
                    }
                    return@setOnPreparedListener
                }
                val vol = if (isDucked) 0.05f else 1.0f
                try {
                    mp.setVolume(vol, vol)
                    mp.start()
                } catch (_: Exception) {
                }
            }
            player.setOnErrorListener { mp, _, _ ->
                try {
                    mp.release()
                } catch (_: Exception) {
                }
                if (mediaPlayer === mp) mediaPlayer = null
                tryStartCandidateUri(uris, index + 1)
                true
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (_: Exception) {
            try {
                player.release()
            } catch (_: Exception) {
            }
            if (mediaPlayer === player) mediaPlayer = null
            tryStartCandidateUri(uris, index + 1)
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
        try {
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
        } catch (_: Exception) {
        }
    }

    private fun duckAudioTemporarily(broadcastUiNotice: Boolean) {
        if (isPausedForDecision) return
        isDucked = true
        val prefs = AppPreferences(this)
        val duckSeconds = prefs.duckDurationSeconds
        handler.removeCallbacks(restoreAudioRunnable)
        try {
            mediaPlayer?.setVolume(0.05f, 0.05f)
        } catch (_: Exception) {
        }
        vibrator?.cancel()
        handler.postDelayed(restoreAudioRunnable, duckSeconds * 1_000L)
        if (broadcastUiNotice) {
            val broadcast = Intent(ACTION_DUCK_TRIGGERED).apply {
                setPackage(packageName)
            }
            sendBroadcast(broadcast)
        }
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
            try {
                it.setVolume(1.0f, 1.0f)
            } catch (_: Exception) {
            }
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
        isServiceActive = false
        isDucked = false
        initialAlarmVolume = -1
        handler.removeCallbacks(restoreAudioRunnable)
        unregisterVolumeListener()
        stopMediaPlayer()
        abandonAlarmAudioFocus()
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
        try {
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SahheeniAlFajr::AlarmWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(60 * 60 * 1_000L)
            }
        } catch (_: Exception) {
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
            try {
                nm.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            } catch (_: Exception) {
            }
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alarm_channel_desc)
                setSound(null, null)
                enableVibration(false)
                try {
                    setBypassDnd(true)
                } catch (_: Exception) {
                }
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        isServiceActive = false
        handler.removeCallbacks(restoreAudioRunnable)
        unregisterVolumeListener()
        stopMediaPlayer()
        abandonAlarmAudioFocus()
        vibrator?.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val LEGACY_CHANNEL_ID = "sahheeni_alarm_channel"
        const val CHANNEL_ID = "sahheeni_alarm_channel_v2"
        private const val NOTIFICATION_ID = 7001

        private const val ACTION_SYSTEM_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"

        const val ACTION_START = "com.farid.sahheenialfajr.action.START"
        const val ACTION_DUCK_AUDIO = "com.farid.sahheenialfajr.action.DUCK"
        const val ACTION_RESTORE_AUDIO = "com.farid.sahheenialfajr.action.RESTORE"
        const val ACTION_PAUSE_FOR_DECISION = "com.farid.sahheenialfajr.action.PAUSE_DECISION"
        const val ACTION_STOP = "com.farid.sahheenialfajr.action.STOP"
        const val ACTION_DUCK_TRIGGERED = "com.farid.sahheenialfajr.action.DUCK_TRIGGERED"

        internal fun isDuckTriggerStream(streamType: Int): Boolean {
            return streamType == AudioManager.STREAM_ALARM ||
                streamType == AudioManager.STREAM_MUSIC ||
                streamType == AudioManager.STREAM_ACCESSIBILITY ||
                streamType == AudioManager.STREAM_RING
        }

        fun sendCommand(context: Context, action: String) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                this.action = action
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
