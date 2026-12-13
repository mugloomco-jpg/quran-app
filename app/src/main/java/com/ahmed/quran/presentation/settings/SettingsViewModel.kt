package com.ahmed.quran.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.domain.model.ReaderSettings
import com.ahmed.quran.domain.model.ThemeMode
import com.ahmed.quran.domain.prayer.AsrJuristic
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    audioRepository: AudioRepository
) : ViewModel() {

    private val audio = audioRepository

    val settings: StateFlow<ReaderSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderSettings())

    private val _method = MutableStateFlow(CalculationMethod.EGYPTIAN)
    val method: StateFlow<CalculationMethod> = _method.asStateFlow()

    private val _asrJuristic = MutableStateFlow(AsrJuristic.SHAFI)
    val asrJuristic: StateFlow<AsrJuristic> = _asrJuristic.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    init {
        viewModelScope.launch {
            _method.value = settingsRepository.methodOverride.first() ?: CalculationMethod.EGYPTIAN
            _asrJuristic.value = settingsRepository.asrJuristic.first()
            _storageBytes.value = audio.totalBytesUsed()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setFontSize(sp: Float) {
        viewModelScope.launch { settingsRepository.setFontSize(sp) }
    }

    fun setAdhanEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAdhanEnabled(enabled) }
    }

    fun setMethod(method: CalculationMethod) {
        _method.value = method
        viewModelScope.launch { settingsRepository.setMethodOverride(method) }
    }

    fun setAsrJuristic(juristic: AsrJuristic) {
        _asrJuristic.value = juristic
        viewModelScope.launch { settingsRepository.setAsrJuristic(juristic) }
    }
}
