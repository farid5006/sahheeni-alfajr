package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.domain.PrayerTimeCalculator
import com.farid.sahheenialfajr.model.CalcMethodOption
import com.farid.sahheenialfajr.model.CityPreset
import com.farid.sahheenialfajr.model.PrayerAlarmConfig
import com.farid.sahheenialfajr.model.PrayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerTimeCalculatorTest {

    private val cairoTz: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

    @Test
    fun `cairo prayer times follow chronological order`() {
        val cal = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 28, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val schedule = PrayerTimeCalculator.calculateForDate(
            date = cal.time,
            latitude = CityPreset.DEFAULT_CAIRO.latitude,
            longitude = CityPreset.DEFAULT_CAIRO.longitude,
            methodOption = CalcMethodOption.EGYPTIAN,
            useHanafiAsr = false,
            timeZone = cairoTz
        )

        val fajr = schedule.adhanTimesMillis.getValue(PrayerType.FAJR)
        val dhuhr = schedule.adhanTimesMillis.getValue(PrayerType.DHUHR)
        val asr = schedule.adhanTimesMillis.getValue(PrayerType.ASR)
        val maghrib = schedule.adhanTimesMillis.getValue(PrayerType.MAGHRIB)
        val isha = schedule.adhanTimesMillis.getValue(PrayerType.ISHA)

        assertTrue(fajr < dhuhr)
        assertTrue(dhuhr < asr)
        assertTrue(asr < maghrib)
        assertTrue(maghrib < isha)
    }

    @Test
    fun `computeNextAlarmTimeMillis rolls over to next day when today alarm passed`() {
        val morningCal = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 28, 1, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todaySchedule = PrayerTimeCalculator.calculateForDate(
            date = morningCal.time,
            latitude = CityPreset.DEFAULT_CAIRO.latitude,
            longitude = CityPreset.DEFAULT_CAIRO.longitude,
            methodOption = CalcMethodOption.EGYPTIAN,
            useHanafiAsr = false,
            timeZone = cairoTz
        )
        val fajrToday = todaySchedule.adhanTimesMillis.getValue(PrayerType.FAJR)

        val config = PrayerAlarmConfig(PrayerType.FAJR, enabled = true, offsetMinutes = -20)
        val triggerBeforeFajr = PrayerTimeCalculator.computeNextAlarmTimeMillis(
            config = config,
            nowMillis = morningCal.timeInMillis,
            latitude = CityPreset.DEFAULT_CAIRO.latitude,
            longitude = CityPreset.DEFAULT_CAIRO.longitude,
            methodOption = CalcMethodOption.EGYPTIAN,
            useHanafiAsr = false,
            timeZone = cairoTz
        )
        assertEquals(fajrToday - 20 * 60_000L, triggerBeforeFajr)

        val afternoonCal = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 28, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerNextDay = PrayerTimeCalculator.computeNextAlarmTimeMillis(
            config = config,
            nowMillis = afternoonCal.timeInMillis,
            latitude = CityPreset.DEFAULT_CAIRO.latitude,
            longitude = CityPreset.DEFAULT_CAIRO.longitude,
            methodOption = CalcMethodOption.EGYPTIAN,
            useHanafiAsr = false,
            timeZone = cairoTz
        )
        assertTrue(triggerNextDay > afternoonCal.timeInMillis)
        assertTrue(triggerNextDay > fajrToday + 12 * 3600_000L)
    }

    @Test
    fun `computeNextCustomAlarmMillis schedules tomorrow if time already passed today`() {
        val nowCal = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 28, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = PrayerTimeCalculator.computeNextCustomAlarmMillis(
            hour = 13,
            minute = 30,
            nowMillis = nowCal.timeInMillis,
            timeZone = cairoTz
        )
        val expected = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 29, 13, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, next)
    }

    @Test
    fun `computeNextCustomAlarmMillis selects next matching weekday when repeatDays set`() {
        // 2026-11-28 is Saturday at 15:00 Cairo time
        val nowCal = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 28, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Repeat on Monday only -> next Monday is 2026-11-30
        val next = PrayerTimeCalculator.computeNextCustomAlarmMillis(
            hour = 14,
            minute = 15,
            nowMillis = nowCal.timeInMillis,
            repeatDays = setOf(Calendar.MONDAY),
            timeZone = cairoTz
        )
        val expected = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 30, 14, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, next)
    }
}
