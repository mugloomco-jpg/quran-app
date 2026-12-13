package com.ahmed.quran.data.local.entity

import androidx.room.Entity

@Entity(tableName = "audio_downloads", primaryKeys = ["reciterId", "surahNumber"])
data class AudioDownloadEntity(
    val reciterId: String,
    val surahNumber: Int,
    val state: String,
    val completed: Int,
    val total: Int,
    val bytes: Long,
    val updatedAt: Long
)
