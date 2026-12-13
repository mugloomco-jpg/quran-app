package com.ahmed.quran.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ahmed.quran.domain.model.PageTone
import com.ahmed.quran.domain.model.ReaderSettings
import com.ahmed.quran.domain.model.ThemeMode
import com.ahmed.quran.domain.prayer.AsrJuristic
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.repository.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "quran_settings")

class SettingsRepositoryImpl(private val context: Context) : SettingsRepository {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val RECITER = stringPreferencesKey("reciter_id")
        val ADHAN = booleanPreferencesKey("adhan_enabled")
        val CITY = longPreferencesKey("city_id")
        val METHOD = stringPreferencesKey("method_override")
        val ASR = stringPreferencesKey("asr_juristic")
        val GPS_LAT = stringPreferencesKey("gps_lat")
        val GPS_LON = stringPreferencesKey("gps_lon")
        val PAGE_TONE = stringPreferencesKey("page_tone")
        val MUSHAF_ZOOM = floatPreferencesKey("mushaf_zoom")
    }

    private val preferences: Flow<Preferences> = context.settingsDataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }

    override val settings: Flow<ReaderSettings> = preferences.map { prefs ->
        ReaderSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME] ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM),
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 26f,
            reciterId = prefs[Keys.RECITER] ?: "minshawi",
            adhanEnabled = prefs[Keys.ADHAN] ?: true,
            pageTone = runCatching { PageTone.valueOf(prefs[Keys.PAGE_TONE] ?: PageTone.GOLD.name) }
                .getOrDefault(PageTone.GOLD),
            mushafZoom = prefs[Keys.MUSHAF_ZOOM] ?: 1f
        )
    }

    override val cityId: Flow<Long?> = preferences.map { it[Keys.CITY] }

    override val methodOverride: Flow<CalculationMethod?> = preferences.map { prefs ->
        prefs[Keys.METHOD]?.let { CalculationMethod.fromName(it) }
    }

    override val asrJuristic: Flow<AsrJuristic> = preferences.map { prefs ->
        runCatching { AsrJuristic.valueOf(prefs[Keys.ASR] ?: AsrJuristic.SHAFI.name) }
            .getOrDefault(AsrJuristic.SHAFI)
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME] = mode.name }
    }

    override suspend fun setFontSize(sp: Float) {
        context.settingsDataStore.edit { it[Keys.FONT_SIZE] = sp.coerceIn(16f, 48f) }
    }

    override suspend fun setReciter(id: String) {
        context.settingsDataStore.edit { it[Keys.RECITER] = id }
    }

    override suspend fun setAdhanEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ADHAN] = enabled }
    }

    override suspend fun setPageTone(tone: PageTone) {
        context.settingsDataStore.edit { it[Keys.PAGE_TONE] = tone.name }
    }

    override suspend fun setMushafZoom(zoom: Float) {
        context.settingsDataStore.edit { it[Keys.MUSHAF_ZOOM] = zoom.coerceIn(1f, 3f) }
    }

    override suspend fun setCityId(id: Long?) {
        context.settingsDataStore.edit { prefs ->
            if (id == null) prefs.remove(Keys.CITY) else prefs[Keys.CITY] = id
        }
    }

    override suspend fun setMethodOverride(method: CalculationMethod?) {
        context.settingsDataStore.edit { prefs ->
            if (method == null) prefs.remove(Keys.METHOD) else prefs[Keys.METHOD] = method.name
        }
    }

    override suspend fun setAsrJuristic(juristic: AsrJuristic) {
        context.settingsDataStore.edit { it[Keys.ASR] = juristic.name }
    }

    override suspend fun lastGpsLocation(): Pair<Double, Double>? {
        val prefs = preferences.first()
        val lat = prefs[Keys.GPS_LAT]?.toDoubleOrNull() ?: return null
        val lon = prefs[Keys.GPS_LON]?.toDoubleOrNull() ?: return null
        return lat to lon
    }

    override suspend fun saveGpsLocation(latitude: Double, longitude: Double) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GPS_LAT] = latitude.toString()
            prefs[Keys.GPS_LON] = longitude.toString()
        }
    }
}
