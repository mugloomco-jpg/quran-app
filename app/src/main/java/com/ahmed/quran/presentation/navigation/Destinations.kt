package com.ahmed.quran.presentation.navigation

object Destinations {
    const val HOME = "home"
    const val SEARCH = "search"
    const val PRAYER = "prayer"
    const val AUDIO = "audio"
    const val SETTINGS = "settings"
    const val READER_ROUTE = "reader/{surah}?ayah={ayah}"

    fun reader(surahNumber: Int, ayahNumber: Int = 1): String =
        "reader/$surahNumber?ayah=$ayahNumber"
}
