package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.data.mushaf.MushafPageRepositoryImpl
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.core.DefaultAppDispatchers
import org.json.JSONObject
import com.ahmed.quran.presentation.mushaf.MushafPageView
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranTheme
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

/**
 * The page at two zooms, drawn by the app's own renderer.
 *
 * The reader zooms by scaling the page with a graphicsLayer, so this draws page 1 inside the
 * same scale the reader applies - once at a hundred percent, once at a hundred and fifty -
 * and writes both to build/screenshots. The images are the proof that a zoom change is
 * visible on the page, not only a number in the state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class MushafZoomImageTest {

    @Test
    fun pageOneAtHundredAndAtHundredAndFifty() {
        val dir = File("build/screenshots").apply { mkdirs() }
        for (zoom in listOf(1f, 1.5f)) {
            val bitmap = render(zoom, Offset.Zero)
            FileOutputStream(File(dir, "zoom-${(zoom * 100).toInt()}.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        // The same page at 150%, dragged to the top-left corner and to the bottom-right: the
        // two edges a reader could not reach before panning existed.
        val w = 411f * 3f
        val h = 891f * 3f
        for ((name, sign) in listOf("pan-topleft" to -1f, "pan-bottomright" to 1f)) {
            val bitmap = render(1.5f, Offset(sign * w * 0.25f, sign * h * 0.25f))
            FileOutputStream(File(dir, "$name.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private fun render(zoom: Float, offset: Offset): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val page: MushafPage = runBlocking {
            MushafPageRepositoryImpl(RuntimeEnvironment.getApplication(), DefaultAppDispatchers).page(1)
        }
        val view = ComposeView(activity).apply {
            setContent {
                QuranTheme {
                    Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        ) {
                            MushafPageView(
                                page = page,
                                palette = PagePalette.Gold,
                                surah = openingSurahOf(page),
                                juz = juzOf(page.number),
                                surahNames = allSurahNames(),
                                ayahCounts = allAyahCounts()
                            )
                        }
                    }
                }
            }
        }
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        val heightPx = (891 * density).toInt()
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(widthPx, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(heightPx, android.view.View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private fun surahsJson(): org.json.JSONArray {
        val raw = RuntimeEnvironment.getApplication().assets.open("quran/quran.json")
            .bufferedReader().use { it.readText() }
        return JSONObject(raw).getJSONArray("surahs")
    }

    private fun openingSurahOf(page: MushafPage): Surah? {
        val number = com.ahmed.quran.presentation.mushaf.openingSurahOf(page.lines) ?: return null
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

    private fun allSurahNames(): Map<Int, String> {
        val arr = surahsJson()
        val out = HashMap<Int, String>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            out[s.getInt("number")] = s.getString("name")
        }
        return out
    }

    private fun allAyahCounts(): Map<Int, Int> {
        val arr = surahsJson()
        val out = HashMap<Int, Int>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            out[s.getInt("number")] = s.getJSONArray("ayahs").length()
        }
        return out
    }
}
