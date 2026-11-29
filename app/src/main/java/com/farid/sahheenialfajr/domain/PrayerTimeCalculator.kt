package com.farid.sahheenialfajr.domain

import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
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
        val coords = Coordinates(latitude, longitude)
        val params = methodOption.buildParameters().apply {
            madhab = if (useHanafiAsr) Madhab.HANAFI else Madhab.SHAFI
            highLatitudeRule = if (kotlin.math.abs(latitude) > 48.0) {
                HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            } else {
                HighLatitudeRule.MIDDLE_OF_THE_NIGHT
            }
            adjustments.fajr = manualAdjustments[PrayerType.FAJR] ?: 0
            adjustments.dhuhr = manualAdjustments[PrayerType.DHUHR] ?: 0
            adjustments.asr = manualAdjustments[PrayerType.ASR] ?: 0
            adjustments.maghrib = manualAdjustments[PrayerType.MAGHRIB] ?: 0
            adjustments.isha = manualAdjustments[PrayerType.ISHA] ?: 0
        }
        val prayerTimes = PrayerTimes(coords, dateComponents, params)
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
        timeZone: TimeZone = TimeZone.getDefault(),
        minAfterMillis: Long = nowMillis + 5_000L
    ): Long {
        val offsetMillis = config.offsetMinutes * 60_000L

        for (dayOffset in -1..2) {
            val dayCal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val schedule = calculateForDate(
                date = dayCal.time,
                latitude = latitude,
                longitude = longitude,
                methodOption = methodOption,
                useHanafiAsr = useHanafiAsr,
                manualAdjustments = manualAdjustments,
                timeZone = timeZone
            )
            val trigger = schedule.adhanTimesMillis.getValue(config.prayer) + offsetMillis
            if (trigger > minAfterMillis) {
                return trigger
            }
        }

        val fallbackCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 2)
        }
        return calculateForDate(
            date = fallbackCal.time,
            latitude = latitude,
            longitude = longitude,
            methodOption = methodOption,
            useHanafiAsr = useHanafiAsr,
            manualAdjustments = manualAdjustments,
            timeZone = timeZone
        ).adhanTimesMillis.getValue(config.prayer) + offsetMillis
    }

    fun computeNextCustomAlarmMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long,
        repeatDays: Set<Int> = emptySet(),
        timeZone: TimeZone = TimeZone.getDefault(),
        minAfterMillis: Long = nowMillis + 5_000L
    ): Long {
        val clampedHour = hour.coerceIn(0, 23)
        val clampedMinute = minute.coerceIn(0, 59)
        val validDays = repeatDays.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()

        fun buildCandidateForOffset(dayOffset: Int): Calendar {
            return Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, clampedHour)
                set(Calendar.MINUTE, clampedMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }

        if (validDays.isEmpty()) {
            for (dayOffset in 0..2) {
                val candidate = buildCandidateForOffset(dayOffset)
                if (candidate.timeInMillis > minAfterMillis) {
                    return candidate.timeInMillis
                }
            }
            return buildCandidateForOffset(1).timeInMillis
        }

        for (dayOffset in 0..8) {
            val candidate = buildCandidateForOffset(dayOffset)
            val dayOfWeek = candidate.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek in validDays && candidate.timeInMillis > minAfterMillis) {
                return candidate.timeInMillis
            }
        }
        return buildCandidateForOffset(1).timeInMillis
    }
}
