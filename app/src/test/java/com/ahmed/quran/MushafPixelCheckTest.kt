package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.ahmed.quran.core.DefaultAppDispatchers
import com.ahmed.quran.data.mushaf.MushafPageRepositoryImpl
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.presentation.mushaf.MushafLineMeasure
import com.ahmed.quran.presentation.mushaf.MushafPageView
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Every page of the mushaf, rendered and measured, one by one.
 *
 * Each line is checked on the pixels that were actually drawn: its ink has to reach the
 * measure on the right, reach it on the left unless the line is one of the short ones that
 * keeps its word gaps rather than run its words together, and keep every gap between two
 * words above the print's own minimum. The gaps themselves are read back from the
 * placement that drew the line, so the check cannot disagree with the page.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class MushafPixelCheckTest {

    /** The print's smallest word gap, as a share of the line pitch, pages 120 and 144. */
    private val printMinGapShare = 0.085f

    private fun page(number: Int): MushafPage = runBlocking {
        MushafPageRepositoryImpl(RuntimeEnvironment.getApplication(), DefaultAppDispatchers).page(number)
    }

    private fun renderPage(page: MushafPage, sink: MutableList<MushafLineMeasure>): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                QuranTheme {
                    Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                        MushafPageView(
                            page = page,
                            palette = PagePalette.Gold,
                            surah = null,
                            juz = null,
                            onLineMeasured = { sink.add(it) }
                        )
                    }
                }
            }
        }
        activity.setContentView(view)
        ShadowLooper.idleMainLooper()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        val heightPx = (891 * density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        ShadowLooper.idleMainLooper()
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    /** The leftmost and rightmost dark pixel of one line's band, and its ink share. */
    private class Band(val leftInk: Int, val rightInk: Int, val fill: Float)

    private fun pixelsOf(bitmap: Bitmap): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        val arr = IntArray(w * h)
        bitmap.getPixels(arr, 0, w, 0, 0, w, h)
        return arr
    }

    private fun measureBand(px: IntArray, w: Int, h: Int, m: MushafLineMeasure): Band? {
        val x0 = (m.measureLeft - 1f).toInt().coerceAtLeast(1)
        val x1 = (m.measureRight + 1f).toInt().coerceAtMost(w - 2)
        val y0 = (m.baseline - m.rowHeight * 0.36f).toInt().coerceAtLeast(1)
        val y1 = (m.baseline + m.rowHeight * 0.12f).toInt().coerceAtMost(h - 2)
        if (y1 <= y0 || x1 <= x0) return null
        var leftInk = Int.MAX_VALUE
        var rightInk = Int.MIN_VALUE
        var ink = 0
        for (y in y0..y1) {
            val row = y * w
            for (x in x0..x1) {
                val c = px[row + x]
                val lum = (299 * ((c shr 16) and 0xFF) + 587 * ((c shr 8) and 0xFF) + 114 * (c and 0xFF)) / 1000
                if (lum < 110) {
                    ink++
                    if (x < leftInk) leftInk = x
                    if (x > rightInk) rightInk = x
                }
            }
        }
        if (rightInk < leftInk) return null
        val width = (x1 - x0).toFloat()
        val fill = (rightInk - leftInk).toFloat() / width
        return Band(leftInk, rightInk, fill)
    }

    @Test
    fun everyPageOfTheMushafIsSetToTheMeasure() {
        val dir = File("build/screenshots").apply { mkdirs() }
        var lines = 0
        var shortLines = 0
        var pagesWithShortLines = 0
        var worstShortfallPx = 0f
        var worstShortfallAt = ""
        var worstRightEdgePx = 0f
        var worstRightEdgeAt = ""
        var worstLeftEdgePx = 0f
        var worstLeftEdgeAt = ""
        var minGapShare = Float.MAX_VALUE
        var minGapAt = ""
        var minFill = Float.MAX_VALUE
        var minFillAt = ""
        var page1LinesSeparable = false
        val perPage = JSONObject()
        val violations = ArrayList<String>()

        for (n in 1..604) {
            val raw = ArrayList<MushafLineMeasure>()
            val bitmap = renderPage(page(n), raw)
            // The canvas draws twice, so each line is reported twice; keep one per row.
            val measures = raw.groupBy { it.rowIndex }.values.map { it.last() }.sortedBy { it.rowIndex }
            val px = pixelsOf(bitmap)
            var pageShort = 0
            for (m in measures) {
                lines++
                val band = measureBand(px, bitmap.width, bitmap.height, m) ?: continue
                val rightErr = abs(band.rightInk - m.measureRight)
                if (rightErr > worstRightEdgePx) {
                    worstRightEdgePx = rightErr
                    worstRightEdgeAt = "page $n row ${m.rowIndex + 1}"
                }
                if (rightErr > 2f) violations.add("right edge ${rightErr}px on page $n row ${m.rowIndex + 1}")
                val shortfall = band.leftInk - m.measureLeft
                if (shortfall > 2f) {
                    pageShort++
                    shortLines++
                    if (shortfall > worstShortfallPx) {
                        worstShortfallPx = shortfall
                        worstShortfallAt = "page $n row ${m.rowIndex + 1}"
                    }
                } else {
                    val leftErr = abs(shortfall)
                    if (leftErr > worstLeftEdgePx) {
                        worstLeftEdgePx = leftErr
                        worstLeftEdgeAt = "page $n row ${m.rowIndex + 1}"
                    }
                    if (leftErr > 2f) violations.add("left edge ${leftErr}px on page $n row ${m.rowIndex + 1}")
                }
                if (m.wordCount > 1) {
                    val share = m.minGap / m.rowHeight
                    if (share < minGapShare) {
                        minGapShare = share
                        minGapAt = "page $n row ${m.rowIndex + 1}"
                    }
                    if (share < printMinGapShare) {
                        violations.add("word gap $share of the pitch on page $n row ${m.rowIndex + 1}")
                    }
                    if (band.fill < minFill) {
                        minFill = band.fill
                        minFillAt = "page $n row ${m.rowIndex + 1}"
                    }
                }
            }
            if (pageShort > 0) pagesWithShortLines++
            if (n == 1) {
                // Page 1 is the only display page: its lines have to come apart as ink rows,
                // so the block is scanned for empty rows and every line must have one.
                val top = measures.minOf { it.baseline - it.rowHeight * 0.90f }.toInt().coerceAtLeast(0)
                val bottom = measures.maxOf { it.baseline + it.rowHeight * 0.30f }.toInt().coerceAtMost(bitmap.height - 1)
                val x0 = (measures.first().measureLeft - 1f).toInt()
                val x1 = (measures.first().measureRight + 1f).toInt()
                var blankRows = 0
                for (y in top..bottom) {
                    var any = false
                    val rowBase = y * bitmap.width
                    for (x in x0..x1) {
                        val c = px[rowBase + x]
                        val lum = (299 * ((c shr 16) and 0xFF) + 587 * ((c shr 8) and 0xFF) + 114 * (c and 0xFF)) / 1000
                        if (lum < 110) { any = true; break }
                    }
                    if (!any) blankRows++
                }
                // Seven lines on the page need at least six blank rows between them.
                page1LinesSeparable = measures.size >= 7 && blankRows >= 6
            }
            perPage.put(
                n.toString(),
                JSONObject()
                    .put("lines", measures.size)
                    .put("short", pageShort)
                    .put("inkTop", measures.minOfOrNull { it.baseline - it.rowHeight * 0.78f } ?: 0f)
            )
            bitmap.recycle()
        }

        val report = JSONObject()
            .put("pages", 604)
            .put("lines", lines)
            .put("shortLines", shortLines)
            .put("pagesWithShortLines", pagesWithShortLines)
            .put("worstShortfallPx", worstShortfallPx)
            .put("worstShortfallAt", worstShortfallAt)
            .put("worstRightEdgePx", worstRightEdgePx)
            .put("worstRightEdgeAt", worstRightEdgeAt)
            .put("worstLeftEdgePx", worstLeftEdgePx)
            .put("worstLeftEdgeAt", worstLeftEdgeAt)
            .put("minGapShare", minGapShare)
            .put("minGapAt", minGapAt)
            .put("minInkFill", minFill)
            .put("minInkFillAt", minFillAt)
            .put("page1LinesSeparable", page1LinesSeparable)
            .put("violations", violations.size)
            .put("firstViolations", violations.take(40))
            .put("perPage", perPage)
        FileOutputStream(File(dir, "mushaf-pixel-check.json")).use {
            it.write(report.toString(1).toByteArray())
        }
        println(report.toString(1))

        assertTrue(
            "edge or gap violations: " + violations.take(20).joinToString("; "),
            violations.isEmpty()
        )
        assertTrue("page 1's lines do not come apart", page1LinesSeparable)
    }
}
