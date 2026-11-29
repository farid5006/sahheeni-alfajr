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
    private val londonTz: TimeZone = TimeZone.getTimeZone("Europe/London")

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
    fun `high latitude london summer prayer times remain valid and ordered`() {
        val summerCal = Calendar.getInstance(londonTz).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val london = CityPreset.PRESETS.first { it.countryCode == "GB" }
        val schedule = PrayerTimeCalculator.calculateForDate(
            date = summerCal.time,
            latitude = london.latitude,
            longitude = london.longitude,
            methodOption = CalcMethodOption.MUSLIM_WORLD_LEAGUE,
            useHanafiAsr = false,
            timeZone = londonTz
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
    fun `midnight crossing negative offset never loops in the past`() {
        val london = CityPreset.PRESETS.first { it.countryCode == "GB" }
        // In June in London, Fajr is around 02:30 BST; with -120 min offset, Day D+1 trigger is after 00:30 or ~23:30
        val lateNight = Calendar.getInstance(londonTz).apply {
            set(2026, Calendar.JUNE, 21, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val config = PrayerAlarmConfig(PrayerType.FAJR, enabled = true, offsetMinutes = -120)
        val next = PrayerTimeCalculator.computeNextAlarmTimeMillis(
            config = config,
            nowMillis = lateNight.timeInMillis,
            latitude = london.latitude,
            longitude = london.longitude,
            methodOption = CalcMethodOption.MUSLIM_WORLD_LEAGUE,
            useHanafiAsr = false,
            timeZone = londonTz
        )
        assertTrue(next > lateNight.timeInMillis + 5_000L)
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
        val nowCal = Calendar.getInstance(cairoTz).apply {
            set(2026, Calendar.NOVEMBER, 28, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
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

    @Test
    fun `computeNextCustomAlarmMillis preserves wall clock hour across DST spring forward`() {
        // US Eastern springs forward on Sunday March 8, 2026 (02:00 -> 03:00)
        val nyTz = TimeZone.getTimeZone("America/New_York")
        val dstDay = Calendar.getInstance(nyTz).apply {
            set(2026, Calendar.MARCH, 8, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = PrayerTimeCalculator.computeNextCustomAlarmMillis(
            hour = 2,
            minute = 30,
            nowMillis = dstDay.timeInMillis,
            timeZone = nyTz
        )
        val nextCal = Calendar.getInstance(nyTz).apply { timeInMillis = next }
        assertEquals(2026, nextCal.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, nextCal.get(Calendar.MONTH))
        assertEquals(9, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, nextCal.get(Calendar.MINUTE))
    }
}
