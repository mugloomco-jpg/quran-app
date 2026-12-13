package com.ahmed.quran.presentation.audio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.domain.model.DownloadState
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.model.SurahDownload
import com.ahmed.quran.presentation.components.LoadingState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioScreen(
    onBack: () -> Unit,
    onOpenSurah: (Int) -> Unit
) {
    val locator = LocalServiceLocator.current
    val viewModel: AudioViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AudioViewModel(
                    audioRepository = locator.audioRepository,
                    quranRepository = locator.quranRepository,
                    settingsRepository = locator.settingsRepository,
                    player = locator.player
                )
            }
        }
    )
    val reciter by viewModel.selectedReciter.collectAsStateWithLifecycle()
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
                title = { Text("التلاوات بدون إنترنت") },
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
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = viewModel.reciters, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == reciter.id,
                        onClick = { viewModel.selectReciter(item.id) },
                        label = { Text(item.nameArabic) }
                    )
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = playback.surahName.ifBlank { "لم يبدأ التشغيل" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (playback.ayahNumber != null) "آية ${ArabicText.toArabicDigits(playback.ayahNumber!!)}" else "سورة كاملة",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    IconButton(onClick = { viewModel.repeatAyah(!playback.repeatAyah) }) {
                        Icon(
                            Icons.Filled.RepeatOne,
                            contentDescription = "تكرار الآية",
                            tint = if (playback.repeatAyah) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    IconButton(onClick = { viewModel.togglePlayPause() }) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "تشغيل/إيقاف",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "المساحة المستخدمة: ${"%.1f".format(storageBytes / (1024.0 * 1024.0))} ميجابايت",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (reciter.bundledSurahs.isNotEmpty()) "الفاتحة وقصار السور مدمجة" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (surahs.isEmpty()) {
                LoadingState()
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = surahs, key = { it.number }) { surah ->
                        val download = downloads[surah.number]
                        SurahAudioRow(
                            surah = surah,
                            reciter = reciter,
                            download = download,
                            onPlay = { viewModel.play(surah) },
                            onDownload = { viewModel.download(surah.number) },
                            onCancel = { viewModel.cancel(surah.number) },
                            onDelete = { viewModel.delete(surah.number) },
                            onOpen = { onOpenSurah(surah.number) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahAudioRow(
    surah: Surah,
    reciter: Reciter,
    download: SurahDownload?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit
) {
    val state = download?.state ?: DownloadState.NOT_DOWNLOADED
    val bundled = reciter.bundledSurahs.contains(surah.number)
    val supported = reciter.supports(surah.number)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(surah.nameArabic, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = buildString {
                        append("${ArabicText.toArabicDigits(surah.ayahCount)} آية")
                        if (bundled) append(" · مدمج في التطبيق")
                        if (!supported) append(" · غير متوفر لهذا القارئ")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when (state) {
                DownloadState.DOWNLOADING -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Filled.Close, contentDescription = "إلغاء التحميل")
                        }
                    }
                }
                DownloadState.DOWNLOADED -> {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف الملفات")
                    }
                    IconButton(onClick = onPlay) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل")
                    }
                }
                else -> {
                    if (bundled) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "مدمج",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDownload, enabled = supported) {
                        Icon(Icons.Filled.Download, contentDescription = "تحميل")
                    }
                    if (bundled) {
                        IconButton(onClick = onPlay) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل")
                        }
                    }
                }
            }
        }
        if (state == DownloadState.DOWNLOADING && download != null && download.total > 0) {
            LinearProgressIndicator(
                progress = { download.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
            Text(
                text = "${ArabicText.toArabicDigits(download.completed)} / ${ArabicText.toArabicDigits(download.total)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state == DownloadState.FAILED) {
            Text(
                text = "فشل التحميل، جرّب مرة أخرى",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
