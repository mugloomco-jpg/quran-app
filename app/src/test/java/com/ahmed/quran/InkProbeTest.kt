package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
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
 * Diagnostic: where a word's ink really lands, against the advance box and against
 * android.graphics.Paint. This decides how the per-line ink correction is measured.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class InkProbeTest {

    private val sizePx = 45.62f
    private val w = 1400
    private val rowH = 120
    private val originX = 500f

    private val samples = listOf(
        "بِسْمِ", "ٱللَّهِ", "ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ", "يَعْمَلُونَ", "أَنصَارًا", "وَلَا", "ٱلضَّآلِّينَ"
    )

    @Test
    fun inkAgainstAdvanceAndPaint() {
        val h = rowH * samples.size
        var measurer: androidx.compose.ui.text.TextMeasurer? = null
        var font: FontFamily? = null
        var density = 1f

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                val m = rememberTextMeasurer()
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val family = FontFamily(Typeface(ResourcesCompat.getFont(ctx, R.font.amiri_quran)!!))
                measurer = m
                font = family
                density = LocalDensity.current.density
                Box(Modifier.fillMaxSize().background(ComposeColor.White)) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val style = TextStyle(fontFamily = family, fontSize = (sizePx / density).sp, color = ComposeColor.Black)
                        samples.forEachIndexed { i, s ->
                            val lay = m.measure(AnnotatedString(s), style)
                            val baseline = i * rowH + rowH * 0.75f
                            drawText(lay, topLeft = Offset(originX, baseline - lay.firstBaseline))
                        }
                    }
                }
            }
        }
        activity.setContentView(view)
        ShadowLooper.idleMainLooper()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        ShadowLooper.idleMainLooper()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        view.draw(c)

        val m = measurer!!
        val tf = ResourcesCompat.getFont(activity, R.font.amiri_quran)!!
        val paint = Paint().apply { isAntiAlias = true; textSize = sizePx; typeface = tf }
        val style = TextStyle(fontFamily = font!!, fontSize = (sizePx / density).sp)
        fun f(v: Float) = String.format(Locale.US, "%.1f", v)

        samples.forEachIndexed { i, s ->
            val lay = m.measure(AnnotatedString(s), style)
            val y0 = i * rowH
            var inkL = Int.MAX_VALUE; var inkR = Int.MIN_VALUE
            for (y in y0 until (y0 + rowH)) for (x in 0 until w) {
                if (bmp.getPixel(x, y) != Color.WHITE) {
                    if (x < inkL) inkL = x
                    if (x > inkR) inkR = x
                }
            }
            val r = android.graphics.Rect()
            paint.getTextBounds(s, 0, s.length, r)
            println(
                "probe \"$s\" advance=${f(lay.size.width.toFloat())} " +
                    "drawnInk=[${inkL - originX.toInt()},${inkR - originX.toInt()}] " +
                    "paintBounds=[${r.left},${r.right}]"
            )
        }
    }
}
