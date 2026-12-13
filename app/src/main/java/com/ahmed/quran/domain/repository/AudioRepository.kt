package com.ahmed.quran.domain.repository

import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.SurahDownload
import kotlinx.coroutines.flow.Flow

interface AudioRepository {
    fun reciters(): List<Reciter>
    fun reciter(id: String): Reciter?
    fun defaultReciter(): Reciter
    fun observeDownloads(reciterId: String): Flow<List<SurahDownload>>
    fun observeDownload(reciterId: String, surahNumber: Int): Flow<SurahDownload?>
    suspend fun downloadSurah(reciter: Reciter, surahNumber: Int)
    suspend fun cancelDownload(reciterId: String, surahNumber: Int)
    suspend fun deleteSurah(reciter: Reciter, surahNumber: Int)
    /** Absolute paths of the playable files of one surah, in ayah order. */
    suspend fun localFiles(reciter: Reciter, surahNumber: Int): List<String>
    suspend fun totalBytesUsed(): Long
}
