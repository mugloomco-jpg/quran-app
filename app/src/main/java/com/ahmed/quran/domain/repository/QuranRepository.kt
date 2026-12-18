package com.ahmed.quran.domain.repository

import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.Bookmark
import com.ahmed.quran.domain.model.Favourite
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.SearchResult
import com.ahmed.quran.domain.model.Surah
import kotlinx.coroutines.flow.Flow

interface QuranRepository {
    fun observeSurahs(): Flow<List<Surah>>
    fun observeSurahAyahs(surahNumber: Int): Flow<List<Ayah>>
    fun observePageAyahs(page: Int): Flow<List<Ayah>>
    suspend fun pageOfAyah(surahNumber: Int, ayahNumber: Int): Int?
    suspend fun ayahsOfSurah(surahNumber: Int): List<Ayah>
    suspend fun getSurah(surahNumber: Int): Surah?
    suspend fun search(query: String, limit: Int = 150): List<SearchResult>
    suspend fun searchSurahs(query: String, limit: Int = 20): List<Surah>
    suspend fun saveLastRead(surahNumber: Int, ayahNumber: Int, page: Int)
    fun observeLastRead(): Flow<LastRead?>
    fun observeBookmarks(): Flow<List<Bookmark>>
    suspend fun toggleBookmark(ayah: Ayah)
    fun observeFavourites(): Flow<List<Favourite>>
    suspend fun toggleFavourite(ayah: Ayah)
    suspend fun ayahsByIds(ids: List<Int>): List<Ayah>
}
