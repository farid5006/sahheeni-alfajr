package com.farid.sahheenialfajr.model

data class CityPreset(
    val nameAr: String,
    val nameEn: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double
) {
    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn

    companion object {
        val DEFAULT_CAIRO = CityPreset("القاهرة، مصر", "Cairo, Egypt", "EG", 30.0444, 31.2357)

        val PRESETS: List<CityPreset> = listOf(
            DEFAULT_CAIRO,
            CityPreset("الإسكندرية، مصر", "Alexandria, Egypt", "EG", 31.2001, 29.9187),
            CityPreset("الجيزة، مصر", "Giza, Egypt", "EG", 30.0131, 31.2089),
            CityPreset("مكة المكرمة، السعودية", "Makkah, Saudi Arabia", "SA", 21.4225, 39.8262),
            CityPreset("المدينة المنورة، السعودية", "Madinah, Saudi Arabia", "SA", 24.4672, 39.6111),
            CityPreset("الرياض، السعودية", "Riyadh, Saudi Arabia", "SA", 24.7136, 46.6753),
            CityPreset("جدة، السعودية", "Jeddah, Saudi Arabia", "SA", 21.4858, 39.1925),
            CityPreset("دبي، الإمارات", "Dubai, UAE", "AE", 25.2048, 55.2708),
            CityPreset("الدوحة، قطر", "Doha, Qatar", "QA", 25.2854, 51.5310),
            CityPreset("الكويت، الكويت", "Kuwait City, Kuwait", "KW", 29.3759, 47.9774),
            CityPreset("عمّان، الأردن", "Amman, Jordan", "JO", 31.9539, 35.9106),
            CityPreset("القدس، فلسطين", "Jerusalem, Palestine", "PS", 31.7683, 35.2137),
            CityPreset("بغداد، العراق", "Baghdad, Iraq", "IQ", 33.3152, 44.3661),
            CityPreset("دمشق، سوريا", "Damascus, Syria", "SY", 33.5138, 36.2765),
            CityPreset("بيروت، لبنان", "Beirut, Lebanon", "LB", 33.8938, 35.5018),
            CityPreset("الرباط، المغرب", "Rabat, Morocco", "MA", 34.0209, -6.8416),
            CityPreset("الجزائر، الجزائر", "Algiers, Algeria", "DZ", 36.7538, 3.0588),
            CityPreset("تونس، تونس", "Tunis, Tunisia", "TN", 36.8065, 10.1815),
            CityPreset("الخرطوم، السودان", "Khartoum, Sudan", "SD", 15.5007, 32.5599),
            CityPreset("إسطنبول، تركيا", "Istanbul, Turkey", "TR", 41.0082, 28.9784),
            CityPreset("لندن، المملكة المتحدة", "London, UK", "GB", 51.5072, -0.1276),
            CityPreset("نيويورك، الولايات المتحدة", "New York, USA", "US", 40.7128, -74.0060)
        )
    }
}
