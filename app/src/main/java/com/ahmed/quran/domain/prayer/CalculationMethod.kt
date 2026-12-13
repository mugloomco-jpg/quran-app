package com.ahmed.quran.domain.prayer

enum class AsrJuristic { SHAFI, HANAFI }

/**
 * Fajr and Isha angles (degrees below the horizon) and the Asr shadow factor,
 * following the conventions published by each authority.
 */
enum class CalculationMethod(
    val labelArabic: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaIntervalMinutes: Int? = null,
    val asrJuristic: AsrJuristic = AsrJuristic.SHAFI
) {
    EGYPTIAN("الهيئة المصرية العامة للمساحة", 19.5, 17.5),
    UMM_AL_QURA("أم القرى - مكة المكرمة", 18.5, 0.0, 90),
    MUSLIM_WORLD_LEAGUE("رابطة العالم الإسلامي", 18.0, 17.0),
    KARACHI("جامعة العلوم الإسلامية - كراتشي", 18.0, 18.0),
    ISNA("الجمعية الإسلامية لأمريكا الشمالية", 15.0, 15.0),
    DUBAI("دبي", 18.2, 18.2),
    KUWAIT("الكويت", 18.0, 17.5),
    QATAR("قطر", 18.0, 0.0, 90),
    TURKEY("تركيا", 18.0, 17.0);

    companion object {
        fun fromName(name: String?): CalculationMethod =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: EGYPTIAN
    }
}
