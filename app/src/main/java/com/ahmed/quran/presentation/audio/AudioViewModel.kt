package com.ahmed.quran.presentation.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.data.audio.QuranPlayer
import com.ahmed.quran.domain.model.DownloadState
import com.ahmed.quran.domain.model.PlaybackSnapshot
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.model.SurahDownload
import com.ahmed.quran.domain.repository.AudioRepository
import com.ahmed.quran.domain.repository.QuranRepository
import com.ahmed.quran.domain.repository.SettingsRepository
import com.ahmed.quran.domain.usecase.DownloadSurahUseCase
import com.ahmed.quran.domain.usecase.GetPlayableFilesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AudioViewModel(
    private val audioRepository: AudioRepository,
    private val quranRepository: QuranRepository,
    private val settingsRepository: SettingsRepository,
    private val player: QuranPlayer
) : ViewModel() {

    val reciters: List<Reciter> = audioRepository.reciters()

    private val downloadSurahUseCase = DownloadSurahUseCase(audioRepository)
    private val playableFilesUseCase = GetPlayableFilesUseCase(audioRepository)

    private val _selectedReciterId = MutableStateFlow(audioRepository.defaultReciter().id)
    val selectedReciterId: StateFlow<String> = _selectedReciterId.asStateFlow()

    val selectedReciter: StateFlow<Reciter> = _selectedReciterId
        .map { id -> reciters.firstOrNull { it.id == id } ?: reciters.first() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), audioRepository.defaultReciter())

    val surahs: StateFlow<List<Surah>> = quranRepository.observeSurahs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloads: StateFlow<Map<Int, SurahDownload>> = _selectedReciterId
        .flatMapLatest { reciterId -> audioRepository.observeDownloads(reciterId) }
        .map { rows -> rows.associateBy { it.surahNumber } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val playback: StateFlow<PlaybackSnapshot> = player.state

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** The downloaded surahs the storage figure was last worked out for. */
    private var storageFor: List<Int> = emptyList()

    init {
        viewModelScope.launch {
            _selectedReciterId.value = settingsRepository.settings.first().reciterId
            refreshStorage()
        }
        // The figure has to follow the files. It used to be read once, when the screen
        // opened, so a surah downloaded a moment later left it saying 0.0 MB while the
        // recitation played. Every change in which surahs are downloaded re-reads the disk.
        viewModelScope.launch {
            downloads.collect { rows ->
                val done = rows.values
                    .filter { it.state == DownloadState.DOWNLOADED }
                    .map { it.surahNumber }
                    .sorted()
                if (done != storageFor) {
                    storageFor = done
                    _storageBytes.value = audioRepository.totalBytesUsed()
                }
            }
        }
    }

    fun selectReciter(reciterId: String) {
        _selectedReciterId.value = reciterId
        viewModelScope.launch { settingsRepository.setReciter(reciterId) }
    }

    fun download(surahNumber: Int) {
        viewModelScope.launch {
            val reciter = selectedReciter.value
            if (!reciter.supports(surahNumber)) {
                _message.value = "هذه السورة غير متوفرة لهذا القارئ"
                return@launch
            }
            downloadSurahUseCase(reciter, surahNumber)
            refreshStorage()
        }
    }

    fun cancel(surahNumber: Int) {
        viewModelScope.launch {
            audioRepository.cancelDownload(selectedReciter.value.id, surahNumber)
            refreshStorage()
        }
    }

    fun delete(surahNumber: Int) {
        viewModelScope.launch {
            audioRepository.deleteSurah(selectedReciter.value, surahNumber)
            refreshStorage()
        }
    }

    fun play(surah: Surah, fromAyah: Int = 1) {
        viewModelScope.launch {
            val reciter = selectedReciter.value
            val files = playableFilesUseCase(reciter, surah.number)
            if (files.isEmpty()) {
                _message.value = "نزّل السورة أولاً لتشغيلها بدون إنترنت"
                return@launch
            }
            val pages = quranRepository.ayahsOfSurah(surah.number).map { it.page }
            player.play(
                reciter = reciter,
                surahNumber = surah.number,
                surahName = surah.nameArabic,
                files = files,
                startAyah = fromAyah,
                pageOfAyah = pages
            )
        }
    }

    fun togglePlayPause() = player.togglePlayPause()

    fun repeatAyah(enabled: Boolean) = player.setRepeatAyah(enabled)

    fun repeatSurah(enabled: Boolean) = player.setRepeatSurah(enabled)

    fun refreshStorage() {
        viewModelScope.launch { _storageBytes.value = audioRepository.totalBytesUsed() }
    }

    fun clearMessage() {
        _message.value = null
    }
}
