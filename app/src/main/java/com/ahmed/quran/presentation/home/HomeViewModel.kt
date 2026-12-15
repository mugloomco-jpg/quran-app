package com.ahmed.quran.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.PrayerRepository
import com.ahmed.quran.domain.repository.QuranRepository
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    repository: QuranRepository,
    audioRepository: AudioRepository,
    private val prayerRepository: PrayerRepository
) : ViewModel() {

    /** Surahs whose recitation ships inside the app, so the list can say so. */
    val bundledAudioSurahs: StateFlow<Set<Int>> = MutableStateFlow(
        audioRepository.defaultReciter().bundledSurahs.toSet()
    ).asStateFlow()

    val surahs: StateFlow<List<Surah>> = repository.observeSurahs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lastRead: StateFlow<LastRead?> = repository.observeLastRead()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _nextPrayerText = MutableStateFlow("مواقيت اليوم")
    val nextPrayerText: StateFlow<String> = _nextPrayerText.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                _nextPrayerText.value = nextPrayerLine()
                delay(30_000L)
            }
        }
    }

    private suspend fun nextPrayerLine(): String {
        val next = runCatching { prayerRepository.nextPrayer() }.getOrNull() ?: return "مواقيت اليوم"
        val remaining = Duration.between(ZonedDateTime.now(), next.at)
        if (remaining.isNegative) return next.prayer.labelArabic
        val minutes = remaining.toMinutes()
        val hours = minutes / 60
        val mins = minutes % 60
        val hour24 = next.at.hour
        val hour12 = if (hour24 == 0) 12 else if (hour24 > 12) hour24 - 12 else hour24
        val clock = ArabicText.clock(hour12, next.at.minute)
        val suffix = if (next.at.hour < 12) "ص" else "م"
        // The number and its unit are kept as one token, and the space before the unit
        // is dropped, so the phrase cannot leave a lone "د" on a line of its own in a
        // card this narrow.
        val left = if (hours > 0) "باقي ${ArabicText.toArabicDigits(hours.toInt())}س ${ArabicText.toArabicDigits(mins.toInt())}د"
        else "باقي ${ArabicText.toArabicDigits(mins.toInt())}د"
        return "${next.prayer.labelArabic} $clock $suffix · $left"
    }
}
