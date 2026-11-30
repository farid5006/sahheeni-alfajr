package com.farid.sahheenialfajr.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.data.AppCrashLogger
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.model.PrayerType

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        acquireHandoffWakeLock(context)

        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
            ?: context.getString(R.string.challenge_default_title)
        val prayerKey = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_KEY)
        val isCustom = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_CUSTOM, false)
        val customAlarmId = intent.getIntExtra(AlarmScheduler.EXTRA_CUSTOM_ALARM_ID, -1)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val requireMath = intent.getBooleanExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, true)
        val firedTriggerMillis = intent.getLongExtra(AlarmScheduler.EXTRA_TRIGGER_MILLIS, 0L)
        val instanceId = System.currentTimeMillis()

        val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_PRAYER_KEY, prayerKey)
            putExtra(AlarmScheduler.EXTRA_IS_SNOOZE, isSnooze)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
            putExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, requireMath)
            putExtra(AlarmScheduler.EXTRA_ALARM_INSTANCE_ID, instanceId)
        }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            AppCrashLogger.recordNonFatal(context, "AlarmReceiver.startForegroundService", e)
        }

        if (!isTest && !isSnooze) {
            val minAfter = maxOf(System.currentTimeMillis() + 5_000L, firedTriggerMillis + 60_000L)
            val prayer = PrayerType.fromKey(prayerKey)
            if (prayer != null) {
                AlarmScheduler.schedulePrayerAlarm(context, prayer, minAfterMillis = minAfter)
            } else if (isCustom && customAlarmId > 0) {
                val prefs = AppPreferences(context)
                val item = prefs.getCustomAlarmById(customAlarmId)
                if (item != null) {
                    if (item.isOneTime) {
                        prefs.setCustomAlarmEnabled(item.id, false)
                    } else {
                        AlarmScheduler.scheduleCustomAlarm(context, item, minAfterMillis = minAfter)
                    }
                }
            }
        }
    }

    private fun acquireHandoffWakeLock(context: Context) {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SahheeniAlFajr::ReceiverHandoff"
            )
            wl.setReferenceCounted(false)
            wl.acquire(10_000L)
        } catch (_: Exception) {
        }
    }
}
