package com.farid.sahheenialfajr.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.model.PrayerType

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "منبه صلاة الفجر"
        val prayerKey = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_KEY)
        val isCustom = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_CUSTOM, false)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val requireMath = intent.getBooleanExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, true)

        val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmScheduler.EXTRA_PRAYER_KEY, prayerKey)
            putExtra(AlarmScheduler.EXTRA_IS_SNOOZE, isSnooze)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
            putExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, requireMath)
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        // Schedule next day occurrence automatically for recurring alarms
        if (!isTest && !isSnooze) {
            val prayer = PrayerType.fromKey(prayerKey)
            if (prayer != null) {
                AlarmScheduler.schedulePrayerAlarm(context, prayer)
            } else if (isCustom) {
                AlarmScheduler.scheduleCustomAlarm(context)
            }
        }
    }
}
