package com.ahmed.quran.data.local.entity

import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.Bookmark
import com.ahmed.quran.domain.model.City
import com.ahmed.quran.domain.model.Favourite
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.model.SurahDownload
import com.ahmed.quran.domain.model.DownloadState
import com.ahmed.quran.domain.prayer.CalculationMethod

fun SurahEntity.toDomain(): Surah = Surah(
    number = number,
    nameArabic = nameArabic,
    nameEnglish = nameEnglish,
    englishTranslation = englishTranslation,
    revelationType = revelationType,
    ayahCount = ayahCount,
    startPage = startPage
)

/**
 * The Uthmani text we ship opens the first ayah of every surah with the basmala,
 * except Al-Fatiha where the basmala really is ayah 1. The reader prints the
 * basmala as its own line, so it has to come off the ayah or it appears twice.
 */
private val BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
private val SPACES = Regex("\\s+")

private fun stripBasmala(surahNumber: Int, ayahNumber: Int, text: String): String {
    if (ayahNumber != 1 || surahNumber == 1) return text
    val words = text.trim().split(SPACES)
    if (words.size <= 4) return text
    val head = words.take(4).joinToString(" ")
    if (ArabicText.normalize(head) != ArabicText.normalize(BASMALA)) return text
    return words.drop(4).joinToString(" ")
}

fun AyahEntity.toDomain(): Ayah = Ayah(
    id = id,
    surahNumber = surahNumber,
    numberInSurah = numberInSurah,
    text = stripBasmala(surahNumber, numberInSurah, textUthmani),
    juz = juz,
    page = page,
    hizbQuarter = hizbQuarter,
    sajda = sajda
)

fun CityEntity.toDomain(): City = City(
    id = id,
    nameArabic = nameAr,
    nameEnglish = nameEn,
    country = country,
    latitude = latitude,
    longitude = longitude,
    timezoneId = timezone,
    defaultMethod = CalculationMethod.fromName(method)
)

fun BookmarkEntity.toDomain(): Bookmark = Bookmark(
    id = id,
    ayahId = ayahId,
    surahNumber = surahNumber,
    ayahNumber = ayahNumber,
    createdAt = createdAt
)

fun LastReadEntity.toDomain(): LastRead = LastRead(
    surahNumber = surahNumber,
    ayahNumber = ayahNumber,
    page = page,
    updatedAt = updatedAt
)

fun AudioDownloadEntity.toDomain(): SurahDownload = SurahDownload(
    reciterId = reciterId,
    surahNumber = surahNumber,
    state = runCatching { DownloadState.valueOf(state) }.getOrDefault(DownloadState.NOT_DOWNLOADED),
    completed = completed,
    total = total,
    bytes = bytes
)

fun FavouriteEntity.toDomain(): Favourite = Favourite(
    ayahId = ayahId,
    surahNumber = surahNumber,
    ayahNumber = ayahNumber,
    createdAt = createdAt
)
