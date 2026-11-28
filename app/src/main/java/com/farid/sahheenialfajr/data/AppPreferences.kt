package com.farid.sahheenialfajr.data

import android.content.Context
import android.content.SharedPreferences
import com.farid.sahheenialfajr.model.CalcMethodOption
import com.farid.sahheenialfajr.model.CityPreset
import com.farid.sahheenialfajr.model.CustomAlarmConfig
import com.farid.sahheenialfajr.model.MathDifficulty
import com.farid.sahheenialfajr.model.PrayerAlarmConfig
import com.farid.sahheenialfajr.model.PrayerType

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var hasLocationSet: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_SET, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCATION_SET, value).apply()

    var cityName: String
        get() = prefs.getString(KEY_CITY_NAME, CityPreset.DEFAULT_CAIRO.nameAr)
            ?: CityPreset.DEFAULT_CAIRO.nameAr
        set(value) = prefs.edit().putString(KEY_CITY_NAME, value).apply()

    var countryCode: String
        get() = prefs.getString(KEY_COUNTRY_CODE, CityPreset.DEFAULT_CAIRO.countryCode)
            ?: CityPreset.DEFAULT_CAIRO.countryCode
        set(value) = prefs.edit().putString(KEY_COUNTRY_CODE, value).apply()

    var latitude: Double
        get() = java.lang.Double.longBitsToDouble(
            prefs.getLong(
                KEY_LATITUDE,
                java.lang.Double.doubleToRawLongBits(CityPreset.DEFAULT_CAIRO.latitude)
            )
        )
        set(value) = prefs.edit().putLong(KEY_LATITUDE, java.lang.Double.doubleToRawLongBits(value)).apply()

    var longitude: Double
        get() = java.lang.Double.longBitsToDouble(
            prefs.getLong(
                KEY_LONGITUDE,
                java.lang.Double.doubleToRawLongBits(CityPreset.DEFAULT_CAIRO.longitude)
            )
        )
        set(value) = prefs.edit().putLong(KEY_LONGITUDE, java.lang.Double.doubleToRawLongBits(value)).apply()

    var calcMethod: CalcMethodOption
        get() = CalcMethodOption.fromKey(prefs.getString(KEY_CALC_METHOD, CalcMethodOption.EGYPTIAN.key))
        set(value) = prefs.edit().putString(KEY_CALC_METHOD, value.key).apply()

    var useHanafiAsr: Boolean
        get() = prefs.getBoolean(KEY_HANAFI_ASR, false)
        set(value) = prefs.edit().putBoolean(KEY_HANAFI_ASR, value).apply()

    var mathDifficulty: MathDifficulty
        get() = MathDifficulty.fromKey(prefs.getString(KEY_MATH_DIFFICULTY, MathDifficulty.EASY.key))
        set(value) = prefs.edit().putString(KEY_MATH_DIFFICULTY, value.key).apply()

    var problemCount: Int
        get() = prefs.getInt(KEY_PROBLEM_COUNT, 1).coerceIn(1, 5)
        set(value) = prefs.edit().putInt(KEY_PROBLEM_COUNT, value.coerceIn(1, 5)).apply()

    var snoozeMinutes: Int
        get() = prefs.getInt(KEY_SNOOZE_MINUTES, 5).coerceIn(1, 30)
        set(value) = prefs.edit().putInt(KEY_SNOOZE_MINUTES, value.coerceIn(1, 30)).apply()

    var duckDurationSeconds: Int
        get() = prefs.getInt(KEY_DUCK_SECONDS, 45).coerceIn(15, 120)
        set(value) = prefs.edit().putInt(KEY_DUCK_SECONDS, value.coerceIn(15, 120)).apply()

    var ringtoneUri: String?
        get() = prefs.getString(KEY_RINGTONE_URI, null)
        set(value) = prefs.edit().putString(KEY_RINGTONE_URI, value).apply()

    var vibrateEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATE_ENABLED, value).apply()

    fun getPrayerAlarmConfig(prayer: PrayerType): PrayerAlarmConfig {
        val enabled = prefs.getBoolean("prayer_${prayer.key}_enabled", false)
        val offset = prefs.getInt("prayer_${prayer.key}_offset", prayer.defaultOffsetMinutes)
        return PrayerAlarmConfig(prayer, enabled, offset)
    }

    fun setPrayerEnabled(prayer: PrayerType, enabled: Boolean) {
        prefs.edit().putBoolean("prayer_${prayer.key}_enabled", enabled).apply()
    }

    fun setPrayerOffset(prayer: PrayerType, offsetMinutes: Int) {
        prefs.edit().putInt("prayer_${prayer.key}_offset", offsetMinutes.coerceIn(-120, 120)).apply()
    }

    fun getManualAdjustment(prayer: PrayerType): Int =
        prefs.getInt("prayer_${prayer.key}_adj", 0).coerceIn(-60, 60)

    fun setManualAdjustment(prayer: PrayerType, minutes: Int) {
        prefs.edit().putInt("prayer_${prayer.key}_adj", minutes.coerceIn(-60, 60)).apply()
    }

    fun getAllManualAdjustments(): Map<PrayerType, Int> =
        PrayerType.entries.associateWith { getManualAdjustment(it) }

    fun getCustomAlarmConfig(): CustomAlarmConfig {
        return CustomAlarmConfig(
            enabled = prefs.getBoolean(KEY_CUSTOM_ENABLED, false),
            hour = prefs.getInt(KEY_CUSTOM_HOUR, 13).coerceIn(0, 23),
            minute = prefs.getInt(KEY_CUSTOM_MINUTE, 30).coerceIn(0, 59),
            label = prefs.getString(KEY_CUSTOM_LABEL, "") ?: "",
            requireMathChallenge = prefs.getBoolean(KEY_CUSTOM_REQUIRE_MATH, true)
        )
    }

    fun setCustomAlarmEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CUSTOM_ENABLED, enabled).apply()
    }

    fun setCustomAlarmTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_CUSTOM_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_CUSTOM_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun setCustomAlarmLabel(label: String) {
        prefs.edit().putString(KEY_CUSTOM_LABEL, label.trim()).apply()
    }

    fun setCustomAlarmRequireMath(requireMath: Boolean) {
        prefs.edit().putBoolean(KEY_CUSTOM_REQUIRE_MATH, requireMath).apply()
    }

    fun saveLocation(
        city: String,
        country: String,
        lat: Double,
        lon: Double,
        autoSelectMethod: Boolean
    ) {
        val editor = prefs.edit()
            .putBoolean(KEY_LOCATION_SET, true)
            .putString(KEY_CITY_NAME, city)
            .putString(KEY_COUNTRY_CODE, country)
            .putLong(KEY_LATITUDE, java.lang.Double.doubleToRawLongBits(lat))
            .putLong(KEY_LONGITUDE, java.lang.Double.doubleToRawLongBits(lon))
        if (autoSelectMethod) {
            editor.putString(KEY_CALC_METHOD, CalcMethodOption.fromCountryCode(country).key)
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "sahheeni_alfajr_prefs"
        private const val KEY_LOCATION_SET = "location_set"
        private const val KEY_CITY_NAME = "city_name"
        private const val KEY_COUNTRY_CODE = "country_code"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"
        private const val KEY_CALC_METHOD = "calc_method"
        private const val KEY_HANAFI_ASR = "hanafi_asr"
        private const val KEY_MATH_DIFFICULTY = "math_difficulty"
        private const val KEY_PROBLEM_COUNT = "problem_count"
        private const val KEY_SNOOZE_MINUTES = "snooze_minutes"
        private const val KEY_DUCK_SECONDS = "duck_seconds"
        private const val KEY_RINGTONE_URI = "ringtone_uri"
        private const val KEY_VIBRATE_ENABLED = "vibrate_enabled"
        private const val KEY_CUSTOM_ENABLED = "custom_alarm_enabled"
        private const val KEY_CUSTOM_HOUR = "custom_alarm_hour"
        private const val KEY_CUSTOM_MINUTE = "custom_alarm_minute"
        private const val KEY_CUSTOM_LABEL = "custom_alarm_label"
        private const val KEY_CUSTOM_REQUIRE_MATH = "custom_alarm_require_math"
    }
}
