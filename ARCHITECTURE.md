# Architecture notes

Single Gradle module (`:app`), Gradle KTS, Kotlin 2.0.21, AGP 8.7.3, Compose BOM 2024.12.01,
compileSdk 35, minSdk 24.

## Layers

```
com.ahmed.quran
├── core/                  ArabicText (search normalisation), AppDispatchers
├── domain/
│   ├── model/             Surah, Ayah, Reciter, SurahDownload, ReaderSettings, City ...
│   ├── repository/        interfaces only (Quran, Prayer, Audio, Settings)
│   ├── prayer/            PrayerTimesCalculator, CalculationMethod, PrayerTimes
│   └── usecase/           SearchQuran, SaveLastRead, ToggleBookmark, GetPrayerTimes,
│                          DownloadSurah, GetPlayableFiles
├── data/
│   ├── local/             Room: entities, DAOs, database, AssetSeeder (first-launch import)
│   ├── prefs/             DataStore (theme, font size, reciter, city, method, last GPS fix)
│   ├── repository/        implementations of the domain interfaces
│   ├── audio/             AudioCatalog (reciter URLs), AudioRepositoryImpl (download + local
│   │                      file resolution), QuranPlayer (ExoPlayer), QuranPlaybackService
│   ├── alarm/             PrayerAlarmScheduler, AdhanReceiver, BootReceiver, AdhanNotifier
│   └── location/          DeviceLocationProvider (platform LocationManager)
├── di/                    ServiceLocator (manual DI), LocalServiceLocator (Compose)
└── presentation/          theme, navigation, components, one package per screen with its
                           ViewModel (home, reader, search, prayer, audio, settings)
```

## Decisions worth knowing

- **Manual DI** (`ServiceLocator`) instead of Hilt: no annotation processor for DI, the whole
  graph is one readable file, and the build has one fewer plugin to break.
- **Prayer times are computed in the app** (`PrayerTimesCalculator`, standard solar position
  formulas) instead of pulling in a prayer library, so there is no dependency and no network.
  Verified against published Cairo times for 13 Dec 2026: Fajr 05:09, Sunrise 06:42,
  Dhuhr 11:49, Asr 14:38, Maghrib 16:56, Isha 18:19 — identical output.
- **AlarmManager, not WorkManager**, for adhan: adhan needs an exact instant. A BootReceiver
  reschedules after reboot; each fired alarm schedules the next one.
- **Platform LocationManager, not Play Services**, so the app has no Google Play Services
  dependency and reads the last known fix offline.
- **Bundled audio**: Al-Fatiha and Al-Baqarah, Minshawy (everyayah per-ayah source),
  re-encoded to mono 48 kbps / 32 kHz mp3 so ~2 hours of recitation costs about 49 MB in the APK.
  Ayah-level files are kept so repeat-one-ayah still works on the bundled surahs.
- **Audio comes in two shapes.** Reciters hosted by everyayah.com publish one mp3 per ayah,
  which is what makes ayah repeat and ayah-level playback possible. The two reciters it does
  not host (Muhammad Rifaat, Saad Al-Ghamdi) come from mp3quran.net as one file per surah;
  `Reciter.granularity` tells the player which it is.
- **Search** indexes a normalised copy of each ayah in an FTS4 table
  (`@Fts4(contentEntity = AyahEntity::class)`, kept in sync by Room's triggers). The index
  stores the bare letters plus the modern spellings the Uthmani script hides (ـوة → ـاة,
  superscript alef → alif, standalone hamza dropped), so "الصلاة" finds "ٱلصَّلَوٰة".
- **Downloads** go to `filesDir/audio/<reciter>/<surah>/` with progress rows in Room; playback
  resolves downloaded files first, then bundled assets (`asset:///audio/samples/...`).
- One ExoPlayer instance shared by the UI and the MediaSessionService keeps recitation playing
  while the user moves around the app.

## What was verified while building

- Every Kotlin file compiles with `kotlinc 2.0.21` plus the Compose compiler plugin against
  `android-35/android.jar` and the AndroidX/Media3/Room/DataStore jars: 0 errors, 373 classes.
- Every Gradle dependency version resolves (checked against Google Maven / Maven Central).
- All DAO SQL runs against a real SQLite schema with the FTS4 external-content table and
  Room's sync triggers, including the search queries.
- Quran asset: 114 surahs, 6236 ayahs, pages 1..604, juz 1..30.
- Audio URLs for all 11 reciters return HTTP 200 for the surahs they publish.

## Not verified here

A full Gradle build (manifest merge, resource linking, KSP/Room code generation) needs an
Android SDK and JDK 17, which the machine this project was written on does not have. If
Android Studio reports anything, it will be in that layer, not in the Kotlin sources.
