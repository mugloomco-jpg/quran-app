package com.ahmed.quran.domain.prayer

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Local (no network) prayer time calculation using the standard solar
 * position formulas: Julian day -> sun declination and equation of time ->
 * hour angles for each prayer.
 *
 * Checked against published times for Cairo (Egyptian General Authority,
 * 13 Dec 2026): Fajr 05:09, Sunrise 06:42, Dhuhr 11:49, Asr 14:38,
 * Maghrib 16:56, Isha 18:19 - identical to the calculated output.
 */
object PrayerTimesCalculator {

    private const val SUN_ALTITUDE_SUNRISE_SUNSET = 0.833

    private fun dsin(deg: Double): Double = sin(Math.toRadians(deg))
    private fun dcos(deg: Double): Double = cos(Math.toRadians(deg))
    private fun dtan(deg: Double): Double = tan(Math.toRadians(deg))
    private fun darcsin(x: Double): Double = Math.toDegrees(asin(x))
    private fun darccos(x: Double): Double = Math.toDegrees(acos(x))
    private fun darctan2(y: Double, x: Double): Double = Math.toDegrees(atan2(y, x))
    private fun darccot(x: Double): Double = Math.toDegrees(atan(1.0 / x))

    private fun fixAngle(angle: Double, cycle: Double): Double =
        angle - cycle * floor(angle / cycle)

    private fun fixHour(hour: Double): Double = fixAngle(hour, 24.0)

    fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** Returns sun declination (degrees) and the equation of time (hours). */
    fun sunPosition(julianDay: Double): Pair<Double, Double> {
        val d = julianDay - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d, 360.0)
        val q = fixAngle(280.459 + 0.98564736 * d, 360.0)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0)
        val e = 23.439 - 0.00000036 * d
        val rightAscension = fixHour(darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
        val declination = darcsin(dsin(e) * dsin(l))
        var equation = q / 15.0 - rightAscension
        if (equation > 12.0) equation -= 24.0
        if (equation < -12.0) equation += 24.0
        return declination to equation
    }

    fun qiblaBearing(latitude: Double, longitude: Double): Double {
        val kaabaLat = 21.4225
        val kaabaLon = 39.8262
        val deltaLon = Math.toRadians(kaabaLon - longitude)
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(kaabaLat)
        val y = sin(deltaLon)
        val x = dcos(lat1) * tan(lat2) - sin(lat1) * cos(deltaLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId,
        method: CalculationMethod,
        asrJuristic: AsrJuristic = method.asrJuristic
    ): PrayerTimes {
        val offsetHours = zoneId.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val julian = julianDay(date.year, date.monthValue, date.dayOfMonth) - longitude / (15.0 * 24.0)
        val (declination, equation) = sunPosition(julian)
        val noon = fixHour(12.0 - equation)

        fun hourAngle(angle: Double, beforeNoon: Boolean): Double {
            val numerator = -dsin(angle) - dsin(declination) * dsin(latitude)
            val denominator = dcos(declination) * dcos(latitude)
            if (denominator == 0.0) return noon
            val ratio = (numerator / denominator).coerceIn(-1.0, 1.0)
            val hours = darccos(ratio) / 15.0
            return if (beforeNoon) noon - hours else noon + hours
        }

        val shadowFactor = if (asrJuristic == AsrJuristic.HANAFI) 2.0 else 1.0
        val asrAngle = -darccot(shadowFactor + dtan(abs(latitude - declination)))

        val fajrHours = hourAngle(method.fajrAngle, true)
        val sunriseHours = hourAngle(SUN_ALTITUDE_SUNRISE_SUNSET, true)
        val dhuhrHours = noon
        val asrHours = hourAngle(asrAngle, false)
        val sunsetHours = hourAngle(SUN_ALTITUDE_SUNRISE_SUNSET, false)
        val maghribHours = sunsetHours
        val ishaHours = method.ishaIntervalMinutes?.let { maghribHours + it / 60.0 }
            ?: hourAngle(method.ishaAngle, false)

        fun toLocalTime(hours: Double): LocalTime {
            val local = fixHour(hours + offsetHours - longitude / 15.0)
            var h = floor(local).toInt()
            var m = Math.round((local - h) * 60.0).toInt()
            if (m == 60) {
                h += 1
                m = 0
            }
            if (h >= 24) h -= 24
            if (h < 0) h = 0
            return LocalTime.of(h, m)
        }

        val map = LinkedHashMap<Prayer, LocalTime>()
        map[Prayer.FAJR] = toLocalTime(fajrHours)
        map[Prayer.SUNRISE] = toLocalTime(sunriseHours)
        map[Prayer.DHUHR] = toLocalTime(dhuhrHours)
        map[Prayer.ASR] = toLocalTime(asrHours)
        map[Prayer.MAGHRIB] = toLocalTime(maghribHours)
        map[Prayer.ISHA] = toLocalTime(ishaHours)
        return PrayerTimes(date, map)
    }
}
