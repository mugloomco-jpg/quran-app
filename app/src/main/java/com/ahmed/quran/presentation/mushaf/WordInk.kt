package com.ahmed.quran.presentation.mushaf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * The ink a word actually covers, measured by drawing it.
 *
 * The page places words by their ink, because an Arabic word's final letter overhangs the
 * box the text engine reports and a line placed by boxes ends short at one margin and past
 * it at the other. Measuring that ink with `Paint.getTextBounds` is not the same thing as
 * the ink the page draws: the two disagree by a few pixels on a long word, and because every
 * word on a line contributes its own disagreement, a line drew up to 52px wider than it was
 * placed and crossed the frame.
 *
 * So the ink is measured by rasterising the word once and reading the pixels. The result is
 * cached per word and size: the mushaf has 77,429 words but far fewer distinct shapes, so
 * the work is done a few thousand times and reused for the rest.
 */
internal object WordInk {

    // The pad is a full em on each side: Amiri's diacritics and final letters overhang the
    // advance by more than a few pixels, and a word clipped by the bitmap edge measures
    // narrower than it draws, which is the fault this class exists to remove.
    private const val PAD_EM = 1.0f
    private val cache = android.util.LruCache<String, RectF>(24000)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.FILL
    }
    private var bitmap: Bitmap? = null
    private var canvas: Canvas? = null

    /**
     * The word's ink rectangle, relative to the TOP-LEFT corner of the box the page draws the
     * word into, which is the point `drawText` is given. That is not the pen origin: an Arabic
     * word's pen origin is the RIGHT edge of its advance box, and the page passes the box's
     * left edge. Ink therefore runs from about 0 to about the advance, not from -advance to 0.
     */
    fun measure(text: String, typeface: Typeface?, sizePx: Float): RectF {
        if (text.isEmpty()) return RectF(0f, 0f, 0f, 0f)
        val key = "$sizePx|${System.identityHashCode(typeface)}|$text"
        cache.get(key)?.let { return it }
        paint.textSize = sizePx
        if (typeface != null) paint.typeface = typeface
        // The frame the ink is measured in, which is the whole point of this class.
        // The page draws a word by handing `drawText` the TOP-LEFT corner of its layout box, so
        // the ink is measured from that same corner: left-align the run (the default) and the
        // word occupies [x, x + advance], which is the box the page positions. Measuring it
        // right-aligned instead reports every word one advance to the left of where it is drawn,
        // which moved every line off the right edge of the paper when it was tried (16 Dec).
        paint.textAlign = Paint.Align.LEFT
        val advance = paint.measureText(text)
        val pad = sizePx * PAD_EM
        val w = (advance + pad * 2f).toInt().coerceIn(8, 4096)
        // Four em of height, and the baseline two em down: Amiri Quran's tall ascenders reach
        // more than 1.4 em above the baseline, and the scan band used to stop there. The
        // stroke that crosses the frame is exactly that: a thin leaning ascender whose lowest
        // pixel was inside the old band and whose topmost pixel, the one furthest left, was
        // outside it, so the word measured narrower than it drew.
        val h = (sizePx * 4f).toInt().coerceIn(8, 1024)
        var bmp = bitmap
        if (bmp == null || bmp.width < w || bmp.height < h) {
            bmp = Bitmap.createBitmap(maxOf(w, bmp?.width ?: 0), maxOf(h, bmp?.height ?: 0), Bitmap.Config.ARGB_8888)
            bitmap = bmp
            canvas = Canvas(bmp)
        }
        val c = canvas ?: return RectF(0f, 0f, advance, 0f)
        bmp.eraseColor(0)
        // The origin sits one pad in from the left edge, and the ink runs rightwards from it:
        // the word occupies [originX, originX + advance], inside the bitmap.
        val originX = pad
        val originY = sizePx * 2.4f
        c.drawText(text, originX, originY, paint)
        val rect = scan(bmp, originX, originY, advance)
        cache.put(key, rect)
        return rect
    }

    /**
     * The ink of a word as the PAGE draws it, measured by drawing the very layout the page
     * hands to `drawText` into a bitmap and reading the pixels.
     *
     * This exists because the Paint path above and the Compose paragraph do not always agree
     * about where a word's ink starts: on kashida-filled words that end with a waqf mark they
     * disagreed by 14-20px, which left 513 of 5,486 rows starting inside the measure's left
     * edge while the model said they were flush. Both engines shape the same string with the
     * same face and still place the ink differently, so the only model that agrees with the
     * render by construction is the render itself.
     *
     * Nothing above the page's own drawing call is reimplemented here: the layout is painted
     * through a CanvasDrawScope with the same `drawText` the page uses, so a difference
     * between this measurement and the page is a difference between the page and itself.
     */
    fun measure(layout: TextLayoutResult, sizePx: Float): RectF {
        val text = layout.layoutInput.text.text
        if (text.isEmpty()) return RectF(0f, 0f, 0f, 0f)
        val key = "L|$sizePx|$text"
        cache.get(key)?.let { return it }
        val advance = layout.size.width.toFloat()
        val pad = sizePx * PAD_EM
        val w = (advance + pad * 2f).toInt().coerceIn(8, 4096)
        val h = (sizePx * 4f).toInt().coerceIn(8, 1024)
        val originX = pad
        val originY = sizePx * 2.4f
        val bmp = ImageBitmap(w, h)
        val canvas = ComposeCanvas(bmp)
        val topLeft = Offset(originX, originY - layout.firstBaseline)
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Rtl,
            canvas,
            Size(w.toFloat(), h.toFloat())
        ) {
            drawText(layout, topLeft = topLeft)
        }
        val rect = scan(bmp.asAndroidBitmap(), originX, originY, advance)
        cache.put(key, rect)
        return rect
    }

    /**
     * The ink inside a rasterised word, relative to the box's top-left corner. The whole
     * bitmap is scanned: a guessed band is what once hid a leaning ascender whose topmost
     * pixel was the one furthest left, and a word measured narrower than it drew.
     */
    private fun scan(bmp: Bitmap, originX: Float, originY: Float, advance: Float): RectF {
        val bandH = bmp.height
        val px = IntArray(bmp.width * bandH)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bandH)
        var left = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var top = Int.MAX_VALUE
        var bottom = Int.MIN_VALUE
        for (y in 0 until bandH) {
            val row = y * bmp.width
            for (x in 0 until bmp.width) {
                if ((px[row + x] ushr 24) > 24) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        return if (right < left) {
            RectF(0f, 0f, advance, 0f)
        } else {
            RectF(left - originX, top - originY, right + 1 - originX, bottom + 1 - originY)
        }
    }

    /** Kept for the callers that only need the width. */
    fun width(text: String, typeface: Typeface?, sizePx: Float): Float = measure(text, typeface, sizePx).width()
}
