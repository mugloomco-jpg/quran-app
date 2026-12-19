package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.data.mushaf.MushafPageRepositoryImpl
import com.ahmed.quran.core.DefaultAppDispatchers
import com.ahmed.quran.presentation.mushaf.MushafPageView
import com.ahmed.quran.presentation.mushaf.PagePalette
import com.ahmed.quran.presentation.mushaf.allAyahCounts
import com.ahmed.quran.presentation.mushaf.allSurahNames
import com.ahmed.quran.presentation.mushaf.juzOf
import com.ahmed.quran.presentation.mushaf.openingSurahOf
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
            val bitmap = render(zoom)
            FileOutputStream(File(dir, "zoom-${(zoom * 100).toInt()}.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private fun render(zoom: Float): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val page: MushafPage = MushafRepository.pages(activity).first()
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
}
