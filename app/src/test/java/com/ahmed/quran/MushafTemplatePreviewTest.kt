package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import com.ahmed.quran.core.DefaultAppDispatchers
import com.ahmed.quran.data.mushaf.MushafPageRepositoryImpl
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.domain.model.MushafToken
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.presentation.mushaf.MushafPageView
import com.ahmed.quran.presentation.mushaf.PageFurniture
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranTheme
import java.io.File
import java.io.FileOutputStream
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
 * Five Ottoman page templates, rendered on the same two pages so the reader can compare like with
 * like.
 *
 * What the test varies is the page's dress: the frame, the header band and the ayah medallion, plus
 * the palette each one is set on. Everything the page's text depends on - the measure, the rows,
 * the type size, the line breaks, the ayah number's size - is passed through untouched, so the two
 * renders of a page differ in the furniture and in nothing else. Page 1 is the display page; page
 * 221 is a dense working page carrying three-digit ayah numbers, which is where a medallion's
 * treatment shows whether it can hold a number legibly.
 *
 * Nothing here is wired into the book: the templates exist as a choice for the reader to make.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class MushafTemplatePreviewTest {

    private data class Template(
        val slug: String,
        val name: String,
        val furniture: PageFurniture,
        val palette: PagePalette
    )

    /**
     * The illuminated frontispiece of a deluxe Ottoman mushaf: warm ivory paper, a gold band worked
     * with a chain of rosettes, a gold rule inside it and a medallion at each corner.
     */
    private val zahriye = Template(
        slug = "1-zahriye",
        name = "Zahriye - illuminated frontispiece",
        furniture = PageFurniture.Zahriye,
        palette = PagePalette(
            ground = Color(0xFFF6EEDC),
            groundGrain = Color(0xFFD8C49A),
            ink = Color(0xFF241C12),
            frameOuter = Color(0xFF8A6A2A),
            frameInner = Color(0xFFB08A3A),
            band = Color(0xFFD9B96A),
            bandEdge = Color(0xFF6E4F16),
            bandInk = Color(0xFF3A2708),
            marker = Color(0xFF8A6520),
            pageNumber = Color(0xFF3A2708)
        )
    )

    /**
     * The red-ruled working mushaf: plain paper, one red rule round the text and a red hairline
     * inside it, the names set in red, and the ayah number in a red ring.
     */
    private val mistara = Template(
        slug = "2-mistara",
        name = "Mistara - red-ruled working mushaf",
        furniture = PageFurniture.Mistara,
        palette = PagePalette(
            ground = Color(0xFFFBF8F1),
            groundGrain = Color(0xFFE6DCC8),
            ink = Color(0xFF1B1B1B),
            frameOuter = Color(0xFFB3261E),
            frameInner = Color(0xFFC0392B),
            band = Color(0xFFFBF8F1),
            bandEdge = Color(0xFFB3261E),
            bandInk = Color(0xFFB3261E),
            marker = Color(0xFFB3261E),
            pageNumber = Color(0xFFB3261E)
        )
    )

    /**
     * Ottoman lacquer: a dark ground band worked in gold, a gold rule each side, gold corner
     * pieces, and the ayah number in a gold rosette.
     */
    private val lacquer = Template(
        slug = "3-lacquer",
        name = "Lacquer - gold on lacquer binding",
        furniture = PageFurniture.Lacquer,
        palette = PagePalette(
            ground = Color(0xFFF3E7CF),
            groundGrain = Color(0xFFD5C39C),
            ink = Color(0xFF20180F),
            frameOuter = Color(0xFFC9A227),
            frameInner = Color(0xFFE0C060),
            band = Color(0xFF14100E),
            bandEdge = Color(0xFFC9A227),
            bandInk = Color(0xFFF0D488),
            marker = Color(0xFFC9A227),
            pageNumber = Color(0xFFC9A227)
        )
    )

    /**
     * The restrained modern revival: two gold hairlines round the text, no band, no chain, no
     * corner pieces, the surah's name alone over a hairline, and a gold lozenge for the number.
     */
    private val revival = Template(
        slug = "4-revival",
        name = "Revival - restrained modern Ottoman",
        furniture = PageFurniture.Revival,
        palette = PagePalette(
            ground = Color(0xFFFAF7F0),
            groundGrain = Color(0xFFE2DAC8),
            ink = Color(0xFF2A2A28),
            frameOuter = Color(0xFFA08A5E),
            frameInner = Color(0xFFC6B48A),
            band = Color(0xFFEFE9DC),
            bandEdge = Color(0xFFA08A5E),
            bandInk = Color(0xFF4A4234),
            marker = Color(0xFF9C8552),
            pageNumber = Color(0xFF6E6350)
        )
    )

    /**
     * The surah head taken seriously: a plain ruled frame, and the page's illumination spent on a
     * lobed gold shamsa at the top holding the surah's name.
     */
    private val surahHead = Template(
        slug = "5-surah-head",
        name = "Surah head - illuminated band",
        furniture = PageFurniture.SurahHead,
        palette = PagePalette(
            ground = Color(0xFFF7F0DF),
            groundGrain = Color(0xFFDAC9A4),
            ink = Color(0xFF241C12),
            frameOuter = Color(0xFF7A5E1E),
            frameInner = Color(0xFFA98B3E),
            band = Color(0xFFE8CE8A),
            bandEdge = Color(0xFF7A5E1E),
            bandInk = Color(0xFF3B2A0C),
            marker = Color(0xFF8A6520),
            pageNumber = Color(0xFF3B2A0C)
        )
    )

    private val templates = listOf(zahriye, mistara, lacquer, revival, surahHead)

    @Test
    fun fiveOttomanTemplatesOnTheSameTwoPages() {
        val dir = File("build/screenshots").apply { mkdirs() }
        // Page 1 for the first look at each dress, page 221 for the same dress on a dense working
        // page whose ayah numbers run to three digits.
        for (number in listOf(1, 221)) {
            val p = page(number)
            for (t in templates) {
                val bitmap = render(p, t)
                val name = "template-${t.slug}-page-$number.png"
                FileOutputStream(File(dir, name)).use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                // A page that came out blank would be a silent failure of the whole preview, so
                // the render is checked for ink before it is written.
                val ink = inkPixels(bitmap)
                assertTrue("$name rendered $ink ink pixels", ink > 2000)
                bitmap.recycle()
            }
        }
    }

    private fun render(page: MushafPage, template: Template): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                QuranTheme {
                    Box(Modifier.fillMaxSize().background(template.palette.ground)) {
                        MushafPageView(
                            page = page,
                            palette = template.palette,
                            surah = openingSurahOf(page),
                            juz = juzOf(page.number),
                            surahNames = allSurahNames(),
                            ayahCounts = allAyahCounts(),
                            furniture = template.furniture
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
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        return bitmap
    }

    private fun inkPixels(bitmap: Bitmap): Int {
        var count = 0
        val step = 3
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val c = bitmap.getPixel(x, y)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                if (r + g + b < 600) count++
                x += step
            }
            y += step
        }
        return count
    }

    private fun page(number: Int): MushafPage = runBlocking {
        MushafPageRepositoryImpl(RuntimeEnvironment.getApplication(), DefaultAppDispatchers).page(number)
    }

    /** The surah the page opens, found the way the screen finds it. */
    private fun openingSurahOf(page: MushafPage): Surah? {
        val number = page.startingSurahs.firstOrNull()
            ?: page.lines.asSequence()
                .flatMap { it.tokens.asSequence() }
                .filterIsInstance<MushafToken.AyahMarker>()
                .firstOrNull()?.surahNumber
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

    private var surahNamesCache: Map<Int, String>? = null
    private var ayahCountsCache: Map<Int, Int>? = null

    private fun surahsJson(): JSONArray {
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
}
