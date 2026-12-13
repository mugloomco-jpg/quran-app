package com.ahmed.quran.presentation.prayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.data.alarm.PrayerAlarmScheduler
import com.ahmed.quran.domain.model.City
import com.ahmed.quran.domain.prayer.AsrJuristic
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.prayer.NextPrayerInfo
import com.ahmed.quran.domain.prayer.Prayer
import com.ahmed.quran.domain.repository.PrayerRepository
import com.ahmed.quran.domain.repository.SettingsRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PrayerUiState(
    val loading: Boolean = true,
    val locationLabel: String = "",
    val dateLabel: String = "",
    val times: List<Pair<Prayer, LocalTime>> = emptyList(),
    val nextPrayer: NextPrayerInfo? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val qiblaDegrees: Double = 0.0,
    val adhanEnabled: Boolean = true,
    val method: CalculationMethod = CalculationMethod.EGYPTIAN,
    val asrJuristic: AsrJuristic = AsrJuristic.SHAFI,
    val cities: List<City> = emptyList(),
    val selectedCityId: Long? = null,
    val message: String? = null
)

class PrayerViewModel(
    private val prayerRepository: PrayerRepository,
    private val settingsRepository: SettingsRepository,
    private val alarmScheduler: PrayerAlarmScheduler
) : ViewModel() {

    private val _state = MutableStateFlow(PrayerUiState())
    val state: StateFlow<PrayerUiState> = _state.asStateFlow()

    private val dateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.forLanguageTag("ar-EG"))

    init {
        refresh()
        viewModelScope.launch {
            while (true) {
                _state.update { it.copy(nowMillis = System.currentTimeMillis()) }
                delay(1_000)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val location = prayerRepository.currentLocation()
        val times = prayerRepository.prayerTimes(LocalDate.now())
        val next = prayerRepository.nextPrayer()
        val qibla = prayerRepository.qiblaBearing()
        val settings = settingsRepository.settings.first()
        val cities = prayerRepository.cities()
        val asr = settingsRepository.asrJuristic.first()
        _state.update {
            it.copy(
                loading = false,
                locationLabel = location.label,
                dateLabel = LocalDate.now().format(dateFormatter),
                times = times.times.toList(),
                nextPrayer = next,
                qiblaDegrees = qibla,
                adhanEnabled = settings.adhanEnabled,
                method = location.method,
                asrJuristic = asr,
                cities = cities,
                selectedCityId = location.cityId,
                nowMillis = System.currentTimeMillis()
            )
        }
    }

    fun selectCity(cityId: Long) {
        viewModelScope.launch {
            prayerRepository.selectCity(cityId)
            load()
            alarmScheduler.scheduleNext()
        }
    }

    fun useDeviceLocation() {
        viewModelScope.launch {
            val location = prayerRepository.useDeviceLocation()
            if (location == null) {
                _state.update { it.copy(message = "لا يوجد موقع محفوظ على الجهاز أو الإذن غير ممنوح") }
            } else {
                load()
                alarmScheduler.scheduleNext()
            }
        }
    }

    fun setMethod(method: CalculationMethod) {
        viewModelScope.launch {
            settingsRepository.setMethodOverride(method)
            load()
            alarmScheduler.scheduleNext()
        }
    }

    fun setAsrJuristic(juristic: AsrJuristic) {
        viewModelScope.launch {
            settingsRepository.setAsrJuristic(juristic)
            load()
            alarmScheduler.scheduleNext()
        }
    }

    fun setAdhanEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAdhanEnabled(enabled)
            _state.update { it.copy(adhanEnabled = enabled) }
            if (enabled) alarmScheduler.scheduleNext() else alarmScheduler.cancel()
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
