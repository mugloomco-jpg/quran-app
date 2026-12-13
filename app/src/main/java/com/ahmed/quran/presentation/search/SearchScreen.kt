package com.ahmed.quran.presentation.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.domain.model.SearchResult
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.presentation.components.EmptyState
import com.ahmed.quran.presentation.components.NumberBadge
import com.ahmed.quran.presentation.theme.QuranFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit
) {
    val locator = LocalServiceLocator.current
    val viewModel: SearchViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SearchViewModel(locator.quranRepository) }
        }
    )
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val surahMatches by viewModel.surahMatches.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text("بحث في القرآن") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                label = { Text("اكتب كلمة أو اسم سورة") },
                singleLine = true
            )
            if (searching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            when {
                query.trim().length < 2 -> EmptyState("اكتب حرفين على الأقل للبحث")
                surahMatches.isEmpty() && results.isEmpty() && !searching ->
                    EmptyState("لا توجد نتائج")
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (surahMatches.isNotEmpty()) {
                        item(key = "surah_header") {
                            Text(
                                "السور",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(items = surahMatches, key = { "s${it.number}" }) { surah ->
                            SurahMatchRow(surah) { onOpenAyah(surah.number, 1) }
                        }
                    }
                    if (results.isNotEmpty()) {
                        item(key = "ayah_header") {
                            Text(
                                "الآيات",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(items = results, key = { "a${it.ayah.id}" }) { result ->
                            AyahMatchRow(result) {
                                onOpenAyah(result.ayah.surahNumber, result.ayah.numberInSurah)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahMatchRow(surah: Surah, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NumberBadge(ArabicText.toArabicDigits(surah.number))
        Column(Modifier.weight(1f)) {
            Text(surah.nameArabic, style = MaterialTheme.typography.titleMedium)
            Text(
                "${surah.englishTranslation} · ${ArabicText.toArabicDigits(surah.ayahCount)} آية",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

@Composable
private fun AyahMatchRow(result: SearchResult, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            "${result.surahName} · آية ${ArabicText.toArabicDigits(result.ayah.numberInSurah)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = result.ayah.text,
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = QuranFontFamily,
            textAlign = TextAlign.Right,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}
