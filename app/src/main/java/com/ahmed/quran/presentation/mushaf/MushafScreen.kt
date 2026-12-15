package com.ahmed.quran.presentation.mushaf

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.R
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.domain.model.MushafLine
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.domain.model.MushafToken
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.presentation.components.LoadingState
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranFontFamily
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The mushaf as a book: one printed page per screen, paged sideways. The page
 * opens where the reader stopped, and the same position feeds the home card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafScreen(startWithIndex: Boolean = false, onBack: () -> Unit) {
    val locator = LocalServiceLocator.current
    val viewModel: MushafViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MushafViewModel(
                    mushafPages = locator.mushafPages,
                    quran = locator.quranRepository,
                    settings = locator.settingsRepository,
                    audio = locator.audioRepository,
                    player = locator.player
                )
            }
        }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedAyahIds.collectAsStateWithLifecycle()
    val favouriteIds by viewModel.favouriteAyahIds.collectAsStateWithLifecycle()
    var showIndex by remember { mutableStateOf(startWithIndex) }

    if (!state.loaded || state.pages.isEmpty()) {
        Scaffold(
            topBar = { MushafTopBar(pageNumber = null, onBack = onBack, onOpenIndex = { showIndex = true }) }
        ) { padding ->
            LoadingState(modifier = Modifier.padding(padding))
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = (state.startPage - 1).coerceIn(0, state.pages.lastIndex),
        pageCount = { state.pages.size }
    )
    val scope = rememberCoroutineScope()
    val palette = PagePalette.of(state.tone)

    // Immersive reading: a tap hides the chrome, a tap brings it back. The page is
    // never re-laid out by the toggle - the header floats over it instead of
    // taking space from it, so the text cannot jump.
    // Hidden by default so the page gets the full height; a tap brings it back and
    // the next tap hides it again.
    var chromeVisible by remember { mutableStateOf(false) }
    var zooming by remember { mutableStateOf(false) }
    val zoom = state.zoom

    val view = LocalView.current
    LaunchedEffect(chromeVisible) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (chromeVisible) controller.show(WindowInsetsCompat.Type.systemBars())
        else controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collectLatest { index ->
            viewModel.onPageSettled(index + 1)
        }
    }

    Column(Modifier.fillMaxSize().background(palette.ground)) {
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it }
        ) {
            val page = state.pages.getOrNull(pagerState.currentPage)
            val pageAyahId by produceState<Int?>(initialValue = null, page?.number) {
                value = page?.let { viewModel.firstAyahOf(it)?.id }
            }
            MushafTopBar(
                pageNumber = pagerState.currentPage + 1,
                bookmarked = pageAyahId != null && pageAyahId in bookmarkedIds,
                favourite = pageAyahId != null && pageAyahId in favouriteIds,
                onBack = onBack,
                onOpenIndex = { showIndex = true },
                onToggleBookmark = { page?.let { viewModel.toggleBookmarkFor(it) } },
                onToggleFavourite = { page?.let { viewModel.toggleFavouriteFor(it) } },
                onPlay = { page?.let { viewModel.playPage(it) } }
            )
        }
        Box(Modifier.weight(1f)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(chromeVisible) {
                    detectTapGestures {
                        // While the chrome is hidden a tap only brings it back; it
                        // never pages, never opens the index, never touches the text.
                        chromeVisible = !chromeVisible
                    }
                }
                .transformable(
                    state = rememberTransformableState { _, _, zoomChange ->
                        zooming = true
                        viewModel.setZoom((zoom * zoomChange).coerceIn(1f, 3f))
                    }
                )
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                }
        ) { index ->
            val page = state.pages[index]
            // The printed page always names its surah and its juz', not only on the
            // page where the surah opens, so the band is filled for every page.
            val pageSurah = remember(page, state.surahs) {
                val number = page.startingSurahs.firstOrNull()
                    ?: page.lines.asSequence()
                        .flatMap { it.tokens.asSequence() }
                        .filterIsInstance<MushafToken.AyahMarker>()
                        .firstOrNull()?.surahNumber
                state.surahs.firstOrNull { it.number == number }
            }
            val juz by produceState<Int?>(initialValue = null, page.number) {
                value = viewModel.juzOfPage(page.number)
            }
            val names = remember(state.surahs) { state.surahs.associate { it.number to it.nameArabic } }
            MushafPageView(
                page = page,
                palette = palette,
                surah = pageSurah,
                juz = juz,
                surahNames = names
            )
        }

        if (chromeVisible && (zoom > 1.01f || zooming)) {
            ZoomControls(
                zoom = zoom,
                onZoomOut = { viewModel.setZoom((zoom - 0.25f).coerceIn(1f, 3f)) },
                onZoomIn = { viewModel.setZoom((zoom + 0.25f).coerceIn(1f, 3f)) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        val message by viewModel.message.collectAsStateWithLifecycle()
        if (message != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).clickable { viewModel.clearMessage() }
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        if (showIndex) {
            SurahIndexSheet(
                surahs = state.surahs,
                currentPage = pagerState.currentPage + 1,
                onDismiss = { showIndex = false },
                onPick = { surah ->
                    showIndex = false
                    scope.launch {
                        pagerState.scrollToPage((surah.startPage - 1).coerceIn(0, state.pages.lastIndex))
                    }
                }
            )
        }
        }
    }
}

/** Minus and plus, on the page, for when two fingers are on the mushaf. */
@Composable
private fun ZoomControls(
    zoom: Float,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.padding(bottom = 28.dp),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onZoomOut) {
                Icon(Icons.Filled.Remove, contentDescription = "تصغير")
            }
            Text(
                text = "${ArabicText.toArabicDigits((zoom * 100).toInt())}%",
                style = MaterialTheme.typography.labelLarge
            )
            IconButton(onClick = onZoomIn) {
                Icon(Icons.Filled.Add, contentDescription = "تكبير")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MushafTopBar(
    pageNumber: Int?,
    onBack: () -> Unit,
    onOpenIndex: () -> Unit,
    bookmarked: Boolean = false,
    favourite: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    onToggleFavourite: () -> Unit = {},
    onPlay: () -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = if (pageNumber == null) "المصحف" else "صفحة ${ArabicText.toArabicDigits(pageNumber)}",
                fontWeight = FontWeight.SemiBold
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
            }
        },
        actions = {
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = "علامة مرجعية"
                )
            }
            IconButton(onClick = onToggleFavourite) {
                Icon(
                    imageVector = if (favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "المفضلة"
                )
            }
            IconButton(onClick = onPlay) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل التلاوة")
            }
            IconButton(onClick = onOpenIndex) {
                Icon(Icons.Filled.List, contentDescription = "الفهرس")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}

/** The 114 surahs with the page each one starts on. */
@Composable
private fun SurahIndexSheet(
    surahs: List<Surah>,
    currentPage: Int,
    onDismiss: () -> Unit,
    onPick: (Surah) -> Unit
) {
    val listState = rememberLazyListState()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("الفهرس", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "الصفحة الحالية ${ArabicText.toArabicDigits(currentPage)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "إغلاق",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onDismiss() }
                )
            }
            HorizontalDivider()
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(surahs, key = { it.number }) { surah ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(surah) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val ringColor = MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier.size(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f
                                drawCircle(
                                    color = ringColor,
                                    radius = r,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }
                            Text(
                                text = ArabicText.toArabicDigits(surah.number),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(surah.nameArabic, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (surah.isMeccan) "مكية" else "مدنية",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "صفحة ${ArabicText.toArabicDigits(surah.startPage)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

/**
 * One printed page: the gold frame, the surah band, and the lines exactly as the
 * Madani page breaks them, each line stretched to both margins unless it is a
 * short line, which is centred the way a printed page centres it.
 */
@Composable
fun MushafPageView(
    page: MushafPage,
    palette: PagePalette,
    surah: Surah?,
    juz: Int? = null,
    surahNames: Map<Int, String> = emptyMap()
) {
    val measurer = rememberTextMeasurer()
    val context = LocalContext.current
    // A synchronous typeface: the bundled font through FontFamily(Font(resId))
    // resolves asynchronously, and until it does every measurement comes back
    // zero, which lets the page overflow its frame on the first frame.
    val mushafFont = remember(context) {
        androidx.core.content.res.ResourcesCompat.getFont(context, R.font.amiri_quran)
            ?.let { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Typeface(it)) }
            ?: QuranFontFamily
    }
    Canvas(modifier = Modifier.fillMaxSize().background(palette.ground)) {
        val w = size.width
        val h = size.height
        drawFrame(palette, w, h)

        val left = w * 0.085f
        val right = w * 0.915f
        val bandTop = h * 0.045f
        var textTop = h * 0.075f

        val juzLabel = juz?.let { "الجزء ${ArabicText.toArabicDigits(it)}" }
        textTop = drawHeaderBand(
            measurer = measurer,
            palette = palette,
            juzLabel = juzLabel,
            surahName = surah?.nameArabic,
            left = left,
            right = right,
            top = bandTop,
            w = w,
            family = mushafFont
        )

        // Every page carries fifteen rows, blank ones included: the printed page spends
        // two of them on a surah's band and its basmala wherever a surah opens.
        val rows: List<MushafLine?> = page.lines
        val content = page.lines.filter { it.tokens.isNotEmpty() }
        if (content.isEmpty()) return@Canvas

        // The row that opens a surah is the one whose first ayah marker closes ayah 1
        // of a surah that has not opened earlier on this page. The blank rows above it
        // are its band and its basmala.
        val surahStart = HashMap<Int, Int>()
        run {
            val seen = HashSet<Int>()
            page.lines.forEachIndexed { index, line ->
                val first = line.tokens.filterIsInstance<MushafToken.AyahMarker>().firstOrNull()
                if (first != null && first.ayahNumber == 1 && seen.add(first.surahNumber)) {
                    surahStart[index] = first.surahNumber
                }
            }
        }
        fun bandRowOf(startRow: Int): Int? =
            if (startRow - 2 >= 0 && page.lines[startRow - 2].tokens.isEmpty() &&
                page.lines[startRow - 1].tokens.isEmpty()
            ) startRow - 2 else null
        fun basmalaRowOf(startRow: Int): Int? =
            if (startRow - 1 >= 0 && page.lines[startRow - 1].tokens.isEmpty()) startRow - 1 else null
        // The foot of the page is reserved before the rows are placed: the ornament
        // and its clearance are subtracted from the text area, so the last line stops
        // a fixed distance above the page number on every page, not only the dense ones.
        val footerCy = h * 0.940f
        val footerHalfH = pageNumberHalfHeight(measurer, page.number, w)
        val footerTop = footerCy - footerHalfH
        val gap = h * 0.012f
        // The last row's ink - its descenders and the foot of its rosette - hangs about
        // a fifth of a row below the nominal bottom of the text area, so that much is
        // taken off as well and the clearance is measured from the ink, not the grid.
        val provisionalBottom = footerTop - gap
        val provisionalRow = (provisionalBottom - textTop) / rows.size
        val textBottom = provisionalBottom - provisionalRow * 0.22f
        val rowHeight = (textBottom - textTop) / rows.size
        val available = right - left

        // One size for the whole page, chosen so the widest line fits the measure.
        // Nothing is scaled per line afterwards: every line is drawn at this size,
        // first line to last, and each line is then set to the full measure by
        // spreading its own word gaps. A line is never squeezed sideways, which is
        // what made the foot of a page look thin, and never shrunk to fit.
        val probe = min(rowHeight / 1.75f, w * 0.062f)
        val probeStyle = wordStyle(probe, mushafFont)
        val probeSpace = spaceWidth(measurer, probeStyle)
        val widest = content.maxOfOrNull { lineNaturalWidth(measurer, it, probeStyle, probe, probeSpace) } ?: 0f
        var sizePx = if (widest > 0f) probe * (available / widest) else probe
        sizePx = min(sizePx, rowHeight / 1.35f)
        val style = wordStyle(sizePx, mushafFont)
        val space = spaceWidth(measurer, style)

        val bandRows = HashMap<Int, Int>()
        val basmalaRows = HashSet<Int>()
        surahStart.forEach { (startRow, surahNumber) ->
            bandRowOf(startRow)?.let { bandRows[it] = surahNumber }
            // Al-Fatiha's basmala is its first ayah and At-Tawbah has none, so neither
            // gets a basmala row of its own; every other surah does.
            if (surahNumber != 1 && surahNumber != 9) {
                basmalaRowOf(startRow)?.let { basmalaRows.add(it) }
            }
        }

        rows.forEachIndexed { index, line ->
            val baseline = textTop + index * rowHeight + rowHeight * 0.78f
            val bandSurah = bandRows[index]
            if (bandSurah != null) {
                drawSurahBand(
                    measurer = measurer,
                    palette = palette,
                    family = mushafFont,
                    name = surahNames[bandSurah],
                    left = left,
                    right = right,
                    baseline = baseline,
                    rowHeight = rowHeight,
                    w = w
                )
            } else if (basmalaRows.contains(index)) {
                drawBasmala(measurer, palette, mushafFont, left, right, baseline, sizePx)
            } else if (line != null && line.tokens.isNotEmpty()) {
                drawLine(
                    measurer = measurer,
                    line = line,
                    style = style,
                    palette = palette,
                    left = left,
                    right = right,
                    baseline = baseline,
                    sizePx = sizePx,
                    family = mushafFont,
                    space = space
                )
            }
        }

        drawPageNumber(measurer, palette, page.number, w / 2f, footerCy, w)
    }
}

private fun wordStyle(sizePx: Float, family: androidx.compose.ui.text.font.FontFamily) = TextStyle(
    fontFamily = family,
    fontSize = sizePx.sp,
    color = Color.Unspecified
)

private fun spaceWidth(measurer: TextMeasurer, style: TextStyle): Float =
    measurer.measure(AnnotatedString(" "), style).size.width.toFloat()

/** One word of a line, with the ayah number that follows it, if one does. */
private class LineWord(val text: String, val markerAfter: Int?)

/** A line as its words, each carrying the rosette number that comes after it. */
private fun lineWords(line: MushafLine): List<LineWord> {
    val out = ArrayList<LineWord>(line.tokens.size)
    for (token in line.tokens) {
        when (token) {
            is MushafToken.Word -> out.add(LineWord(token.text, null))
            is MushafToken.AyahMarker ->
                if (out.isNotEmpty() && out.last().markerAfter == null) {
                    out[out.size - 1] = LineWord(out.last().text, token.ayahNumber)
                } else {
                    out.add(LineWord("", token.ayahNumber))
                }
        }
    }
    return out
}

/** Sized from the page's own type, so every rosette on the page is the same size. */
private fun rosetteRadius(sizePx: Float): Float = (sizePx * 1.2f * 0.26f).coerceAtLeast(9f)

/** The width a line needs at a given size: its words, its rosettes and its gaps. */
private fun lineNaturalWidth(
    measurer: TextMeasurer,
    line: MushafLine,
    style: TextStyle,
    sizePx: Float,
    space: Float
): Float {
    val words = lineWords(line)
    if (words.isEmpty()) return 0f
    val slot = rosetteRadius(sizePx) * 2f
    var total = 0f
    words.forEach { w ->
        if (w.text.isNotEmpty()) {
            total += measurer.measure(AnnotatedString(w.text), style).size.width.toFloat()
        }
        if (w.markerAfter != null) total += slot
    }
    return total + space * (words.size - 1)
}

/**
 * One printed line, set to the full measure. The words keep the size they were given
 * and the leftover width is shared evenly between the gaps, so the line reaches both
 * margins without any of its letters being stretched or squeezed. The ayah rosette
 * sits in its own slot after the word it belongs to.
 */
private fun DrawScope.drawLine(
    measurer: TextMeasurer,
    line: MushafLine,
    style: TextStyle,
    palette: PagePalette,
    left: Float,
    right: Float,
    baseline: Float,
    sizePx: Float,
    family: androidx.compose.ui.text.font.FontFamily,
    space: Float
) {
    val words = lineWords(line)
    if (words.isEmpty()) return
    val available = right - left
    if (available <= 0f) return

    val radius = rosetteRadius(sizePx)
    val slot = radius * 2f
    val layouts = words.map {
        if (it.text.isEmpty()) null else measurer.measure(AnnotatedString(it.text), style.copy(color = palette.ink))
    }
    val widths = layouts.map { it?.size?.width?.toFloat() ?: 0f }
    val slots = words.count { it.markerAfter != null }
    val natural = widths.sum() + slot * slots + space * (words.size - 1)
    val leftover = available - natural
    // A line that is nearly the measure is set to it; a line of few words - the end of
    // a surah - is centred at its own width instead, so no line is pulled apart.
    val justify = words.size > 1 && leftover <= available * 0.18f
    val gap = if (justify) space + leftover / (words.size - 1) else space

    var x = if (!justify) left + (available - natural) / 2f else left
    words.forEachIndexed { i, word ->
        val layout = layouts[i]
        if (layout != null) {
            drawText(textLayoutResult = layout, topLeft = Offset(x, baseline - layout.firstBaseline))
            x += widths[i]
        }
        val number = word.markerAfter
        if (number != null) {
            val cx = x + slot / 2f
            val typeHeight = layout?.size?.height?.toFloat() ?: (sizePx * 1.2f)
            val cy = baseline - typeHeight * 0.16f
            drawRosette(Offset(cx, cy), radius, palette)
            val em = radius * 0.95f
            val label = measurer.measure(
                AnnotatedString(ArabicText.toArabicDigits(number)),
                TextStyle(fontFamily = family, fontSize = em.toSp(), color = palette.ink)
            )
            drawText(
                textLayoutResult = label,
                topLeft = Offset(
                    cx - label.size.width / 2f,
                    cy + em * 0.225f - label.getLineBaseline(0)
                )
            )
            x += slot
        }
        if (i < words.size - 1) x += gap
    }
}

/** The band that names a surah where it opens part-way down a page. */
private fun DrawScope.drawSurahBand(
    measurer: TextMeasurer,
    palette: PagePalette,
    family: androidx.compose.ui.text.font.FontFamily,
    name: String?,
    left: Float,
    right: Float,
    baseline: Float,
    rowHeight: Float,
    w: Float
) {
    if (name.isNullOrBlank()) return
    val width = right - left
    val height = rowHeight * 0.62f
    val top = baseline - height * 0.78f
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.002f))
    val pad = width * 0.02f
    val cart = Rect(left + pad, top + height * 0.14f, right - pad, top + height * 0.86f)
    drawCartouche(cart, palette, w)
    // Set exactly as the page's own header band sets a name, so the two match.
    drawCartoucheText(measurer, name, cart, palette, height, family)
}

/** A small eight-petal rosette: the ayah mark of the printed page. */
private fun DrawScope.drawRosette(center: Offset, radius: Float, palette: PagePalette) {
    if (radius <= 0f) return
    val petals = 8
    val path = Path()
    for (i in 0 until petals * 2) {
        val angle = Math.PI * i / petals
        val r = if (i % 2 == 0) radius else radius * 0.74f
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, palette.marker)
    drawPath(path, palette.ink, style = Stroke(radius * 0.12f))
    drawCircle(palette.ground, radius * 0.56f, center)
}

/** The basmala that opens a surah, printed once above its first ayah. */
private fun DrawScope.drawBasmala(
    measurer: TextMeasurer,
    palette: PagePalette,
    family: androidx.compose.ui.text.font.FontFamily,
    left: Float,
    right: Float,
    baseline: Float,
    sizePx: Float
) {
    val layout = measurer.measure(
        AnnotatedString("\u0628\u0650\u0633\u0645\u0650 \u0671\u0644\u0644\u064E\u0651\u0647\u0650 \u0671\u0644\u0631\u064E\u0651\u062D\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u064E\u0651\u062D\u0650\u064A\u0645\u0650"),
        TextStyle(fontFamily = family, fontSize = (sizePx * 0.92f).sp, color = palette.marker)
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            (left + right) / 2f - layout.size.width / 2f,
            baseline - layout.firstBaseline
        )
    )
}

/**
 * The page frame of the printed mushaf: an interlaced band between double rules,
 * a rosette in each corner, and a chain of small medallions running along it.
 */
private fun DrawScope.drawFrame(palette: PagePalette, w: Float, h: Float) {
    val inset = w * 0.018f
    val band = w * 0.028f
    val outerRule = w * 0.0035f
    val inner = inset + w * 0.005f

    // The band field, drawn as four strips so the corners stay square.
    drawRect(palette.band.copy(alpha = 0.55f), Offset(inner, inner), Size(w - inner * 2, band))
    drawRect(palette.band.copy(alpha = 0.55f), Offset(inner, h - inner - band), Size(w - inner * 2, band))
    drawRect(palette.band.copy(alpha = 0.55f), Offset(inner, inner), Size(band, h - inner * 2))
    drawRect(palette.band.copy(alpha = 0.55f), Offset(w - inner - band, inner), Size(band, h - inner * 2))

    // The chain of medallions along the middle of the band.
    val step = band * 1.25f
    val radius = band * 0.30f
    val midY = inner + band / 2f
    val midX = inner + band / 2f
    var x = inner + band + step / 2f
    while (x < w - inner - band) {
        drawRosette(Offset(x, midY), radius, palette)
        drawRosette(Offset(x, h - midY), radius, palette)
        x += step
    }
    var y = inner + band + step / 2f
    while (y < h - inner - band) {
        drawRosette(Offset(midX, y), radius, palette)
        drawRosette(Offset(w - midX, y), radius, palette)
        y += step
    }

    // Rules: one outside the band, two inside it.
    drawRect(palette.frameOuter, Offset(inset, inset), Size(w - inset * 2, h - inset * 2), style = Stroke(outerRule))
    val in0 = inner + band
    drawRect(palette.frameOuter, Offset(in0, in0), Size(w - in0 * 2, h - in0 * 2), style = Stroke(outerRule))
    val in1 = in0 + w * 0.006f
    drawRect(palette.frameInner, Offset(in1, in1), Size(w - in1 * 2, h - in1 * 2), style = Stroke(outerRule * 0.5f))

    // Corner medallions, on the band's own centre line.
    val corners = listOf(
        Offset(midX, midY),
        Offset(w - midX, midY),
        Offset(midX, h - midY),
        Offset(w - midX, h - midY)
    )
    corners.forEach { drawRosette(it, band * 0.95f, palette) }
}

/**
 * The header band of the printed page: the juz' in its cartouche on the right,
 * the surah name in its cartouche on the left, and an ornament between them.
 */
private fun DrawScope.drawHeaderBand(
    measurer: TextMeasurer,
    palette: PagePalette,
    juzLabel: String?,
    surahName: String?,
    left: Float,
    right: Float,
    top: Float,
    w: Float,
    family: androidx.compose.ui.text.font.FontFamily
): Float {
    val height = w * 0.088f
    val width = right - left
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.002f))

    val pad = width * 0.012f
    val cartWidth = width * 0.46f
    val cartTop = top + height * 0.16f
    val cartHeight = height * 0.68f
    val rightCart = Rect(right - pad - cartWidth, cartTop, right - pad, cartTop + cartHeight)
    val leftCart = Rect(left + pad, cartTop, left + pad + cartWidth, cartTop + cartHeight)

    drawCartouche(rightCart, palette, w)
    drawCartouche(leftCart, palette, w)
    juzLabel?.let { drawCartoucheText(measurer, it, rightCart, palette, height, family) }
    surahName?.let { drawCartoucheText(measurer, it, leftCart, palette, height, family) }

    drawRosette(Offset((left + right) / 2f, top + height / 2f), height * 0.24f, palette)
    return top + height + w * 0.030f
}

/** A cartouche: a rounded plate with a pointed end at each side. */
private fun DrawScope.drawCartouche(rect: Rect, palette: PagePalette, w: Float) {
    val radius = rect.height * 0.5f
    drawRoundRect(
        color = palette.ground,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
    )
    drawRoundRect(
        color = palette.bandEdge,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
        style = Stroke(w * 0.0022f)
    )
    val tip = rect.height * 0.30f
    listOf(
        Offset(rect.left, rect.center.y) to -1f,
        Offset(rect.right, rect.center.y) to 1f
    ).forEach { (point, direction) ->
        val path = Path().apply {
            moveTo(point.x, point.y)
            lineTo(point.x + direction * tip, rect.top + rect.height * 0.18f)
            lineTo(point.x + direction * tip, rect.bottom - rect.height * 0.18f)
            close()
        }
        drawPath(path, palette.bandEdge)
    }
}

private fun DrawScope.drawCartoucheText(
    measurer: TextMeasurer,
    text: String,
    rect: Rect,
    palette: PagePalette,
    bandHeight: Float,
    family: androidx.compose.ui.text.font.FontFamily
) {
    if (text.isBlank()) return
    // Sized by construction, not by measurement: the cartouche's own height with a wide
    // margin, then shrunk by the name's length so the longest name in the book still
    // clears both edges. Nothing is clipped, so a name can never be cut mid letter.
    val glyphs = text.count { !it.isWhitespace() }.coerceAtLeast(1)
    val allowed = rect.width * 0.86f
    var size = rect.height * 0.40f
    val generous = size * 0.62f * glyphs
    if (generous > allowed) size *= allowed / generous
    val layout = measurer.measure(
        AnnotatedString(text),
        TextStyle(fontFamily = family, fontSize = size.sp, color = palette.bandInk)
    )
    // The drawn width is the larger of what the layout reports and the generous
    // estimate, so the name is centred on its real ink and cannot drift to one edge.
    val width = max(layout.size.width.toFloat(), size * 0.62f * glyphs)
    val baseline = rect.top + rect.height * 0.72f
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            rect.center.x - width / 2f,
            baseline - layout.firstBaseline
        )
    )
}

/** The band that names a surah where it opens part-way down a page. */
private fun DrawScope.drawSurahBand(
    measurer: TextMeasurer,
    palette: PagePalette,
    family: androidx.compose.ui.text.font.FontFamily,
    name: String?,
    left: Float,
    right: Float,
    baseline: Float,
    rowHeight: Float,
    w: Float
) {
    if (name.isNullOrBlank()) return
    val width = right - left
    val height = rowHeight * 0.62f
    val top = baseline - height * 0.78f
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.002f))
    val pad = width * 0.02f
    val cart = Rect(left + pad, top + height * 0.14f, right - pad, top + height * 0.86f)
    drawCartouche(cart, palette, w)
    // Set exactly as the page's own header band sets a name, so the two match.
    drawCartoucheText(measurer, name, cart, palette, height, family)
}

/** A small eight-petal rosette: the ayah mark of the printed page. */
private fun DrawScope.drawRosette(center: Offset, radius: Float, palette: PagePalette) {
    if (radius <= 0f) return
    val petals = 8
    val path = Path()
    for (i in 0 until petals * 2) {
        val angle = Math.PI * i / petals
        val r = if (i % 2 == 0) radius else radius * 0.74f
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, palette.marker)
    drawPath(path, palette.ink, style = Stroke(radius * 0.12f))
    drawCircle(palette.ground, radius * 0.56f, center)
}

/** The basmala that opens a surah, printed once above its first ayah. */
private fun DrawScope.drawBasmala(
    measurer: TextMeasurer,
    palette: PagePalette,
    family: androidx.compose.ui.text.font.FontFamily,
    left: Float,
    right: Float,
    baseline: Float,
    sizePx: Float
) {
    val layout = measurer.measure(
        AnnotatedString("\u0628\u0650\u0633\u0645\u0650 \u0671\u0644\u0644\u064E\u0651\u0647\u0650 \u0671\u0644\u0631\u064E\u0651\u062D\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u064E\u0651\u062D\u0650\u064A\u0645\u0650"),
        TextStyle(fontFamily = family, fontSize = (sizePx * 0.92f).sp, color = palette.marker)
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            (left + right) / 2f - layout.size.width / 2f,
            baseline - layout.firstBaseline
        )
    )
}

/**
 * The page frame of the printed mushaf: an interlaced band between double rules,
 * a rosette in each corner, and a chain of small medallions running along it.
 */
private fun DrawScope.drawFrame(palette: PagePalette, w: Float, h: Float) {
    val inset = w * 0.018f
    val band = w * 0.028f
    val outerRule = w * 0.0035f
    val inner = inset + w * 0.005f

    // The band field, drawn as four strips so the corners stay square.
    drawRect(palette.band.copy(alpha = 0.55f), Offset(inner, inner), Size(w - inner * 2, band))
    drawRect(palette.band.copy(alpha = 0.55f), Offset(inner, h - inner - band), Size(w - inner * 2, band))
    drawRect(palette.band.copy(alpha = 0.55f), Offset(inner, inner), Size(band, h - inner * 2))
    drawRect(palette.band.copy(alpha = 0.55f), Offset(w - inner - band, inner), Size(band, h - inner * 2))

    // The chain of medallions along the middle of the band.
    val step = band * 1.25f
    val radius = band * 0.30f
    val midY = inner + band / 2f
    val midX = inner + band / 2f
    var x = inner + band + step / 2f
    while (x < w - inner - band) {
        drawRosette(Offset(x, midY), radius, palette)
        drawRosette(Offset(x, h - midY), radius, palette)
        x += step
    }
    var y = inner + band + step / 2f
    while (y < h - inner - band) {
        drawRosette(Offset(midX, y), radius, palette)
        drawRosette(Offset(w - midX, y), radius, palette)
        y += step
    }

    // Rules: one outside the band, two inside it.
    drawRect(palette.frameOuter, Offset(inset, inset), Size(w - inset * 2, h - inset * 2), style = Stroke(outerRule))
    val in0 = inner + band
    drawRect(palette.frameOuter, Offset(in0, in0), Size(w - in0 * 2, h - in0 * 2), style = Stroke(outerRule))
    val in1 = in0 + w * 0.006f
    drawRect(palette.frameInner, Offset(in1, in1), Size(w - in1 * 2, h - in1 * 2), style = Stroke(outerRule * 0.5f))

    // Corner medallions, on the band's own centre line.
    val corners = listOf(
        Offset(midX, midY),
        Offset(w - midX, midY),
        Offset(midX, h - midY),
        Offset(w - midX, h - midY)
    )
    corners.forEach { drawRosette(it, band * 0.95f, palette) }
}

/**
 * The header band of the printed page: the juz' in its cartouche on the right,
 * the surah name in its cartouche on the left, and an ornament between them.
 */
private fun DrawScope.drawHeaderBand(
    measurer: TextMeasurer,
    palette: PagePalette,
    juzLabel: String?,
    surahName: String?,
    left: Float,
    right: Float,
    top: Float,
    w: Float,
    family: androidx.compose.ui.text.font.FontFamily
): Float {
    val height = w * 0.088f
    val width = right - left
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.002f))

    val pad = width * 0.012f
    val cartWidth = width * 0.46f
    val cartTop = top + height * 0.16f
    val cartHeight = height * 0.68f
    val rightCart = Rect(right - pad - cartWidth, cartTop, right - pad, cartTop + cartHeight)
    val leftCart = Rect(left + pad, cartTop, left + pad + cartWidth, cartTop + cartHeight)

    drawCartouche(rightCart, palette, w)
    drawCartouche(leftCart, palette, w)
    juzLabel?.let { drawCartoucheText(measurer, it, rightCart, palette, height, family) }
    surahName?.let { drawCartoucheText(measurer, it, leftCart, palette, height, family) }

    drawRosette(Offset((left + right) / 2f, top + height / 2f), height * 0.24f, palette)
    return top + height + w * 0.030f
}

/** A cartouche: a rounded plate with a pointed end at each side. */
private fun DrawScope.drawCartouche(rect: Rect, palette: PagePalette, w: Float) {
    val radius = rect.height * 0.5f
    drawRoundRect(
        color = palette.ground,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
    )
    drawRoundRect(
        color = palette.bandEdge,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
        style = Stroke(w * 0.0022f)
    )
    val tip = rect.height * 0.30f
    listOf(
        Offset(rect.left, rect.center.y) to -1f,
        Offset(rect.right, rect.center.y) to 1f
    ).forEach { (point, direction) ->
        val path = Path().apply {
            moveTo(point.x, point.y)
            lineTo(point.x + direction * tip, rect.top + rect.height * 0.18f)
            lineTo(point.x + direction * tip, rect.bottom - rect.height * 0.18f)
            close()
        }
        drawPath(path, palette.bandEdge)
    }
}

private fun DrawScope.drawCartoucheText(
    measurer: TextMeasurer,
    text: String,
    rect: Rect,
    palette: PagePalette,
    bandHeight: Float,
    family: androidx.compose.ui.text.font.FontFamily
) {
    // Sized from the cartouche it sits in, not from the band: a name set to the band's
    // height overflows the cartouche and is cut by it.
    var size = bandHeight * 0.26f
    var layout = measurer.measure(
        AnnotatedString(text),
        TextStyle(fontFamily = family, fontSize = size.sp, color = palette.bandInk)
    )
    // A long name is set to its cartouche rather than clipped by it.
    val room = rect.width * 0.78f
    if (layout.size.width > room && layout.size.width > 0) {
        size *= room / layout.size.width.toFloat()
        layout = measurer.measure(
            AnnotatedString(text),
            TextStyle(fontFamily = family, fontSize = size.sp, color = palette.bandInk)
        )
    }
    // Placed by its baseline: the font's line box is far taller than the ink of a
    // short name, so centring the box drops the name out of its cartouche.
    val baseline = rect.top + rect.height * 0.80f
    clipRect(left = rect.left, top = rect.top, right = rect.right, bottom = rect.bottom) {
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                rect.center.x - layout.size.width / 2f,
                baseline - layout.firstBaseline
            )
        )
    }
}

/** Half the height of the page-number ornament, measured the way it is drawn. */
private fun pageNumberHalfHeight(measurer: TextMeasurer, page: Int, w: Float): Float {
    val label = measurer.measure(
        AnnotatedString(ArabicText.toArabicDigits(page)),
        TextStyle(fontFamily = QuranFontFamily, fontSize = (w * 0.030f).sp, color = androidx.compose.ui.graphics.Color.Black)
    )
    return label.size.height * 0.30f + w * 0.004f
}

/** The page number inside its ornament, at the foot of the frame. */
private fun DrawScope.drawPageNumber(
    measurer: TextMeasurer,
    palette: PagePalette,
    page: Int,
    cx: Float,
    cy: Float,
    w: Float
) {
    val digits = ArabicText.toArabicDigits(page)
    val em = w * 0.030f
    val label = measurer.measure(
        AnnotatedString(digits),
        TextStyle(fontFamily = QuranFontFamily, fontSize = em.sp, color = palette.ink)
    )
    // The lozenge is built from the digits themselves, so one, two and three digit
    // numbers all sit inside it with the same margin instead of hanging below it.
    // Fitted to the margin under the last line: at 0.40 of the line box the ornament
    // hung past the frame's bottom rule on a full fifteen-line page.
    val halfH = label.size.height * 0.30f + w * 0.004f
    val halfW = kotlin.math.max(label.size.width * 0.55f + w * 0.012f, halfH * 1.30f)
    val path = Path().apply {
        moveTo(cx, cy - halfH)
        lineTo(cx + halfW, cy)
        lineTo(cx, cy + halfH)
        lineTo(cx - halfW, cy)
        close()
    }
    drawPath(path, palette.band)
    drawPath(path, palette.bandEdge, style = Stroke(w * 0.0018f))
    // Centre the glyphs, not the font's tall line box: Amiri's digits ride low.
    drawText(
        textLayoutResult = label,
        topLeft = Offset(
            cx - label.size.width / 2f,
            cy + label.size.height * 0.0918f - label.getLineBaseline(0)
        )
    )
}
