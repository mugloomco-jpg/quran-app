package com.ahmed.quran.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.repository.QuranRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SavedAyah(
    val ayah: Ayah,
    val surahName: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val repository: QuranRepository) : ViewModel() {

    private val names = HashMap<Int, String>()

    val bookmarks: StateFlow<List<SavedAyah>> = repository.observeBookmarks()
        .mapLatest { list -> resolve(list.map { it.ayahId }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favourites: StateFlow<List<SavedAyah>> = repository.observeFavourites()
        .mapLatest { list -> resolve(list.map { it.ayahId }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private suspend fun resolve(ids: List<Int>): List<SavedAyah> {
        val ayahs = repository.ayahsByIds(ids)
        return ayahs.map { ayah ->
            val name = names.getOrPut(ayah.surahNumber) {
                repository.getSurah(ayah.surahNumber)?.nameArabic ?: "سورة ${ayah.surahNumber}"
            }
            SavedAyah(ayah, name)
        }
    }

    fun removeBookmark(ayah: Ayah) {
        viewModelScope.launch { repository.toggleBookmark(ayah) }
    }

    fun removeFavourite(ayah: Ayah) {
        viewModelScope.launch { repository.toggleFavourite(ayah) }
    }
}
