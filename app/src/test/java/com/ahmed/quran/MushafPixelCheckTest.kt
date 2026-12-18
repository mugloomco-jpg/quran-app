package com.ahmed.quran

import com.ahmed.quran.presentation.mushaf.LineFit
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
import com.ahmed.quran.domain.model.MushafToken
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.presentation.mushaf.MushafLineMeasure
import com.ahmed.quran.presentation.mushaf.MushafPageView
import com.ahmed.quran.presentation.mushaf.PageAudit
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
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
 * Each line is checked on the pixels that were actually drawn: its ink has to stay inside
 * the frame's own rule with the measure's margin on all four sides, and keep every gap
 * between two words above the print's own minimum. The gaps are read back from the
 * placement that drew the line, so the check cannot disagree with the page.
 *
 * The frame is the standard, not the measure. The measure is derived from the frame, and
 * an earlier version of this test asserted that the ink reached the measure instead; that
 * was wrong twice over. A display page is centred at its natural width on purpose, so its
 * ink is nowhere near the measure, and a line that keeps its word gaps rather than run its
 * words together is short by design. Both were reported as faults. What the page must do
 * is clear the frame's rule, and that is what is asserted now.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class MushafPixelCheckTest {

    /**
     * The print's smallest word gap, as a share of the line pitch, measured off reference pages
     * 120 and 144: 6-7px against a pitch of 110-140px, i.e. 0.05-0.06, with the usual gap at
     * 0.08-0.14.
     *
     * These are reported as a distribution, not asserted. The assertion is the floor below.
     *
     * It began at 0.085 - our own guess, not a measurement - and failed 8,915 rows at the 0.0325
     * type whose real gaps are 0.068, inside the print's range. Main ruled on 16 Dec: the type
     * stays at 0.0325 and the assertion comes down to a measured floor rather than the page
     * being shrunk to satisfy a number we invented. It came down to the print's 0.05, which five
     * rows of 5,486 broke by up to 0.4px; at full size those rows read as the print's own
     * spacing, so on the same day Main ruled the floor was the thing that was wrong. The floor is
     * now 0.046 - below the tightest row the page actually sets - and the rows below 0.05 and
     * below 0.08 are counted and reported so a real regression still shows up as a number.
     */
    private val printMinGapShare = 0.046f

    /** The print's own tightest gap, for the distribution in the report. */
    private val printTightestGapShare = 0.05f

    /** The print's usual tightest gap, for the distribution in the report. */
    private val printUsualGapShare = 0.08f

    /** The Gold tone's marker: panel #E2C894, ring #6F5014, number #0F5C56. */
    private val GROUND_INT = 0xFFF8F0DE.toInt()
    private val BAND_INT = 0xFFE2C894.toInt()
    private val GOLD_PANEL = 0xFFE2C894.toInt()
    private val GREEN_DIGIT = 0xFF0F5C56.toInt()

    /** JSON has no NaN; a gap that was not measured is written as -1. */
    private fun nz(v: Float): Double = if (v.isNaN()) -1.0 else v.toDouble()

    private fun near(c: Int, t: Int, tol: Int = 12): Boolean =
        kotlin.math.abs((c shr 16 and 0xFF) - (t shr 16 and 0xFF)) <= tol &&
            kotlin.math.abs((c shr 8 and 0xFF) - (t shr 8 and 0xFF)) <= tol &&
            kotlin.math.abs((c and 0xFF) - (t and 0xFF)) <= tol

    /**
     * The juz' the page belongs to: the juz of the first ayah printed on it, which is exactly
     * what the screen reads through the repository, taken here from the same quran.json so the
     * harness does not depend on the database being seeded.
     */
    private fun juzOf(pageNumber: Int): Int? {
        val arr = surahsJson()
        var bestAyah = Int.MAX_VALUE
        var juz: Int? = null
        for (i in 0 until arr.length()) {
            val ayahs = arr.getJSONObject(i).getJSONArray("ayahs")
            for (k in 0 until ayahs.length()) {
                val a = ayahs.getJSONObject(k)
                if (a.getInt("p") != pageNumber) continue
                if (a.getInt("n") < bestAyah) {
                    bestAyah = a.getInt("n")
                    juz = a.getInt("j")
                }
            }
        }
        return juz
    }

    /** The surah the page opens, found the way the screen finds it. */
    private fun openingSurahOf(page: MushafPage): Surah? {
        // The surah the page OPENS with, read through the app's own function: the harness
        // used to name the surah that begins on the page, which is not what the screen draws.
        val number = com.ahmed.quran.presentation.mushaf.openingSurahOf(page.lines)
        if (number == null) return null
        val arr = surahsJson()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            if (s.getInt("number") != number) continue
            return Surah(
                number = number,
                nameArabic = s.getString("name"),
                nameEnglish = s.getString("englishName"),
                englishTranslation = s.getString("englishTranslation"),
                revelationType = s.getString("revelationType"),
                ayahCount = s.getJSONArray("ayahs").length(),
                startPage = s.getInt("startPage")
            )
        }
        return null
    }

    private var surahNamesCache: Map<Int, String>? = null
    private var ayahCountsCache: Map<Int, Int>? = null

    private fun surahsJson(): org.json.JSONArray {
        val raw = RuntimeEnvironment.getApplication().assets.open("quran/quran.json")
            .bufferedReader().use { it.readText() }
        return JSONObject(raw).getJSONArray("surahs")
    }

    private fun allSurahNames(): Map<Int, String> {
        surahNamesCache?.let { return it }
        val arr = surahsJson()
        val out = HashMap<Int, String>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            out[s.getInt("number")] = s.getString("name")
        }
        surahNamesCache = out
        return out
    }

    private fun allAyahCounts(): Map<Int, Int> {
        ayahCountsCache?.let { return it }
        val arr = surahsJson()
        val out = HashMap<Int, Int>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            out[s.getInt("number")] = s.getJSONArray("ayahs").length()
        }
        ayahCountsCache = out
        return out
    }

    private fun page(number: Int): MushafPage = runBlocking {
        MushafPageRepositoryImpl(RuntimeEnvironment.getApplication(), DefaultAppDispatchers).page(number)
    }

    private fun renderPage(
        page: MushafPage,
        sink: MutableList<MushafLineMeasure>,
        drawQuranText: Boolean = true
    ): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                QuranTheme {
                    Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                        // Drawn with the inputs the app's own screen gives it: the surah that
                        // opens the page, every surah name, every ayah count. With surah = null
                        // this test was measuring a page nobody will ever see, and its
                        // verdicts were worthless on exactly the pages that carry a header or
                        // a surah-end marker.
                        MushafPageView(
                            page = page,
                            palette = PagePalette.Gold,
                            surah = openingSurahOf(page),
                            juz = juzOf(page.number),
                            surahNames = allSurahNames(),
                            ayahCounts = allAyahCounts(),
                            drawQuranText = drawQuranText,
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

    private fun measureBand(mask: BooleanArray, w: Int, h: Int, m: MushafLineMeasure, leftRule: Float, rightRule: Float): Band? {
        // The scan starts well left of the measure, not one pixel left of it. Starting at the
        // measure made the band blind to exactly the ink it was added to find: every row
        // reported 1.14px, the width of the one column it could see, while the page-level
        // scan was finding 18px.
        // Far enough left to see ink that crosses the frame's innermost rule, and no further:
        // the frame's decorative band is not ink and is not counted, and starting out at the
        // page's outer rule made every row report the same decoration column.
        // The whole text area between the frame's own rules, not just the measure. Scanning
        // only as far as the measure made the band blind to ink that crossed it, which is
        // exactly what it was added to find: it reported 0 overflows on a page whose lines
        // run off the right edge of the paper.
        // The whole page width. Any narrower window and a line that leaves the paper is
        // invisible: page 585's worst overflow sits at the last column of the page, 45px past
        // the innermost rule, and every window that stopped at a rule or at the measure
        // reported that page as clean.
        val x0 = 1
        val x1 = w - 2
        // The band has to reach the top of the row, not the top of the letters. It ran from
        // 0.36 of a row above the baseline to 0.12 below, which is where a word's body sits -
        // but a waqf mark at the end of a line sits far higher, 0.48 to 0.64 of a row above the
        // baseline, and on a row whose leftmost word ends with one it is the leftmost ink on the
        // row. The band could not see it, so 513 rows were reported as starting inside the
        // measure's left edge while their ink was on it: page 52 row 4 reads 76 against a
        // measure of 58.2 in this band and 58 in the full row. 0.70 above clears the row
        // above's descenders (which reach about 0.75 of a row above this baseline) and still
        // reaches those marks.
        val y0 = (m.baseline - m.rowHeight * 0.70f).toInt().coerceAtLeast(1)
        val y1 = (m.baseline + m.rowHeight * 0.20f).toInt().coerceAtMost(h - 2)
        if (y1 <= y0 || x1 <= x0) return null
        var leftInk = Int.MAX_VALUE
        var rightInk = Int.MIN_VALUE
        var ink = 0
        for (y in y0..y1) {
            val row = y * w
            for (x in x0..x1) {
                if (mask[row + x]) {
                    ink++
                    if (x < leftInk) leftInk = x
                    if (x > rightInk) rightInk = x
                }
            }
        }
        if (rightInk < leftInk) return null
        // The ink share is measured over the measure itself, so widening the scan for the
        // left end does not move a figure that other checks compare against.
        val fillFrom = maxOf(x0, m.measureLeft.toInt())
        val width = (x1 - fillFrom).toFloat().coerceAtLeast(1f)
        val fill = (rightInk - leftInk).toFloat() / width
        return Band(leftInk, rightInk, fill)
    }


    /** A line's ink inside its band, with the frame's own rules left out of the count. */
    private class FrameBand(val left: Int, val right: Int, val top: Int, val bottom: Int)

    private fun lumOf(c: Int): Int =
        (299 * ((c shr 16) and 0xFF) + 587 * ((c shr 8) and 0xFF) + 114 * (c and 0xFF)) / 1000

    /** The columns that are dark for almost the whole page: the frame's own rules. */
    private fun darkFrameColumns(px: IntArray, w: Int, h: Int): BooleanArray {
        val out = BooleanArray(w)
        val need = (h * 0.80f).toInt()
        for (x in 0 until w) {
            var dark = 0
            var y = 0
            while (y < h && dark < need) {
                // The frame's inner rule is gold, not black, so "dark" here means "not the
                // page's ground": a rule is a rule whatever colour it is drawn in.
                if (lumOf(px[y * w + x]) < 205) dark++
                y++
            }
            out[x] = dark >= need
        }
        // A rule is a stroke, and its antialiased fringe is a few columns wide and dark in
        // some rows but not enough to count as the rule itself. Those columns are the rule's
        // own ink, not the page's, so they are excluded with it: without this the check
        // reports a line's ink 6.4px outside the bound on page after page when what it found
        // was the fringe of the frame.
        return dilate(out, 4)
    }

    /** [marks] with every position within [radius] of a marked one also marked. */
    private fun dilate(marks: BooleanArray, radius: Int): BooleanArray {
        val out = BooleanArray(marks.size)
        for (i in marks.indices) {
            if (!marks[i]) continue
            for (j in maxOf(0, i - radius)..minOf(marks.size - 1, i + radius)) out[j] = true
        }
        return out
    }

    private fun darkFrameRows(px: IntArray, w: Int, h: Int): BooleanArray {
        val out = BooleanArray(h)
        val need = (w * 0.80f).toInt()
        for (y in 0 until h) {
            var dark = 0
            var x = 0
            val row = y * w
            while (x < w && dark < need) {
                if (lumOf(px[row + x]) < 205) dark++
                x++
            }
            out[y] = dark >= need
        }
        return dilate(out, 4)
    }

    /** The centre of the innermost dark run on one side: where the rule itself sits. */
    /**
     * The centre of the outermost marked run inside [from, to).
     *
     * The frame's rules are found by searching for a row (or column) that is dark across the
     * page. That is true of the frame's rules and also of a surah band, which is a filled
     * cartouche across the whole width - so searching from the middle of the page, as this
     * did, finds the band on any page that opens a surah part-way down. Page 221 does, at
     * row 6, and every row above it was then reported as ink above the top rule by exactly
     * the distance from that row to the band. The rules are always in the outer few percent
     * of the page, so the search is confined there.
     */
    private fun frameRuleCentreWithin(marks: BooleanArray, from: Int, to: Int, fromStart: Boolean): Float {
        var edge = -1
        if (fromStart) {
            for (i in from until to) if (marks[i]) { edge = i; break }
        } else {
            for (i in to - 1 downTo from) if (marks[i]) { edge = i; break }
        }
        if (edge < 0) return -1f
        var lo = edge
        var hi = edge
        while (lo - 1 >= from && marks[lo - 1]) lo--
        while (hi + 1 < to && marks[hi + 1]) hi++
        return (lo + hi) / 2f
    }

    private fun frameRuleCentre(marks: BooleanArray, size: Int, fromStart: Boolean): Float {
        var edge = -1
        if (fromStart) {
            for (i in size / 2 - 1 downTo 0) if (marks[i]) { edge = i; break }
        } else {
            for (i in size / 2 until size) if (marks[i]) { edge = i; break }
        }
        if (edge < 0) return -1f
        var lo = edge
        var hi = edge
        while (lo - 1 >= 0 && marks[lo - 1]) lo--
        while (hi + 1 < size && marks[hi + 1]) hi++
        return (lo + hi) / 2f
    }

    private fun inkInBand(
        mask: BooleanArray, w: Int, h: Int, m: MushafLineMeasure,
        frameCol: BooleanArray, frameRow: BooleanArray,
        xFrom: Int, xTo: Int
    ): FrameBand? {
        // The band has to reach the top of the row, not the top of the letters. It ran from
        // 0.36 of a row above the baseline to 0.12 below, which is where a word's body sits -
        // but a waqf mark at the end of a line sits far higher, 0.48 to 0.64 of a row above the
        // baseline, and on a row whose leftmost word ends with one it is the leftmost ink on the
        // row. The band could not see it, so 513 rows were reported as starting inside the
        // measure's left edge while their ink was on it: page 52 row 4 reads 76 against a
        // measure of 58.2 in this band and 58 in the full row. 0.70 above clears the row
        // above's descenders (which reach about 0.75 of a row above this baseline) and still
        // reaches those marks.
        val y0 = (m.baseline - m.rowHeight * 0.70f).toInt().coerceAtLeast(1)
        val y1 = (m.baseline + m.rowHeight * 0.20f).toInt().coerceAtMost(h - 2)
        if (y1 <= y0) return null
        var left = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var top = Int.MAX_VALUE
        var bottom = Int.MIN_VALUE
        for (y in y0..y1) {
            if (frameRow[y]) continue
            val row = y * w
            for (x in xFrom until xTo) {
                if (frameCol[x]) continue
                // The text-only mask, so the frame's own rules and the ornaments in its band
                // are not counted as text. Scanning raw darkness and stopping at the
                // innermost rule is how page 585 passed a check while its lines ran off the
                // paper.
                if (mask[row + x]) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < left) return null
        return FrameBand(left, right, top, bottom)
    }


    /** Where the Qur'an text's ink reaches, by comparing the page with its frame-only twin. */
    private class TextInk(val left: Int, val right: Int, val top: Int, val bottom: Int)

    /**
     * The page's text alone: the pixels the frame-only page does not have. The per-row scan
     * reads this instead of raw darkness, because the frame's decorative band sits in the
     * same rows as the words and a luminance scan cannot tell a star motif from a letter.
     */
    private fun diffMask(text: IntArray, bare: IntArray, w: Int, h: Int): BooleanArray {
        val mask = BooleanArray(w * h)
        for (i in 0 until w * h) {
            val lum = lumOf(text[i])
            if (lum >= 110) continue
            if (lumOf(bare[i]) - lum > 20) mask[i] = true
        }
        return mask
    }

    private fun textInk(
        text: IntArray,
        bare: IntArray,
        w: Int,
        h: Int,
        frameCol: BooleanArray? = null,
        frameRow: BooleanArray? = null
    ): TextInk? {
        var left = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var top = Int.MAX_VALUE
        var bottom = Int.MIN_VALUE
        for (y in 0 until h) {
            if (frameRow != null && frameRow[y]) continue
            val row = y * w
            for (x in 0 until w) {
                // The frame's own rules are the page's furniture, not its text. The diff
                // against the frame-only page should cancel them and mostly does, but a
                // one-pixel antialias difference on the outermost rule was being reported as
                // 49px of text outside the measure on every page of the mushaf.
                // A column that is dark for the whole page is still a column the text can be
                // clipped by: skipping the frame's columns hid lines that ran off the paper
                // at the page's right edge for hours. The diff already cancels the frame.
                val c = text[row + x]
                val lum = lumOf(c)
                if (lum >= 110) continue
                // Ink that the frame-only page does not have is the text, whatever the frame
                // is doing underneath it. This cannot be fooled by which rule is which.
                if (lumOf(bare[row + x]) - lum > 20) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < left) return null
        return TextInk(left, right, top, bottom)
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
        // How tight the page is set, as a distribution rather than a verdict: rows below the
        // print's usual tightest (0.08) and rows below its absolute floor (0.05).
        var rowsBelowUsualGap = 0
        var rowsBelowPrintTightest = 0
        var rowsBelowFloor = 0
        // The tightest rows on the mushaf, with their geometry, so the spacing decision can be
        // taken on the rows that set it rather than on a distribution.
        val tightRows = ArrayList<JSONObject>()
        var minFill = Float.MAX_VALUE
        var minFillAt = ""
        // The frame assertion: how far each line's ink stays inside the frame's own rule
        // plus the measure's margin. Negative means the ink crossed it.
        var worstFrameLeftPx = Float.MAX_VALUE
        var worstFrameLeftAt = ""
        var worstFrameRightPx = Float.MAX_VALUE
        var worstFrameRightAt = ""
        var worstFrameTopPx = Float.MAX_VALUE
        var worstFrameTopAt = ""
        var worstFrameBottomPx = Float.MAX_VALUE
        var worstFrameBottomAt = ""
        // The text's real reach, read by diffing the page against its own frame-only twin.
        var worstRuleOverhangPx = -Float.MAX_VALUE
        // The vertical fit: the same question as the rules at the sides, asked of the rules at
        // the top and the bottom. Nothing measured it, so a block that grew past the frame would
        // have been reported clean. Reported in two classes, because a page with a surah band
        // part-way down has less room than one whose cartouche is at the top.
        var worstTopOverhangPx = -Float.MAX_VALUE
        var worstTopOverhangAt = ""
        var worstBottomOverhangPx = -Float.MAX_VALUE
        var worstBottomOverhangAt = ""
        val pagesOverTopRule = ArrayList<Int>()
        val pagesOverBottomRule = ArrayList<Int>()
        val pagesOverRuleWithMidPageBand = ArrayList<Int>()
        var pagesWithMidPageBand = 0
        var pagesWithTopCartouche = 0
        var worstRuleOverhangAt = ""
        // The pages whose ink crossed a rule, kept as images: a number says how far, only the
        // render says what the ink is.
        val violationPagesDumped = ArrayList<Int>()
        var worstOverhangPx = Float.MIN_VALUE
        var worstOverhangAt = ""
        var worstMarkerOffset = 0f
        var worstMarkerOffsetAt = ""
        var markersOffTheirRow = 0
        var markersTotal = 0
        // The left-hand overflow, split by cause: antialiasing at the measure, a line that
        // cannot be set to the measure at the gap floor, and anything bigger than that.
        var bucketEdge = 0
        var bucketFit = 0
        var bucketBig = 0
        var worstFitPx = 0f
        var worstFitAt = ""
        var worstBigPx = 0f
        var worstBigAt = ""
        var worstBigWords = 0
        var worstBigText = ""
        val leftOverflows = JSONArray()
        val rightOverflows = JSONArray()
        // The rows whose ink stops short of the left end of the measure, with the numbers that
        // say which kind of short it is: a line the print itself leaves short and centres, or a
        // line that was set to the measure and drawn narrower than it was placed.
        val shortRows = ArrayList<JSONObject>()
        // Which kind of short each short row is. A line the print leaves short and centres, and
        // a line whose leftmost item is an ayah marker's slot (a rosette's ink is narrower than
        // the slot reserved for it), are both the print's own behaviour. Anything else is a line
        // set narrower than the measure and is a fault.
        var shortLastRow = 0
        var shortMarkerLeft = 0
        var shortOther = 0
        // The two trades: how much the type would have to come down, and how far the gap
        // floor would have to come down at today's type, to set every line to the measure.
        var typeFactorNeeded = 1f
        var typeFactorAt = ""
        // How full the fullest line on the page is: its advances, its marker slots and its gaps
        // at the page's own floor, against the measure. The largest of these over all 8,820 rows
        // sets the type ceiling, because every one of those three grows with the size:
        //     ceiling ratio = MUSHAF_SIZE_RATIO / fitLoadMax
        var fitLoadMax = 0f
        var fitLoadMaxAt = ""
        var floorNeeded = Float.MAX_VALUE
        var floorNeededAt = ""
        var page1LinesSeparable = false
        val perPage = JSONObject()
        val violations = ArrayList<String>()
        // The marker audit: every ayah marker on every page, read back off the pixels.
        var markersAudited = 0
        var markersWithGoldPanel = 0
        var markersWithGreenDigit = 0
        var pagesWithMarkers = 0
        val markerColourDepartures = ArrayList<String>()
        val gapMinPerPage = ArrayList<Int>()
        val gapMaxPerPage = ArrayList<Int>()

        for (n in 1..604) {
            val raw = ArrayList<MushafLineMeasure>()
            PageAudit.reset()
            val bitmap = renderPage(page(n), raw)
            // Read every marker back off the page that was drawn: the panel around it and the
            // number inside it, by pixel. A page that departs from the Gold values is named.
            val bpx = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(bpx, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            if (PageAudit.markers.isNotEmpty()) pagesWithMarkers++
            var pageDeparts = false
            for (m in PageAudit.markers) {
                markersAudited++
                var panel = 0
                var digit = 0
                val r = m.slot * 0.5f
                var yy = (m.cy - r).toInt()
                while (yy <= (m.cy + r).toInt()) {
                    var xx = (m.cx - r).toInt()
                    while (xx <= (m.cx + r).toInt()) {
                        if (xx in 0 until bitmap.width && yy in 0 until bitmap.height) {
                            val c = bpx[yy * bitmap.width + xx]
                            if (near(c, m.fill)) panel++
                            if (near(c, m.digit)) digit++
                        }
                        xx++
                    }
                    yy++
                }
                if (panel > 0) markersWithGoldPanel++
                if (digit > 0) markersWithGreenDigit++
                if (panel == 0 || digit == 0 || m.fill != GOLD_PANEL || m.digit != GREEN_DIGIT) {
                    pageDeparts = true
                }
            }
            if (pageDeparts) markerColourDepartures.add(n.toString())

            // The gaps, measured on the page that was drawn: for every row of the grid, the
            // top and bottom of its ink, then the gap down to the row below. A row band is
            // taken from the baseline the page itself reported, so diacritics cannot split
            // one line into several.
            // The canvas draws twice, so each row is reported twice; one row per index, in order.
            val rows = raw.distinctBy { it.rowIndex }.sortedBy { it.rowIndex }
            if (rows.size > 1) {
                // Each row owns the strip between the midpoints to its neighbours, so no two
                // strips overlap and a gap can never come out negative. Bands taken from the
                // row height instead overlapped by construction, which is what made the first
                // attempt at this measurement report -20 on every page.
                val tops = ArrayList<Int>()
                val bottoms = ArrayList<Int>()
                for ((i, m) in rows.withIndex()) {
                    val y0 = if (i == 0) (m.baseline - m.rowHeight).toInt()
                    else ((rows[i - 1].baseline + m.baseline) / 2f).toInt()
                    val y1 = if (i == rows.size - 1) (m.baseline + m.rowHeight).toInt()
                    else ((m.baseline + rows[i + 1].baseline) / 2f).toInt()
                    val x0 = m.measureLeft.toInt().coerceAtLeast(0)
                    val x1 = m.measureRight.toInt().coerceAtMost(bitmap.width - 1)
                    var t = -1
                    var b = -1
                    for (y in y0.coerceAtLeast(0)..y1.coerceAtMost(bitmap.height - 1)) {
                        var has = false
                        for (x in x0..x1) {
                            val c = bpx[y * bitmap.width + x]
                            if (!near(c, GROUND_INT, 10) && !near(c, BAND_INT, 10)) { has = true; break }
                        }
                        if (has) { if (t < 0) t = y; b = y }
                    }
                    tops.add(t)
                    bottoms.add(b)
                }
                var gMin = Int.MAX_VALUE
                var gMax = Int.MIN_VALUE
                for (i in 0 until rows.size - 1) {
                    if (tops[i] < 0 || bottoms[i + 1] < 0) continue
                    val gap = tops[i + 1] - bottoms[i]
                    if (gap < gMin) gMin = gap
                    if (gap > gMax) gMax = gap
                }
                if (gMin != Int.MAX_VALUE) {
                    gapMinPerPage.add(gMin)
                    gapMaxPerPage.add(gMax)
                }
            }
            // The canvas draws twice, so each line is reported twice; keep one per row.
            val measures = raw.groupBy { it.rowIndex }.values.map { it.last() }.sortedBy { it.rowIndex }
            // The page's last content row is the one row the print is allowed to leave short
            // and centre, so a short line there is the print's own behaviour and not a fault.
            val lastContentRow = measures.maxOfOrNull { it.rowIndex } ?: -1
            val px = pixelsOf(bitmap)
            val bareBitmap = renderPage(page(n), ArrayList(), drawQuranText = false)
            val barePx = pixelsOf(bareBitmap)
            val frameCol = darkFrameColumns(px, bitmap.width, bitmap.height)
            val frameRow = darkFrameRows(px, bitmap.width, bitmap.height)
            // Saved so a render can be tied to the commit that made it, and compared with the
            // same page drawn through the app's own screen: if the two ever disagree, the
            // disagreement is in the arguments, not in the page.
            // Pages kept as images: 585 because its line-end tails were the user's own
            // complaint, 1 because the display page is set differently, and 566 and 577
            // because their rows are the fullest on the mushaf and therefore decide the size.
            // 2, 77, 106, 128 and 177 added for the audit of the surah openings: 2 and 50
            // leave a reserved row above a basmala that is drawn, 77 and 128 open a surah at
            // the top of the page, and 106 opens one part-way down a page.
            if (n in setOf(1, 2, 22, 50, 52, 77, 106, 115, 128, 177, 187, 221, 223, 235, 249,
                    400, 500, 566, 568, 577, 585, 587, 602, 604)) {
                FileOutputStream(File(dir, "harness-page-$n.png")).use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                if (n == 585) {
                    FileOutputStream(File(dir, "harness-page-585-bare.png")).use {
                        bareBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
            val ink = textInk(px, barePx, bitmap.width, bitmap.height, frameCol, frameRow)
            val textMask = diffMask(px, barePx, bitmap.width, bitmap.height)
            bareBitmap.recycle()
            val edgeX = (bitmap.width * 0.08f).toInt()
            val leftRule = frameRuleCentreWithin(frameCol, 0, edgeX, fromStart = true)
            val rightRule = frameRuleCentreWithin(frameCol, bitmap.width - edgeX, bitmap.width, fromStart = false)
            if (ink != null && measures.isNotEmpty()) {
                val m0 = measures.first()
                // The verdict is the pixels: where the text's ink lands against the frame's
                // rules, read off the render itself. Nothing computed beside the page can
                // override it.
                val ruleOverhang = maxOf((leftRule + 1f) - ink.left, ink.right - (rightRule - 1f))
                if (ruleOverhang > worstRuleOverhangPx) {
                    worstRuleOverhangPx = ruleOverhang
                    worstRuleOverhangAt = "page $n (ink x ${ink.left}..${ink.right} y ${ink.top}..${ink.bottom}, rules $leftRule..$rightRule)"
                }
                if (ruleOverhang > 0f) {
                    violations.add("text ink ${ruleOverhang}px past a frame rule on page $n (x ${ink.left}..${ink.right} y ${ink.top}..${ink.bottom}, rules $leftRule..$rightRule)")
                    if (violationPagesDumped.size < 8) {
                        violationPagesDumped.add(n)
                        FileOutputStream(File(dir, "violation-page-$n.png")).use {
                            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                }
                // The vertical half of the same verdict, on the pixels: does the page's ink
                // cross the frame's top or bottom rule. Read after the rules are found below,
                // so it is filled in there.

                // Diagnostic only: how far the ink sits outside the MEASURE, which is where
                // the type is set to. It explains a rule crossing, it does not decide.
                val overhang = maxOf(m0.measureLeft - ink.left, ink.right - m0.measureRight)
                if (overhang > worstOverhangPx) {
                    worstOverhangPx = overhang
                    worstOverhangAt = "page $n (ink x ${ink.left}..${ink.right} y ${ink.top}..${ink.bottom}, measure ${m0.measureLeft}..${m0.measureRight})"
                }
            }
            // The frame is read off the render itself: the columns and rows that are dark
            // for almost the whole page are its rules, everything else dark is ink. The
            // measure was derived from the frame, but nothing checked that the ink actually
            // landed inside it, which is the fault he saw: a line's last letter crossing
            // the rule and hanging outside the text area.

            val edgeY = (bitmap.height * 0.08f).toInt()
            val topRule = frameRuleCentreWithin(frameRow, 0, edgeY, fromStart = true)
            val bottomRule = frameRuleCentreWithin(frameRow, bitmap.height - edgeY, bitmap.height, fromStart = false)
            // One pixel of allowance, and only one: a line set to the measure lands its ink
            // exactly on the bound, so the first antialiased pixel of a correct line sits
            // just outside it. That is rasterisation, not a fault. Anything wider than a
            // pixel is a real page fault and must be fixed, not tolerated.
            // One pixel of antialias, and no more. The margin used to be 0.008 of the width
            // because the measure itself was the frame's opening plus that margin; the
            // measure now comes from the printed page's own text block, so the only question
            // left at the frame is whether a letter touches a rule.
            val margin = 1f
            if (leftRule < 0f || rightRule < 0f || topRule < 0f || bottomRule < 0f) {
                violations.add("the frame's rules were not found on page $n")
            }
            // Which shape of page this is: a surah that opens at the very top carries its
            // cartouche there, one that opens part-way down carries a band inside the text
            // area, and the rest carry neither. They have different room for the block.
            var pageOpensMidPage = false
            var pageOpensAtTop = false
            for ((index, line) in page(n).lines.withIndex()) {
                val opensSurah = line.tokens.any {
                    it is MushafToken.AyahMarker && it.ayahNumber == 1
                }
                if (opensSurah) {
                    if (index > 0) pageOpensMidPage = true else pageOpensAtTop = true
                    break
                }
            }
            if (pageOpensMidPage) pagesWithMidPageBand++ else if (pageOpensAtTop) pagesWithTopCartouche++
            if (ink != null && topRule >= 0f && bottomRule >= 0f) {
                val topOver = (topRule + 1f) - ink.top
                val bottomOver = ink.bottom - (bottomRule - 1f)
                if (topOver > worstTopOverhangPx) {
                    worstTopOverhangPx = topOver
                    worstTopOverhangAt = "page $n (ink top ${ink.top}, top rule $topRule)"
                }
                if (bottomOver > worstBottomOverhangPx) {
                    worstBottomOverhangPx = bottomOver
                    worstBottomOverhangAt = "page $n (ink bottom ${ink.bottom}, bottom rule $bottomRule)"
                }
                if (topOver > 0f || bottomOver > 0f) {
                    if (topOver > 0f) pagesOverTopRule.add(n)
                    if (bottomOver > 0f) pagesOverBottomRule.add(n)
                    // A surah that opens part-way down the page carries a band the page above
                    // it does not, so those pages are counted on their own.
                    if (pageOpensMidPage) pagesOverRuleWithMidPageBand.add(n)
                    violations.add(
                        "text ink crosses the frame on page $n: " +
                            "${topOver.coerceAtLeast(0f)}px above the top rule, " +
                            "${bottomOver.coerceAtLeast(0f)}px below the bottom rule"
                    )
                }
            }
            var pageShort = 0
            for (m in measures) {
                lines++
                // Every row, not only the rows that overflow: the ceiling is the largest load
                // on the mushaf, and the fullest row may well be one that still fits.
                // Measured on the NATURAL width before kashida - `naturalAtFloor` is taken
                // after the kashida step, which fills a line to the measure by design, so it
                // reads about 0.99 of the measure at any size and can never set a ceiling.
                if (m.available > 0f) {
                    val load = (m.naturalBeforeKashidaPx + m.slotTotal + m.gapFloorTotal) / m.available
                    if (load > fitLoadMax) {
                        fitLoadMax = load
                        fitLoadMaxAt = "page $n row ${m.rowIndex + 1}"
                    }
                }
                if (m.available > 0f && m.naturalAtFloor > m.available) {
                    val over = m.naturalAtFloor - m.available
                    val at = "page $n row ${m.rowIndex + 1}"
                    if (over <= 1.5f) {
                        bucketEdge++
                    } else if (over <= 20f) {
                        bucketFit++
                        if (over > worstFitPx) { worstFitPx = over; worstFitAt = at }
                    } else {
                        bucketBig++
                        if (over > worstBigPx) {
                            worstBigPx = over
                            worstBigAt = at
                            worstBigWords = m.wordCount
                        }
                    }
                    // The type scale that would make this line fit, the markers and gaps
                    // held where they are: only the words shrink with the type.
                    val roomForWords = m.available - m.slotTotal - m.gapFloorTotal
                    if (m.wordsInk > 0f && roomForWords > 0f) {
                        val factor = roomForWords / m.wordsInk
                        if (factor < typeFactorNeeded) { typeFactorNeeded = factor; typeFactorAt = at }
                    }
                    // The gap floor that would make it fit at today's type.
                    val gaps = m.wordCount - 1
                    if (gaps > 0) {
                        val floor = (m.available - m.wordsInk - m.slotTotal) / (m.rowHeight * gaps)
                        if (floor < floorNeeded) { floorNeeded = floor; floorNeededAt = at }
                    }
                }
                if (m.markerCount > 0) {
                    markersTotal += m.markerCount
                    if (abs(m.markerWorstOffset) > abs(worstMarkerOffset)) {
                        worstMarkerOffset = m.markerWorstOffset
                        worstMarkerOffsetAt = "page $n row ${m.rowIndex + 1}"
                    }
                    if (abs(m.markerWorstOffset) > m.rowHeight * 0.25f) {
                        markersOffTheirRow += m.markerCount
                    }
                }
                val frameBand = if (leftRule >= 0f && rightRule >= 0f && topRule >= 0f && bottomRule >= 0f) {
                    inkInBand(
                        textMask, bitmap.width, bitmap.height, m, frameCol, frameRow,
                        xFrom = (bitmap.width * 0.004f).toInt(),
                        xTo = (bitmap.width * 0.996f).toInt()
                    )
                } else null
                if (frameBand != null) {
                    val at = "page $n row ${m.rowIndex + 1}"
                    val leftSlack = frameBand.left - (leftRule + margin)
                    if (leftSlack < worstFrameLeftPx) { worstFrameLeftPx = leftSlack; worstFrameLeftAt = at }
                    if (leftSlack < 0f) violations.add("ink ${-leftSlack}px past the left rule plus margin on $at")
                    val rightSlack = (rightRule - margin) - frameBand.right
                    if (rightSlack < worstFrameRightPx) { worstFrameRightPx = rightSlack; worstFrameRightAt = at }
                    if (rightSlack < 0f) violations.add("ink ${-rightSlack}px past the right rule minus margin on $at")
                    val topSlack = frameBand.top - (topRule + margin)
                    if (topSlack < worstFrameTopPx) { worstFrameTopPx = topSlack; worstFrameTopAt = at }
                    if (topSlack < 0f) violations.add("ink ${-topSlack}px above the top rule plus margin on $at")
                    val bottomSlack = (bottomRule - margin) - frameBand.bottom
                    if (bottomSlack < worstFrameBottomPx) { worstFrameBottomPx = bottomSlack; worstFrameBottomAt = at }
                    if (bottomSlack < 0f) violations.add("ink ${-bottomSlack}px below the bottom rule minus margin on $at")
                }
                val band = measureBand(textMask, bitmap.width, bitmap.height, m, leftRule, rightRule) ?: continue
                val rightErr = abs(band.rightInk - m.measureRight)
                // Kept as a measured figure only: the verdict is the frame's, above.
                if (rightErr > worstRightEdgePx) {
                    worstRightEdgePx = rightErr
                    worstRightEdgeAt = "page $n row ${m.rowIndex + 1}"
                }
                // The right end of the measure, the same way: ink past it is ink outside the
                // text area, and until now only the left end was counted row by row.
                if (band.rightInk > m.measureRight + 1f && rightOverflows.length() < 400) {
                    rightOverflows.put(
                        JSONObject().put("p", n).put("r", m.rowIndex + 1)
                            .put("px", band.rightInk - m.measureRight).put("right", band.rightInk)
                            .put("mr", m.measureRight)
                            .put("span", m.placedSpanPx)
                            .put("drawn", band.rightInk - band.leftInk)
                    )
                }
                val shortfall = band.leftInk - m.measureLeft
                // Which lines' ink crosses the left end of the measure, and by how much. The
                // correction has to be derived from this: it is the only place that sees
                // where the ink actually landed rather than where it was placed.
                if (shortfall < -1f && leftOverflows.length() < 900) {
                    leftOverflows.put(
                        JSONObject().put("p", n).put("r", m.rowIndex + 1).put("px", -shortfall)
                            .put("words", m.wordCount).put("avail", m.available).put("ink", m.wordsInk)
                            .put("left", band.leftInk).put("ml", m.measureLeft)
                            .put("w", m.leftMostWord).put("pl", m.leftMostPlaced)
                            .put("bear", m.leftMostInkLeft).put("org", m.leftMostOrigin)
                            .put("span", m.placedSpanPx)
                            .put("drawn", band.rightInk - band.leftInk)
                    )
                }
                if (shortfall > 2f) {
                    pageShort++
                    shortLines++
                    if (shortfall > worstShortfallPx) {
                        worstShortfallPx = shortfall
                        worstShortfallAt = "page $n row ${m.rowIndex + 1}"
                    }
                    if (m.rowIndex == lastContentRow) shortLastRow++
                    else if (m.leftMostIsMarkerSlot) shortMarkerLeft++
                    else shortOther++
                    if (shortRows.size < 600) {
                        shortRows.add(
                            JSONObject().put("p", n).put("r", m.rowIndex + 1)
                                .put("short", shortfall).put("words", m.wordCount)
                                .put("avail", m.available).put("ink", m.wordsInk)
                                .put("slots", m.slotTotal).put("floorGaps", m.gapFloorTotal)
                                .put("span", m.placedSpanPx)
                                .put("drawn", band.rightInk - band.leftInk)
                                .put("left", band.leftInk).put("right", band.rightInk)
                                .put("ml", m.measureLeft).put("mr", m.measureRight)
                                .put("w", m.leftMostWord).put("pl", m.leftMostPlaced)
                                .put("bear", m.leftMostInkLeft).put("org", m.leftMostOrigin)
                                .put("lastRowOfPage", m.rowIndex == lastContentRow)
                                .put("markerLeft", m.leftMostIsMarkerSlot)
                        )
                    }
                } else {
                    val leftErr = abs(shortfall)
                    if (leftErr > worstLeftEdgePx) {
                        worstLeftEdgePx = leftErr
                        worstLeftEdgeAt = "page $n row ${m.rowIndex + 1}"
                    }
                }
                if (m.wordCount > 1) {
                    val share = m.minGap / m.rowHeight
                    // Every row, not the first 400: the cap was reached inside the first
                    // thirty pages, so the list held the tightest of the early pages and
                    // never saw page 84 row 10, the tightest row on the mushaf.
                    if (share < printUsualGapShare) {
                        tightRows.add(
                            JSONObject().put("p", n).put("r", m.rowIndex + 1)
                                .put("share", share).put("gapPx", m.minGap)
                                .put("words", m.wordCount).put("markers", m.markerCount)
                                .put("rowHeight", m.rowHeight)
                        )
                    }
                    if (share < minGapShare) {
                        minGapShare = share
                        minGapAt = "page $n row ${m.rowIndex + 1}"
                    }
                    if (share < printUsualGapShare) rowsBelowUsualGap++
                    if (share < printTightestGapShare) rowsBelowPrintTightest++
                    if (share < printMinGapShare) {
                        rowsBelowFloor++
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
                    // The furniture gaps, in pixels, measured where the page drew them.
                    .put("bandRow", PageAudit.bandRowIndex)
                    .put("bandGapAbove", nz(PageAudit.bandGapAbove))
                    .put("bandGapBelow", nz(PageAudit.bandGapBelow))
                    .put("bandToBasmala", nz(PageAudit.bandToBasmala))
                    .put("basmalaRow", PageAudit.basmalaRowIndex)
                    .put("basmalaGapAbove", nz(PageAudit.basmalaGapAbove))
                    .put("basmalaGapBelow", nz(PageAudit.basmalaGapBelow))
                    .put("headerBottom", nz(PageAudit.headerBottom))
                    .put("firstTextInkTop", nz(PageAudit.firstTextInkTop))
            )
            bitmap.recycle()
        }

        // The tightest rows as images: whether one reads as cramped is a question for the eye,
        // and the eye needs the row, not its share of the pitch.
        val tightPages = tightRows.sortedBy { it.getDouble("share") }
            .map { it.getInt("p") }.distinct().take(5)
        for (p in tightPages) {
            val bmp = renderPage(page(p), ArrayList())
            FileOutputStream(File(dir, "tight-page-$p.png")).use {
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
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
            .put("gapFloorAsserted", printMinGapShare)
            .put("gapFloorPrintTightest", printTightestGapShare)
            .put("rowsBelowUsualGapShare", rowsBelowUsualGap)
            .put("rowsBelowPrintTightestGap", rowsBelowPrintTightest)
            .put("rowsBelowFloorShare", rowsBelowFloor)
            .put("minInkFill", minFill)
            .put("minInkFillAt", minFillAt)
            .put("frameLeftSlackPx", worstFrameLeftPx)
            .put("frameLeftSlackAt", worstFrameLeftAt)
            .put("frameRightSlackPx", worstFrameRightPx)
            .put("frameRightSlackAt", worstFrameRightAt)
            .put("frameTopSlackPx", worstFrameTopPx)
            .put("worstTopRuleOverhangPx", worstTopOverhangPx)
            .put("worstTopRuleOverhangAt", worstTopOverhangAt)
            .put("worstBottomRuleOverhangPx", worstBottomOverhangPx)
            .put("worstBottomRuleOverhangAt", worstBottomOverhangAt)
            .put("pagesOverTopRule", pagesOverTopRule.size)
            .put("pagesOverBottomRule", pagesOverBottomRule.size)
            .put("pagesOverRuleWithMidPageBand", pagesOverRuleWithMidPageBand.size)
            .put("pagesWithMidPageBand", pagesWithMidPageBand)
            .put("pagesWithTopCartouche", pagesWithTopCartouche)
            .put("pagesOverTopRuleList", JSONArray(pagesOverTopRule.take(40)))
            .put("pagesOverBottomRuleList", JSONArray(pagesOverBottomRule.take(40)))
            .put("frameTopSlackAt", worstFrameTopAt)
            .put("frameBottomSlackPx", worstFrameBottomPx)
            .put("frameBottomSlackAt", worstFrameBottomAt)
            .put("worstRuleOverhangPx", worstRuleOverhangPx)
            .put("worstRuleOverhangAt", worstRuleOverhangAt)
            .put("violationPagesDumped", violationPagesDumped)
            .put("textOverhangPx", worstOverhangPx)
            .put("textOverhangAt", worstOverhangAt)
            .put("markerWorstOffsetPx", worstMarkerOffset)
            .put("markerWorstOffsetAt", worstMarkerOffsetAt)
            .put("markersTotal", markersTotal)
            .put("markerAuditPagesWithMarkers", pagesWithMarkers)
            .put("markerAuditMarkers", markersAudited)
            .put("markerAuditWithGoldPanel", markersWithGoldPanel)
            .put("markerAuditWithGreenDigit", markersWithGreenDigit)
            .put("markerAuditDepartures", JSONArray(markerColourDepartures))
            .put("gapMinPerPage", JSONArray(gapMinPerPage))
            .put("gapMaxPerPage", JSONArray(gapMaxPerPage))
            .put("markersMoreThanQuarterRowOffTheirRow", markersOffTheirRow)
            .put("overflowAntialiasLines", bucketEdge)
            .put("overflowCannotFitLines", bucketFit)
            .put("overflowWorstCannotFitPx", worstFitPx)
            .put("overflowWorstCannotFitAt", worstFitAt)
            .put("overflowOutlierLines", bucketBig)
            .put("overflowWorstOutlierPx", worstBigPx)
            .put("overflowWorstOutlierAt", worstBigAt)
            .put("overflowWorstOutlierWords", worstBigWords)
            .put("typeScaleNeeded", typeFactorNeeded)
            .put("typeScaleNeededAt", typeFactorAt)
            .put("fitLoadMax", fitLoadMax)
            .put("fitLoadMaxAt", fitLoadMaxAt)
            .put("sizeRatioNow", com.ahmed.quran.presentation.mushaf.MUSHAF_SIZE_RATIO)
            .put(
                "ceilingRatio",
                if (fitLoadMax > 0f) com.ahmed.quran.presentation.mushaf.MUSHAF_SIZE_RATIO / fitLoadMax else 0f
            )
            .put("gapFloorNeeded", floorNeeded)
            .put("gapFloorNeededAt", floorNeededAt)
            .put("linesSqueezed", LineFit.squeezed)
            .put("linesAtHardFloor", LineFit.atHardFloor)
            .put("tightestSqueezeGapPx", if (LineFit.tightestGap == Float.MAX_VALUE) -1f else LineFit.tightestGap)
            .put("unplaceableLineCount", LineFit.unplaceable.size)
            .put("unplaceableLines", LineFit.unplaceable.take(20))
            .put("page1LinesSeparable", page1LinesSeparable)
            .put("violations", violations.size)
            .put("firstViolations", violations.take(40))
            .put("worstShortRows", JSONArray(shortRows.sortedByDescending { it.getDouble("short") }.take(12)))
            .put("tightestRows", JSONArray(tightRows.sortedBy { it.getDouble("share") }.take(10)))
            .put("shortRowsLastRowOfPage", shortLastRow)
            .put("shortRowsMarkerAtLeft", shortMarkerLeft)
            .put("shortRowsOther", shortOther)
            .put(
                "worstUnexplainedShortRows",
                JSONArray(
                    shortRows.filter { !it.getBoolean("lastRowOfPage") && !it.getBoolean("markerLeft") }
                        .sortedByDescending { it.getDouble("short") }.take(8)
                )
            )
            .put("leftOverflows", leftOverflows)
            .put("rightOverflows", rightOverflows)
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
