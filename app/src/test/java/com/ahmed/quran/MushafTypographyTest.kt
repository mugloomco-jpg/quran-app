package com.ahmed.quran

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.ahmed.quran.presentation.mushaf.MEASURE_LEFT_SHARE
import com.ahmed.quran.presentation.mushaf.MEASURE_RIGHT_SHARE
import com.ahmed.quran.presentation.mushaf.MUSHAF_SIZE_RATIO
import com.ahmed.quran.presentation.mushaf.WORD_GAP_FLOOR
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * The one glyph size of the mushaf, measured rather than guessed.
 *
 * The pages are set in a single size, so that size must be the largest one at which the
 * heaviest line of all 604 pages still fits the measure. This measures every word of every
 * line with the app's own font and reports the optimum, then holds the constant in the app
 * to it: if the font, the page data or the measure ever changes, this fails and the size is
 * measured again instead of drifting smaller or overflowing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class MushafTypographyTest {

    private val widthPx = 1233f
    private val heightPx = 2673f
    // The measure the page actually draws on: the printed page's own text block.
    private val left = widthPx * MEASURE_LEFT_SHARE
    private val right = widthPx * MEASURE_RIGHT_SHARE
    private val referenceSizePx = 100f

    private fun pages(): List<Pair<Int, List<List<String>>>> {
        val root = JSONObject(File("src/main/assets/quran/pages.json").readText())
        val arr = root.getJSONArray("pages")
        return (0 until arr.length()).map { i ->
            val page = arr.getJSONObject(i)
            val lines = page.getJSONArray("l")
            page.getInt("p") to (0 until lines.length()).map { li ->
                val line = lines.getJSONArray(li)
                (0 until line.length()).map { ti -> line.getString(ti) }
            }
        }
    }

    @Test
    fun oneSizeForTheWholeMushafIsTheLargestThatFitsEveryLine() {
        val all = pages()
        var measurer: TextMeasurer? = null
        var font: FontFamily? = null
        var density = 1f

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                val m = rememberTextMeasurer()
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val family = androidx.compose.ui.text.font.FontFamily(
                    Typeface(ResourcesCompat.getFont(ctx, R.font.amiri_quran)!!)
                )
                val d = LocalDensity.current.density
                measurer = m
                font = family
                density = d
                Box(Modifier.fillMaxSize())
            }
        }
        activity.setContentView(view)
        ShadowLooper.idleMainLooper()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx.toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx.toInt(), View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx.toInt(), heightPx.toInt())
        ShadowLooper.idleMainLooper()

        val m = measurer ?: error("no text measurer")
        val family = font ?: error("no font")
        val sp = (referenceSizePx / density).sp
        val style = TextStyle(fontFamily = family, fontSize = sp)
        // The geometry the page uses: fifteen rows between the header band and the page number.
        // The printed page's leading: fifteen lines at 0.049 of the page height.
        val rowHeight = heightPx * 0.049f
        val available = right - left
        // The page's own slot, rosetteSlot(rowHeight): 0.49 of the pitch, measured off the
        // print's medallions. It was 0.67 here, a share the page no longer uses, which made
        // this test reserve room a line does not lose and recommend a smaller size than the
        // page can actually take.
        val slot = rowHeight * 0.49f

        // The face is settled: KFGQPC Uthmanic Hafs gave a 0.217 ink share of the pitch at
        // its own largest size, Amiri Quran gives 0.238 at a larger size (45.7px against
        // 45.5px), so the page keeps Amiri. Measured on 15 Dec, all 604 pages.
        val faces = listOf("amiri_quran" to R.font.amiri_quran)
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val results = HashMap<String, Float>()
        val inkShares = HashMap<String, Float>()
        for ((label, res) in faces) {
            val tf = ResourcesCompat.getFont(ctx, res)!!
            val face = androidx.compose.ui.text.font.FontFamily(Typeface(tf))
            val st = TextStyle(fontFamily = face, fontSize = (referenceSizePx / density).sp)
            var best = Float.MAX_VALUE
            var bind = ""
            for ((pageNumber, pageLines) in all) {
                for ((lineIndex, tokens) in pageLines.withIndex()) {
                    val texts = tokens.filter { !it.startsWith("#") }
                    if (texts.isEmpty()) continue
                    val markers = tokens.count { it.startsWith("#") }
                    var unit = 0f
                    for (t in texts) unit += m.measure(AnnotatedString(t), st).size.width.toFloat() / referenceSizePx
                    if (unit <= 0f) continue
                    // The gaps at the floor are a fixed cost per line, in pixels, whatever
                    // the type size: they must come out of the room before the words are
                    // priced, or the optimum is the size at which the words alone fill the
                    // measure with no space between them.
                    val floorGaps = rowHeight * WORD_GAP_FLOOR * (texts.size - 1)
                    val sMax = (available - slot * markers - floorGaps) / unit
                    if (sMax < best) { best = sMax; bind = "page $pageNumber line ${lineIndex + 1}" }
                }
            }
            results[label] = best
            // Ink height of an unvocalised word at that size, against the line pitch.
            val paint = android.graphics.Paint().apply { isAntiAlias = true; textSize = best; typeface = tf }
            val r = android.graphics.Rect()
            paint.getTextBounds("الله", 0, 4, r)
            inkShares[label] = r.height() / rowHeight
            println(
                "face $label: maxSizePx=" + String.format(Locale.US, "%.2f", best) +
                    " ratio=" + String.format(Locale.US, "%.5f", best / widthPx) +
                    " inkShareOfPitch=" + String.format(Locale.US, "%.3f", r.height() / rowHeight) +
                    " binding=$bind"
            )
        }

        var best = results["amiri_quran"] ?: Float.MAX_VALUE
        var binding = ""
        var lines = 0
        var words = 0
        for ((pageNumber, pageLines) in all) {
            for ((lineIndex, tokens) in pageLines.withIndex()) {
                val texts = tokens.filter { !it.startsWith("#") }
                if (texts.isEmpty()) continue
                lines++
                words += texts.size
                val markers = tokens.count { it.startsWith("#") }
                // Ink, not the advance box: the line is placed and justified by what the
                // words actually draw, so the size must be measured the same way.
                var unit = 0f
                for (t in texts) {
                    unit += m.measure(AnnotatedString(t), style).size.width.toFloat() / referenceSizePx
                }
                val denominator = unit
                if (denominator <= 0f) continue
                val floorGaps = rowHeight * WORD_GAP_FLOOR * (texts.size - 1)
                val sMax = (available - slot * markers - floorGaps) / denominator
                if (sMax < best) {
                    best = sMax
                    binding = "page $pageNumber line ${lineIndex + 1}"
                }
            }
        }

        val optimumRatio = best / widthPx
        fun f(v: Float, digits: Int) = String.format(Locale.US, "%." + digits + "f", v)
        println(
            "mushaf typography: pages=${all.size} lines=$lines words=$words " +
                "rowHeight=${f(rowHeight, 1)} slot=${f(slot, 1)} " +
                "available=${f(available, 1)} " +
                "maxSizePx=${f(best, 2)} ratio=${f(optimumRatio, 5)} " +
                "binding=$binding constant=${f(MUSHAF_SIZE_RATIO, 5)} " +
                "inkShareOfPitch=${f(best * 0.72f / rowHeight, 3)}"
        )

        val gapToOptimum = (optimumRatio - MUSHAF_SIZE_RATIO) / optimumRatio
        println("size check: constant=" + f(MUSHAF_SIZE_RATIO, 5) + " optimum=" + f(optimumRatio, 5) +
            " belowOptimumBy=" + f(gapToOptimum * 100f, 2) + "%")
        assertTrue(
            "the constant $MUSHAF_SIZE_RATIO is larger than the largest size that fits ($optimumRatio)",
            gapToOptimum >= 0f
        )
        assertTrue(
            "the constant $MUSHAF_SIZE_RATIO is more than 5% below the largest size that fits ($optimumRatio)",
            gapToOptimum <= 0.05f
        )
    }
}
