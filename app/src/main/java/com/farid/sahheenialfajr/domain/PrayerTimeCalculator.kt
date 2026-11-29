package com.farid.sahheenialfajr.domain

import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import com.farid.sahheenialfajr.model.CalcMethodOption
import com.farid.sahheenialfajr.model.PrayerAlarmConfig
import com.farid.sahheenialfajr.model.PrayerType
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

data class DailyPrayerSchedule(
    val adhanTimesMillis: Map<PrayerType, Long>
)

object PrayerTimeCalculator {

    fun calculateForDate(
        date: Date,
        latitude: Double,
        longitude: Double,
        methodOption: CalcMethodOption,
        useHanafiAsr: Boolean,
        manualAdjustments: Map<PrayerType, Int> = emptyMap(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): DailyPrayerSchedule {
        val cal = Calendar.getInstance(timeZone).apply { time = date }
        val dateComponents = DateComponents(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val params = methodOption.buildParameters().apply {
            madhab = if (useHanafiAsr) Madhab.HANAFI else Madhab.SHAFI
            adjustments.fajr = manualAdjustments[PrayerType.FAJR] ?: 0
            adjustments.dhuhr = manualAdjustments[PrayerType.DHUHR] ?: 0
            adjustments.asr = manualAdjustments[PrayerType.ASR] ?: 0
            adjustments.maghrib = manualAdjustments[PrayerType.MAGHRIB] ?: 0
            adjustments.isha = manualAdjustments[PrayerType.ISHA] ?: 0
        }
        val prayerTimes = PrayerTimes(Coordinates(latitude, longitude), dateComponents, params)
        fun normalizeMillis(rawMillis: Long): Long = (rawMillis / 1_000L) * 1_000L
        val map = linkedMapOf(
            PrayerType.FAJR to normalizeMillis(prayerTimes.fajr.time),
            PrayerType.DHUHR to normalizeMillis(prayerTimes.dhuhr.time),
            PrayerType.ASR to normalizeMillis(prayerTimes.asr.time),
            PrayerType.MAGHRIB to normalizeMillis(prayerTimes.maghrib.time),
            PrayerType.ISHA to normalizeMillis(prayerTimes.isha.time)
        )
        return DailyPrayerSchedule(map)
    }

    fun computeNextAlarmTimeMillis(
        config: PrayerAlarmConfig,
        nowMillis: Long,
        latitude: Double,
        longitude: Double,
        methodOption: CalcMethodOption,
        useHanafiAsr: Boolean,
        manualAdjustments: Map<PrayerType, Int> = emptyMap(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val offsetMillis = config.offsetMinutes * 60_000L

        val todaySchedule = calculateForDate(
            date = Date(nowMillis),
            latitude = latitude,
            longitude = longitude,
            methodOption = methodOption,
            useHanafiAsr = useHanafiAsr,
            manualAdjustments = manualAdjustments,
            timeZone = timeZone
        )
        val todayAdhan = todaySchedule.adhanTimesMillis.getValue(config.prayer)
        val todayTrigger = todayAdhan + offsetMillis
        if (todayTrigger > nowMillis + 5_000L) {
            return todayTrigger
        }

        val tomorrowCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val tomorrowSchedule = calculateForDate(
            date = tomorrowCal.time,
            latitude = latitude,
            longitude = longitude,
            methodOption = methodOption,
            useHanafiAsr = useHanafiAsr,
            manualAdjustments = manualAdjustments,
            timeZone = timeZone
        )
        return tomorrowSchedule.adhanTimesMillis.getValue(config.prayer) + offsetMillis
    }

    fun computeNextCustomAlarmMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long,
        repeatDays: Set<Int> = emptySet(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val base = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (repeatDays.isEmpty()) {
            if (base.timeInMillis <= nowMillis + 5_000L) {
                base.add(Calendar.DAY_OF_YEAR, 1)
            }
            return base.timeInMillis
        }

        for (dayOffset in 0..7) {
            val candidate = (base.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val dayOfWeek = candidate.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek in repeatDays && candidate.timeInMillis > nowMillis + 5_000L) {
                return candidate.timeInMillis
            }
        }
        base.add(Calendar.DAY_OF_YEAR, 1)
        return base.timeInMillis
    }
}
