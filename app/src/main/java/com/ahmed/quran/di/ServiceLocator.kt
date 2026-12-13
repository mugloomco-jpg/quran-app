package com.ahmed.quran.di

import android.content.Context
import com.ahmed.quran.core.AppDispatchers
import com.ahmed.quran.core.DefaultAppDispatchers
import com.ahmed.quran.data.alarm.PrayerAlarmScheduler
import com.ahmed.quran.data.audio.AudioCatalog
import com.ahmed.quran.data.audio.AudioRepositoryImpl
import com.ahmed.quran.data.audio.QuranPlayer
import com.ahmed.quran.data.local.QuranDatabase
import com.ahmed.quran.data.local.seed.AssetSeeder
import com.ahmed.quran.data.location.DeviceLocationProvider
import com.ahmed.quran.data.mushaf.MushafPageRepositoryImpl
import com.ahmed.quran.data.prefs.SettingsRepositoryImpl
import com.ahmed.quran.data.repository.PrayerRepositoryImpl
import com.ahmed.quran.data.repository.QuranRepositoryImpl
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.MushafPageRepository
import com.ahmed.quran.domain.repository.PrayerRepository
import com.ahmed.quran.domain.repository.QuranRepository
import com.ahmed.quran.domain.repository.SettingsRepository

/**
 * Small manual dependency container: one instance of each repository for the
 * whole process. Kept explicit instead of adding an annotation processor, so
 * the wiring is readable in one file.
 */
class ServiceLocator(context: Context) {

    private val appContext: Context = context.applicationContext

    val dispatchers: AppDispatchers = DefaultAppDispatchers

    val database: QuranDatabase by lazy { QuranDatabase.build(appContext) }

    val quranRepository: QuranRepository by lazy {
        QuranRepositoryImpl(
            surahDao = database.surahDao(),
            ayahDao = database.ayahDao(),
            lastReadDao = database.lastReadDao(),
            bookmarkDao = database.bookmarkDao(),
            favouriteDao = database.favouriteDao(),
            dispatchers = dispatchers
        )
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(appContext) }

    val audioRepository: AudioRepository by lazy {
        AudioRepositoryImpl(
            context = appContext,
            downloadDao = database.audioDownloadDao(),
            ayahDao = database.ayahDao(),
            dispatchers = dispatchers
        )
    }

    val prayerRepository: PrayerRepository by lazy {
        PrayerRepositoryImpl(
            cityDao = database.cityDao(),
            settings = settingsRepository,
            locationProvider = DeviceLocationProvider(appContext)
        )
    }

    val mushafPages: MushafPageRepository by lazy {
        MushafPageRepositoryImpl(appContext, dispatchers)
    }

    val player: QuranPlayer by lazy {
        QuranPlayer(appContext).apply {
            // Only the bundled surahs have audio, so this advances inside that set
            // and stops cleanly when it runs out. Nothing is fetched from the network.
            onNextSurah = {
                val current = surahInPlay
                val next = AudioCatalog.BUNDLED_SURAHS.firstOrNull { it > current }
                if (next == null) stopAndClear() else startBundledSurah(next)
            }
            onPreviousSurah = {
                val current = surahInPlay
                val previous = AudioCatalog.BUNDLED_SURAHS.lastOrNull { it < current } ?: current
                startBundledSurah(previous)
            }
            onSurahFinished = { finished ->
                val next = AudioCatalog.BUNDLED_SURAHS.firstOrNull { it > finished }
                if (next == null) {
                    stopAndClear()
                } else {
                    val reciter = AudioCatalog.defaultReciter()
                    val files = audioRepository.localFiles(reciter, next)
                    if (files.isEmpty()) {
                        stopAndClear()
                    } else {
                        val name = quranRepository.getSurah(next)?.nameArabic ?: "سورة $next"
                        play(reciter, next, name, files)
                    }
                }
            }
        }
    }

    private suspend fun QuranPlayer.startBundledSurah(surahNumber: Int) {
        val reciter = AudioCatalog.defaultReciter()
        val files = audioRepository.localFiles(reciter, surahNumber)
        if (files.isEmpty()) {
            stopAndClear()
        } else {
            val name = quranRepository.getSurah(surahNumber)?.nameArabic ?: "سورة $surahNumber"
            play(reciter, surahNumber, name, files)
        }
    }

    val alarmScheduler: PrayerAlarmScheduler by lazy {
        PrayerAlarmScheduler(appContext, prayerRepository)
    }

    val seeder: AssetSeeder by lazy { AssetSeeder(appContext, database) }
}
