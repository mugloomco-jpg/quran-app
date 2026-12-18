package com.ahmed.quran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ahmed.quran.data.local.entity.AyahEntity
import com.ahmed.quran.data.local.entity.AyahWithSurah
import kotlinx.coroutines.flow.Flow

@Dao
interface AyahDao {

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber ORDER BY numberInSurah ASC")
    fun observeBySurah(surahNumber: Int): Flow<List<AyahEntity>>

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber ORDER BY numberInSurah ASC")
    suspend fun getBySurah(surahNumber: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs WHERE page = :page ORDER BY id ASC")
    fun observeByPage(page: Int): Flow<List<AyahEntity>>

    /** The page an ayah is printed on, so an entry that holds an ayah can open the book there. */
    @Query("SELECT page FROM ayahs WHERE surahNumber = :surahNumber AND numberInSurah = :ayahNumber LIMIT 1")
    suspend fun pageOf(surahNumber: Int, ayahNumber: Int): Int?

    @Query("SELECT * FROM ayahs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): AyahEntity?

    @Query("SELECT * FROM ayahs WHERE id IN (:ids) ORDER BY id ASC")
    suspend fun getByIds(ids: List<Int>): List<AyahEntity>

    @Query("SELECT COUNT(*) FROM ayahs WHERE surahNumber = :surahNumber")
    suspend fun countInSurah(surahNumber: Int): Int

    @Query("SELECT COUNT(*) FROM ayahs")
    suspend fun count(): Int

    /**
     * Fast word search: the FTS4 index is queried first (prefix match on the
     * bare-letter form of the text).
     */
    @Query(
        """
        SELECT ayahs.*, surahs.nameArabic AS surahName
        FROM ayahs
        INNER JOIN surahs ON surahs.number = ayahs.surahNumber
        WHERE ayahs.id IN (SELECT rowid FROM ayahs_fts WHERE ayahs_fts MATCH :match)
        ORDER BY ayahs.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchFts(match: String, limit: Int): List<AyahWithSurah>

    /** Fallback used when the FTS query finds nothing (single letters, punctuation). */
    @Query(
        """
        SELECT ayahs.*, surahs.nameArabic AS surahName
        FROM ayahs
        INNER JOIN surahs ON surahs.number = ayahs.surahNumber
        WHERE ayahs.textPlain LIKE '%' || :query || '%'
        ORDER BY ayahs.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchLike(query: String, limit: Int): List<AyahWithSurah>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(ayahs: List<AyahEntity>)
}
