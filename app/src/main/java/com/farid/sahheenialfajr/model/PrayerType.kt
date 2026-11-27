package com.farid.sahheenialfajr.model

enum class PrayerType(
    val key: String,
    val arabicName: String,
    val requestCode: Int,
    val defaultOffsetMinutes: Int
) {
    FAJR("fajr", "الفجر", 101, -20),
    DHUHR("dhuhr", "الظهر", 102, -15),
    ASR("asr", "العصر", 103, -15),
    MAGHRIB("maghrib", "المغرب", 104, -10),
    ISHA("isha", "العشاء", 105, -15);

    companion object {
        fun fromKey(key: String?): PrayerType? = entries.firstOrNull { it.key == key }
    }
}
