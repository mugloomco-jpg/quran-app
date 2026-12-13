package com.ahmed.quran.data.repository

import com.ahmed.quran.data.local.dao.CityDao
import com.ahmed.quran.data.local.entity.toDomain
import com.ahmed.quran.data.location.DeviceLocationProvider
import com.ahmed.quran.domain.model.City
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.prayer.NextPrayerInfo
import com.ahmed.quran.domain.prayer.Prayer
import com.ahmed.quran.domain.prayer.PrayerTimes
import com.ahmed.quran.domain.prayer.PrayerTimesCalculator
import com.ahmed.quran.domain.repository.PrayerLocation
import com.ahmed.quran.domain.repository.PrayerRepository
import com.ahmed.quran.domain.repository.SettingsRepository
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class PrayerRepositoryImpl(
    private val cityDao: CityDao,
    private val settings: SettingsRepository,
    private val locationProvider: DeviceLocationProvider
) : PrayerRepository {

    override suspend fun cities(): List<City> = cityDao.getAll().map { it.toDomain() }

    override fun observeCities(): Flow<List<City>> =
        cityDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun currentLocation(): PrayerLocation {
        val methodOverride = settings.methodOverride.first()
        val savedCityId = settings.cityId.first()

        if (savedCityId != null) {
            val city = cityDao.getById(savedCityId)
            if (city != null) {
                return PrayerLocation(
                    label = city.nameAr,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    zoneId = ZoneId.of(city.timezone),
                    method = methodOverride ?: CalculationMethod.fromName(city.method),
                    cityId = city.id
                )
            }
        }

        val gps = settings.lastGpsLocation()
        if (gps != null) {
            return PrayerLocation(
                label = "موقعي الحالي",
                latitude = gps.first,
                longitude = gps.second,
                zoneId = ZoneId.systemDefault(),
                method = methodOverride ?: CalculationMethod.EGYPTIAN
            )
        }

        val fallback = cityDao.getById(DEFAULT_CITY_ID) ?: cityDao.getAll().firstOrNull()
        return if (fallback != null) {
            PrayerLocation(
                label = fallback.nameAr,
                latitude = fallback.latitude,
                longitude = fallback.longitude,
                zoneId = ZoneId.of(fallback.timezone),
                method = methodOverride ?: CalculationMethod.fromName(fallback.method),
                cityId = fallback.id
            )
        } else {
            PrayerLocation(
                label = "القاهرة",
                latitude = 30.0444,
                longitude = 31.2357,
                zoneId = ZoneId.of("Africa/Cairo"),
                method = methodOverride ?: CalculationMethod.EGYPTIAN
            )
        }
    }

    override suspend fun selectCity(cityId: Long) {
        settings.setCityId(cityId)
    }

    override suspend fun useDeviceLocation(): PrayerLocation? {
        val fix = locationProvider.lastKnownLocation() ?: return null
        settings.saveGpsLocation(fix.first, fix.second)
        settings.setCityId(null)
        return currentLocation()
    }

    override suspend fun prayerTimes(date: LocalDate): PrayerTimes {
        val location = currentLocation()
        val asr = settings.asrJuristic.first()
        return PrayerTimesCalculator.calculate(
            date = date,
            latitude = location.latitude,
            longitude = location.longitude,
            zoneId = location.zoneId,
            method = location.method,
            asrJuristic = asr
        )
    }

    override suspend fun nextPrayer(now: ZonedDateTime): NextPrayerInfo? {
        val location = currentLocation()
        val today = prayerTimes(now.toLocalDate())
        val next = today.nextPrayerAfter(now.toLocalDateTime())
        if (next != null) {
            return NextPrayerInfo(next.first, ZonedDateTime.of(next.second, location.zoneId))
        }
        val tomorrow = prayerTimes(now.toLocalDate().plusDays(1))
        val fajr = tomorrow.at(Prayer.FAJR) ?: return null
        return NextPrayerInfo(Prayer.FAJR, ZonedDateTime.of(fajr, location.zoneId))
    }

    override suspend fun qiblaBearing(): Double {
        val location = currentLocation()
        return PrayerTimesCalculator.qiblaBearing(location.latitude, location.longitude)
    }

    private companion object {
        const val DEFAULT_CITY_ID = 61L // كفر الزيات، الغربية
    }
}
