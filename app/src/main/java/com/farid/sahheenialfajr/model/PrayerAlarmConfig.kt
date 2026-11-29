package com.farid.sahheenialfajr.model

import java.util.Calendar

data class PrayerAlarmConfig(
    val prayer: PrayerType,
    val enabled: Boolean,
    val offsetMinutes: Int
)

data class CustomAlarmItem(
    val id: Int,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val requireMathChallenge: Boolean = true,
    val repeatDays: Set<Int> = emptySet()
) {
    val isOneTime: Boolean
        get() = repeatDays.isEmpty()

    fun displayTitle(defaultTitle: String = "منبه حر"): String =
        label.trim().ifEmpty { defaultTitle }

    fun repeatSummaryArabic(): String {
        if (repeatDays.isEmpty()) return "مرة واحدة فقط"
        if (repeatDays.size == 7) return "يومياً"
        val orderedDays = listOf(
            Calendar.SATURDAY to "السبت",
            Calendar.SUNDAY to "الأحد",
            Calendar.MONDAY to "الإثنين",
            Calendar.TUESDAY to "الثلاثاء",
            Calendar.WEDNESDAY to "الأربعاء",
            Calendar.THURSDAY to "الخميس",
            Calendar.FRIDAY to "الجمعة"
        )
        return orderedDays
            .filter { it.first in repeatDays }
            .joinToString("، ") { it.second }
    }
}
