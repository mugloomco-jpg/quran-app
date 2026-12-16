package com.ahmed.quran.presentation.mushaf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface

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

    /** The word's ink rectangle, relative to the drawing origin (left of the pen, baseline). */
    fun measure(text: String, typeface: Typeface?, sizePx: Float): RectF {
        if (text.isEmpty()) return RectF(0f, 0f, 0f, 0f)
        val key = "$sizePx|${System.identityHashCode(typeface)}|$text"
        cache.get(key)?.let { return it }
        paint.textSize = sizePx
        if (typeface != null) paint.typeface = typeface
        // The frame the ink is measured in, which is the whole point of this class.
        // A mushaf word is right-to-left and its pen origin is its RIGHT edge: the page sets a
        // line from the right margin leftwards, so a word's ink hangs to the LEFT of the origin
        // and `placeLineByInk` reads it that way. `Canvas.drawText` under the default
        // Align.LEFT anchors a run at its LEFT edge instead, so the same word drawn at x lands
        // in [x, x + advance] and every rect comes back on the wrong side of the origin by one
        // advance. That is what inflated the line's right end by 204.93px on page 8 row 8 for a
        // word of about 205px, made span0 131px wider than the advance sum, drove needGap
        // negative, pinned the gap to the hard floor, and left 3511 of the 8820 lines drawn
        // short at the left (16 Dec, run 49840451557). Right-aligning the run puts the origin
        // where the page puts it, so the rect is [-advance + bearing, +bearing].
        paint.textAlign = Paint.Align.RIGHT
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
        // The origin sits one advance in from the pad, because the ink now runs leftwards from
        // it: the word occupies [originX - advance, originX], which is [pad, pad + advance] and
        // inside the bitmap.
        val originX = pad + advance
        val originY = sizePx * 2.4f
        c.drawText(text, originX, originY, paint)
        // Only the band a word can reach is scanned: type runs about 1.4 em above the
        // baseline and 0.8 em below it, and everything outside that is empty.
        // The whole bitmap is scanned. A guessed band is what hid the ascender in the first
        // place: nothing a word can draw is allowed to fall outside the measurement.
        val y0 = 0
        val y1 = bmp.height - 1
        val bandH = y1 - y0 + 1
        val px = IntArray(bmp.width * bandH)
        bmp.getPixels(px, 0, bmp.width, 0, y0, bmp.width, bandH)
        var left = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var top = Int.MAX_VALUE
        var bottom = Int.MIN_VALUE
        for (yy in 0 until bandH) {
            val y = yy + y0
            val row = yy * bmp.width
            for (x in 0 until bmp.width) {
                if ((px[row + x] ushr 24) > 24) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        val rect = if (right < left) {
            RectF(0f, 0f, advance, 0f)
        } else {
            RectF(
                left - originX,
                top - originY,
                right + 1 - originX,
                bottom + 1 - originY
            )
        }
        cache.put(key, rect)
        return rect
    }

    /** Kept for the callers that only need the width. */
    fun width(text: String, typeface: Typeface?, sizePx: Float): Float = measure(text, typeface, sizePx).width()
}
