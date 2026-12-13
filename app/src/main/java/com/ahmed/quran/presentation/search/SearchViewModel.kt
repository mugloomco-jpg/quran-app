package com.ahmed.quran.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.quran.domain.model.SearchResult
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.repository.QuranRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SearchViewModel(private val repository: QuranRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _results = MutableStateFlow<List<SearchResult>>(emptyList())
    val results: StateFlow<List<SearchResult>> = _results

    private val _surahMatches = MutableStateFlow<List<Surah>>(emptyList())
    val surahMatches: StateFlow<List<Surah>> = _surahMatches

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching

    private var searchJob: Job? = null

    fun onQueryChange(value: String) {
        _query.value = value
        searchJob?.cancel()
        if (value.trim().length < 2) {
            _results.value = emptyList()
            _surahMatches.value = emptyList()
            _searching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(200)
            _searching.value = true
            val ayahResults = repository.search(value)
            val surahs = repository.searchSurahs(value)
            _results.value = ayahResults
            _surahMatches.value = surahs
            _searching.value = false
        }
    }

    fun clear() = onQueryChange("")
}
