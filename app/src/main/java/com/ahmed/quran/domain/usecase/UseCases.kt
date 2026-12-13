package com.ahmed.quran.domain.usecase

import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.SearchResult
import com.ahmed.quran.domain.prayer.NextPrayerInfo
import com.ahmed.quran.domain.prayer.PrayerTimes
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.PrayerRepository
import com.ahmed.quran.domain.repository.QuranRepository
import java.time.LocalDate
import java.time.ZonedDateTime

class SearchQuranUseCase(private val repository: QuranRepository) {
    suspend operator fun invoke(query: String): List<SearchResult> =
        if (query.trim().length < 2) emptyList() else repository.search(query.trim())
}

class SaveLastReadUseCase(private val repository: QuranRepository) {
    suspend operator fun invoke(ayah: Ayah) =
        repository.saveLastRead(ayah.surahNumber, ayah.numberInSurah, ayah.page)
}

class ToggleBookmarkUseCase(private val repository: QuranRepository) {
    suspend operator fun invoke(ayah: Ayah) = repository.toggleBookmark(ayah)
}

class GetPrayerTimesUseCase(private val repository: PrayerRepository) {
    suspend operator fun invoke(date: LocalDate = LocalDate.now()): PrayerTimes =
        repository.prayerTimes(date)

    suspend fun next(now: ZonedDateTime = ZonedDateTime.now()): NextPrayerInfo? =
        repository.nextPrayer(now)
}

class DownloadSurahUseCase(private val repository: AudioRepository) {
    suspend operator fun invoke(reciter: Reciter, surahNumber: Int) {
        if (!reciter.supports(surahNumber)) return
        repository.downloadSurah(reciter, surahNumber)
    }
}

class GetPlayableFilesUseCase(private val repository: AudioRepository) {
    suspend operator fun invoke(reciter: Reciter, surahNumber: Int): List<String> =
        repository.localFiles(reciter, surahNumber)
}
