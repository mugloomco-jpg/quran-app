package com.ahmed.quran.data.local.seed

import android.content.Context
import androidx.room.withTransaction
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.data.local.QuranDatabase
import com.ahmed.quran.data.local.entity.AyahEntity
import com.ahmed.quran.data.local.entity.CityEntity
import com.ahmed.quran.data.local.entity.SurahEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * First-launch import of the bundled Quran text (assets/quran/quran.json) and
 * the offline city list (assets/cities/cities.json) into Room.
 */
class AssetSeeder(
    private val context: Context,
    private val database: QuranDatabase
) {

    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        seedQuran()
        seedCities()
    }

    private suspend fun seedQuran() {
        val root = JSONObject(readAsset("quran/quran.json"))
        // The bundled text is versioned so a corrected text reaches an install
        // that already has a database, without touching bookmarks, favourites or
        // the saved position: ayah ids are derived from the same fixed order.
        val revision = root.optString("revision", "1")
        val prefs = context.getSharedPreferences(SEED_PREFS, Context.MODE_PRIVATE)
        val alreadySeeded = prefs.getString(KEY_REVISION, null)
        if (database.surahDao().count() > 0 && alreadySeeded == revision) return
        val surahsArray = root.getJSONArray("surahs")
        val surahEntities = ArrayList<SurahEntity>(surahsArray.length())
        val ayahEntities = ArrayList<AyahEntity>(6236)
        var globalId = 0

        for (i in 0 until surahsArray.length()) {
            val surahJson = surahsArray.getJSONObject(i)
            val number = surahJson.getInt("number")
            val ayahs = surahJson.getJSONArray("ayahs")
            val nameArabic = surahJson.getString("name")

            surahEntities += SurahEntity(
                number = number,
                nameArabic = nameArabic,
                nameEnglish = surahJson.getString("englishName"),
                englishTranslation = surahJson.getString("englishTranslation"),
                revelationType = surahJson.getString("revelationType"),
                ayahCount = ayahs.length(),
                startPage = surahJson.getInt("startPage"),
                namePlain = ArabicText.normalize(nameArabic)
            )

            for (j in 0 until ayahs.length()) {
                val ayahJson = ayahs.getJSONObject(j)
                val text = ayahJson.getString("t")
                globalId += 1
                ayahEntities += AyahEntity(
                    id = globalId,
                    surahNumber = number,
                    numberInSurah = ayahJson.getInt("n"),
                    textUthmani = text,
                    textPlain = ArabicText.searchableText(text),
                    juz = ayahJson.getInt("j"),
                    page = ayahJson.getInt("p"),
                    hizbQuarter = ayahJson.getInt("h"),
                    sajda = ayahJson.getBoolean("s")
                )
            }
        }

        database.withTransaction {
            database.surahDao().insertAll(surahEntities)
            var index = 0
            while (index < ayahEntities.size) {
                val end = minOf(index + 500, ayahEntities.size)
                database.ayahDao().insertAll(ayahEntities.subList(index, end))
                index = end
            }
        }
        prefs.edit().putString(KEY_REVISION, revision).apply()
    }

    private suspend fun seedCities() {
        // Upserted on every launch rather than only on first run: the city list
        // gains entries over time and a new one has to reach an existing install.
        val root = JSONObject(readAsset("cities/cities.json"))
        val array = root.getJSONArray("cities")
        val cities = ArrayList<CityEntity>(array.length())
        for (i in 0 until array.length()) {
            val city = array.getJSONObject(i)
            cities += CityEntity(
                id = city.getLong("id"),
                nameAr = city.getString("nameAr"),
                nameEn = city.getString("nameEn"),
                country = city.getString("country"),
                latitude = city.getDouble("lat"),
                longitude = city.getDouble("lon"),
                timezone = city.getString("timezone"),
                method = city.getString("method")
            )
        }
        database.withTransaction { database.cityDao().insertAll(cities) }
    }

    private companion object {
        const val SEED_PREFS = "quran_seed"
        const val KEY_REVISION = "quran_text_revision"
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }
}
