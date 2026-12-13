package com.ahmed.quran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ahmed.quran.data.local.entity.SurahEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SurahDao {

    @Query("SELECT * FROM surahs ORDER BY number ASC")
    fun observeAll(): Flow<List<SurahEntity>>

    @Query("SELECT * FROM surahs ORDER BY number ASC")
    suspend fun getAll(): List<SurahEntity>

    @Query("SELECT * FROM surahs WHERE number = :number LIMIT 1")
    suspend fun getByNumber(number: Int): SurahEntity?

    @Query("SELECT * FROM surahs WHERE namePlain LIKE '%' || :query || '%' OR LOWER(nameEnglish) LIKE '%' || LOWER(:query) || '%' ORDER BY number ASC LIMIT :limit")
    suspend fun searchByName(query: String, limit: Int): List<SurahEntity>

    @Query("SELECT COUNT(*) FROM surahs")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(surahs: List<SurahEntity>)
}
