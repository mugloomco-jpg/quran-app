package com.ahmed.quran.domain.model

enum class DownloadState { NOT_DOWNLOADED, DOWNLOADING, DOWNLOADED, FAILED }

data class SurahDownload(
    val reciterId: String,
    val surahNumber: Int,
    val state: DownloadState,
    val completed: Int,
    val total: Int,
    val bytes: Long
) {
    val progress: Float get() = if (total <= 0) 0f else completed.toFloat() / total.toFloat()
    val isReady: Boolean get() = state == DownloadState.DOWNLOADED
}

data class PlaybackSnapshot(
    val reciterId: String? = null,
    val surahNumber: Int? = null,
    val ayahNumber: Int? = null,
    val surahName: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatAyah: Boolean = false
)
