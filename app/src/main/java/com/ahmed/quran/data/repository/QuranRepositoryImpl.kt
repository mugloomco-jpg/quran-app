package com.ahmed.quran.data.repository

import com.ahmed.quran.core.AppDispatchers
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.data.local.dao.AyahDao
import com.ahmed.quran.data.local.dao.BookmarkDao
import com.ahmed.quran.data.local.dao.FavouriteDao
import com.ahmed.quran.data.local.dao.LastReadDao
import com.ahmed.quran.data.local.dao.SurahDao
import com.ahmed.quran.data.local.entity.BookmarkEntity
import com.ahmed.quran.data.local.entity.FavouriteEntity
import com.ahmed.quran.data.local.entity.LastReadEntity
import com.ahmed.quran.data.local.entity.toDomain
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.Bookmark
import com.ahmed.quran.domain.model.Favourite
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.SearchResult
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.repository.QuranRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class QuranRepositoryImpl(
    private val surahDao: SurahDao,
    private val ayahDao: AyahDao,
    private val lastReadDao: LastReadDao,
    private val bookmarkDao: BookmarkDao,
    private val favouriteDao: FavouriteDao,
    private val dispatchers: AppDispatchers
) : QuranRepository {

    override fun observeSurahs(): Flow<List<Surah>> =
        surahDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeSurahAyahs(surahNumber: Int): Flow<List<Ayah>> =
        ayahDao.observeBySurah(surahNumber).map { rows -> rows.map { it.toDomain() } }

    override fun observePageAyahs(page: Int): Flow<List<Ayah>> =
        ayahDao.observeByPage(page).map { rows -> rows.map { it.toDomain() } }

    override suspend fun pageOfAyah(surahNumber: Int, ayahNumber: Int): Int? =
        withContext(dispatchers.io) { ayahDao.pageOf(surahNumber, ayahNumber) }

    override suspend fun ayahsOfSurah(surahNumber: Int): List<Ayah> = withContext(dispatchers.io) {
        ayahDao.getBySurah(surahNumber).map { it.toDomain() }
    }

    override suspend fun getSurah(surahNumber: Int): Surah? = withContext(dispatchers.io) {
        surahDao.getByNumber(surahNumber)?.toDomain()
    }

    override suspend fun search(query: String, limit: Int): List<SearchResult> =
        withContext(dispatchers.io) {
            val normalized = ArabicText.normalize(query)
            if (normalized.isBlank()) return@withContext emptyList()
            val match = ArabicText.ftsQuery(query)
            val fromIndex = if (match != null) ayahDao.searchFts(match, limit) else emptyList()
            val rows = if (fromIndex.isNotEmpty()) fromIndex else ayahDao.searchLike(normalized, limit)
            rows.map { SearchResult(ayah = it.ayah.toDomain(), surahName = it.surahName) }
        }

    override suspend fun searchSurahs(query: String, limit: Int): List<Surah> =
        withContext(dispatchers.io) {
            val normalized = ArabicText.normalize(query)
            if (normalized.isBlank()) return@withContext emptyList()
            surahDao.searchByName(normalized, limit).map { it.toDomain() }
        }

    override suspend fun saveLastRead(surahNumber: Int, ayahNumber: Int, page: Int) =
        withContext(dispatchers.io) {
            lastReadDao.save(
                LastReadEntity(
                    surahNumber = surahNumber,
                    ayahNumber = ayahNumber,
                    page = page,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    override fun observeLastRead(): Flow<LastRead?> =
        lastReadDao.observe().map { it?.toDomain() }

    override fun observeBookmarks(): Flow<List<Bookmark>> =
        bookmarkDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeFavourites(): Flow<List<Favourite>> =
        favouriteDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun toggleFavourite(ayah: Ayah): Unit = withContext(dispatchers.io) {
        if (favouriteDao.findByAyah(ayah.id) != null) {
            favouriteDao.deleteByAyah(ayah.id)
        } else {
            favouriteDao.insert(
                FavouriteEntity(
                    ayahId = ayah.id,
                    surahNumber = ayah.surahNumber,
                    ayahNumber = ayah.numberInSurah,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        Unit
    }

    override suspend fun ayahsByIds(ids: List<Int>): List<Ayah> = withContext(dispatchers.io) {
        if (ids.isEmpty()) emptyList() else ayahDao.getByIds(ids).map { it.toDomain() }
    }

    override suspend fun toggleBookmark(ayah: Ayah): Unit = withContext(dispatchers.io) {
        val existing = bookmarkDao.findByAyah(ayah.id)
        if (existing != null) {
            bookmarkDao.deleteByAyah(ayah.id)
        } else {
            bookmarkDao.insert(
                BookmarkEntity(
                    ayahId = ayah.id,
                    surahNumber = ayah.surahNumber,
                    ayahNumber = ayah.numberInSurah,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        Unit
    }
}
