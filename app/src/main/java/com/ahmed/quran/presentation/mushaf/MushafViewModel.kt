package com.ahmed.quran.presentation.mushaf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.data.audio.QuranPlayer
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.DownloadState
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull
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

    /** The surah being fetched for playback, so a second tap does not start it twice. */
    private val _downloadingSurah = MutableStateFlow<Int?>(null)

    /** Marks for the page on screen: the first ayah of a page is what a page mark means. */
    val bookmarkedAyahIds: StateFlow<Set<Int>> = quran.observeBookmarks()
        .map { list -> list.map { it.ayahId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favouriteAyahIds: StateFlow<Set<Int>> = quran.observeFavourites()
        .map { list -> list.map { it.ayahId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var startPageApplied = false

    /**
     * A page an entry point asked for, waiting for the pager to take it.
     *
     * It is separate from [MushafUiState.startPage] because the pager is created once with
     * its first page: a page resolved after that has to be scrolled to.
     */
    private val _jumpTo = MutableStateFlow<Int?>(null)
    val jumpTo: StateFlow<Int?> = _jumpTo.asStateFlow()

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

    /**
     * Opens the book at the page an ayah is printed on.
     *
     * Every entry that carries a position used to open the ayah view instead - continue
     * reading, a saved page, a search hit, a surah in the listening list - so the reader
     * landed on a different screen from the one he reads the book on. The entry passes the
     * ayah it already holds and the page comes from the book itself.
     */
    fun openAt(surahNumber: Int, ayahNumber: Int) {
        if (surahNumber <= 0) return
        viewModelScope.launch {
            val page = quran.pageOfAyah(surahNumber, ayahNumber) ?: return@launch
            startPageApplied = true
            _state.update { it.copy(startPage = page) }
            _jumpTo.value = page
        }
    }

    /** Clears the requested page once the pager has moved to it. */
    fun consumeJump() {
        _jumpTo.value = null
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

    /**
     * Plays the recitation from the first ayah of the page, and on through the pages.
     *
     * The recitation is downloaded rather than bundled, so the page's surah is fetched the
     * first time it is asked for, with its progress on screen, and played as soon as it is
     * complete. It used to stop with a line pointing at another screen, which left the play
     * button inert on a fresh install.
     */
    fun playPage(page: MushafPage) {
        if (_downloadingSurah.value != null) return
        viewModelScope.launch {
            val ayah = firstAyahOf(page) ?: return@launch
            val reader = settings.settings.first()
            val reciter = audio.reciter(reader.reciterId) ?: audio.defaultReciter()
            val name = quran.getSurah(ayah.surahNumber)?.nameArabic ?: "سورة ${ayah.surahNumber}"
            var files = audio.localFiles(reciter, ayah.surahNumber)
            if (files.isEmpty()) {
                _downloadingSurah.value = ayah.surahNumber
                _message.value = "جاري تنزيل تلاوة $name"
                // downloadSurah starts the fetch in the repository's own scope and returns at
                // once, so its completion has to be read from the download's own state rather
                // than from the call. Reading it from the call is what made the button report
                // a failed download a moment after it started one.
                audio.downloadSurah(reciter, ayah.surahNumber)
                withTimeoutOrNull(300_000L) {
                    audio.observeDownload(reciter.id, ayah.surahNumber)
                        .filterNotNull()
                        .onEach { download ->
                            if (download.state == DownloadState.DOWNLOADING) {
                                val percent = (download.progress * 100f).toInt()
                                _message.value = "جاري تنزيل تلاوة $name $percent٪"
                            }
                        }
                        .first { it.state == DownloadState.DOWNLOADED || it.state == DownloadState.FAILED }
                }
                _downloadingSurah.value = null
                files = audio.localFiles(reciter, ayah.surahNumber)
                if (files.isEmpty()) {
                    _message.value = "تعذّر تنزيل تلاوة $name. تحقّق من الاتصال وأعد المحاولة."
                    return@launch
                }
            }
            _message.value = null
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
