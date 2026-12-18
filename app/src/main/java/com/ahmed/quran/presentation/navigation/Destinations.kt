package com.ahmed.quran.presentation.navigation

object Destinations {
    const val HOME = "home"
    const val MUSHAF = "mushaf"
    const val MUSHAF_ROUTE = "mushaf?index={index}&surah={surah}&ayah={ayah}"

    /**
     * The book, optionally opening at an ayah's page.
     *
     * Every entry that carries a position - continue reading, a saved page, a search hit, a
     * surah in the listening list - comes through here, so it opens the page view and not the
     * ayah view.
     */
    fun mushaf(openIndex: Boolean = false, surah: Int = 0, ayah: Int = 1): String =
        "mushaf?index=$openIndex&surah=$surah&ayah=$ayah"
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
