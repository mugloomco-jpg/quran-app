package com.ahmed.quran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ahmed.quran.data.local.entity.AudioDownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioDownloadDao {

    @Query("SELECT * FROM audio_downloads WHERE reciterId = :reciterId ORDER BY surahNumber ASC")
    fun observeByReciter(reciterId: String): Flow<List<AudioDownloadEntity>>

    @Query("SELECT * FROM audio_downloads WHERE reciterId = :reciterId AND surahNumber = :surahNumber LIMIT 1")
    fun observeOne(reciterId: String, surahNumber: Int): Flow<AudioDownloadEntity?>

    @Query("SELECT * FROM audio_downloads WHERE reciterId = :reciterId AND surahNumber = :surahNumber LIMIT 1")
    suspend fun get(reciterId: String, surahNumber: Int): AudioDownloadEntity?

    @Query("SELECT * FROM audio_downloads")
    suspend fun getAll(): List<AudioDownloadEntity>

    @Query("SELECT COALESCE(SUM(bytes), 0) FROM audio_downloads")
    suspend fun totalBytes(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AudioDownloadEntity)

    @Query("DELETE FROM audio_downloads WHERE reciterId = :reciterId AND surahNumber = :surahNumber")
    suspend fun delete(reciterId: String, surahNumber: Int)
}
