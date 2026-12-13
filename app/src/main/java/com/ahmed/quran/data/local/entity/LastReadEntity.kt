package com.ahmed.quran.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Single-row table (id is always 1) holding the last reading position. */
@Entity(tableName = "last_read")
data class LastReadEntity(
    @PrimaryKey val id: Int = 1,
    val surahNumber: Int,
    val ayahNumber: Int,
    val page: Int,
    val updatedAt: Long
)
