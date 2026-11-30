package com.farid.sahheenialfajr.data

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager
import com.farid.sahheenialfajr.model.CalcMethodOption
import com.farid.sahheenialfajr.model.CityPreset
import com.farid.sahheenialfajr.model.CustomAlarmItem
import com.farid.sahheenialfajr.model.MathDifficulty
import com.farid.sahheenialfajr.model.PrayerAlarmConfig
import com.farid.sahheenialfajr.model.PrayerType
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences = openDeviceProtectedPreferences(context.applicationContext)

    var hasLocationSet: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_SET, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCATION_SET, value).apply()

    var hasUserSelectedCalcMethod: Boolean
        get() = prefs.getBoolean(KEY_USER_SELECTED_CALC_METHOD, false)
        set(value) = prefs.edit().putBoolean(KEY_USER_SELECTED_CALC_METHOD, value).apply()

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

    var lastCrashLog: String?
        get() = prefs.getString(KEY_LAST_CRASH_LOG, null)?.takeIf { it.isNotBlank() }
        set(value) {
            saveCrashLogSync(value)
        }

    fun saveCrashLogSync(log: String?) {
        val editor = prefs.edit()
        if (log.isNullOrBlank()) {
            editor.remove(KEY_LAST_CRASH_LOG)
        } else {
            editor.putString(KEY_LAST_CRASH_LOG, log)
        }
        editor.commit()
    }

    fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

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

    fun getCustomAlarms(): List<CustomAlarmItem> {
        migrateLegacyCustomAlarmIfNeeded()
        val raw = prefs.getString(KEY_CUSTOM_ALARMS_JSON, null) ?: return emptyList()
        val array = try {
            JSONArray(raw)
        } catch (_: Exception) {
            return emptyList()
        }
        return buildList {
            for (i in 0 until array.length()) {
                try {
                    val obj = array.getJSONObject(i)
                    val daysJson = obj.optJSONArray("repeatDays") ?: JSONArray()
                    val days = buildSet {
                        for (d in 0 until daysJson.length()) {
                            val dayVal = daysJson.getInt(d)
                            if (dayVal in Calendar.SUNDAY..Calendar.SATURDAY) {
                                add(dayVal)
                            }
                        }
                    }
                    add(
                        CustomAlarmItem(
                            id = obj.getInt("id"),
                            enabled = obj.optBoolean("enabled", true),
                            hour = obj.getInt("hour").coerceIn(0, 23),
                            minute = obj.getInt("minute").coerceIn(0, 59),
                            label = obj.optString("label", ""),
                            requireMathChallenge = obj.optBoolean("requireMathChallenge", true),
                            repeatDays = days
                        )
                    )
                } catch (_: Exception) {
                    // Isolate single malformed entry without losing the rest
                }
            }
        }
    }

    fun getCustomAlarmById(id: Int): CustomAlarmItem? =
        getCustomAlarms().firstOrNull { it.id == id }

    fun nextCustomAlarmId(): Int {
        val next = prefs.getInt(KEY_NEXT_CUSTOM_ALARM_ID, 1)
        prefs.edit().putInt(KEY_NEXT_CUSTOM_ALARM_ID, next + 1).apply()
        return next
    }

    fun saveCustomAlarm(item: CustomAlarmItem) {
        val list = getCustomAlarms().toMutableList()
        val existingIdx = list.indexOfFirst { it.id == item.id }
        if (existingIdx >= 0) {
            list[existingIdx] = item
        } else {
            list.add(item)
        }
        persistCustomAlarms(list)
    }

    fun deleteCustomAlarm(id: Int) {
        val updated = getCustomAlarms().filterNot { it.id == id }
        persistCustomAlarms(updated)
    }

    fun setCustomAlarmEnabled(id: Int, enabled: Boolean) {
        val existing = getCustomAlarmById(id) ?: return
        saveCustomAlarm(existing.copy(enabled = enabled))
    }

    private fun persistCustomAlarms(list: List<CustomAlarmItem>) {
        val array = JSONArray()
        for (item in list) {
            val daysArray = JSONArray()
            item.validRepeatDays.sorted().forEach { daysArray.put(it) }
            val obj = JSONObject().apply {
                put("id", item.id)
                put("enabled", item.enabled)
                put("hour", item.hour)
                put("minute", item.minute)
                put("label", item.label)
                put("requireMathChallenge", item.requireMathChallenge)
                put("repeatDays", daysArray)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_ALARMS_JSON, array.toString()).apply()
    }

    private fun migrateLegacyCustomAlarmIfNeeded() {
        if (prefs.getBoolean(KEY_LEGACY_CUSTOM_MIGRATED, false)) return
        val hasLegacy = prefs.contains(KEY_CUSTOM_ENABLED) ||
            prefs.contains(KEY_CUSTOM_HOUR) ||
            prefs.contains(KEY_CUSTOM_MINUTE) ||
            prefs.contains(KEY_CUSTOM_LABEL)
        if (hasLegacy && !prefs.contains(KEY_CUSTOM_ALARMS_JSON)) {
            val legacyEnabled = prefs.getBoolean(KEY_CUSTOM_ENABLED, false)
            val legacyHour = prefs.getInt(KEY_CUSTOM_HOUR, 13).coerceIn(0, 23)
            val legacyMinute = prefs.getInt(KEY_CUSTOM_MINUTE, 30).coerceIn(0, 59)
            val legacyLabel = prefs.getString(KEY_CUSTOM_LABEL, "") ?: ""
            val legacyMath = prefs.getBoolean(KEY_CUSTOM_REQUIRE_MATH, true)
            val id = nextCustomAlarmId()
            persistCustomAlarms(
                listOf(
                    CustomAlarmItem(
                        id = id,
                        enabled = legacyEnabled,
                        hour = legacyHour,
                        minute = legacyMinute,
                        label = legacyLabel,
                        requireMathChallenge = legacyMath,
                        repeatDays = emptySet()
                    )
                )
            )
        }
        prefs.edit()
            .remove(KEY_CUSTOM_ENABLED)
            .remove(KEY_CUSTOM_HOUR)
            .remove(KEY_CUSTOM_MINUTE)
            .remove(KEY_CUSTOM_LABEL)
            .remove(KEY_CUSTOM_REQUIRE_MATH)
            .putBoolean(KEY_LEGACY_CUSTOM_MIGRATED, true)
            .apply()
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
        private const val KEY_USER_SELECTED_CALC_METHOD = "user_selected_calc_method"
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

        private const val KEY_CUSTOM_ALARMS_JSON = "custom_alarms_json"
        private const val KEY_NEXT_CUSTOM_ALARM_ID = "next_custom_alarm_id"
        private const val KEY_LEGACY_CUSTOM_MIGRATED = "legacy_custom_migrated"
        private const val KEY_CUSTOM_ENABLED = "custom_alarm_enabled"
        private const val KEY_CUSTOM_HOUR = "custom_alarm_hour"
        private const val KEY_CUSTOM_MINUTE = "custom_alarm_minute"
        private const val KEY_CUSTOM_LABEL = "custom_alarm_label"
        private const val KEY_CUSTOM_REQUIRE_MATH = "custom_alarm_require_math"
        private const val KEY_LAST_CRASH_LOG = "last_crash_log"

        private const val KEY_DE_MIGRATED = "de_storage_migrated"

        private fun openDeviceProtectedPreferences(appContext: Context): SharedPreferences {
            val deContext = appContext.createDeviceProtectedStorageContext()
            val dePrefs = deContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!dePrefs.getBoolean(KEY_DE_MIGRATED, false)) {
                val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
                if (userManager?.isUserUnlocked == true) {
                    try {
                        deContext.moveSharedPreferencesFrom(appContext, PREFS_NAME)
                    } catch (_: Exception) {
                    }
                    deContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_DE_MIGRATED, true)
                        .apply()
                }
            }
            return deContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }
}
