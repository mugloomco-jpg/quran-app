package com.ahmed.quran.presentation.library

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.ahmed.quran.presentation.components.EmptyState
import com.ahmed.quran.presentation.theme.QuranFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    initialTab: Int,
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit
) {
    val locator = LocalServiceLocator.current
    val viewModel: LibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { LibraryViewModel(locator.quranRepository) } }
    )
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text(if (tab == 0) "العلامات المرجعية" else "المفضلة") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("العلامات (${ArabicText.toArabicDigits(bookmarks.size)})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("المفضلة (${ArabicText.toArabicDigits(favourites.size)})") })
            }
            val list = if (tab == 0) bookmarks else favourites
            if (list.isEmpty()) {
                EmptyState(
                    if (tab == 0) "لا توجد علامات بعد. اضغط أيقونة العلامة بجانب أي آية."
                    else "لا توجد آيات في المفضلة بعد. اضغط القلب بجانب أي آية."
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(items = list, key = { it.ayah.id }) { saved ->
                        SavedAyahRow(
                            saved = saved,
                            onOpen = { onOpenAyah(saved.ayah.surahNumber, saved.ayah.numberInSurah) },
                            onRemove = {
                                if (tab == 0) viewModel.removeBookmark(saved.ayah)
                                else viewModel.removeFavourite(saved.ayah)
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedAyahRow(saved: SavedAyah, onOpen: () -> Unit, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${saved.surahName} · آية ${ArabicText.toArabicDigits(saved.ayah.numberInSurah)} · جزء ${ArabicText.toArabicDigits(saved.ayah.juz)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = saved.ayah.text,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = QuranFontFamily,
                textAlign = TextAlign.Right,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = "إزالة")
        }
    }
}
