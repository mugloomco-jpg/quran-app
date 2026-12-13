package com.ahmed.quran.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ahmed.quran.data.local.dao.AudioDownloadDao
import com.ahmed.quran.data.local.dao.AyahDao
import com.ahmed.quran.data.local.dao.BookmarkDao
import com.ahmed.quran.data.local.dao.CityDao
import com.ahmed.quran.data.local.dao.FavouriteDao
import com.ahmed.quran.data.local.dao.LastReadDao
import com.ahmed.quran.data.local.dao.SurahDao
import com.ahmed.quran.data.local.entity.AudioDownloadEntity
import com.ahmed.quran.data.local.entity.AyahEntity
import com.ahmed.quran.data.local.entity.AyahFtsEntity
import com.ahmed.quran.data.local.entity.BookmarkEntity
import com.ahmed.quran.data.local.entity.CityEntity
import com.ahmed.quran.data.local.entity.FavouriteEntity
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
        AudioDownloadEntity::class,
        FavouriteEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class QuranDatabase : RoomDatabase() {

    abstract fun surahDao(): SurahDao
    abstract fun ayahDao(): AyahDao
    abstract fun cityDao(): CityDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun lastReadDao(): LastReadDao
    abstract fun audioDownloadDao(): AudioDownloadDao
    abstract fun favouriteDao(): FavouriteDao

    companion object {
        private const val DB_NAME = "quran.db"

        fun build(context: Context): QuranDatabase =
            Room.databaseBuilder(context, QuranDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .build()

        /** v2 adds the favourites table; nothing else changes, so no data is lost. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favourites` (" +
                        "`ayahId` INTEGER NOT NULL, " +
                        "`surahNumber` INTEGER NOT NULL, " +
                        "`ayahNumber` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`ayahId`))"
                )
            }
        }
    }
}
