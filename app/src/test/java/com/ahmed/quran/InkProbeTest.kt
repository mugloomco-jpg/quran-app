package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.res.ResourcesCompat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.Locale

/**
 * How far a word's ink runs past the box the text engine reports for it.
 *
 * This draws a few words at known positions and reads the pixels back, so the page can
 * place lines by ink with measured numbers instead of an assumption. It is a diagnostic:
 * it prints the three widths (advance, per-character union, actual ink) for each word.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class InkProbeTest {

    private val sizePx = 45.7f
    private val canvasW = 1200
    private val canvasH = 300
    private val originX = 400f
    private val baselineY = 200f

    private val samples = listOf(
        "بِسْمِ", "ٱللَّهِ", "ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ", "يَعْمَلُونَ", "أَنصَارًا", "وَلَا"
    )

    @Test
    fun inkAgainstAdvanceAndCharacterBoxes() {
        var measurer: TextMeasurer? = null
        var font: FontFamily? = null
        var density = 1f
        var bitmap: Bitmap? = null

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                val m = rememberTextMeasurer()
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val family = FontFamily(Typeface(ResourcesCompat.getFont(ctx, R.font.amiri_quran)!!))
                measurer = m
                font = family
                density = LocalDensity.current.density
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val style = TextStyle(fontFamily = family, fontSize = (sizePx / density).sp)
                        var y = baselineY
                        for (s in samples) {
                            val lay = m.measure(AnnotatedString(s), style)
                            drawText(lay, topLeft = Offset(originX, y - lay.firstBaseline))
                            y += 40f
                        }
                    }
                )
            }
        }
        activity.setContentView(view)
        ShadowLooper.idleMainLooper()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(canvasW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(canvasH, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, canvasW, canvasH)
        ShadowLooper.idleMainLooper()
        val bmp = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        bitmap = bmp

        val m = measurer!!
        val family = font!!
        val style = TextStyle(fontFamily = family, fontSize = (sizePx / density).sp)
        val px = bitmap!!
        fun f(v: Float) = String.format(Locale.US, "%.1f", v)
        var y = baselineY.toInt()
        for (s in samples) {
            val lay = m.measure(AnnotatedString(s), style)
            var l = Float.MAX_VALUE; var r = -Float.MAX_VALUE
            for (i in 0 until s.length) {
                val box = lay.getBoundingBox(i)
                if (box.right <= box.left && box.bottom <= box.top) continue
                l = minOf(l, box.left); r = maxOf(r, box.right)
            }
            // Actual ink of this word in the rendered bitmap.
            var inkL = Int.MAX_VALUE; var inkR = Int.MIN_VALUE
            for (yy in (y - 35) until (y + 5)) {
                if (yy < 0 || yy >= canvasH) continue
                for (xx in 0 until canvasW) {
                    val p = px.getPixel(xx, yy)
                    val rr = (p shr 16) and 0xFF; val gg = (p shr 8) and 0xFF; val bb = p and 0xFF
                    if (rr < 110 && gg < 110 && bb < 110) {
                        if (xx < inkL) inkL = xx
                        if (xx > inkR) inkR = xx
                    }
                }
            }
            println(
                "inkprobe \"$s\": advance=${f(lay.size.width.toFloat())} " +
                    "charUnion=[${f(l)},${f(r)}] width=${f(r - l)} " +
                    "bitmapInk=[${inkL - originX.toInt()},${inkR - originX.toInt()}] width=${inkR - inkL + 1}"
            )
            y += 40
        }
    }
}
