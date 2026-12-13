package com.ahmed.quran.domain.repository

import com.ahmed.quran.domain.model.PageTone
import com.ahmed.quran.domain.model.ReaderSettings
import com.ahmed.quran.domain.model.ThemeMode
import com.ahmed.quran.domain.prayer.AsrJuristic
import com.ahmed.quran.domain.prayer.CalculationMethod
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<ReaderSettings>
    val cityId: Flow<Long?>
    val methodOverride: Flow<CalculationMethod?>
    val asrJuristic: Flow<AsrJuristic>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setFontSize(sp: Float)
    suspend fun setReciter(id: String)
    suspend fun setAdhanEnabled(enabled: Boolean)
    suspend fun setPageTone(tone: PageTone)
    suspend fun setMushafZoom(zoom: Float)
    suspend fun setCityId(id: Long?)
    suspend fun setMethodOverride(method: CalculationMethod?)
    suspend fun setAsrJuristic(juristic: AsrJuristic)
    suspend fun lastGpsLocation(): Pair<Double, Double>?
    suspend fun saveGpsLocation(latitude: Double, longitude: Double)
}
