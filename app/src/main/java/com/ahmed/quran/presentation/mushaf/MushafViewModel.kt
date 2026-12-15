package com.ahmed.quran.presentation.mushaf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.data.audio.QuranPlayer
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.domain.model.MushafToken
import com.ahmed.quran.domain.model.PageTone
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.MushafPageRepository
import com.ahmed.quran.domain.repository.QuranRepository
import com.ahmed.quran.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MushafUiState(
    val pages: List<MushafPage> = emptyList(),
    val surahs: List<Surah> = emptyList(),
    val tone: PageTone = PageTone.GOLD,
    val zoom: Float = 1f,
    /** Page to open on. Comes from the same saved position the home card reads. */
    val startPage: Int = 1,
    val loaded: Boolean = false
) {
    fun surahStartingOn(pageNumber: Int): Surah? =
        surahs.firstOrNull { it.startPage == pageNumber }
}

class MushafViewModel(
    private val mushafPages: MushafPageRepository,
    private val quran: QuranRepository,
    private val settings: SettingsRepository,
    private val audio: AudioRepository,
    private val player: QuranPlayer
) : ViewModel() {

    private val _state = MutableStateFlow(MushafUiState())
    val state: StateFlow<MushafUiState> = _state.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Marks for the page on screen: the first ayah of a page is what a page mark means. */
    val bookmarkedAyahIds: StateFlow<Set<Int>> = quran.observeBookmarks()
        .map { list -> list.map { it.ayahId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favouriteAyahIds: StateFlow<Set<Int>> = quran.observeFavourites()
        .map { list -> list.map { it.ayahId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var startPageApplied = false

    init {
        viewModelScope.launch {
            val pages = mushafPages.allPages()
            val surahs = quran.observeSurahs().first()
            _state.update { it.copy(pages = pages, surahs = surahs, loaded = true) }
        }
        viewModelScope.launch {
            settings.settings.collect { reader ->
                _state.update { it.copy(tone = reader.pageTone, zoom = reader.mushafZoom) }
            }
        }
        viewModelScope.launch {
            quran.observeLastRead().collect { last ->
                // Only the first value decides where the book opens; paging
                // afterwards must not pull the reader back.
                if (!startPageApplied && last != null) {
                    startPageApplied = true
                    _state.update { it.copy(startPage = last.page) }
                }
            }
        }
    }

    /** Keeps the home card and the mushaf on the same page. */
    fun onPageSettled(pageNumber: Int) {
        val page = _state.value.pages.getOrNull(pageNumber - 1) ?: return
        val marker = page.lines.asSequence()
            .flatMap { it.tokens.asSequence() }
            .filterIsInstance<MushafToken.AyahMarker>()
            .firstOrNull() ?: return
        viewModelScope.launch {
            quran.saveLastRead(marker.surahNumber, marker.ayahNumber, pageNumber)
        }
    }

    /** The juz' the page belongs to, read from the page's first ayah. */
    suspend fun juzOfPage(pageNumber: Int): Int? =
        quran.observePageAyahs(pageNumber).first().firstOrNull()?.juz

    /** The first ayah printed on a page, which is what a mark on that page refers to. */
    suspend fun firstAyahOf(page: MushafPage): Ayah? =
        quran.observePageAyahs(page.number).first().firstOrNull()

    fun toggleBookmarkFor(page: MushafPage) {
        viewModelScope.launch {
            val ayah = firstAyahOf(page) ?: return@launch
            quran.toggleBookmark(ayah)
        }
    }

    fun toggleFavouriteFor(page: MushafPage) {
        viewModelScope.launch {
            val ayah = firstAyahOf(page) ?: return@launch
            quran.toggleFavourite(ayah)
        }
    }

    /** Plays the recitation from the first ayah of the page, and on through the pages. */
    fun playPage(page: MushafPage) {
        viewModelScope.launch {
            val ayah = firstAyahOf(page) ?: return@launch
            val reader = settings.settings.first()
            val reciter = audio.reciter(reader.reciterId) ?: audio.defaultReciter()
            val files = audio.localFiles(reciter, ayah.surahNumber)
            if (files.isEmpty()) {
                _message.value = "تلاوة هذه السورة غير محمّلة. نزّلها من شاشة التلاوات."
                return@launch
            }
            val name = quran.getSurah(ayah.surahNumber)?.nameArabic ?: "سورة ${ayah.surahNumber}"
            val pages = quran.ayahsOfSurah(ayah.surahNumber).map { it.page }
            player.play(reciter, ayah.surahNumber, name, files, ayah.numberInSurah, pages)
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun setZoom(zoom: Float) {
        viewModelScope.launch { settings.setMushafZoom(zoom) }
    }

    fun setTone(tone: PageTone) {
        viewModelScope.launch { settings.setPageTone(tone) }
    }
}
