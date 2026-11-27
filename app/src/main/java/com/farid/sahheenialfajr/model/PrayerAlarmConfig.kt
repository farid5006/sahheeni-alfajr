package com.farid.sahheenialfajr.model

data class PrayerAlarmConfig(
    val prayer: PrayerType,
    val enabled: Boolean,
    val offsetMinutes: Int
)

data class CustomAlarmConfig(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val label: String
)
