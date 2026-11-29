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
    val validRepeatDays: Set<Int>
        get() = repeatDays.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()

    val isOneTime: Boolean
        get() = validRepeatDays.isEmpty()

    fun displayTitle(defaultTitle: String = "منبه حر"): String =
        label.trim().ifEmpty { defaultTitle }

    fun repeatSummary(isArabic: Boolean): String {
        val valid = validRepeatDays
        if (valid.isEmpty()) return if (isArabic) "مرة واحدة فقط" else "Once only"
        if (valid.size == 7) return if (isArabic) "يومياً" else "Every day"
        val orderedDays = listOf(
            Calendar.SATURDAY to if (isArabic) "السبت" else "Sat",
            Calendar.SUNDAY to if (isArabic) "الأحد" else "Sun",
            Calendar.MONDAY to if (isArabic) "الإثنين" else "Mon",
            Calendar.TUESDAY to if (isArabic) "الثلاثاء" else "Tue",
            Calendar.WEDNESDAY to if (isArabic) "الأربعاء" else "Wed",
            Calendar.THURSDAY to if (isArabic) "الخميس" else "Thu",
            Calendar.FRIDAY to if (isArabic) "الجمعة" else "Fri"
        )
        val separator = if (isArabic) "، " else ", "
        return orderedDays
            .filter { it.first in valid }
            .joinToString(separator) { it.second }
    }
}
