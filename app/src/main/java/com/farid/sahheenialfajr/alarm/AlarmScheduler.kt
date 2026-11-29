package com.farid.sahheenialfajr.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.data.LocaleHelper
import com.farid.sahheenialfajr.domain.PrayerTimeCalculator
import com.farid.sahheenialfajr.model.CustomAlarmItem
import com.farid.sahheenialfajr.model.PrayerType
import com.farid.sahheenialfajr.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

data class NextAlarmSummary(
    val label: String,
    val triggerMillis: Long,
    val formattedTime: String
)

object AlarmScheduler {

    private const val CUSTOM_ALARM_REQUEST_CODE_BASE = 2_000
    private const val SNOOZE_REQUEST_CODE_BASE = 50_000
    private const val TEST_ALARM_REQUEST_CODE = 401
    private const val SHOW_INTENT_OFFSET = 100_000

    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_PRAYER_KEY = "extra_prayer_key"
    const val EXTRA_IS_CUSTOM = "extra_is_custom"
    const val EXTRA_CUSTOM_ALARM_ID = "extra_custom_alarm_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_IS_TEST = "extra_is_test"
    const val EXTRA_REQUIRE_MATH = "extra_require_math"
    const val EXTRA_TRIGGER_MILLIS = "extra_trigger_millis"
    const val EXTRA_ALARM_INSTANCE_ID = "extra_alarm_instance_id"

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

    fun schedulePrayerAlarm(
        context: Context,
        prayer: PrayerType,
        minAfterMillis: Long = System.currentTimeMillis() + 5_000L
    ): Long? {
        val prefs = AppPreferences(context)
        val config = prefs.getPrayerAlarmConfig(prayer)
        if (!config.enabled) {
            cancelPrayerAlarm(context, prayer)
            return null
        }

        val isAr = LocaleHelper.isArabic(context)
        val triggerMillis = PrayerTimeCalculator.computeNextAlarmTimeMillis(
            config = config,
            nowMillis = System.currentTimeMillis(),
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            methodOption = prefs.calcMethod,
            useHanafiAsr = prefs.useHanafiAsr,
            manualAdjustments = prefs.getAllManualAdjustments(),
            minAfterMillis = minAfterMillis
        )

        val label = context.getString(R.string.alarm_prayer_label_format, prayer.displayName(isAr))
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_PRAYER_KEY, prayer.key)
            putExtra(EXTRA_IS_CUSTOM, false)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_REQUIRE_MATH, true)
            putExtra(EXTRA_TRIGGER_MILLIS, triggerMillis)
        }
        setAlarmClockInternal(context, prayer.requestCode, triggerMillis, intent)
        return triggerMillis
    }

    fun cancelPrayerAlarm(context: Context, prayer: PrayerType) {
        cancelByRequestCode(context, prayer.requestCode)
    }

    fun scheduleCustomAlarm(
        context: Context,
        item: CustomAlarmItem,
        minAfterMillis: Long = System.currentTimeMillis() + 5_000L
    ): Long? {
        if (!item.enabled) {
            cancelCustomAlarm(context, item.id)
            return null
        }
        val triggerMillis = PrayerTimeCalculator.computeNextCustomAlarmMillis(
            hour = item.hour,
            minute = item.minute,
            nowMillis = System.currentTimeMillis(),
            repeatDays = item.validRepeatDays,
            minAfterMillis = minAfterMillis
        )
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, item.displayTitle(context.getString(R.string.custom_alarm_title)))
            putExtra(EXTRA_IS_CUSTOM, true)
            putExtra(EXTRA_CUSTOM_ALARM_ID, item.id)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_REQUIRE_MATH, item.requireMathChallenge)
            putExtra(EXTRA_TRIGGER_MILLIS, triggerMillis)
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
        val suffix = context.getString(R.string.snooze_label_suffix)
        val snoozeLabel = if (label.endsWith(suffix) || label.endsWith("(غفوة)") || label.endsWith("(Snooze)")) {
            label
        } else {
            "$label$suffix"
        }
        val snoozeCode = SNOOZE_REQUEST_CODE_BASE + ((prayerKey ?: label).hashCode() and 0x3FF)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, snoozeLabel)
            putExtra(EXTRA_PRAYER_KEY, prayerKey)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_REQUIRE_MATH, requireMathChallenge)
            putExtra(EXTRA_TRIGGER_MILLIS, triggerMillis)
        }
        setAlarmClockInternal(context, snoozeCode, triggerMillis, intent)
    }

    fun scheduleTestAlarm(context: Context, delaySeconds: Int = 5) {
        val triggerMillis = System.currentTimeMillis() + delaySeconds * 1_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_LABEL, context.getString(R.string.challenge_test_title))
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_IS_TEST, true)
            putExtra(EXTRA_REQUIRE_MATH, true)
            putExtra(EXTRA_TRIGGER_MILLIS, triggerMillis)
        }
        setAlarmClockInternal(context, TEST_ALARM_REQUEST_CODE, triggerMillis, intent)
    }

    fun getNextScheduledSummary(context: Context): NextAlarmSummary? {
        val prefs = AppPreferences(context)
        val isAr = LocaleHelper.isArabic(context)
        val locale = LocaleHelper.effectiveLocale(context)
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
                candidates.add(context.getString(R.string.prayer_title_format, prayer.displayName(isAr)) to trigger)
            }
        }

        for (item in prefs.getCustomAlarms()) {
            if (item.enabled) {
                val trigger = PrayerTimeCalculator.computeNextCustomAlarmMillis(
                    hour = item.hour,
                    minute = item.minute,
                    nowMillis = now,
                    repeatDays = item.validRepeatDays
                )
                candidates.add(item.displayTitle(context.getString(R.string.custom_alarm_summary_name)) to trigger)
            }
        }

        val earliest = candidates.minByOrNull { it.second } ?: return null
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "hh:mm a"
        val fmt = SimpleDateFormat(pattern, locale)
        val dayPrefix = formatRelativeDay(context, earliest.second, now, locale)
        return NextAlarmSummary(
            label = earliest.first,
            triggerMillis = earliest.second,
            formattedTime = "$dayPrefix ${fmt.format(Date(earliest.second))}"
        )
    }

    private fun formatRelativeDay(
        context: Context,
        targetMillis: Long,
        nowMillis: Long,
        locale: java.util.Locale
    ): String {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }
        val nowDay = nowCal.get(Calendar.YEAR) * 1000 + nowCal.get(Calendar.DAY_OF_YEAR)
        val targetDay = targetCal.get(Calendar.YEAR) * 1000 + targetCal.get(Calendar.DAY_OF_YEAR)
        if (nowDay == targetDay) return context.getString(R.string.day_today)

        val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val tomorrowDay = tomorrowCal.get(Calendar.YEAR) * 1000 + tomorrowCal.get(Calendar.DAY_OF_YEAR)
        if (tomorrowDay == targetDay) return context.getString(R.string.day_tomorrow)

        return SimpleDateFormat("EEEE", locale).format(Date(targetMillis))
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
            requestCode + SHOW_INTENT_OFFSET,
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
