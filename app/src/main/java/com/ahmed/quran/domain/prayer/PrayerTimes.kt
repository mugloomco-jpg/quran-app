package com.ahmed.quran.domain.prayer

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

enum class Prayer(val labelArabic: String) {
    FAJR("الفجر"),
    SUNRISE("الشروق"),
    DHUHR("الظهر"),
    ASR("العصر"),
    MAGHRIB("المغرب"),
    ISHA("العشاء");

    companion object {
        /** Sunrise is displayed but is not one of the five prayers. */
        val PRAYERS_ONLY: List<Prayer> = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
    }
}

data class PrayerTimes(
    val date: LocalDate,
    val times: Map<Prayer, LocalTime>
) {
    fun timeOf(prayer: Prayer): LocalTime? = times[prayer]

    fun at(prayer: Prayer): LocalDateTime? = times[prayer]?.let { LocalDateTime.of(date, it) }

    /** Next prayer strictly after [now], or null when the day has ended. */
    fun nextPrayerAfter(now: LocalDateTime): Pair<Prayer, LocalDateTime>? {
        var best: Pair<Prayer, LocalDateTime>? = null
        for (prayer in Prayer.PRAYERS_ONLY) {
            val moment = at(prayer) ?: continue
            if (moment.isAfter(now) && (best == null || moment.isBefore(best.second))) {
                best = prayer to moment
            }
        }
        return best
    }
}

data class NextPrayerInfo(
    val prayer: Prayer,
    val at: ZonedDateTime
) {
    fun remainingFrom(now: ZonedDateTime): Duration = Duration.between(now, at)
}
