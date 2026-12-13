package com.ahmed.quran.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ayahs",
    indices = [Index("surahNumber"), Index("page"), Index("juz")]
)
data class AyahEntity(
    @PrimaryKey val id: Int,
    val surahNumber: Int,
    val numberInSurah: Int,
    val textUthmani: String,
    /** Same text without tashkeel, used for search and for the FTS index. */
    val textPlain: String,
    val juz: Int,
    val page: Int,
    val hizbQuarter: Int,
    val sajda: Boolean
)

/**
 * External-content FTS4 table over [AyahEntity.textPlain]. Room keeps it in
 * sync with triggers, so inserts and deletes need no extra bookkeeping.
 */
@Fts4(contentEntity = AyahEntity::class)
@Entity(tableName = "ayahs_fts")
data class AyahFtsEntity(
    val textPlain: String
)

data class AyahWithSurah(
    @Embedded val ayah: AyahEntity,
    val surahName: String
)
