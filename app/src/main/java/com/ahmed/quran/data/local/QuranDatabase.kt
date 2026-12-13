package com.ahmed.quran.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.ahmed.quran.data.local.dao.AudioDownloadDao
import com.ahmed.quran.data.local.dao.AyahDao
import com.ahmed.quran.data.local.dao.BookmarkDao
import com.ahmed.quran.data.local.dao.CityDao
import com.ahmed.quran.data.local.dao.LastReadDao
import com.ahmed.quran.data.local.dao.SurahDao
import com.ahmed.quran.data.local.entity.AudioDownloadEntity
import com.ahmed.quran.data.local.entity.AyahEntity
import com.ahmed.quran.data.local.entity.AyahFtsEntity
import com.ahmed.quran.data.local.entity.BookmarkEntity
import com.ahmed.quran.data.local.entity.CityEntity
import com.ahmed.quran.data.local.entity.LastReadEntity
import com.ahmed.quran.data.local.entity.SurahEntity

@Database(
    entities = [
        SurahEntity::class,
        AyahEntity::class,
        AyahFtsEntity::class,
        CityEntity::class,
        BookmarkEntity::class,
        LastReadEntity::class,
        AudioDownloadEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class QuranDatabase : RoomDatabase() {

    abstract fun surahDao(): SurahDao
    abstract fun ayahDao(): AyahDao
    abstract fun cityDao(): CityDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun lastReadDao(): LastReadDao
    abstract fun audioDownloadDao(): AudioDownloadDao

    companion object {
        private const val DB_NAME = "quran.db"

        fun build(context: Context): QuranDatabase =
            Room.databaseBuilder(context, QuranDatabase::class.java, DB_NAME)
                .fallbackToDestructiveMigration()
                .build()
    }
}
