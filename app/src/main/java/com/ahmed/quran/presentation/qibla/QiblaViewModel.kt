package com.ahmed.quran.presentation.qibla

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.domain.repository.PrayerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QiblaUiState(
    val loading: Boolean = true,
    val bearing: Float = 0f,
    val locationLabel: String = ""
)

class QiblaViewModel(private val prayerRepository: PrayerRepository) : ViewModel() {

    private val _state = MutableStateFlow(QiblaUiState())
    val state: StateFlow<QiblaUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val bearing = prayerRepository.qiblaBearing().toFloat()
            val location = prayerRepository.currentLocation()
            _state.update {
                it.copy(loading = false, bearing = bearing, locationLabel = location.label)
            }
        }
    }
}
