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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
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
                    settings = locator.settingsRepository
                )
            }
        }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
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
    var chromeVisible by remember { mutableStateOf(true) }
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

    Box(Modifier.fillMaxSize().background(palette.ground)) {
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
            MushafPageView(
                page = page,
                palette = palette,
                surah = state.surahStartingOn(page.number)
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            MushafTopBar(
                pageNumber = pagerState.currentPage + 1,
                onBack = onBack,
                onOpenIndex = { showIndex = true }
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
private fun MushafTopBar(pageNumber: Int?, onBack: () -> Unit, onOpenIndex: () -> Unit) {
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
fun MushafPageView(page: MushafPage, palette: PagePalette, surah: Surah?) {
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

        if (surah != null) {
            textTop = drawSurahBand(measurer, palette, surah.nameArabic, left, right, bandTop, w)
        }

        val content = page.lines.filter { it.tokens.isNotEmpty() }
        if (content.isEmpty()) return@Canvas
        val textBottom = h * 0.925f
        val lineHeight = (textBottom - textTop) / content.size

        // One size for the whole page, shrunk until the longest line fits.
        var sizePx = min(lineHeight / 1.75f, w * 0.062f)
        val available = right - left
        var guard = 0
        while (guard++ < 24) {
            val style = wordStyle(sizePx, mushafFont)
            val widest = content.maxOf { line -> lineWidth(measurer, line, style, sizePx) }
            if (widest <= available || sizePx < 8f) break
            sizePx *= 0.96f
        }
        // Belt and braces: whatever the measurer and the drawing disagree about, the
        // page is scaled so its longest line can never leave the frame.
        val widestNow = content.maxOf { line -> lineWidth(measurer, line, wordStyle(sizePx, mushafFont), sizePx) }
        if (widestNow > available && widestNow > 0f) {
            sizePx *= available / widestNow
        }
        val style = wordStyle(sizePx, mushafFont)

        content.forEachIndexed { index, line ->
            val baseline = textTop + index * lineHeight + lineHeight * 0.78f
            drawLine(
                measurer = measurer,
                line = line,
                style = style,
                palette = palette,
                left = left,
                right = right,
                baseline = baseline,
                sizePx = sizePx
            )
        }

        drawPageNumber(measurer, palette, page.number, w / 2f, h * 0.955f, w)
    }
}

private fun wordStyle(sizePx: Float, family: androidx.compose.ui.text.font.FontFamily) = TextStyle(
    fontFamily = family,
    fontSize = sizePx.sp,
    color = Color.Unspecified
)

private fun lineWidth(measurer: TextMeasurer, line: MushafLine, style: TextStyle, sizePx: Float): Float {
    var total = 0f
    line.tokens.forEach { token ->
        total += when (token) {
            is MushafToken.Word -> measurer.measure(AnnotatedString(token.text), style).size.width.toFloat()
            is MushafToken.AyahMarker -> sizePx * 0.86f
        }
    }
    return total
}

private fun DrawScope.drawLine(
    measurer: TextMeasurer,
    line: MushafLine,
    style: TextStyle,
    palette: PagePalette,
    left: Float,
    right: Float,
    baseline: Float,
    sizePx: Float
) {
    val available = right - left
    val widths = line.tokens.map { token ->
        when (token) {
            is MushafToken.Word -> measurer.measure(AnnotatedString(token.text), style).size.width.toFloat()
            is MushafToken.AyahMarker -> sizePx * 0.86f
        }
    }
    val total = widths.sum()
    val centered = total < available * 0.62f
    val gap = if (centered || line.tokens.size <= 1) 0f
    else ((available - total) / (line.tokens.size - 1)).coerceIn(2f, sizePx * 0.9f)
    var x = if (centered) right - (available - total) / 2f else right

    line.tokens.forEachIndexed { i, token ->
        val tokenWidth = widths[i]
        when (token) {
            is MushafToken.Word -> {
                val layout = measurer.measure(
                    AnnotatedString(token.text),
                    style.copy(color = palette.ink)
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x - tokenWidth, baseline - layout.firstBaseline)
                )
            }
            is MushafToken.AyahMarker -> {
                val cx = x - tokenWidth / 2f
                val cy = baseline - sizePx * 0.30f
                drawAyahMarker(
                    measurer = measurer,
                    palette = palette,
                    cx = cx,
                    cy = cy,
                    radius = sizePx * 0.36f,
                    number = token.ayahNumber,
                    sizePx = sizePx
                )
            }
        }
        x -= tokenWidth + gap
    }
}

private fun DrawScope.drawAyahMarker(
    measurer: TextMeasurer,
    palette: PagePalette,
    cx: Float,
    cy: Float,
    radius: Float,
    number: Int,
    sizePx: Float
) {
    drawCircle(color = palette.marker, radius = radius, center = Offset(cx, cy), style = Stroke(1.6f))
    for (i in 0 until 8) {
        val angle = (Math.PI * 2 * i / 8).toFloat()
        drawLine(
            color = palette.marker,
            start = Offset(cx + cos(angle) * radius, cy + sin(angle) * radius),
            end = Offset(cx + cos(angle) * radius * 1.28f, cy + sin(angle) * radius * 1.28f),
            strokeWidth = 1.6f
        )
    }
    val digits = measurer.measure(
        AnnotatedString(ArabicText.toArabicDigits(number)),
        TextStyle(fontFamily = QuranFontFamily, fontSize = (sizePx * 0.42f).sp, color = palette.marker)
    )
    drawText(
        textLayoutResult = digits,
        topLeft = Offset(
            cx - digits.size.width / 2f,
            cy - digits.size.height / 2f + digits.size.height * 0.02f
        )
    )
}

private fun DrawScope.drawFrame(palette: PagePalette, w: Float, h: Float) {
    val inset = w * 0.022f
    val stroke = w * 0.0035f
    drawRect(
        color = palette.frameOuter,
        topLeft = Offset(inset, inset),
        size = Size(w - inset * 2, h - inset * 2),
        style = Stroke(stroke)
    )
    val inset2 = inset + w * 0.011f
    drawRect(
        color = palette.frameInner,
        topLeft = Offset(inset2, inset2),
        size = Size(w - inset2 * 2, h - inset2 * 2),
        style = Stroke(stroke * 0.5f)
    )
    val inset3 = inset2 + w * 0.008f
    drawRect(
        color = palette.frameOuter,
        topLeft = Offset(inset3, inset3),
        size = Size(w - inset3 * 2, h - inset3 * 2),
        style = Stroke(stroke * 0.8f)
    )
}

private fun DrawScope.drawSurahBand(
    measurer: TextMeasurer,
    palette: PagePalette,
    name: String,
    left: Float,
    right: Float,
    top: Float,
    w: Float
): Float {
    val height = w * 0.072f
    drawRect(
        color = palette.band,
        topLeft = Offset(left, top),
        size = Size(right - left, height)
    )
    drawRect(
        color = palette.bandEdge,
        topLeft = Offset(left, top),
        size = Size(right - left, height),
        style = Stroke(w * 0.002f)
    )
    val title = measurer.measure(
        AnnotatedString(name),
        TextStyle(
            fontFamily = QuranFontFamily,
            fontSize = (height * 0.52f).sp,
            color = palette.bandInk
        )
    )
    drawText(
        textLayoutResult = title,
        topLeft = Offset(
            (left + right) / 2f - title.size.width / 2f,
            top + height / 2f - title.size.height / 2f
        )
    )
    return top + height + w * 0.03f
}

private fun DrawScope.drawPageNumber(
    measurer: TextMeasurer,
    palette: PagePalette,
    page: Int,
    cx: Float,
    cy: Float,
    w: Float
) {
    val label = measurer.measure(
        AnnotatedString(ArabicText.toArabicDigits(page)),
        TextStyle(fontFamily = QuranFontFamily, fontSize = (w * 0.036f).sp, color = palette.pageNumber)
    )
    drawText(
        textLayoutResult = label,
        topLeft = Offset(cx - label.size.width / 2f, cy - label.size.height / 2f)
    )
}
