package com.ahmed.quran.data.audio

import android.content.Context
import android.net.Uri
import com.ahmed.quran.core.AppDispatchers
import com.ahmed.quran.data.local.dao.AudioDownloadDao
import com.ahmed.quran.data.local.dao.AyahDao
import com.ahmed.quran.data.local.entity.AudioDownloadEntity
import com.ahmed.quran.data.local.entity.toDomain
import com.ahmed.quran.domain.model.AudioGranularity
import com.ahmed.quran.domain.model.DownloadState
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.SurahDownload
import com.ahmed.quran.domain.repository.AudioRepository
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Downloads recitation files into app-private storage and resolves what is
 * already playable offline (downloaded files first, bundled assets second).
 */
class AudioRepositoryImpl(
    private val context: Context,
    private val downloadDao: AudioDownloadDao,
    private val ayahDao: AyahDao,
    private val dispatchers: AppDispatchers
) : AudioRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val jobs = ConcurrentHashMap<String, Job>()

    override fun reciters(): List<Reciter> = AudioCatalog.reciters

    override fun reciter(id: String): Reciter? = AudioCatalog.byId(id)

    override fun defaultReciter(): Reciter = AudioCatalog.defaultReciter()

    override fun observeDownloads(reciterId: String): Flow<List<SurahDownload>> =
        downloadDao.observeByReciter(reciterId).map { rows -> rows.map { it.toDomain() } }

    override fun observeDownload(reciterId: String, surahNumber: Int): Flow<SurahDownload?> =
        downloadDao.observeOne(reciterId, surahNumber).map { row ->
            row?.toDomain() ?: SurahDownload(
                reciterId = reciterId,
                surahNumber = surahNumber,
                state = DownloadState.NOT_DOWNLOADED,
                completed = 0,
                total = 0,
                bytes = 0
            )
        }

    override suspend fun downloadSurah(reciter: Reciter, surahNumber: Int) {
        val key = key(reciter.id, surahNumber)
        if (jobs[key]?.isActive == true) return
        jobs[key] = scope.launch {
            try {
                runDownload(reciter, surahNumber)
            } finally {
                jobs.remove(key)
            }
        }
    }

    override suspend fun cancelDownload(reciterId: String, surahNumber: Int) {
        jobs.remove(key(reciterId, surahNumber))?.cancel()
        downloadDao.upsert(
            AudioDownloadEntity(
                reciterId = reciterId,
                surahNumber = surahNumber,
                state = DownloadState.NOT_DOWNLOADED.name,
                completed = 0,
                total = 0,
                bytes = 0,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteSurah(reciter: Reciter, surahNumber: Int) = withContext(dispatchers.io) {
        jobs.remove(key(reciter.id, surahNumber))?.cancel()
        surahDir(reciter, surahNumber).deleteRecursively()
        downloadDao.delete(reciter.id, surahNumber)
    }

    override suspend fun localFiles(reciter: Reciter, surahNumber: Int): List<String> =
        withContext(dispatchers.io) {
            val dir = surahDir(reciter, surahNumber)
            if (reciter.granularity == AudioGranularity.PER_AYAH) {
                val count = ayahDao.countInSurah(surahNumber)
                if (count > 0) {
                    val files = (1..count).map { File(dir, fileName(it)) }
                    if (files.all { it.length() > 0L }) {
                        return@withContext files.map { Uri.fromFile(it).toString() }
                    }
                    if (reciter.bundledSurahs.contains(surahNumber)) {
                        val bundled = (1..count).map { assetUri(reciter.id, surahNumber, it) }
                        if (bundled.all { assetExists(it) }) return@withContext bundled
                    }
                }
                emptyList()
            } else {
                val file = File(dir, SURAH_FILE_NAME)
                if (file.length() > 0L) listOf(Uri.fromFile(file).toString()) else emptyList()
            }
        }

    /**
     * What the recitation actually occupies on disk, walked from the files themselves.
     *
     * It used to sum the `bytes` column of the download table, and the screen read it once
     * when it opened. A surah downloaded after that left the figure reading 0.0 MB while the
     * recitation played, which is the app telling the reader something untrue about his own
     * phone. The files are the record of what is on the phone: a half-written .part and a
     * file left behind by a failed row are space too, so they count.
     */
    override suspend fun totalBytesUsed(): Long = withContext(dispatchers.io) {
        val root = File(context.filesDir, "audio")
        if (!root.exists()) return@withContext 0L
        var total = 0L
        root.walkTopDown().forEach { file -> if (file.isFile) total += file.length() }
        total
    }

    private suspend fun runDownload(reciter: Reciter, surahNumber: Int) {
        val dir = surahDir(reciter, surahNumber)
        if (!dir.exists() && !dir.mkdirs()) {
            markFailed(reciter, surahNumber, 0, 0)
            return
        }

        val plan: List<Pair<String, String>>
        val total: Int
        if (reciter.granularity == AudioGranularity.PER_AYAH) {
            val count = ayahDao.countInSurah(surahNumber)
            if (count <= 0) {
                markFailed(reciter, surahNumber, 0, 0)
                return
            }
            total = count
            plan = (1..count).map { fileName(it) to reciter.ayahUrl(surahNumber, it) }
        } else {
            total = 1
            plan = listOf(SURAH_FILE_NAME to reciter.surahUrl(surahNumber))
        }

        downloadDao.upsert(
            AudioDownloadEntity(
                reciterId = reciter.id,
                surahNumber = surahNumber,
                state = DownloadState.DOWNLOADING.name,
                completed = 0,
                total = total,
                bytes = 0L,
                updatedAt = System.currentTimeMillis()
            )
        )

        var completed = 0
        var bytes = 0L
        try {
            for ((name, url) in plan) {
                val target = File(dir, name)
                if (target.length() == 0L) {
                    downloadFile(url, target)
                }
                completed += 1
                bytes += target.length()
                if (completed % 5 == 0 || completed == total) {
                    downloadDao.upsert(
                        AudioDownloadEntity(
                            reciterId = reciter.id,
                            surahNumber = surahNumber,
                            state = DownloadState.DOWNLOADING.name,
                            completed = completed,
                            total = total,
                            bytes = bytes,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            downloadDao.upsert(
                AudioDownloadEntity(
                    reciterId = reciter.id,
                    surahNumber = surahNumber,
                    state = DownloadState.DOWNLOADED.name,
                    completed = total,
                    total = total,
                    bytes = bytes,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            markFailed(reciter, surahNumber, completed, total)
        }
    }

    private fun downloadFile(url: String, target: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code for $url")
            val temp = File(target.parentFile, target.name + ".part")
            connection.inputStream.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            }
            if (temp.length() == 0L) throw IOException("empty file for $url")
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) throw IOException("could not move $temp")
        } finally {
            connection.disconnect()
        }
    }

    private fun markFailed(reciter: Reciter, surahNumber: Int, completed: Int, total: Int) {
        scope.launch {
            downloadDao.upsert(
                AudioDownloadEntity(
                    reciterId = reciter.id,
                    surahNumber = surahNumber,
                    state = DownloadState.FAILED.name,
                    completed = completed,
                    total = total,
                    bytes = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun surahDir(reciter: Reciter, surahNumber: Int): File =
        File(File(File(context.filesDir, "audio"), reciter.id), surahNumber.toString())

    private fun fileName(ayahNumber: Int): String = ayahNumber.toString().padStart(3, '0') + ".mp3"

    private fun assetUri(reciterId: String, surahNumber: Int, ayahNumber: Int): String =
        "asset:///audio/samples/" + reciterId + "_" +
            surahNumber.toString().padStart(3, '0') + "_" +
            ayahNumber.toString().padStart(3, '0') + ".mp3"

    private fun assetExists(uri: String): Boolean {
        val path = uri.removePrefix("asset:///")
        return try {
            context.assets.open(path).use { true }
        } catch (error: IOException) {
            false
        }
    }

    private fun key(reciterId: String, surahNumber: Int): String = "$reciterId:$surahNumber"

    private companion object {
        const val SURAH_FILE_NAME = "surah.mp3"
    }
}
