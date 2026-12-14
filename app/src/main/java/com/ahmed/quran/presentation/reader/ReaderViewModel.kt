package com.ahmed.quran.presentation.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.data.audio.QuranPlayer
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.QuranRepository
import com.ahmed.quran.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReaderViewModel(
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    private val settingsRepository: SettingsRepository,
    private val player: QuranPlayer,
    private val surahNumber: Int
) : ViewModel() {

    private val _surah = MutableStateFlow<Surah?>(null)
    val surah: StateFlow<Surah?> = _surah

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val ayahs: StateFlow<List<Ayah>> = quranRepository.observeSurahAyahs(surahNumber)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bookmarkedIds: StateFlow<Set<Int>> = quranRepository.observeBookmarks()
        .map { bookmarks -> bookmarks.map { it.ayahId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favouriteIds: StateFlow<Set<Int>> = quranRepository.observeFavourites()
        .map { favourites -> favourites.map { it.ayahId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val fontSizeSp: StateFlow<Float> = settingsRepository.settings
        .map { it.fontSizeSp }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 26f)

    init {
        viewModelScope.launch { _surah.value = quranRepository.getSurah(surahNumber) }
    }

    fun increaseFontSize() {
        viewModelScope.launch { settingsRepository.setFontSize(fontSizeSp.value + 2f) }
    }

    fun decreaseFontSize() {
        viewModelScope.launch { settingsRepository.setFontSize(fontSizeSp.value - 2f) }
    }

    fun saveLastRead(ayah: Ayah) {
        viewModelScope.launch {
            quranRepository.saveLastRead(ayah.surahNumber, ayah.numberInSurah, ayah.page)
        }
    }

    fun toggleBookmark(ayah: Ayah) {
        viewModelScope.launch { quranRepository.toggleBookmark(ayah) }
    }

    fun toggleFavourite(ayah: Ayah) {
        viewModelScope.launch { quranRepository.toggleFavourite(ayah) }
    }

    fun playFrom(ayahNumber: Int) {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val reciter: Reciter = audioRepository.reciter(settings.reciterId)
                ?: audioRepository.defaultReciter()
            val files = audioRepository.localFiles(reciter, surahNumber)
            if (files.isEmpty()) {
                _message.value = "تلاوة " + (_surah.value?.nameArabic ?: "هذه السورة") +
                    " غير محمّلة. افتح شاشة التلاوات ونزّلها لتشغيلها بدون نت."
                return@launch
            }
            // The pages ride along with the queue so playback can roll from this page
            // into the next one, and so the notification's next and previous move by page.
            val pages = quranRepository.ayahsOfSurah(surahNumber).map { it.page }
            player.play(
                reciter = reciter,
                surahNumber = surahNumber,
                surahName = _surah.value?.nameArabic ?: "سورة $surahNumber",
                files = files,
                startAyah = ayahNumber,
                pageOfAyah = pages
            )
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
