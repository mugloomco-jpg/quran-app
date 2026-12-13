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
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onOpenKhatmDua: () -> Unit = {},
    onOpenIndex: () -> Unit = {}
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
    var selectedAyah by remember { mutableStateOf<com.ahmed.quran.domain.model.Ayah?>(null) }
    val message by viewModel.message.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    // The ayah the header acts on: the one he selected, or the one at the top of
    // what he is reading. Bookmarking lives in the header, never beside the text.
    val firstVisibleIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val headerAyah = selectedAyah ?: ayahs.getOrNull(firstVisibleIndex)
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
                    val target = headerAyah
                    if (target != null) {
                        IconButton(onClick = { viewModel.toggleBookmark(target) }) {
                            Icon(
                                imageVector = if (bookmarks.contains(target.id)) Icons.Filled.Bookmark
                                else Icons.Filled.BookmarkBorder,
                                contentDescription = "حفظ العلامة",
                                tint = if (bookmarks.contains(target.id)) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        IconButton(onClick = { viewModel.toggleFavourite(target) }) {
                            Icon(
                                imageVector = if (favourites.contains(target.id)) Icons.Filled.Favorite
                                else Icons.Filled.FavoriteBorder,
                                contentDescription = "المفضلة",
                                tint = if (favourites.contains(target.id)) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.decreaseFontSize() }) {
                        Icon(Icons.Filled.Remove, contentDescription = "تصغير الخط")
                    }
                    IconButton(onClick = { viewModel.increaseFontSize() }) {
                        Icon(Icons.Filled.Add, contentDescription = "تكبير الخط")
                    }
                    IconButton(onClick = { viewModel.playFrom(1) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل السورة")
                    }
                    IconButton(onClick = onOpenIndex) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = "الفهرس")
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
                    // The basmala stands once, unnumbered, at the head of the surah,
                    // the way a printed mushaf prints it. It is part of ayah 1 only
                    // in Al-Fatiha, where it is numbered and must not be repeated here.
                    if (surahNumber != 1 && surahNumber != 9) {
                        item(key = "basmala") {
                            Text(
                                text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                fontFamily = com.ahmed.quran.presentation.theme.QuranFontFamily,
                                fontSize = 26.sp,
                                textAlign = TextAlign.Center,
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
                                selectedAyah = ayah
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
            selectedAyah?.let { ayah ->
                ModalBottomSheet(
                    onDismissRequest = { selectedAyah = null },
                    sheetState = rememberModalBottomSheetState()
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text(
                            text = "الآية ${ArabicText.toArabicDigits(ayah.numberInSurah)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = ayah.text,
                            maxLines = 2,
                            fontFamily = com.ahmed.quran.presentation.theme.QuranFontFamily,
                            fontSize = 20.sp,
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        SheetAction(
                            label = if (bookmarks.contains(ayah.id)) "إزالة العلامة" else "حفظ العلامة",
                            icon = if (bookmarks.contains(ayah.id)) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder
                        ) {
                            viewModel.toggleBookmark(ayah)
                            selectedAyah = null
                        }
                        SheetAction(
                            label = if (favourites.contains(ayah.id)) "إزالة من المفضلة" else "إضافة إلى المفضلة",
                            icon = if (favourites.contains(ayah.id)) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
                        ) {
                            viewModel.toggleFavourite(ayah)
                            selectedAyah = null
                        }
                        SheetAction(label = "تشغيل التلاوة من هنا", icon = Icons.Filled.PlayArrow) {
                            viewModel.playFrom(ayah.numberInSurah)
                            selectedAyah = null
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
