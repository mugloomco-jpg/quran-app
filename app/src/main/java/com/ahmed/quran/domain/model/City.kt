package com.ahmed.quran.domain.model

import com.ahmed.quran.domain.prayer.CalculationMethod

data class City(
    val id: Long,
    val nameArabic: String,
    val nameEnglish: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneId: String,
    val defaultMethod: CalculationMethod
) {
    val displayName: String get() = "$nameArabic - $country"
}
