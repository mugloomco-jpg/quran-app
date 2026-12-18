package com.ahmed.quran.presentation.mushaf

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.RowScope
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
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.toArgb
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The measure, as shares of the page width, taken from the printed page's own text block.
 *
 * Measured off the reference images of the Madani print across fourteen pages (2, 3, 4, 50,
 * 100, 144, 200, 300, 400, 500, 570, 577, 600, 604): the leftmost ink sits at 0.0472 of the
 * width on every ordinary page and the rightmost at 0.9593, the two outliers being one line
 * on page 577 (0.0361) and one on page 50 (0.9648). The display page 2 is centred narrower
 * at 0.080..0.915 by design.
 *
 * It used to be the frame's inner rule plus a margin, 0.057 + 0.008, which put the text 28px
 * per side inside where the print puts it and cost every line 53px of measure. The print's
 * reference pages carry no vertical rules at all, so there was no print rule to copy: the
 * 0.057 was ours.
 */
const val MEASURE_LEFT_SHARE = 0.0472f
const val MEASURE_RIGHT_SHARE = 0.9593f

/**
 * The mushaf as a book: one printed page per screen, paged sideways. The page
 * opens where the reader stopped, and the same position feeds the home card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafScreen(
    startWithIndex: Boolean = false,
    startAtSurah: Int = 0,
    startAtAyah: Int = 1,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit = {}
) {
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

    // An entry point that carries a position opens the book where that ayah is printed.
    LaunchedEffect(startAtSurah, startAtAyah) {
        if (startAtSurah > 0) viewModel.openAt(startAtSurah, startAtAyah)
    }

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

    // The requested page is resolved after the pager exists, so it is scrolled to rather
    // than set as the pager's first page.
    val jumpTo by viewModel.jumpTo.collectAsStateWithLifecycle()
    LaunchedEffect(jumpTo) {
        val page = jumpTo ?: return@LaunchedEffect
        pagerState.scrollToPage((page - 1).coerceIn(0, state.pages.lastIndex))
        viewModel.consumeJump()
    }

    Column(Modifier.fillMaxSize().background(palette.ground)) {
        Box(Modifier.weight(1f)) {
        // One gesture handler for the page: a two-finger pinch zooms, a single finger that
        // never moves toggles the chrome. This used to be a tap detector, a finger counter
        // and a transformable stacked on the same node, and the pinch never got through to
        // the transformable - the pager's own scroll took the two-finger drag first. Here
        // the fingers are counted as they arrive and the pinch is computed from the pointers
        // themselves, and the pager's scroll is off for as long as two are down.
        var twoFingersDown by remember { mutableStateOf(false) }
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !twoFingersDown,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var pinched = false
                        var moved = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } > 1) {
                                pinched = true
                                if (!twoFingersDown) {
                                    twoFingersDown = true
                                    chromeVisible = true
                                    android.util.Log.d("MushafZoom", "second finger down")
                                }
                                val zoomChange = event.calculateZoom()
                                if (zoomChange != 1f) {
                                    zooming = true
                                    val next = (zoom * zoomChange).coerceIn(1f, 3f)
                                    android.util.Log.d("MushafZoom", "zoomChange=$zoomChange zoom=$next")
                                    viewModel.setZoom(next)
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (event.changes.any { it.positionChanged() }) {
                                moved = true
                            }
                        } while (event.changes.any { it.pressed })
                        if (twoFingersDown) twoFingersDown = false
                        if (!pinched && !moved) chromeVisible = !chromeVisible
                    }
                }
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                }
        ) { index ->
            val page = state.pages[index]
            // The printed page always names its surah and its juz', not only on the
            // page where the surah opens, so the band is filled for every page.
            val pageSurah = remember(page, state.surahs) {
                // The surah the page OPENS with, not the one that begins part-way down it:
                // a page can carry the end of Yunus and the head of Hud, and the band at the
                // top names the page, while Hud's own band names Hud where it begins.
                val number = openingSurahOf(page.lines)
                state.surahs.firstOrNull { it.number == number }
            }
            val juz by produceState<Int?>(initialValue = null, page.number) {
                value = viewModel.juzOfPage(page.number)
            }
            val names = remember(state.surahs) { state.surahs.associate { it.number to it.nameArabic } }
            val counts = remember(state.surahs) { state.surahs.associate { it.number to it.ayahCount } }
            MushafPageView(
                page = page,
                palette = palette,
                surah = pageSurah,
                juz = juz,
                surahNames = names,
                ayahCounts = counts,
                furniture = PageFurniture.SurahHead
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

        // The one bar, at the bottom, up only while the chrome is: home, bookmark,
        // favourites, listen, search. There is no top bar in the reader at all.
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            val page = state.pages.getOrNull(pagerState.currentPage)
            val pageAyahId by produceState<Int?>(initialValue = null, page?.number) {
                value = page?.let { viewModel.firstAyahOf(it)?.id }
            }
            MushafBottomBar(
                bookmarked = pageAyahId != null && pageAyahId in bookmarkedIds,
                favourite = pageAyahId != null && pageAyahId in favouriteIds,
                onHome = onBack,
                onBookmark = { page?.let { viewModel.toggleBookmarkFor(it) } },
                onFavourite = { page?.let { viewModel.toggleFavouriteFor(it) } },
                onListen = { page?.let { viewModel.playPage(it) } },
                onSearch = onOpenSearch
            )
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

/**
 * The reader's one bar, at the bottom: home, bookmark, favourites, listen, search. He asked
 * for a single bar - not a top bar and a bottom bar together - hidden while reading, up on a
 * tap on the page, down on a second tap.
 */
@Composable
internal fun MushafBottomBar(
    bookmarked: Boolean,
    favourite: Boolean,
    onHome: () -> Unit,
    onBookmark: () -> Unit,
    onFavourite: () -> Unit,
    onListen: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ReaderBarItem(Icons.Filled.Home, "الرئيسية", onHome)
            ReaderBarItem(
                if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                "الحفظ", onBookmark
            )
            ReaderBarItem(
                if (favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                "المفضلة", onFavourite
            )
            ReaderBarItem(Icons.Filled.Headphones, "استماع", onListen)
            ReaderBarItem(Icons.Filled.Search, "بحث", onSearch)
        }
    }
}

@Composable
private fun RowScope.ReaderBarItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .weight(1f)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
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
/** What one set line measured, reported so the whole mushaf can be checked. */
data class MushafLineMeasure(
    val pageNumber: Int,
    val rowIndex: Int,
    val minGap: Float,
    val leftEdge: Float,
    val rightEdge: Float,
    val measureLeft: Float,
    val measureRight: Float,
    val wordCount: Int,
    val baseline: Float,
    val rowHeight: Float,
    /** How far the worst ayah marker on this line sits from its own row's ink centre. */
    val markerWorstOffset: Float = 0f,
    /** How many ayah markers this line carries. */
    val markerCount: Int = 0,
    /** The line's width at the word-gap floor, which is the narrowest it can be set. */
    val naturalAtFloor: Float = 0f,
    /** The measure the line was set to. */
    val available: Float = 0f,
    /** The width the line's words' ink takes. */
    val wordsInk: Float = 0f,
    /** The line's natural width before any kashida was added, in advances. This is the width
     *  a size ceiling must be measured on: kashida fills the line to the measure, so the
     *  post-kashida sum is about the measure whatever size the page is set at. */
    val naturalBeforeKashidaPx: Float = 0f,
    /** The width the line's ayah markers take. */
    val slotTotal: Float = 0f,
    /** The width the line's word gaps take at the floor. */
    val gapFloorTotal: Float = 0f,
    /** The leftmost word on the line, as placed and as drawn, so a line that lands left of
     *  the measure can be read without guessing: the word itself, where its pen origin was
     *  put, and the left bearing the ink measurement gave it. */
    val leftMostWord: String = "",
    val leftMostPlaced: Float = 0f,
    val leftMostInkLeft: Float = 0f,
    val leftMostOrigin: Float = 0f,
    /** True when the leftmost thing on the line is an ayah marker's slot, not a word's box.
     *  A rosette's ink is narrower than the slot the placement reserves for it, so a line that
     *  ends in a marker reads a few px short of the measure without being set short. */
    val leftMostIsMarkerSlot: Boolean = false,
    /** The width the placement arithmetic says the line occupies, slot included. Compared
     *  against the width the pixels actually show, it separates a line that was PLACED too
     *  wide from one that was drawn wider than it was placed. */
    val placedSpanPx: Float = 0f
)

@Composable
fun MushafPageView(
    page: MushafPage,
    palette: PagePalette,
    surah: Surah?,
    juz: Int? = null,
    surahNames: Map<Int, String> = emptyMap(),
    ayahCounts: Map<Int, Int> = emptyMap(),
    /** False draws the page's furniture only: the frame, the bands, the page number. */
    drawQuranText: Boolean = true,
    /**
     * Which Ottoman page template to dress the page in. The book is dressed in
     * [PageFurniture.SurahHead], the template he chose on 17 Dec; [PageFurniture.AsBuilt] is the
     * page as it stood before the templates, kept so the two can still be compared. A template
     * changes the frame, the header band and the ayah medallion and nothing else - not the
     * measure, not the rows, not the type.
     */
    furniture: PageFurniture = PageFurniture.SurahHead,
    onLineMeasured: ((MushafLineMeasure) -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val context = LocalContext.current
    // A synchronous typeface: the bundled font through FontFamily(Font(resId))
    // resolves asynchronously, and until it does every measurement comes back
    // zero, which lets the page overflow its frame on the first frame.
    val mushafTypeface = remember(context) {
        androidx.core.content.res.ResourcesCompat.getFont(context, R.font.amiri_quran)
    }
    val mushafFont = remember(mushafTypeface) {
        mushafTypeface
            ?.let { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Typeface(it)) }
            ?: QuranFontFamily
    }
    Canvas(modifier = Modifier.fillMaxSize().background(palette.ground)) {
        val w = size.width
        val h = size.height
        if (furniture == PageFurniture.AsBuilt) drawFrame(palette, w, h)
        else drawTemplateFrame(furniture, palette, w, h)

        // The measure is taken from the frame's own inner opening, not from the print's
        // share of the page. The frame draws three rules, at 0.018, 0.051 and 0.057 of the
        // width, and the opening is the INNERMOST one, 0.057: measuring from the middle
        // rule left the text only 2.75px clear of the edge it is meant to clear, which is
        // the ink-outside-the-frame he saw. The measure starts 0.008 of the width inside
        // the opening, so a justified line is correct against both measure and frame.
        val left = w * MEASURE_LEFT_SHARE
        val right = w * MEASURE_RIGHT_SHARE
        // The print's display page sets its surah band 0.306 of the way down the page and
        // centres the whole page under it; a normal page carries its band at the top.
        // The band sits at the top of the frame on every page, the display page included.
        // Page 1 used to carry it at 0.306 of the height, which left a third of the paper
        // empty above it and made the page read as a block pasted into the middle.
        val bandTop = h * 0.045f
        var textTop = h * 0.075f

        val juzLabel = juz?.let { "الجزء ${ArabicText.toArabicDigits(it)}" }
        textTop = if (furniture == PageFurniture.AsBuilt) {
            drawHeaderBand(
                measurer = measurer,
                palette = palette,
                juzLabel = juzLabel,
                surahName = surah?.nameArabic,
                left = left,
                right = right,
                top = bandTop,
                w = w,
                family = mushafFont,
                typeface = mushafTypeface
            )
        } else {
            drawTemplateHeader(
                f = furniture,
                measurer = measurer,
                palette = palette,
                juzLabel = juzLabel,
                surahName = surah?.nameArabic,
                left = left,
                right = right,
                top = bandTop,
                w = w,
                family = mushafFont,
                typeface = mushafTypeface
            )
        }

        // Every page carries fifteen rows, blank ones included: the printed page spends
        // two of them on a surah's band and its basmala wherever a surah opens.
        val rows: List<MushafLine?> = page.lines
        val content = page.lines.filter { it.tokens.isNotEmpty() }
        if (content.isEmpty()) return@Canvas

        // Where each surah on this page opens, and the rows the page reserves above it.
        // See [surahOpenings]: the opening is the first row of the surah's text, not the
        // row where its ayah 1 happens to close.
        val openings = surahOpenings(page.lines)
        // The foot of the page is reserved before the rows are placed: the ornament
        // and its clearance are subtracted from the text area, so the last line stops
        // a fixed distance above the page number on every page, not only the dense ones.
        val footerCy = h * 0.940f
        val footerHalfH = pageNumberHalfHeight(measurer, page.number, w)
        val footerTop = footerCy - footerHalfH
        val gap = h * 0.012f
        val bandRows = HashMap<Int, Int>()
        val basmalaRows = HashSet<Int>()
        val firstContentRow = page.lines.indexOfFirst { it.tokens.isNotEmpty() }
        // Every reserved row is filled, and every opening draws its surah's band - the
        // print does, on the pages that open with a surah as much as on the ones that
        // open one part-way down: page 177 carries the header, then the band سورة الأنفال,
        // then the basmala, then the first line. See [furnitureFor].
        val opensThePage = openings.firstOrNull { it.firstTextRow == firstContentRow }
        // A page that opens with a surah sets its block from the header's foot so that the
        // band lands where a normal page's first line sits. Nothing is left white.
        val startsUnderTheHeader = page.number != 1 && opensThePage != null
        openings.forEach { opening ->
            val furniture = furnitureFor(opening, page.number)
            furniture.bandRow?.let { bandRows[it] = opening.surahNumber }
            furniture.basmalaRow?.let { basmalaRows.add(it) }
        }
        // A page whose text stops well above the foot - the opening page of a short surah,
        // Al-Fatiha above all - is set out over the whole text area instead of leaving the
        // bottom third empty, the way the print opens the book.
        val lastUsedRow = maxOf(
            page.lines.indexOfLast { it.tokens.isNotEmpty() },
            bandRows.keys.maxOrNull() ?: -1,
            basmalaRows.maxOrNull() ?: -1
        ) + 1
        val usedRows = if (lastUsedRow in 1 until rows.size) lastUsedRow else rows.size
        // The last row's ink - its descenders and the foot of its rosette - hangs about
        // a fifth of a row below the nominal bottom of the text area, so that much is
        // taken off as well and the clearance is measured from the ink, not the grid.
        val provisionalBottom = footerTop - gap
        val provisionalRow = (provisionalBottom - textTop) / usedRows
        val textBottom = provisionalBottom - provisionalRow * 0.22f
        // The printed page sets fifteen lines at 0.049 of the page height. The block is
        // centred in the space between the header band and the page number, so the page
        // keeps the print's leading instead of stretching to whatever room is left.
        val area = textBottom - textTop
        val firstContentRowIndex = page.lines.indexOfFirst { it.tokens.isNotEmpty() }
        val lastContentRowIndex = page.lines.indexOfLast { it.tokens.isNotEmpty() }
        // Every page keeps the print's fifteen lines at 0.049 of the height, page 1 included:
        // a display page set smaller than the page after it is the first thing the eye
        // catches. Page 1's block therefore ends where it ends, the way the print's short
        // opening page does, and the paper below it stays empty.
        val rowHeight = minOf(h * 0.049f, area / usedRows)
        // The pitch the ayah medallions are drawn at: the pitch a normal page of this book
        // has, not the display page's. The print's medallion is the same size on every page.
        val markerPitch = minOf(h * 0.049f, area / usedRows)
        var blockTop = if (page.number == 1) {
            // Placed below, once the display size is known: the block starts at the band's
            // foot, and where that is depends on the height of the first line's ink.
            textTop
        } else {
            // Centred in the space between the header band and the page number, which is what
            // the print does: on page 84 its block runs from 0.132 to 0.864 of the height, a
            // 285px margin above and 293px below. Ours started at the band's foot and left
            // every pixel of the leftover at the bottom - 343px of empty paper on page 221 -
            // which reads as a top-heavy page even though nothing crosses a rule. The block is
            // the same height either way; only its start moves, so the pitch and the type are
            // untouched.
            val blockHeight = usedRows * rowHeight
            val room = (footerTop - gap) - textTop
            // Centring the GRID is not centring the INK. A row's tallest ascender starts about
            // 0.35 of a row below the top of its box, and the last row's descenders hang about
            // 0.22 of a row below the bottom of it, so the ink sits low in the grid by about
            // 0.13 of a row - measured on the render: with the grid centred, page 52 had 195px
            // of paper above the first line's ink and 143px below the last. Half that
            // difference is taken off, which makes the two margins equal the way the print's
            // are (285px above, 293px below on its page 84).
            val inkSitsLowInItsGrid = rowHeight * 0.13f
            textTop + ((room - blockHeight) / 2f).coerceAtLeast(0f) - inkSitsLowInItsGrid
        }
        val available = right - left

        // One glyph size for the whole mushaf, not one size per page: the largest size at
        // which the heaviest line of all 604 pages still fits the measure. It is held as a
        // share of the page width, so the same setting holds on any screen. The share is
        // measured by MushafTypographyTest, which fails if it stops being the largest size
        // that fits every page.
        val bodySizePx = w * MUSHAF_SIZE_RATIO
        var sizePx = bodySizePx
        // Page 1 is a display page in the print: its letter body measures 0.84 of its own
        // line pitch against 0.50 on page 120 and 0.40 on page 144, so the Fatiha is set
        // much larger than the body of the book. It takes the largest size its own widest
        // line allows, up to 1.75 times the body size, and never more.
        if (page.number == 1) {
            // The print sets page 1 at 0.84 of its own line pitch, against 0.50 on page 120,
            // and its pitch is the same share of the page as ours, so the display size is
            // taken from the pitch rather than from a multiple of the body size. It is still
            // capped by what the widest line of the page can hold at that size.
            // Set from the room the line has to leave, not from a fixed share of the pitch:
            // at 0.84 our type's ink filled 0.86 of the pitch and the diacritics of one line
            // touched the next, where the print leaves 16 to 28px between its rows.
            // 0.69 still merged rows: this font's ink, diacritics included, runs to 0.92 of
            // the pitch at that size where the print's runs to 0.80, so the share is set
            // from the ink it must leave rather than from the print's nominal share.
            val target = rowHeight * 0.60f
            val probe = wordStyle(target, mushafFont)
            val probeSpace = spaceWidth(measurer, probe)
            val widest = content.maxOf { lineNaturalWidth(measurer, it, probe, rowHeight, probeSpace) }
            sizePx = if (widest > 0f && widest > available) {
                target * (available / widest)
            } else {
                target
            }
            // Width is not the only room the display page has to leave: a line's ink, its
            // diacritics included, runs to about 1.6 em in this face, so at 0.60 of the
            // pitch the ink filled 0.96 of it and the lines merged into one another, which
            // is what made the page read as a staircase instead of seven centred lines.
            // The print leaves 16 to 28px between the rows of its display page. The size is
            // solved from that room by measuring the ink, not taken as a share of the pitch.
            val printGap = rowHeight * 0.13f
            val roomForInk = rowHeight - printGap
            val inkPaintProbe = android.graphics.Paint().apply {
                isAntiAlias = true
                mushafTypeface?.let { typeface = it }
            }
            fun lineInkHeight(px: Float): Float {
                inkPaintProbe.textSize = px
                var tallest = 0f
                content.forEach { line ->
                    lineWords(line).forEach { w ->
                        if (w.text.isNotEmpty()) {
                            val r = inkBounds(inkPaintProbe, w.text)
                            if (r.height().toFloat() > tallest) tallest = r.height().toFloat()
                        }
                    }
                }
                return tallest
            }
            var fitted = sizePx
            var guard = 0
            while (fitted > rowHeight * 0.30f && lineInkHeight(fitted) > roomForInk && guard < 40) {
                fitted *= 0.97f
                guard++
            }
            // Width was capped on the line's ADVANCES, and a centred line is placed by its
            // INK: a word's last letter overhangs the box it is measured in, so the ink of the
            // widest line ran 21px past the frame rule on the first render of the enlarged
            // page. The cap is closed on the ink span now, the same figure the drawing uses.
            fun lineInkSpan(line: MushafLine, px: Float): Float {
                val st = wordStyle(px, mushafFont)
                val sp = spaceWidth(measurer, st)
                val slotHere = rosetteSlot(rowHeight)
                val words = lineWords(line)
                var x = 0f
                var minInk = Float.MAX_VALUE
                var maxInk = -Float.MAX_VALUE
                words.forEachIndexed { i, w ->
                    val layout = measurer.measure(AnnotatedString(w.text), st)
                    val ink = WordInk.measure(layout, px)
                    minInk = minOf(minInk, x + ink.left)
                    maxInk = maxOf(maxInk, x + ink.right)
                    x += layout.size.width.toFloat()
                    if (w.markerAfter != null) {
                        x += slotHere
                        maxInk = maxOf(maxInk, x)
                    }
                    if (i < words.size - 1) x += sp
                }
                return if (maxInk > minInk) maxInk - minInk else 0f
            }
            var inkGuard = 0
            while (inkGuard < 8 && fitted > rowHeight * 0.30f) {
                val widestSpan = content.maxOf { lineInkSpan(it, fitted) }
                if (widestSpan <= available || widestSpan <= 0f) break
                fitted *= (available / widestSpan) * 0.998f
                inkGuard++
            }
            sizePx = fitted
        }
        val style = wordStyle(sizePx, mushafFont)
        val inkPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            // Measure at the size Compose will actually draw, not at the size we asked for:
            // the type size goes through sp, and the round trip is what made every word
            // measure a fraction of a percent narrow and every line draw that much too wide.
            textSize = with(density) { sizePx.toSp().toPx() }
            mushafTypeface?.let { typeface = it }
        }
        val space = spaceWidth(measurer, style)
        // The Fatiha's basmala is its first ayah, so on page 1 it is drawn as a line rather
        // than through the basmala path. The print sets it at the body size and centres it,
        // while the verses under it take the display size.
        val bodyStyle = wordStyle(bodySizePx, mushafFont)
        val bodySpace = spaceWidth(measurer, bodyStyle)
        val bodyInkPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { bodySizePx.toSp().toPx() }
            mushafTypeface?.let { typeface = it }
        }
        if (page.number == 1) {
            // The display page's block starts at the band's foot, not at a share of the page.
            // It is placed from the INK of its first line: the basmala is set at the body
            // size, so how far its ink sits above its baseline is measured rather than
            // assumed, and the row's own box offset is taken off so that ink lands one
            // small gap below the band.
            val firstLine = content.firstOrNull()
            val firstInkTop = if (firstLine == null) -0.7f * bodySizePx else {
                lineWords(firstLine)
                    .filter { it.text.isNotEmpty() }
                    .minOfOrNull { inkBounds(bodyInkPaint, it.text).top.toFloat() }
                    ?: (-0.7f * bodySizePx)
            }
            // One pitch is taken off for the band, which now sits in the page's top row.
            blockTop = textTop + gap - firstInkTop -
                (firstContentRowIndex.coerceAtLeast(0) - 1 + 0.78f) * rowHeight
        }
        if (startsUnderTheHeader) {
            // A page that opens with a surah sets its first reserved row - the surah's band -
            // at the top of the text area, where a normal page's first line sits, so the band
            // falls the same distance under the header on every opening page. The basmala and
            // the text then follow one pitch apart, as the print sets them. Centring a short
            // page's block would drop its band hundreds of pixels down the paper, which is why
            // the block is placed from the header rather than centred.
            // The row of THIS opening's furniture, not the page's lowest one: page 587 opens
            // with al-Infitar in row 0 and carries al-Mutaffifin's band at row 10, and taking
            // the page's lowest band row put the whole block ten rows above the top rule.
            val firstFurnitureRow = listOfNotNull(opensThePage?.bandRow, opensThePage?.basmalaRow)
                .minOrNull() ?: 0
            blockTop = textTop - firstFurnitureRow * rowHeight
        }

        // The clearance the print keeps between a surah's basmala and the first line of its
        // text: measured on page 106 at 1233 wide, the basmala's ink ends 13px above the ink
        // of the line under it. Every opening gets that same clearance, the pages that open
        // with a surah included; it is placed from the ink on both sides rather than from the
        // row's baseline, because on those pages the row below the basmala starts immediately
        // and a baseline placement let the basmala's ink run down into the line's diacritics.
        // 13px is the painted clearance: the ink a text engine reports stops about 3px short
        // of the pixels it antialiases out, so the placement asks for 9 and the page shows 13.
        val openingLineGap = h * (9f / 2673f)

        // The ink of a row, in page coordinates, for the gap audit: where the row's words
        // actually paint, so a gap is the distance between two inks rather than a guess.
        fun rowInk(i: Int): Pair<Float, Float>? {
            val ln = rows.getOrNull(i) ?: return null
            val words = lineWords(ln).filter { it.text.isNotEmpty() }
            if (words.isEmpty()) return null
            val bs = blockTop + i * rowHeight + rowHeight * 0.78f
            val top = words.minOf { inkBounds(bodyInkPaint, it.text).top }.toFloat() + bs
            val bottom = words.maxOf { inkBounds(bodyInkPaint, it.text).bottom }.toFloat() + bs
            return top to bottom
        }
        // The band's own bottom edge, carried from the band's row to the basmala's row so the
        // basmala can be placed against the band rather than against the line below it.
        var bandDrawnBottom = Float.NaN
        rows.forEachIndexed { index, line ->
            val baseline = blockTop + index * rowHeight + rowHeight * 0.78f
            val bandSurah = bandRows[index]
            if (bandSurah != null) {
                if (furniture != PageFurniture.AsBuilt) {
                    drawTemplateSurahBand(
                        f = furniture,
                        measurer = measurer,
                        palette = palette,
                        name = surahNames[bandSurah],
                        left = left,
                        right = right,
                        baseline = baseline,
                        rowHeight = rowHeight,
                        w = w,
                        family = mushafFont,
                        typeface = mushafTypeface
                    )
                } else drawSurahBand(
                    measurer = measurer,
                    palette = palette,
                    family = mushafFont,
                    name = surahNames[bandSurah],
                    left = left,
                    right = right,
                    baseline = baseline,
                    rowHeight = rowHeight,
                    w = w,
                    typeface = mushafTypeface
                )
                // The rect every template band is drawn into: height 0.62 of the row, its top
                // at 0.78 of that height above the baseline.
                val bandH = rowHeight * 0.62f
                val bandTopDrawn = baseline - bandH * 0.78f
                bandDrawnBottom = bandTopDrawn + bandH
                PageAudit.bandRowIndex = index
                PageAudit.bandTop = bandTopDrawn
                PageAudit.bandBottom = bandDrawnBottom
                rowInk(index - 1)?.let { PageAudit.bandGapAbove = PageAudit.bandTop - it.second }
                rowInk(index + 1)?.let { PageAudit.bandGapBelow = it.first - PageAudit.bandBottom }
            } else if (!drawQuranText) {
                // A frame-only reference: the furniture is drawn, the Qur'an text is not.
            } else if (basmalaRows.contains(index)) {
                // The print sets the basmala at the body size even on the display page:
                // it spans about 0.45 of the measure there, against the Fatiha's full measure.
                // Its baseline is placed so its ink ends [openingLineGap] above the ink of the
                // first text line below it, whatever the row's own baseline would have given.
                val nextLine = rows.getOrNull(index + 1)
                val nextInkTop = if (nextLine != null && nextLine.tokens.isNotEmpty()) {
                    val nextBaseline = blockTop + (index + 1) * rowHeight + rowHeight * 0.78f
                    nextBaseline + (lineWords(nextLine)
                        .filter { it.text.isNotEmpty() }
                        .minOfOrNull { inkBounds(bodyInkPaint, it.text).top.toFloat() }
                        ?: (-rowHeight * 0.30f))
                } else null
                // Trial: place the basmala a fixed distance under its band instead of a fixed
                // distance above the line below it, so the band-to-basmala step is the same on
                // every page. The clearance to the line below still wins wherever the two
                // rules disagree, so no page can lose the 9px it has today.
                val basmalaInkTopRel = inkBounds(bodyInkPaint, BASMALA_TEXT).top.toFloat()
                val basmalaInkBottomRel = inkBounds(bodyInkPaint, BASMALA_TEXT).bottom.toFloat()
                val fromBand = if (!bandDrawnBottom.isNaN()) {
                    bandDrawnBottom + h * (65.1f / 2673f) - basmalaInkTopRel
                } else null
                val fromLine = if (nextInkTop != null) {
                    nextInkTop - openingLineGap - basmalaInkBottomRel
                } else null
                val basmalaBaseline = when {
                    fromBand == null -> fromLine ?: baseline
                    fromLine == null -> fromBand
                    // The band rule may not push the basmala into the line below it.
                    fromBand + basmalaInkBottomRel > nextInkTop!! - openingLineGap -> fromLine
                    else -> fromBand
                }
                drawBasmala(measurer, palette, mushafFont, left, right, basmalaBaseline, bodySizePx)
                PageAudit.basmalaRowIndex = index
                if (PageAudit.bandRowIndex == index - 1) {
                    // The gap that exists on every band page: the band's own bottom edge to
                    // the basmala's ink, which is the pair a reader sees one under the other.
                    PageAudit.bandToBasmala = Float.NaN
                    PageAudit.pendingBandToBasmala = true
                }
                PageAudit.basmalaInkTop =
                    basmalaBaseline + inkBounds(bodyInkPaint, BASMALA_TEXT).top
                PageAudit.basmalaInkBottom =
                    basmalaBaseline + inkBounds(bodyInkPaint, BASMALA_TEXT).bottom
                if (PageAudit.pendingBandToBasmala) {
                    PageAudit.bandToBasmala = PageAudit.basmalaInkTop - PageAudit.bandBottom
                    PageAudit.pendingBandToBasmala = false
                }
                rowInk(index - 1)?.let {
                    PageAudit.basmalaGapAbove = PageAudit.basmalaInkTop - it.second
                }
                nextInkTop?.let { PageAudit.basmalaGapBelow = it - PageAudit.basmalaInkBottom }
            } else if (line != null && line.tokens.isNotEmpty()) {
                rowInk(index)?.let { ink ->
                    if (PageAudit.firstTextInkTop.isNaN()) PageAudit.firstTextInkTop = ink.first
                    PageAudit.lastTextInkBottom = ink.second
                }
                // Every line is set to the measure, the last line of a surah included:
                // a centred line among justified ones is the one line that does not look
                // like the rest of the page.
                val displayBasmala = page.number == 1 && index == firstContentRowIndex
                drawLine(
                    measurer = measurer,
                    line = line,
                    style = if (displayBasmala) bodyStyle else style,
                    palette = palette,
                    left = left,
                    right = right,
                    baseline = baseline,
                    sizePx = if (displayBasmala) bodySizePx else sizePx,
                    rowHeight = rowHeight,
                    markerPitch = markerPitch,
                    furniture = furniture,
                    family = mushafFont,
                    inkPaint = if (displayBasmala) bodyInkPaint else inkPaint,
                    space = if (displayBasmala) bodySpace else space,
                    typeface = mushafTypeface,
                    // Page 1's first line is the Fatiha's basmala, which the print
                    // centres at its natural width instead of setting it to the measure.
                    // The print centres every line of its display page: the widest of them
                    // is 0.83 of the measure, so none of them is ever set to it.
                    justify = page.number != 1 && !displayBasmala,
                    pageNumber = page.number,
                    rowIndex = index,
                    centred = displayBasmala || page.number == 1,
                    allowCentredShort = index == lastContentRowIndex
                )?.let { measure -> onLineMeasured?.invoke(measure) }
            }
        }

        if (furniture == PageFurniture.AsBuilt) {
            drawPageNumber(measurer, palette, page.number, w / 2f, footerCy, w)
        } else {
            drawTemplatePageNumber(furniture, measurer, palette, page.number, w / 2f, footerCy, w)
        }
    }
}

/**
 * The page's type style. The size arrives in pixels, so it is converted to sp through the
 * current density: setting a pixel count straight into fontSize renders the page three
 * times too large on a 3x screen, which is what put words through the frame.
 */
private fun Density.wordStyle(sizePx: Float, family: androidx.compose.ui.text.font.FontFamily) = TextStyle(
    fontFamily = family,
    fontSize = sizePx.toSp(),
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
/**
 * The one glyph size of the whole mushaf, as a share of the page width. Measured as the
 * largest size at which the heaviest line of all 604 pages still fits the measure, and
 * held by MushafTypographyTest: if the font, the data or the measure changes, the test
 * fails and the share is measured again rather than drifting.
 */
// Measured, not chosen, and re-measured on 16 Dec once the placement was honest.
//
// The ceiling is set by the fullest line of the 8,820: its words' ADVANCES, its marker slots
// and its gaps at the floor, against the measure. Measured from the font itself (natural
// advances before any kashida, which fills a line to the measure by design and therefore
// cannot be used to ask whether the text fits), the largest ratio at which every row still
// fits is 0.0394, and the binding row is page 566 row 1. Main set the shipped value one
// percent inside that ceiling, at 0.0390, so a real device rasterising differently cannot
// tip the fullest line over.
//
// What the old 0.0325 was: the fit measured with the placement counting one word twice, which
// understated the room by 16 percent and set the whole mushaf that much smaller than the
// print. At 0.0390 the page's line ink matches the print's own (measured on pages 3 and 585
// at 0.083 of the page width against our 0.067 at 0.0325).
internal const val MUSHAF_SIZE_RATIO = 0.0390f

/** The unnumbered basmala that stands at the head of a surah. */
internal const val BASMALA_TEXT =
    "\u0628\u0650\u0633\u0645\u0650 \u0671\u0644\u0644\u064E\u0651\u0647\u0650 \u0671\u0644\u0631\u064E\u0651\u062D\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u064E\u0651\u062D\u0650\u064A\u0645\u0650"

/**
 * The bounds a word actually inks at [sizePx], measured with the same typeface the page
 * draws with. An Arabic word's final letter overhangs the box the text engine reports, so
 * a line placed by that box ends short at one margin and past it at the other; placing by
 * the ink is what puts every line exactly on the measure.
 */
internal fun inkBounds(paint: android.graphics.Paint, text: String): android.graphics.Rect {
    val rect = android.graphics.Rect()
    paint.getTextBounds(text, 0, text.length, rect)
    return rect
}

/** Half the rosette's diameter: 0.45 of the line pitch across, the way the print draws it. */
private fun rosetteRadius(rowHeight: Float): Float = rowHeight * 0.245f

/**
 * The width a rosette takes on its line: its diameter plus clear space on both sides, the
 * same floor the gap between two words must keep. A marker that touches the word beside it
 * reads as a defect, so the clearance is part of the slot, not a hope.
 */
// Measured off the print, not chosen: on dense reference pages (3, 144, 570, 577) the
// tightest gap between two words is 6-7px against a row pitch of 110-140px, about 0.05-0.06
// of the pitch, with the usual gap at 0.08-0.14. The floor is the value that sets the whole
// mushaf to the measure at today's type, 0.0856, which sits inside the print's own range.
// The 0.09 it replaces was our guess and the deviation, not the print's floor.
internal const val WORD_GAP_FLOOR = 0.0559f

/**
 * How much larger the ayah medallion's ink is drawn than the slot the line reserved for it.
 * The extra comes out of the word gap either side of the slot, which is the line's own
 * clearance and is never less than the word-gap floor, so the growth is bounded: at 1.12 the
 * medallion's ink reaches 0.06 of the slot past each edge, about 3.9px, against a floor of
 * 7.3px on the tightest rows. Nothing is re-fitted: the slot, and so every line's width, is
 * unchanged.
 */
internal const val MARKER_INK_GROWTH = 1.12f

/**
 * The tallest digit's ink height, as a share of the ayah medallion's own ink height.
 *
 * The number used to be set at half the pair's height and then cut down to whatever width the
 * pair had left, which on the tightest pages left it at a fifth of the pair and unreadable. It
 * is set from its height now and cut by width only where the width is the real limit.
 */
internal const val MARKER_DIGIT_SHARE = 0.46f

/** The gap between two digits of an ayah number, as a share of the pair's ink height. */
internal const val MARKER_DIGIT_GAP = 0.04f

/**
 * How far a digit may stand past the arcs' ink edge and still clear their ink, as a share of the
 * arcs' own ink width. The pair is two crescents, and its inner edge at mid height is the
 * narrowest point of the hollow a digit sits in: above and below that the arcs curve away, so a
 * digit's shoulders can pass their ink edge. Measured on the render: at 0.12 a digit's ink came
 * within 1px of an arc's ink and one number touched it outright, so the hollow is worth 0.05 and
 * no more; the room that leaves goes into the number's own size instead.
 */
internal const val MARKER_LENS_SHARE = 0.05f

/**
 * The room a number has inside a ring, a rosette, a lozenge or a pill, as a share of the slot: the
 * medallion's inside is the slot itself there, where the crescent pair leaves a hollow of a fifth
 * of it.
 */
internal const val MARKER_TEMPLATE_DIGIT_ROOM = 0.70f

/**
 * The tallest digit inside one of those medallions, as a share of the slot. Taken from the slot
 * rather than from the crescent pair's ink height, because those medallions are sized from the
 * slot: the number then comes out the same size on a dense working page as on the display page,
 * which the crescent pair cannot do - its pair is shorter wherever the ornament is smaller.
 */
internal const val MARKER_TEMPLATE_DIGIT_SHARE = 0.40f

/**
 * How far above its row's ink centre an ayah medallion's centre sits, as a share of the
 * pitch. Zero: the reader wants the bracket and its number exactly in the middle of the
 * words it closes, on the same line, not lifted above them. The print's page 1 does set its
 * medallion about 0.18 of the pitch above its row's ink centre, and that was tried - with
 * the medallion at its old size it read as low, and at the size he approved it read as
 * sitting above the text. Dead centre is what he asked for.
 */
internal const val MARKER_RAISE = 0f

/** The floor a single overflowing line may be closed to, on its own gaps only. */
internal const val HARD_WORD_GAP_FLOOR = 0.03f

private fun rosetteSlot(rowHeight: Float): Float =
    // Measured on the print itself, pages 120 and 144 of the Madani reference: a medallion
    // is 52px across on a 106.5px line pitch, so 0.49 of the pitch, and the pale field the
    // number sits in is 37px, 0.35 of it. The slot is that share of the pitch, not the 1.02
    // it had grown to: a slot is the room a marker takes out of a line, and taking twice
    // the print's share is what pushed lines through the frame.
    rowHeight * 0.49f

/** The width a line needs at a given size: its words, its rosettes and its gaps. */
private fun lineNaturalWidth(
    measurer: TextMeasurer,
    line: MushafLine,
    style: TextStyle,
    rowHeight: Float,
    space: Float
): Float {
    val words = lineWords(line)
    if (words.isEmpty()) return 0f
    val slot = rosetteSlot(rowHeight)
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
    rowHeight: Float,
    family: androidx.compose.ui.text.font.FontFamily,
    inkPaint: android.graphics.Paint,
    /**
     * The pitch the ayah marker is drawn at, which is not always this page's own pitch: the
     * display page spreads seven lines over the whole text area, and a medallion sized from
     * that pitch came out half again as tall as the print's and floated above its line. The
     * print draws the same medallion on every page, about 0.024 of the page height, which is
     * 0.49 of a normal pitch.
     */
    markerPitch: Float = rowHeight,
    /** Which template's ayah medallion to draw round the number. */
    furniture: PageFurniture = PageFurniture.AsBuilt,
    space: Float,
    justify: Boolean,
    typeface: android.graphics.Typeface?,
    pageNumber: Int,
    rowIndex: Int,
    centred: Boolean = false,
    allowCentredShort: Boolean = false
): MushafLineMeasure? {
    val words = lineWords(line)
    if (words.isEmpty()) return null
    val available = right - left
    if (available <= 0f) return null

    val radius = rosetteRadius(rowHeight)
    val slot = rosetteSlot(markerPitch)
    val markers = words.count { it.markerAfter != null }
    val inkStyle = style.copy(color = palette.ink)

    fun inkWidthOf(t: String): Float {
        val w = WordInk.width(t, typeface, sizePx)
        return if (w > 0f) w else measurer.measure(AnnotatedString(t), inkStyle).size.width.toFloat()
    }

    // ۞ is the rub' al-hizb mark: the print draws it as an ornament, and the face we use
    // draws it as a bare asterisk in the middle of a line. It is lifted out of the text and
    // drawn as a small medallion before its word instead.
    val hizbBefore = words.map { it.text.startsWith("\u06DE") }
    val texts = words.map { if (it.text.startsWith("\u06DE")) it.text.drop(1).trimStart() else it.text }.toMutableList()
    val widths = texts.map { inkWidthOf(it) }.toMutableList()
    val room = available - slot * markers

    // A line the print leaves short - the last line of a surah, which is the last line of
    // the page when a surah ends there - is centred at its natural width instead of being
    // spread across the measure. A full line always comes within 0.80 of the measure at
    // the word-gap floor, so the test cannot catch one by accident.
    // Only the row the table ends the page's text on can be centred this way, so a full
    // canonical row is never centred by accident, and it is centred at the natural word
    // spacing: no kashida is added to a line that is not set to the measure.
    val naturalAtFloor = widths.sum() + slot * markers + rowHeight * WORD_GAP_FLOOR * (texts.size - 1)
    val leaveShort = justify && allowCentredShort && naturalAtFloor < available * 0.80f
    val spread = justify && !leaveShort

    // Kashida first: the print fills a line by elongating inside its long words, not by
    // pulling the words apart. The elongation exists only in these strings, which are
    // drawn and thrown away; the page data is never touched.
    // The line's natural width before any kashida. Kashida fills a line to the measure by
    // design, so a post-kashida sum is always about the measure and can never say whether the
    // text fits at a given size; this is the figure a size ceiling has to be measured on.
    var naturalAdvanceSum = 0f
    if (spread) {
        val tatweel = inkWidthOf(KASHIDA.toString()).coerceAtLeast(1f)
        // The elongation may fill the line only down to the floor a word gap must keep:
        // kashida that eats the space between words runs them together.
        // What the elongation fills is measured in ADVANCES, not ink. A line is set by the
        // advance each word takes up, so a deficit worked out from ink widths asks for more
        // elongation than the measure has room for, and the line then runs off the page at
        // the right end. This is what put page 585's lines through the edge of the paper.
        fun advanceOf(t: String): Float =
            if (t.isEmpty()) 0f else measurer.measure(AnnotatedString(t), inkStyle).size.width.toFloat()
        val floorTotal = rowHeight * WORD_GAP_FLOOR * (texts.size - 1)
        var advanceTotal = texts.sumOf { advanceOf(it).toDouble() }.toFloat()
        naturalAdvanceSum = advanceTotal
        var deficit = room - advanceTotal - floorTotal
        if (deficit > tatweel * 0.5f) {
            for (i in texts.indices.sortedByDescending { texts[it].length }) {
                if (deficit <= tatweel * 0.5f) break
                val sites = kashidaSites(texts[i])
                if (sites.isEmpty()) continue
                // Never ask for more elongation than the deficit has room for. The old form
                // coerced the request up to at least one tatweel and up to three per site, so
                // a nearly full line could be over-filled by tens of pixels. That overshoot is
                // what set lines wider than the measure and pushed the start word through the
                // frame on the right.
                val room = (deficit / tatweel).toInt()
                if (room < 1) continue
                val want = room.coerceAtMost(sites.size * 3)
                // A tatweel does not always grow a word by exactly one tatweel: in a joined
                // form it can grow by more. So the request is tried at the cap and stepped
                // down until the word's actual growth fits what the deficit has left, and a
                // word that cannot be grown without overshooting is left alone.
                val before = texts[i]
                val beforeAdvance = advanceOf(before)
                var used = 0
                var grew = 0f
                for (w in want downTo 1) {
                    texts[i] = withKashida(before, sites, w)
                    val g = advanceOf(texts[i]) - beforeAdvance
                    if (g <= deficit) { used = w; grew = g; break }
                }
                if (used == 0) { texts[i] = before; continue }
                widths[i] = inkWidthOf(texts[i])
                advanceTotal += grew
                deficit -= grew
            }
        }
    }

    val layouts = texts.map { if (it.isEmpty()) null else measurer.measure(AnnotatedString(it), inkStyle) }
    // The advance each word takes up in the line, which is what tiles it.
    val advances = layouts.mapIndexed { i, l -> l?.size?.width?.toFloat()?.takeIf { it > 0f } ?: widths[i] }
    if (!spread) naturalAdvanceSum = advances.sum()
    // The ink each word draws, read by rasterising it at the size the page draws it. Nothing
    // the text engine reports can stand in for this: TextLayoutResult.getBoundingBox returned
    // 206px of ink for a 71px word on page 8 row 8, which inflated the line's span by 135px,
    // drove the gap to the hard floor and over-placed the line by 104px. Measured off the
    // pixels, this figure agrees with the render to about a pixel at both ends of a line.
    val inkRects = layouts.mapIndexed { i, l -> if (l == null) RectF() else WordInk.measure(l, sizePx) }
    val inkLefts = inkRects.map { it.left }
    val inkRights = inkRects.map { it.right }
    // The row's own ink centre, so each ayah marker can be held to the line it belongs to:
    // a marker that sits half a row above its words reads as a marker floating between rows.
    val rowInkTop = texts.indices.minOfOrNull { inkBounds(inkPaint, texts[it]).top }?.toFloat() ?: 0f
    val rowInkBottom = texts.indices.maxOfOrNull { inkBounds(inkPaint, texts[it]).bottom }?.toFloat() ?: 0f
    val rowInkCentre = baseline + (rowInkTop + rowInkBottom) / 2f
    var markerWorstOffset = 0f
    var markerCount = 0

    // The words are placed right to left by placeLine, which is pure arithmetic and is
    // checked over every page of the mushaf by the unit test, so a mirrored line cannot
    // come back unnoticed. This block only draws what placeLine returns.
    // The words are set by their advances and the line is closed on the measure by the ink
    // at its two ends, which is how a line of type is actually set: tiling the words by
    // their ink counted the overhang of every final letter as extra width, so a line of
    // nine words drew up to 30px wider than the measure and crossed the frame.
    // The line is closed on the ink the words put on the page, measured by rasterising each
    // word once (WordInk). The ink of every word is handed in, not only the two ends, because
    // the extreme ink on a line is not always an end word's: a middle word's swash can reach
    // further than the first or last letter.
    val placed = placeLineByInk(
        words = words.mapIndexed { i, w -> texts[i] to w.markerAfter },
        advances = advances.toFloatArray(),
        inkLefts = inkLefts.toFloatArray(),
        inkRights = inkRights.toFloatArray(),
        slot = slot,
        space = space,
        left = left,
        right = right,
        justify = spread,
        minGap = rowHeight * WORD_GAP_FLOOR,
        // The hard floor a line may be closed to on its own gaps when it comes out wider
        // than the measure. Below the print's own density, so it is a compromise, and it is
        // counted: LineFit records every line that needed it.
        hardMinGap = rowHeight * HARD_WORD_GAP_FLOOR,
        label = "page " + pageNumber + " row " + rowIndex
    )
    // A centred line keeps its natural width and takes half of what it leaves on each
    // side. The print sets the Fatiha's basmala that way on the display page, and only
    // that line: every other line of page 1, and every line elsewhere, fills the measure.
    // Centring is done inside placeLineByInk, on the line's ink, so there is nothing to
    // shift here and no way for a centred line to be pushed outside the measure.
    val shift = 0f
    placed.forEachIndexed { i, word ->
        val layout = layouts[i]
        if (layout != null) {
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(word.left, baseline - layout.firstBaseline)
            )
        }
        if (hizbBefore[i]) {
            // The rub' al-hizb ornament sits in the gap before its word. It used to be hung
            // past the word's right edge by more than its own radius, which put its ink 31px
            // outside the measure on every line that carries one; it is held inside the
            // measure instead, because an ornament is not allowed to leave the frame either.
            val hy = baseline - sizePx * 0.34f
            val hizbRadius = radius * 0.42f
            val hizbX = (word.right + radius * 0.55f).coerceAtMost(right - hizbRadius)
            drawRosette(Offset(hizbX, hy), hizbRadius, palette)
        }
        val number = word.marker
        if (number != null) {
            val cx = word.markerCenterX
            // The marker is the Uthmani ornate pair the mushaf sets round an ayah number,
            // not a disc: the bundled face carries U+FD3E and U+FD3F, so the shape is the
            // one Uthmani texts use rather than a curve of our own. The number is drawn
            // between the two arcs as one run, so it is centred in the pair by construction
            // and the pair's own inner height sets its size.
            val digits = ArabicText.toArabicDigits(number)
            val inkPaintMark = android.graphics.Paint().apply {
                isAntiAlias = true
                typeface?.let { this.typeface = it }
            }
            fun inkRectOf(text: String, em: Float): android.graphics.Rect {
                inkPaintMark.textSize = em
                return inkBounds(inkPaintMark, text)
            }
            markerCount++
            // The three parts are drawn separately and placed by hand. As one string the
            // bidi algorithm reorders the arcs and the number depending on the text around
            // them, which put the number outside its arcs on some lines; placed by hand the
            // number is always between them and centred.
            // The pair sits ON the line: its optical centre is the ink centre of the row it
            // closes, dead centre between the words. It was lifted above that centre for one
            // round and the reader saw the brackets sitting above the text, so the lift is
            // zero now and the number is level with the words it closes.
            val opticalCentre = rowInkCentre - markerPitch * MARKER_RAISE
            val arcInk = 1.163f    // the ornate pair's ink height, in em, in this face
            val digitInk = 0.662f  // an Arabic-Indic digit's ink height, in em
            // The pair is sized from the slot, which is the print's own share of the pitch,
            // rather than from the type size: the size that makes the pair's ink fill the
            // slot is measured here at a reference size and scaled.
            // It fills the slot EDGE TO EDGE now, where it used to leave a word-gap floor
            // clear on each side. The slot is room the line has already given up, and the
            // clearance either side of the medallion is the line's own word gap, which is
            // still kept: a line never draws its medallion against a word. Filling it is
            // what makes both the ornament and the number inside it readable at phone size.
            //
            // The reader asked for a little more on top of that, and the room for it is the
            // word gap either side, not the measure: the slot is unchanged, so no line is
            // re-fitted, and the medallion's ink grows into the clearance its neighbours
            // already keep. On the tightest rows of the book that clearance is the word-gap
            // floor, 0.056 of the pitch, so the growth is held to a share that still leaves
            // air between the medallion and the words beside it.
            val roomInSlot = slot * MARKER_INK_GROWTH
            val refEm = 100f
            val refDigitEm = (arcInk * refEm * 0.50f) / digitInk
            val refArc = inkRectOf("\uFD3E", refEm)
            val refDigit = inkRectOf(digits, refDigitEm)
            val refWidth = refArc.width() + refArc.width() + refDigit.width()
            // No cap against the type size: the pair's size is the slot's, and the slot is
            // already the print's share of the pitch, so a cap could only make a medallion
            // smaller than the room its own line reserved for it.
            val emArc = refEm * roomInSlot / refWidth.toFloat().coerceAtLeast(1f)
            val pairHeight = arcInk * emArc
            val arcLayout = measurer.measure(
                AnnotatedString("\uFD3E"),
                TextStyle(fontFamily = family, fontSize = emArc.toSp(), color = palette.marker)
            )
            val arcLayoutEnd = measurer.measure(
                AnnotatedString("\uFD3F"),
                TextStyle(fontFamily = family, fontSize = emArc.toSp(), color = palette.marker)
            )
            // The three parts are placed by the INK each one draws, not by the boxes the
            // text engine reports. A box is taller than the letters in it and holds the ink
            // differently: a digit's ink sits low in its box, an arc's fills most of its
            // own, so placing the three by their boxes lifted the number above the pair's
            // centre and pushed it to one side. At the end of a line, where the pair stands
            // against the frame with nothing after it, that read as the number having left
            // its arcs. Centring the ink on the ink is what the print does.
            val arcInkRect = inkRectOf("\uFD3E", emArc)
            val arcInkRectEnd = inkRectOf("\uFD3F", emArc)
            // How far the pair's ink reaches past its own row's BOX: the measure of whether
            // a marker sits on its line or has been pushed into the row above or below.
            // Measured against the row's box rather than the row's ink, because the marker
            // is deliberately raised above the words' ink centre and a tall pair therefore
            // rises above the tallest diacritic on its line without leaving the line.
            val pairInkH = maxOf(arcInkRect.height(), arcInkRectEnd.height()).toFloat()
            val rowBoxTop = baseline - rowHeight * 0.78f
            val rowBoxBottom = baseline + rowHeight * 0.22f
            val stickOut = maxOf(
                rowBoxTop - (opticalCentre - pairInkH / 2f),
                (opticalCentre + pairInkH / 2f) - rowBoxBottom
            )
            if (stickOut > markerWorstOffset) markerWorstOffset = stickOut
            // ---- the number itself ----
            // Each digit is placed by its own ink, with one gap between neighbours. Drawn as
            // one string the digits sat on the face's own advances, which are much wider than
            // the digits are: on a three-digit ayah number the two gaps took as much width as
            // the three digits together, so the number read as scattered, and it was that
            // width, not the pair, that set how small it had to be. Set by ink the digits take
            // the print's spacing, and the width that frees goes back into their size.
            val glyphs = digits.map { it.toString() }
            val inkPerEm = glyphs.map { inkRectOf(it, refEm) }
            val wPerEm = inkPerEm.sumOf { it.width() }.toFloat() / refEm
            val hPerEm = inkPerEm.maxOf { it.height() }.toFloat() / refEm
            val leftW = arcInkRect.width().toFloat()
            val rightW = arcInkRectEnd.width().toFloat()
            val digitGap = pairHeight * MARKER_DIGIT_GAP
            // The room the number has: the clear width between the two arcs' ink, plus the
            // hollow each arc leaves beside a digit. The pair is a crescent pair, not a disc:
            // its inner edge at mid height is its narrowest point, and above and below that
            // it curves away. A digit may therefore stand past the arcs' ink edge by about
            // MARKER_LENS_SHARE of the arcs' own width and still clear their ink, which was
            // measured on the render rather than guessed.
            val digitRoom = if (furniture.usesCrescentPair) {
                (slot - leftW - rightW) + (leftW + rightW) * MARKER_LENS_SHARE
            } else {
                // The other templates' medallions are rings, rosettes, lozenges and pills: their
                // inside is the whole slot rather than the narrow hollow between two crescents,
                // so the number is set to the room that is really there.
                slot * MARKER_TEMPLATE_DIGIT_ROOM
            }
            // The crescent pair's own ink height is the limit for its number; a ring or a
            // rosette is sized from the slot, so the number inside it is too, and comes out the
            // same size on a dense page as on the display page.
            val digitRef = if (furniture.usesCrescentPair) pairHeight * MARKER_DIGIT_SHARE
            else slot * MARKER_TEMPLATE_DIGIT_SHARE
            val emByHeight = digitRef / hPerEm.coerceAtLeast(0.01f)
            val emByWidth =
                (digitRoom - digitGap * (glyphs.size - 1)) / wPerEm.coerceAtLeast(0.01f)
            val digitEm = minOf(emByHeight, emByWidth).coerceAtLeast(1f)
            val digitInkRects = glyphs.map { inkRectOf(it, digitEm) }
            val digitW = digitInkRects.sumOf { it.width() }.toFloat() +
                digitGap * (glyphs.size - 1)
            // The pair's ink is set to the slot's own width and centred on the marker's centre,
            // so the number grows into the hollows beside it and the medallion's ink is exactly
            // as wide as it was: no word beside it loses a pixel to this.
            val arcLeft = cx - slot / 2f
            val arcRight = cx + slot / 2f - rightW
            val digitLayouts = glyphs.map {
                measurer.measure(
                    AnnotatedString(it),
                    TextStyle(fontFamily = family, fontSize = digitEm.toSp(), color = palette.marker)
                )
            }
            // Vertically, each run's ink is centred on the pair's optical centre.
            //
            // `drawText` places the top-left corner of a layout BOX, and a box's top is not
            // its ink: the first baseline sits one firstBaseline below the box's top, so the
            // ink of a run drawn at y starts at y + firstBaseline + rect.top. Without that
            // term every part of the marker was drawn one firstBaseline too LOW - 45 to 65px
            // on page 1, which is what the reader saw as the ayah numbers sitting under the
            // line instead of in it. It also displaced the three parts by different amounts,
            // because a smaller em has a smaller firstBaseline: the number, set at about half
            // the pair's height, was left ~15px above its arcs. Measured on the render before
            // this line: markers centred 43 to 66px below their row's baseline, and the
            // number 15px above the pair's ink centre.
            fun inkTopLeft(
                x: Float,
                rect: android.graphics.Rect,
                layout: androidx.compose.ui.text.TextLayoutResult,
                centreY: Float
            ): Offset = Offset(
                x - rect.left,
                centreY - (rect.top + rect.bottom) / 2f - layout.firstBaseline
            )
            // Recorded for the whole-book audit: the colours this marker was actually given.
            PageAudit.recordMarker(
                cx = cx,
                cy = opticalCentre,
                slot = slot,
                fill = palette.band.toArgb(),
                ring = palette.bandEdge.toArgb(),
                digit = palette.marker.toArgb()
            )
            if (!furniture.usesCrescentPair) {
                drawTemplateMarker(
                    f = furniture,
                    palette = palette,
                    cx = cx,
                    cy = opticalCentre,
                    slot = slot,
                    pairHeight = pairHeight,
                    digitW = digitW,
                    digitH = digitInkRects.maxOf { it.height() }.toFloat()
                )
            }
            if (furniture.usesCrescentPair) {
                drawText(
                    textLayoutResult = arcLayout,
                    topLeft = inkTopLeft(arcLeft, arcInkRect, arcLayout, opticalCentre)
                )
            }
            var penX = cx - digitW / 2f
            glyphs.forEachIndexed { gi, _ ->
                val rect = digitInkRects[gi]
                drawText(
                    textLayoutResult = digitLayouts[gi],
                    topLeft = inkTopLeft(penX, rect, digitLayouts[gi], opticalCentre)
                )
                penX += rect.width() + digitGap
            }
            if (furniture.usesCrescentPair) {
                drawText(
                    textLayoutResult = arcLayoutEnd,
                    topLeft = inkTopLeft(arcRight, arcInkRectEnd, arcLayoutEnd, opticalCentre)
                )
            }
        }
    }

    // The gaps are read back from the placement, not measured again: this is the same
    // arithmetic that drew the line, so the check cannot disagree with the page.
    // A word is drawn into the box whose LEFT edge it is given and fills it from that edge, so
    // the gap between two words is the left edge of the one on the left, less the right edge of
    // the one on the right, less any marker slot between them:
    //
    //     placed[i].left - (placed[i + 1].left + placed[i + 1].width) - slotHere
    //
    // (word i is the RIGHT-hand one, so the space between the pair is its left edge less the
    // right edge of the word to its left. Written the other way round it comes out as minus the
    // sum of two advances and reported -1.4 to -5.3 of the pitch on every row of the mushaf.)
    //
    // The old form read the words as pen origins (left - width - ...), which is one advance out
    // in the same way the placement itself was: it reported gaps of -0.05 to -1.3 of the pitch
    // on almost every line of a page whose gaps were 0.068, i.e. it invented a fault and hid
    // the real one behind 8,915 false violations (16 Dec).
    val minGap = if (placed.size > 1) {
        (0 until placed.size - 1).minOf { i ->
            val slotHere = if (placed[i].marker != null) slot else 0f
            placed[i].left - (placed[i + 1].left + placed[i + 1].width) - slotHere
        }
    } else Float.MAX_VALUE
    val leftEdge = placed.minOf { it.left - (if (it.marker != null) slot else 0f) }
    val rightEdge = placed.maxOf { it.right }
    val li = placed.indices.minByOrNull { placed[it].left } ?: 0
    return MushafLineMeasure(
        pageNumber = pageNumber,
        rowIndex = rowIndex,
        minGap = minGap,
        leftEdge = leftEdge,
        rightEdge = rightEdge,
        measureLeft = left,
        measureRight = right,
        wordCount = placed.size,
        baseline = baseline,
        rowHeight = rowHeight,
        markerWorstOffset = markerWorstOffset,
        markerCount = markerCount,
        // Reported in advances: the line is set by them, so this is the narrowest the line
        // can be, and the fit test is only honest if it uses the same figure the setting does.
        naturalAtFloor = advances.sum() + slot * markers + rowHeight * WORD_GAP_FLOOR * (texts.size - 1),
        available = available,
        // The width the line's words take up as they are actually set: their advances, not
        // their ink. Tiling a line by ink under-counts it, because a final letter's overhang
        // sits in the gap beside it rather than adding to the line.
        wordsInk = advances.sum(),
        naturalBeforeKashidaPx = naturalAdvanceSum,
        slotTotal = slot * markers,
        gapFloorTotal = rowHeight * WORD_GAP_FLOOR * (texts.size - 1),
        leftMostWord = texts[li],
        placedSpanPx = placed.maxOf { it.right } - placed.minOf { it.left - (if (it.marker != null) slot else 0f) },
        leftMostPlaced = placed[li].left,
        leftMostInkLeft = inkLefts[li],
        leftMostOrigin = placed[li].left,
        leftMostIsMarkerSlot = placed[li].marker != null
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
    w: Float,
    typeface: android.graphics.Typeface?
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
    drawCartoucheText(measurer, name, cart, palette, family, typeface)
}

/** A small eight-petal rosette: the ayah mark of the printed page. */
internal fun DrawScope.drawRosette(center: Offset, radius: Float, palette: PagePalette) {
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
    // The rosette's own outline takes the same green as the number inside it: the mark is
    // the ayah's number, and on this page the numbers are the header's green.
    drawPath(path, palette.marker, style = Stroke(radius * 0.12f))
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
        AnnotatedString(BASMALA_TEXT),
        TextStyle(fontFamily = family, fontSize = sizePx.toSp(), color = palette.marker)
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
    // The print's text starts at 0.0472 of the width, so no rule may sit inside that: the
    // outer rule at 0.018, and the band with its two edge rules between 0.020 and 0.040.
    // The rules used to be at 0.051 and 0.057, which would have run through the text once
    // the measure was widened to the print's own block.
    // The print's text block is 0.0472 to 0.9593 of the width: its left margin is 0.0472 and
    // its RIGHT margin only 0.0407, so the right-hand rules are the tight ones. The outer
    // rule sits at 0.018 and the band's two edge rules at 0.028 and 0.038, which clears the
    // print's own right margin by 3.3px and its left by 11px. At 0.040 the right rule fell
    // 1px outside the print's right margin and the last letter of every line touched it.
    val inset = w * 0.018f
    val band = w * 0.010f
    val outerRule = w * 0.0035f
    val inner = w * 0.028f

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
    val in0 = w * 0.038f
    drawRect(palette.frameOuter, Offset(in0, in0), Size(w - in0 * 2, h - in0 * 2), style = Stroke(outerRule))
    val in1 = w * 0.028f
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
    family: androidx.compose.ui.text.font.FontFamily,
    typeface: android.graphics.Typeface?
): Float {
    val height = w * 0.088f
    val width = right - left
    PageAudit.headerBottom = top + height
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
    juzLabel?.let { drawCartoucheText(measurer, it, rightCart, palette, family, typeface) }
    surahName?.let { drawCartoucheText(measurer, it, leftCart, palette, family, typeface) }

    drawRosette(Offset((left + right) / 2f, top + height / 2f), height * 0.24f, palette)
    return top + height + w * 0.030f
}

/** A cartouche: a rounded plate with a pointed end at each side. */
internal fun DrawScope.drawCartouche(rect: Rect, palette: PagePalette, w: Float) {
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
    family: androidx.compose.ui.text.font.FontFamily,
    typeface: android.graphics.Typeface?
) {
    if (text.isBlank()) return
    // The name's INK is what has to sit inside the panel, so the size is chosen from the
    // ink the font actually draws, not from the advance box the layout reports: at 0.80 of
    // the panel's height the drawn ink overran the panel above and below, which is the
    // fault he saw on page 1 and page 604. The print keeps the name's ink at 0.70 of its
    // cartouche's height with equal margins top and bottom, measured on its page 1
    // cartouche and on the mid-page band of page 585.
    val inkTarget = rect.height * 0.70f
    val allowed = rect.width * 0.86f
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = 100f
        typeface?.let { this.typeface = it }
    }
    val inkAt100 = inkBounds(paint, text).height().toFloat().coerceAtLeast(1f)
    var size = 100f * (inkTarget / inkAt100)
    var layout = measurer.measure(
        AnnotatedString(text),
        TextStyle(fontFamily = family, fontSize = size.toSp(), color = palette.bandInk)
    )
    if (layout.size.width > allowed && layout.size.width > 0) {
        size *= allowed / layout.size.width.toFloat()
        layout = measurer.measure(
            AnnotatedString(text),
            TextStyle(fontFamily = family, fontSize = size.toSp(), color = palette.bandInk)
        )
    }
    // An Arabic name set as one string overhangs its advance box on the left: the final
    // letter's tail runs past the width the layout reports. The box is therefore shifted
    // right by a share of its own width so the ink, not the box, ends up centred, and it
    // is centred vertically on the cartouche.
    val overhang = layout.size.width * 0.05f
    // Vertically the INK is centred on the panel, not the box. A layout box is taller than the
    // letters in it and holds them unevenly - more room above the ascenders than below the
    // descenders - so centring the box put page 1's name low enough for its descenders to touch
    // the pill's bottom stroke while page 221's sat clear. Both are now the same relationship.
    paint.textSize = with(density) { size.toSp().toPx() }
    val inkNow = inkBounds(paint, text)
    val inkTopInBox = layout.firstBaseline + inkNow.top
    val inkBottomInBox = layout.firstBaseline + inkNow.bottom
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            rect.center.x - layout.size.width / 2f + overhang,
            rect.center.y - (inkTopInBox + inkBottomInBox) / 2f
        )
    )
}

/** Half the height of the page-number ornament, measured the way it is drawn. */
private fun Density.pageNumberHalfHeight(measurer: TextMeasurer, page: Int, w: Float): Float {
    val label = measurer.measure(
        AnnotatedString(ArabicText.toArabicDigits(page)),
        TextStyle(fontFamily = QuranFontFamily, fontSize = (w * 0.030f).toSp(), color = androidx.compose.ui.graphics.Color.Black)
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
        TextStyle(fontFamily = QuranFontFamily, fontSize = em.toSp(), color = palette.ink)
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
