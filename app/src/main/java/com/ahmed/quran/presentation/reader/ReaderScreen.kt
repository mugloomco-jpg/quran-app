package com.ahmed.quran.presentation.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.presentation.components.AyahRow
import com.ahmed.quran.presentation.components.LoadingState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    surahNumber: Int,
    startAyah: Int,
    onBack: () -> Unit,
    onOpenKhatmDua: () -> Unit = {}
) {
    val locator = LocalServiceLocator.current
    val viewModel: ReaderViewModel = viewModel(
        key = "reader-$surahNumber",
        factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    quranRepository = locator.quranRepository,
                    audioRepository = locator.audioRepository,
                    settingsRepository = locator.settingsRepository,
                    player = locator.player,
                    surahNumber = surahNumber
                )
            }
        }
    )

    val surah by viewModel.surah.collectAsStateWithLifecycle()
    val ayahs by viewModel.ayahs.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarkedIds.collectAsStateWithLifecycle()
    val favourites by viewModel.favouriteIds.collectAsStateWithLifecycle()
    val fontSize by viewModel.fontSizeSp.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(ayahs.size, startAyah) {
        if (ayahs.isNotEmpty()) {
            val target = (startAyah - 1).coerceIn(0, ayahs.lastIndex)
            listState.scrollToItem(target)
        }
    }

    // Automatic last-read bookmark: whatever ayah is at the top of the screen.
    LaunchedEffect(listState, ayahs) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index -> ayahs.getOrNull(index)?.let(viewModel::saveLastRead) }
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = {
                    Column {
                        Text(surah?.nameArabic ?: "سورة $surahNumber")
                        val first = ayahs.firstOrNull()
                        if (first != null) {
                            Text(
                                "جزء ${ArabicText.toArabicDigits(first.juz)} · صفحة ${ArabicText.toArabicDigits(first.page)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.decreaseFontSize() }) {
                        Icon(Icons.Filled.Remove, contentDescription = "تصغير الخط")
                    }
                    IconButton(onClick = { viewModel.increaseFontSize() }) {
                        Icon(Icons.Filled.Add, contentDescription = "تكبير الخط")
                    }
                    IconButton(onClick = { viewModel.playFrom(1) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل السورة")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        if (ayahs.isEmpty()) {
            LoadingState(Modifier.padding(padding))
        } else {
            Box(Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    if (surahNumber != 1 && surahNumber != 9) {
                        item(key = "basmala") {
                            Text(
                                text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    items(items = ayahs, key = { it.id }) { ayah ->
                        AyahRow(
                            ayah = ayah,
                            fontSizeSp = fontSize,
                            bookmarked = bookmarks.contains(ayah.id),
                            favourite = favourites.contains(ayah.id),
                            onClick = {
                                viewModel.saveLastRead(ayah)
                                viewModel.playFrom(ayah.numberInSurah)
                            },
                            onToggleBookmark = { viewModel.toggleBookmark(ayah) },
                            onToggleFavourite = { viewModel.toggleFavourite(ayah) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    if (surahNumber == 114) {
                        item(key = "khatm_dua") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .clickable(onClick = onOpenKhatmDua),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(
                                        "دعاء ختم القرآن",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        "أتممت المصحف · اضغط للدعاء",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                    item(key = "footer") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val last = ayahs.lastOrNull()
                            if (last != null) {
                                Text(
                                    "نهاية السورة · جزء ${ArabicText.toArabicDigits(last.juz)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
