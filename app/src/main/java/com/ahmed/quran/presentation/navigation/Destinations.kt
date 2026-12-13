package com.ahmed.quran.presentation.navigation

object Destinations {
    const val HOME = "home"
    const val MUSHAF = "mushaf"
    const val MUSHAF_ROUTE = "mushaf?index={index}"

    fun mushaf(openIndex: Boolean = false): String = "mushaf?index=$openIndex"
    const val SEARCH = "search"
    const val PRAYER = "prayer"
    const val QIBLA = "qibla"
    const val AUDIO = "audio"
    const val ADHKAR = "adhkar"
    const val ADHKAR_ROUTE = "adhkar?category={category}"

    fun adhkar(category: String? = null): String =
        if (category.isNullOrBlank()) "adhkar" else "adhkar?category=${java.net.URLEncoder.encode(category, "UTF-8")}"
    const val SETTINGS = "settings"
    const val LIBRARY_ROUTE = "library?tab={tab}"
    const val READER_ROUTE = "reader/{surah}?ayah={ayah}"

    fun reader(surahNumber: Int, ayahNumber: Int = 1): String =
        "reader/$surahNumber?ayah=$ayahNumber"

    fun library(tab: Int): String = "library?tab=$tab"
}
