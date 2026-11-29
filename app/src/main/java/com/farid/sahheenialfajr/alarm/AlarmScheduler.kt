package com.farid.sahheenialfajr.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.domain.PrayerTimeCalculator
import com.farid.sahheenialfajr.model.CustomAlarmItem
import com.farid.sahheenialfajr.model.PrayerType
import com.farid.sahheenialfajr.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NextAlarmSummary(
    val label: String,
    val triggerMillis: Long,
    val formattedTime: String
)

object AlarmScheduler {

    private const val CUSTOM_ALARM_REQUEST_CODE_BASE = 2000
    private const val SNOOZE_REQUEST_CODE = 301
    private const val TEST_ALARM_REQUEST_CODE = 401

    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_PRAYER_KEY = "extra_prayer_key"
    const val EXTRA_IS_CUSTOM = "extra_is_custom"
    const val EXTRA_CUSTOM_ALARM_ID = "extra_custom_alarm_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_IS_TEST = "extra_is_test"
    const val EXTRA_REQUIRE_MATH = "extra_require_math"

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun scheduleAllEnabled(context: Context) {
        val prefs = AppPreferences(context)
        for (prayer in PrayerType.entries) {
            val config = prefs.getPrayerAlarmConfig(prayer)
            if (config.enabled) {
                schedulePrayerAlarm(context, prayer)
            } else {
                cancelPrayerAlarm(context, prayer)
            }
        }
        for (item in prefs.getCustomAlarms()) {
            if (item.enabled) {
                scheduleCustomAlarm(context, item)
            } else {
                cancelCustomAlarm(context, item.id)
            }
        }
    }

    fun schedulePrayerAlarm(context: Context, prayer: PrayerType): Long? {
        val prefs = AppPreferences(context)
        val config = prefs.getPrayerAlarmConfig(prayer)
        if (!config.enabled) {
            cancelPrayerAlarm(context, prayer)
            return null
        }

        val triggerMillis = PrayerTimeCalculator.computeNextAlarmTimeMillis(
            config = config,
            nowMillis = System.currentTimeMillis(),
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            methodOption = prefs.calcMethod,
            useHanafiAsr = prefs.useHanafiAsr,
            manualAdjustments = prefs.getAllManualAdjustments()
        )

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, "منبه صلاة ${prayer.arabicName}")
            putExtra(EXTRA_PRAYER_KEY, prayer.key)
            putExtra(EXTRA_IS_CUSTOM, false)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_REQUIRE_MATH, true)
        }
        setAlarmClockInternal(context, prayer.requestCode, triggerMillis, intent)
        return triggerMillis
    }

    fun cancelPrayerAlarm(context: Context, prayer: PrayerType) {
        cancelByRequestCode(context, prayer.requestCode)
    }

    fun scheduleCustomAlarm(context: Context, item: CustomAlarmItem): Long? {
        if (!item.enabled) {
            cancelCustomAlarm(context, item.id)
            return null
        }
        val triggerMillis = PrayerTimeCalculator.computeNextCustomAlarmMillis(
            hour = item.hour,
            minute = item.minute,
            nowMillis = System.currentTimeMillis(),
            repeatDays = item.repeatDays
        )
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, item.displayTitle("منبه حر"))
            putExtra(EXTRA_IS_CUSTOM, true)
            putExtra(EXTRA_CUSTOM_ALARM_ID, item.id)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_REQUIRE_MATH, item.requireMathChallenge)
        }
        setAlarmClockInternal(
            context,
            CUSTOM_ALARM_REQUEST_CODE_BASE + item.id,
            triggerMillis,
            intent
        )
        return triggerMillis
    }

    fun cancelCustomAlarm(context: Context, alarmId: Int) {
        cancelByRequestCode(context, CUSTOM_ALARM_REQUEST_CODE_BASE + alarmId)
    }

    fun scheduleSnooze(
        context: Context,
        label: String,
        prayerKey: String?,
        snoozeMinutes: Int,
        requireMathChallenge: Boolean = true
    ) {
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, "$label (غفوة)")
            putExtra(EXTRA_PRAYER_KEY, prayerKey)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_REQUIRE_MATH, requireMathChallenge)
        }
        setAlarmClockInternal(context, SNOOZE_REQUEST_CODE, triggerMillis, intent)
    }

    fun scheduleTestAlarm(context: Context, delaySeconds: Int = 5) {
        val triggerMillis = System.currentTimeMillis() + delaySeconds * 1_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, "منبه تجريبي — صلاة الفجر")
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_IS_TEST, true)
            putExtra(EXTRA_REQUIRE_MATH, true)
        }
        setAlarmClockInternal(context, TEST_ALARM_REQUEST_CODE, triggerMillis, intent)
    }

    fun getNextScheduledSummary(context: Context): NextAlarmSummary? {
        val prefs = AppPreferences(context)
        val now = System.currentTimeMillis()
        val candidates = mutableListOf<Pair<String, Long>>()

        for (prayer in PrayerType.entries) {
            val config = prefs.getPrayerAlarmConfig(prayer)
            if (config.enabled) {
                val trigger = PrayerTimeCalculator.computeNextAlarmTimeMillis(
                    config = config,
                    nowMillis = now,
                    latitude = prefs.latitude,
                    longitude = prefs.longitude,
                    methodOption = prefs.calcMethod,
                    useHanafiAsr = prefs.useHanafiAsr,
                    manualAdjustments = prefs.getAllManualAdjustments()
                )
                candidates.add("صلاة ${prayer.arabicName}" to trigger)
            }
        }

        for (item in prefs.getCustomAlarms()) {
            if (item.enabled) {
                val trigger = PrayerTimeCalculator.computeNextCustomAlarmMillis(
                    hour = item.hour,
                    minute = item.minute,
                    nowMillis = now,
                    repeatDays = item.repeatDays
                )
                candidates.add(item.displayTitle("منبه حر") to trigger)
            }
        }

        val earliest = candidates.minByOrNull { it.second } ?: return null
        val fmt = SimpleDateFormat("hh:mm a", Locale("ar"))
        return NextAlarmSummary(
            label = earliest.first,
            triggerMillis = earliest.second,
            formattedTime = fmt.format(Date(earliest.second))
        )
    }

    private fun setAlarmClockInternal(
        context: Context,
        requestCode: Int,
        triggerMillis: Long,
        receiverIntent: Intent
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val operation = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val showIntent = PendingIntent.getActivity(
            context,
            requestCode + 10_000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val info = AlarmManager.AlarmClockInfo(triggerMillis, showIntent)
            alarmManager.setAlarmClock(info, operation)
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
            }
        }
    }

    private fun cancelByRequestCode(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }
}
