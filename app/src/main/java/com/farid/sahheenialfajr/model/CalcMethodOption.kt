package com.farid.sahheenialfajr.model

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters

enum class CalcMethodOption(
    val key: String,
    val arabicName: String,
    val englishName: String,
    private val adhanMethod: CalculationMethod?
) {
    EGYPTIAN(
        "egyptian",
        "الهيئة المصرية العامة للمساحة",
        "Egyptian General Authority of Survey",
        CalculationMethod.EGYPTIAN
    ),
    UMM_AL_QURA(
        "umm_al_qura",
        "أم القرى (مكة المكرمة)",
        "Umm al-Qura University, Makkah",
        CalculationMethod.UMM_AL_QURA
    ),
    MUSLIM_WORLD_LEAGUE(
        "mwl",
        "رابطة العالم الإسلامي",
        "Muslim World League",
        CalculationMethod.MUSLIM_WORLD_LEAGUE
    ),
    NORTH_AMERICA(
        "isna",
        "الجمعية الإسلامية لأمريكا الشمالية (ISNA)",
        "Islamic Society of North America (ISNA)",
        CalculationMethod.NORTH_AMERICA
    ),
    KARACHI(
        "karachi",
        "جامعة العلوم الإسلامية بكراتشي",
        "University of Islamic Sciences, Karachi",
        CalculationMethod.KARACHI
    ),
    DUBAI(
        "dubai",
        "دائرة الشؤون الإسلامية بدبي",
        "Dubai (IACAD)",
        CalculationMethod.DUBAI
    ),
    KUWAIT(
        "kuwait",
        "وزارة الأوقاف الكويتية",
        "Kuwait",
        CalculationMethod.KUWAIT
    ),
    QATAR(
        "qatar",
        "التقويم القطري",
        "Qatar",
        CalculationMethod.QATAR
    ),
    SINGAPORE(
        "singapore",
        "المجلس الديني الإسلامي بسنغافورة",
        "Singapore (MUIS)",
        CalculationMethod.SINGAPORE
    ),
    TURKEY(
        "turkey",
        "رئاسة الشؤون الدينية التركية (ديانت)",
        "Turkey (Diyanet)",
        null
    ),
    MOON_SIGHTING_COMMITTEE(
        "moon_sighting",
        "لجنة رؤية الهلال العالمية",
        "Moonsighting Committee Worldwide",
        CalculationMethod.MOON_SIGHTING_COMMITTEE
    );

    fun displayName(isArabic: Boolean): String = if (isArabic) arabicName else englishName

    fun buildParameters(): CalculationParameters {
        return adhanMethod?.parameters
            ?: CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters.apply {
                fajrAngle = 18.0
                ishaAngle = 17.0
            }
    }

    companion object {
        fun fromKey(key: String?): CalcMethodOption =
            entries.firstOrNull { it.key == key } ?: EGYPTIAN

        fun fromCountryCode(countryCode: String?): CalcMethodOption {
            return when (countryCode?.trim()?.uppercase()) {
                "EG", "SD", "LY", "SY", "LB", "IQ", "PS", "JO", "DZ", "TN", "MA" -> EGYPTIAN
                "SA", "YE", "OM", "BH" -> UMM_AL_QURA
                "AE" -> DUBAI
                "KW" -> KUWAIT
                "QA" -> QATAR
                "TR" -> TURKEY
                "PK", "IN", "BD", "AF" -> KARACHI
                "SG", "MY", "ID" -> SINGAPORE
                "US", "CA" -> NORTH_AMERICA
                "GB", "FR", "DE", "NL", "SE", "NO" -> MUSLIM_WORLD_LEAGUE
                else -> MUSLIM_WORLD_LEAGUE
            }
        }
    }
}
