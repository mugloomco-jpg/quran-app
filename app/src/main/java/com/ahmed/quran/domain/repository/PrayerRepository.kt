package com.ahmed.quran.domain.repository

import com.ahmed.quran.domain.model.City
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.prayer.NextPrayerInfo
import com.ahmed.quran.domain.prayer.PrayerTimes
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow

data class PrayerLocation(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: ZoneId,
    val method: CalculationMethod,
    val cityId: Long? = null
)

interface PrayerRepository {
    suspend fun cities(): List<City>
    fun observeCities(): Flow<List<City>>
    suspend fun currentLocation(): PrayerLocation
    suspend fun selectCity(cityId: Long)
    suspend fun useDeviceLocation(): PrayerLocation?
    suspend fun prayerTimes(date: LocalDate = LocalDate.now()): PrayerTimes
    suspend fun nextPrayer(now: ZonedDateTime = ZonedDateTime.now()): NextPrayerInfo?
    suspend fun qiblaBearing(): Double
}
