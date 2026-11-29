package com.farid.sahheenialfajr.model

enum class PrayerType(
    val key: String,
    val arabicName: String,
    val englishName: String,
    val requestCode: Int,
    val defaultOffsetMinutes: Int
) {
    FAJR("fajr", "الفجر", "Fajr", 101, -20),
    DHUHR("dhuhr", "الظهر", "Dhuhr", 102, -15),
    ASR("asr", "العصر", "Asr", 103, -15),
    MAGHRIB("maghrib", "المغرب", "Maghrib", 104, -10),
    ISHA("isha", "العشاء", "Isha", 105, -15);

    fun displayName(isArabic: Boolean): String = if (isArabic) arabicName else englishName

    companion object {
        fun fromKey(key: String?): PrayerType? = entries.firstOrNull { it.key == key }
    }
}
