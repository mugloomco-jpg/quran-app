package com.ahmed.quran.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.repository.QuranRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(repository: QuranRepository) : ViewModel() {

    val surahs: StateFlow<List<Surah>> = repository.observeSurahs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lastRead: StateFlow<LastRead?> = repository.observeLastRead()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
