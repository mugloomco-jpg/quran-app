package com.ahmed.quran.domain.model

enum class ReciterOrigin { EGYPT, SAUDI }

/** How a reciter's audio is published: one file per ayah, or one file per surah. */
enum class AudioGranularity { PER_AYAH, PER_SURAH }

data class Reciter(
    val id: String,
    val nameArabic: String,
    val nameEnglish: String,
    val origin: ReciterOrigin,
    val granularity: AudioGranularity,
    val baseUrl: String,
    val bitrateKbps: Int,
    /** Surahs shipped inside the APK assets so playback works with no network. */
    val bundledSurahs: List<Int> = emptyList(),
    /** Surahs this reciter has published; empty list means all 114. */
    val availableSurahs: List<Int> = emptyList()
) {
    fun supports(surahNumber: Int): Boolean =
        availableSurahs.isEmpty() || availableSurahs.contains(surahNumber)

    fun ayahUrl(surahNumber: Int, ayahNumber: Int): String =
        baseUrl + pad3(surahNumber) + pad3(ayahNumber) + ".mp3"

    fun surahUrl(surahNumber: Int): String = baseUrl + pad3(surahNumber) + ".mp3"

    private fun pad3(value: Int): String = value.toString().padStart(3, '0')
}
