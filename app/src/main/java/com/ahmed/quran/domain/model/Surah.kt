package com.ahmed.quran.domain.model

data class Surah(
    val number: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val englishTranslation: String,
    val revelationType: String,
    val ayahCount: Int,
    val startPage: Int
) {
    val isMeccan: Boolean get() = revelationType.equals("Meccan", ignoreCase = true)
}
