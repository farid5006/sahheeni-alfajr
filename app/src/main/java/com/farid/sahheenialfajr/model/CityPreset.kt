package com.farid.sahheenialfajr.model

data class CityPreset(
    val nameAr: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double
) {
    companion object {
        val DEFAULT_CAIRO = CityPreset("القاهرة، مصر", "EG", 30.0444, 31.2357)

        val PRESETS: List<CityPreset> = listOf(
            DEFAULT_CAIRO,
            CityPreset("الإسكندرية، مصر", "EG", 31.2001, 29.9187),
            CityPreset("الجيزة، مصر", "EG", 30.0131, 31.2089),
            CityPreset("مكة المكرمة، السعودية", "SA", 21.4225, 39.8262),
            CityPreset("المدينة المنورة، السعودية", "SA", 24.4672, 39.6111),
            CityPreset("الرياض، السعودية", "SA", 24.7136, 46.6753),
            CityPreset("جدة، السعودية", "SA", 21.4858, 39.1925),
            CityPreset("دبي، الإمارات", "AE", 25.2048, 55.2708),
            CityPreset("الدوحة، قطر", "QA", 25.2854, 51.5310),
            CityPreset("الكويت، الكويت", "KW", 29.3759, 47.9774),
            CityPreset("عمّان، الأردن", "JO", 31.9539, 35.9106),
            CityPreset("القدس، فلسطين", "PS", 31.7683, 35.2137),
            CityPreset("بغداد، العراق", "IQ", 33.3152, 44.3661),
            CityPreset("دمشق، سوريا", "SY", 33.5138, 36.2765),
            CityPreset("بيروت، لبنان", "LB", 33.8938, 35.5018),
            CityPreset("الرباط، المغرب", "MA", 34.0209, -6.8416),
            CityPreset("الجزائر، الجزائر", "DZ", 36.7538, 3.0588),
            CityPreset("تونس، تونس", "TN", 36.8065, 10.1815),
            CityPreset("الخرطوم، السودان", "SD", 15.5007, 32.5599),
            CityPreset("إسطنبول، تركيا", "TR", 41.0082, 28.9784),
            CityPreset("لندن، المملكة المتحدة", "GB", 51.5072, -0.1276),
            CityPreset("نيويورك، الولايات المتحدة", "US", 40.7128, -74.0060)
        )
    }
}
