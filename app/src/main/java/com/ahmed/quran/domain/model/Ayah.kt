package com.ahmed.quran.domain.model

data class Ayah(
    val id: Int,
    val surahNumber: Int,
    val numberInSurah: Int,
    val text: String,
    val juz: Int,
    val page: Int,
    val hizbQuarter: Int,
    val sajda: Boolean
)

data class SearchResult(
    val ayah: Ayah,
    val surahName: String
)

data class Bookmark(
    val id: Long,
    val ayahId: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdAt: Long
)

data class Favourite(
    val ayahId: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdAt: Long
)

data class LastRead(
    val surahNumber: Int,
    val ayahNumber: Int,
    val page: Int,
    val updatedAt: Long
)
