package com.farid.sahheenialfajr.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.model.PrayerType

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "منبه صلاة الفجر"
        val prayerKey = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_KEY)
        val isCustom = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_CUSTOM, false)
        val customAlarmId = intent.getIntExtra(AlarmScheduler.EXTRA_CUSTOM_ALARM_ID, -1)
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

        if (!isTest && !isSnooze) {
            val prayer = PrayerType.fromKey(prayerKey)
            if (prayer != null) {
                AlarmScheduler.schedulePrayerAlarm(context, prayer)
            } else if (isCustom && customAlarmId > 0) {
                val prefs = AppPreferences(context)
                val item = prefs.getCustomAlarmById(customAlarmId)
                if (item != null) {
                    if (item.isOneTime) {
                        prefs.setCustomAlarmEnabled(item.id, false)
                    } else {
                        AlarmScheduler.scheduleCustomAlarm(context, item)
                    }
                }
            }
        }
    }
}
