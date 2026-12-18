package com.ahmed.quran.presentation.mushaf

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Five Ottoman page templates, drawn for the reader to choose between.
 *
 * What changes between them is the page's furniture - the frame, the header band and the ayah
 * medallion - and nothing else. The measure, the rows, the type size, the line breaks and the
 * ayah number's own size are the page's, not the template's: a template that moved any of them
 * would be a different book rather than a different dress, and the reader is choosing a dress.
 *
 * Every frame keeps its innermost ink outside [MEASURE_LEFT_SHARE] of the width, so no rule can
 * run through a line of text, and every header draws inside the strip the page already reserves
 * for it, so the first row of text stays exactly where it is.
 *
 * The five, and where each one comes from:
 *
 * - [PageFurniture.Zahriye] - the illuminated frontispiece frame of a deluxe Ottoman mushaf: a
 *   wide gold band worked with a chain of rosettes, a large corner medallion at each corner, and
 *   a gold rule inside it. This is the book's own frame, dressed up.
 * - [PageFurniture.Mistara] - the red-ruled working mushaf: a single red rule round the text and
 *   a hairline inside it, no gold, no chain, nothing illuminated. The frame a hafiz's copy has
 *   carried for four centuries because it costs nothing to print and never distracts.
 * - [PageFurniture.Lacquer] - Ottoman lacquer binding: a dark ground band with gold vine work, a
 *   gold rule each side and a gold rosette at each corner, the way a lacquered cover is worked.
 * - [PageFurniture.Revival] - the restrained modern revival: two gold hairlines round the text,
 *   no band, no chain, no corner pieces, and the paper doing the work.
 * - [PageFurniture.SurahHead] - the surah head taken seriously: a plain ruled frame and an
 *   illuminated shamsa at the top of the page holding the surah's name, which is where an
 *   Ottoman page spends its illumination when it has only one place to spend it.
 *
 * [PageFurniture.AsBuilt] is the page as it stands today, so the book is unchanged until the
 * reader picks one of the five.
 */
enum class PageFurniture {
    AsBuilt,
    Zahriye,
    Mistara,
    Lacquer,
    Revival,
    SurahHead;

    /** True for the templates whose ayah medallion is the ornate crescent pair itself. */
    val usesCrescentPair: Boolean get() = this == AsBuilt || this == Zahriye
}

/** The frame of the chosen template. [PageFurniture.AsBuilt] draws nothing here. */
internal fun DrawScope.drawTemplateFrame(f: PageFurniture, palette: PagePalette, w: Float, h: Float) {
    when (f) {
        PageFurniture.AsBuilt -> Unit
        PageFurniture.Zahriye -> zahriyeFrame(palette, w, h)
        PageFurniture.Mistara -> mistaraFrame(palette, w, h)
        PageFurniture.Lacquer -> lacquerFrame(palette, w, h)
        PageFurniture.Revival -> revivalFrame(palette, w, h)
        PageFurniture.SurahHead -> surahHeadFrame(palette, w, h)
    }
}

/**
 * The header strip: the juz' on the right, the surah's name on the left, in the template's own
 * manner. Returns the top of the text area, which is the same for all of them.
 */
internal fun DrawScope.drawTemplateHeader(
    f: PageFurniture,
    measurer: TextMeasurer,
    palette: PagePalette,
    juzLabel: String?,
    surahName: String?,
    left: Float,
    right: Float,
    top: Float,
    w: Float,
    family: androidx.compose.ui.text.font.FontFamily,
    typeface: android.graphics.Typeface?
): Float {
    val height = w * 0.088f
    val bottom = top + height
    PageAudit.headerBottom = bottom
    when (f) {
        PageFurniture.Zahriye -> zahriyeHeader(measurer, palette, juzLabel, surahName, left, right, top, height, w, family, typeface)
        PageFurniture.Mistara -> mistaraHeader(measurer, palette, juzLabel, surahName, left, right, top, height, w, family, typeface)
        PageFurniture.Lacquer -> lacquerHeader(measurer, palette, juzLabel, surahName, left, right, top, height, w, family, typeface)
        PageFurniture.Revival -> revivalHeader(measurer, palette, juzLabel, surahName, left, right, top, height, w, family, typeface)
        PageFurniture.SurahHead -> surahHeadHeader(measurer, palette, juzLabel, surahName, left, right, top, height, w, family, typeface)
        PageFurniture.AsBuilt -> Unit
    }
    return bottom + w * 0.030f
}

/** The band that names a surah opening part-way down a page, in the template's own manner. */
internal fun DrawScope.drawTemplateSurahBand(
    f: PageFurniture,
    measurer: TextMeasurer,
    palette: PagePalette,
    name: String?,
    left: Float,
    right: Float,
    baseline: Float,
    rowHeight: Float,
    w: Float,
    family: androidx.compose.ui.text.font.FontFamily,
    typeface: android.graphics.Typeface?
) {
    if (name.isNullOrBlank()) return
    val width = right - left
    val height = rowHeight * 0.62f
    val top = baseline - height * 0.78f
    val rect = Rect(left, top, right, top + height)
    // The band's own rectangle, for the gap audit: the visible band, not its row box.
    PageAudit.bandTop = top
    PageAudit.bandBottom = top + height
    when (f) {
        PageFurniture.Zahriye -> {
            drawRect(palette.band, Offset(left, top), Size(width, height))
            drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.002f))
            drawRuleInside(rect, palette.bandEdge, w * 0.0012f, inset = height * 0.10f)
            drawLobedShamsa(rect, palette, lobes = 24, depth = 0.10f)
            drawInkedName(measurer, name, inset(rect, width * 0.18f, height * 0.08f), family, typeface, palette.bandInk, 0.56f)
        }
        PageFurniture.Mistara -> {
            drawLine(palette.bandEdge, Offset(left, top), Offset(right, top), w * 0.0018f)
            drawLine(palette.bandEdge, Offset(left, top + height), Offset(right, top + height), w * 0.0018f)
            drawInkedName(measurer, name, rect, family, typeface, palette.bandInk, 0.60f)
        }
        PageFurniture.Lacquer -> {
            drawRect(palette.band, Offset(left, top), Size(width, height))
            drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.0018f))
            drawLobedShamsa(rect, palette, lobes = 28, depth = 0.12f)
            drawInkedName(measurer, name, inset(rect, width * 0.18f, height * 0.08f), family, typeface, palette.bandInk, 0.56f)
        }
        PageFurniture.Revival -> {
            drawLine(palette.frameInner, Offset(left, top + height * 0.06f), Offset(right, top + height * 0.06f), w * 0.0010f)
            drawLine(palette.frameInner, Offset(left, top + height * 0.94f), Offset(right, top + height * 0.94f), w * 0.0010f)
            drawInkedName(measurer, name, rect, family, typeface, palette.bandInk, 0.52f)
        }
        PageFurniture.SurahHead -> {
            drawRect(palette.band, Offset(left, top), Size(width, height))
            drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.0022f))
            drawLobedShamsa(rect, palette, lobes = 32, depth = 0.14f)
            drawInkedName(measurer, name, inset(rect, width * 0.16f, height * 0.08f), family, typeface, palette.bandInk, 0.58f)
        }
        PageFurniture.AsBuilt -> Unit
    }
}

/** The page number at the foot, in the template's own manner. */
internal fun DrawScope.drawTemplatePageNumber(
    f: PageFurniture,
    measurer: TextMeasurer,
    palette: PagePalette,
    page: Int,
    cx: Float,
    cy: Float,
    w: Float
) {
    val digits = ArabicText.toArabicDigits(page)
    val em = w * 0.030f
    fun layoutOf(colour: Color) = measurer.measure(
        AnnotatedString(digits),
        TextStyle(fontFamily = QuranFontFamily, fontSize = em.toSp(), color = colour)
    )
    fun putAt(label: androidx.compose.ui.text.TextLayoutResult) {
        drawText(
            textLayoutResult = label,
            topLeft = Offset(cx - label.size.width / 2f, cy + label.size.height * 0.0918f - label.getLineBaseline(0))
        )
    }
    when (f) {
        PageFurniture.Zahriye, PageFurniture.AsBuilt -> {
            val label = layoutOf(palette.ink)
            val halfH = label.size.height * 0.30f + w * 0.004f
            val halfW = maxOf(label.size.width * 0.55f + w * 0.012f, halfH * 1.30f)
            val path = Path().apply {
                moveTo(cx, cy - halfH); lineTo(cx + halfW, cy); lineTo(cx, cy + halfH); lineTo(cx - halfW, cy); close()
            }
            drawPath(path, palette.band)
            drawPath(path, palette.bandEdge, style = Stroke(w * 0.0018f))
            putAt(label)
        }
        PageFurniture.Mistara -> {
            drawLine(palette.bandEdge, Offset(cx - w * 0.026f, cy - w * 0.021f), Offset(cx + w * 0.026f, cy - w * 0.021f), w * 0.0012f)
            drawLine(palette.bandEdge, Offset(cx - w * 0.026f, cy + w * 0.021f), Offset(cx + w * 0.026f, cy + w * 0.021f), w * 0.0012f)
            putAt(layoutOf(palette.pageNumber))
        }
        PageFurniture.Lacquer -> {
            drawRosette(Offset(cx, cy), w * 0.026f, palette)
            putAt(layoutOf(palette.ink))
        }
        PageFurniture.Revival -> {
            drawLine(palette.frameInner, Offset(cx - w * 0.024f, cy - w * 0.020f), Offset(cx + w * 0.024f, cy - w * 0.020f), w * 0.0009f)
            drawLine(palette.frameInner, Offset(cx - w * 0.024f, cy + w * 0.020f), Offset(cx + w * 0.024f, cy + w * 0.020f), w * 0.0009f)
            putAt(layoutOf(palette.pageNumber))
        }
        PageFurniture.SurahHead -> {
            val label = layoutOf(palette.ink)
            val halfH = label.size.height * 0.34f + w * 0.004f
            val halfW = maxOf(label.size.width * 0.58f + w * 0.014f, halfH * 1.35f)
            val rect = Rect(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
            drawLobedShamsa(rect, palette, lobes = 16, depth = 0.12f, innerGround = false)
            putAt(label)
        }
    }
}

/**
 * The ayah medallion of the chosen template, drawn BEFORE the number so the number sits on it.
 * The crescent pair is drawn by the page itself, so only the other four arrive here.
 */
internal fun DrawScope.drawTemplateMarker(
    f: PageFurniture,
    palette: PagePalette,
    cx: Float,
    cy: Float,
    slot: Float,
    pairHeight: Float,
    digitW: Float,
    digitH: Float
) {
    when (f) {
        // A plain red ring: the working mushaf's own mark, a circle drawn round the number.
        PageFurniture.Mistara -> {
            drawCircle(palette.marker, radius = slot * 0.44f, center = Offset(cx, cy), style = Stroke(slot * 0.030f))
        }
        // A gold rosette with the number set in the paper of its own centre.
        PageFurniture.Lacquer -> drawRosette(Offset(cx, cy), slot * 0.50f, palette)
        // A gold lozenge, the page-number ornament in miniature.
        PageFurniture.Revival -> {
            val halfW = slot * 0.44f
            // Taken from the slot, not from the crescent pair's own height: a dense page's pair is
            // shorter, and a lozenge cut to it left a three-digit number poking out of its points.
            val halfH = slot * 0.46f
            val path = Path().apply {
                moveTo(cx, cy - halfH); lineTo(cx + halfW, cy); lineTo(cx, cy + halfH); lineTo(cx - halfW, cy); close()
            }
            drawPath(path, palette.marker, style = Stroke(slot * 0.022f))
        }
        // A pale gold pill behind the number, as a surah head's panel holds its name.
        PageFurniture.SurahHead -> {
            val halfW = maxOf(digitW * 0.62f + slot * 0.14f, slot * 0.30f)
            val halfH = maxOf(digitH * 0.66f + slot * 0.06f, slot * 0.20f)
            drawRoundRect(
                color = palette.band,
                topLeft = Offset(cx - halfW, cy - halfH),
                size = Size(halfW * 2f, halfH * 2f),
                cornerRadius = CornerRadius(halfH, halfH)
            )
            drawRoundRect(
                color = palette.bandEdge,
                topLeft = Offset(cx - halfW, cy - halfH),
                size = Size(halfW * 2f, halfH * 2f),
                cornerRadius = CornerRadius(halfH, halfH),
                style = Stroke(slot * 0.016f)
            )
        }
        PageFurniture.AsBuilt, PageFurniture.Zahriye -> Unit
    }
}

// ---------------------------------------------------------------- frames

/**
 * The illuminated frame of a deluxe Ottoman mushaf: a gold band between two rules, worked with a
 * chain of small rosettes, a large medallion at each corner, and a gold rule inside the band.
 */
private fun DrawScope.zahriyeFrame(palette: PagePalette, w: Float, h: Float) {
    val outer = w * 0.0150f
    val bandIn = w * 0.0190f
    val bandOut = w * 0.0400f
    val inner = w * 0.0440f
    val band = bandOut - bandIn
    drawRect(palette.frameOuter, Offset(outer, outer), Size(w - outer * 2f, h - outer * 2f), style = Stroke(w * 0.0020f))
    // The band, as four strips so the corners stay square.
    drawRect(palette.band, Offset(bandIn, bandIn), Size(w - bandIn * 2f, band))
    drawRect(palette.band, Offset(bandIn, h - bandIn - band), Size(w - bandIn * 2f, band))
    drawRect(palette.band, Offset(bandIn, bandIn), Size(band, h - bandIn * 2f))
    drawRect(palette.band, Offset(w - bandIn - band, bandIn), Size(band, h - bandIn * 2f))
    drawRect(palette.bandEdge, Offset(bandIn, bandIn), Size(w - bandIn * 2f, h - bandIn * 2f), style = Stroke(w * 0.0012f))
    drawRect(palette.bandEdge, Offset(bandOut, bandOut), Size(w - bandOut * 2f, h - bandOut * 2f), style = Stroke(w * 0.0012f))
    chainAlongBand(palette, w, h, bandIn, band, step = band * 1.6f, radius = band * 0.30f, rosettes = true)
    drawRect(palette.frameInner, Offset(inner, inner), Size(w - inner * 2f, h - inner * 2f), style = Stroke(w * 0.0012f))
    // Corner medallions: the illuminated square an Ottoman frame turns its corner with.
    val cornerR = w * 0.034f
    val c = bandIn + band / 2f
    listOf(Offset(c, c), Offset(w - c, c), Offset(c, h - c), Offset(w - c, h - c)).forEach { p ->
        drawCircle(palette.bandEdge, cornerR * 0.62f, p, style = Stroke(w * 0.0014f))
        drawRosette(p, cornerR * 0.44f, palette)
    }
}

/** The red-ruled working mushaf: one red rule round the text and a hairline inside it. */
private fun DrawScope.mistaraFrame(palette: PagePalette, w: Float, h: Float) {
    val rule = w * 0.0300f
    val hair = w * 0.0400f
    drawRect(palette.frameOuter, Offset(rule, rule), Size(w - rule * 2f, h - rule * 2f), style = Stroke(w * 0.0026f))
    drawRect(palette.frameInner, Offset(hair, hair), Size(w - hair * 2f, h - hair * 2f), style = Stroke(w * 0.0010f))
}

/** Ottoman lacquer: a dark band worked in gold, a gold rule each side, gold corner pieces. */
private fun DrawScope.lacquerFrame(palette: PagePalette, w: Float, h: Float) {
    val outer = w * 0.0140f
    val bandIn = w * 0.0180f
    val bandOut = w * 0.0410f
    val inner = w * 0.0440f
    val band = bandOut - bandIn
    drawRect(palette.band, Offset(bandIn, bandIn), Size(w - bandIn * 2f, band))
    drawRect(palette.band, Offset(bandIn, h - bandIn - band), Size(w - bandIn * 2f, band))
    drawRect(palette.band, Offset(bandIn, bandIn), Size(band, h - bandIn * 2f))
    drawRect(palette.band, Offset(w - bandIn - band, bandIn), Size(band, h - bandIn * 2f))
    drawRect(palette.frameOuter, Offset(outer, outer), Size(w - outer * 2f, h - outer * 2f), style = Stroke(w * 0.0018f))
    drawRect(palette.frameOuter, Offset(bandIn, bandIn), Size(w - bandIn * 2f, h - bandIn * 2f), style = Stroke(w * 0.0014f))
    drawRect(palette.frameOuter, Offset(bandOut, bandOut), Size(w - bandOut * 2f, h - bandOut * 2f), style = Stroke(w * 0.0014f))
    chainAlongBand(palette, w, h, bandIn, band, step = band * 1.25f, radius = band * 0.24f, rosettes = false)
    drawRect(palette.frameInner, Offset(inner, inner), Size(w - inner * 2f, h - inner * 2f), style = Stroke(w * 0.0014f))
    val cornerR = w * 0.026f
    val c = bandIn + band / 2f
    listOf(Offset(c, c), Offset(w - c, c), Offset(c, h - c), Offset(w - c, h - c)).forEach { p ->
        drawRosette(p, cornerR, palette)
    }
}

/** The restrained revival: two gold hairlines and nothing else. */
private fun DrawScope.revivalFrame(palette: PagePalette, w: Float, h: Float) {
    val a = w * 0.0280f
    val b = w * 0.0315f
    drawRect(palette.frameOuter, Offset(a, a), Size(w - a * 2f, h - a * 2f), style = Stroke(w * 0.0018f))
    drawRect(palette.frameInner, Offset(b, b), Size(w - b * 2f, h - b * 2f), style = Stroke(w * 0.0008f))
}

/** A plain ruled frame, so that the illumination of the page can go into its surah head. */
private fun DrawScope.surahHeadFrame(palette: PagePalette, w: Float, h: Float) {
    val outer = w * 0.0180f
    val bandIn = w * 0.0240f
    val bandOut = w * 0.0370f
    val inner = w * 0.0440f
    val band = bandOut - bandIn
    drawRect(palette.band, Offset(bandIn, bandIn), Size(w - bandIn * 2f, band))
    drawRect(palette.band, Offset(bandIn, h - bandIn - band), Size(w - bandIn * 2f, band))
    drawRect(palette.band, Offset(bandIn, bandIn), Size(band, h - bandIn * 2f))
    drawRect(palette.band, Offset(w - bandIn - band, bandIn), Size(band, h - bandIn * 2f))
    drawRect(palette.frameOuter, Offset(outer, outer), Size(w - outer * 2f, h - outer * 2f), style = Stroke(w * 0.0016f))
    drawRect(palette.bandEdge, Offset(bandIn, bandIn), Size(w - bandIn * 2f, h - bandIn * 2f), style = Stroke(w * 0.0010f))
    drawRect(palette.bandEdge, Offset(bandOut, bandOut), Size(w - bandOut * 2f, h - bandOut * 2f), style = Stroke(w * 0.0010f))
    drawRect(palette.frameInner, Offset(inner, inner), Size(w - inner * 2f, h - inner * 2f), style = Stroke(w * 0.0012f))
    chainAlongBand(palette, w, h, bandIn, band, step = band * 2.6f, radius = band * 0.26f, rosettes = false)
}

/** A chain of rosettes, or of small gold beads, running along the middle of a frame band. */
private fun DrawScope.chainAlongBand(
    palette: PagePalette,
    w: Float,
    h: Float,
    inset: Float,
    band: Float,
    step: Float,
    radius: Float,
    rosettes: Boolean
) {
    val mid = inset + band / 2f
    fun mark(p: Offset) {
        if (rosettes) drawRosette(p, radius, palette)
        else {
            drawCircle(palette.bandEdge, radius * 0.55f, p)
            drawCircle(palette.band, radius * 0.22f, p)
        }
    }
    var x = inset + step
    while (x < w - inset - step * 0.45f) {
        mark(Offset(x, mid))
        mark(Offset(x, h - mid))
        x += step
    }
    var y = inset + step
    while (y < h - inset - step * 0.45f) {
        mark(Offset(mid, y))
        mark(Offset(w - mid, y))
        y += step
    }
}

// ---------------------------------------------------------------- headers

/** A gold header band with the two names in cartouches and a rosette between them. */
private fun DrawScope.zahriyeHeader(
    measurer: TextMeasurer, palette: PagePalette, juzLabel: String?, surahName: String?,
    left: Float, right: Float, top: Float, height: Float, w: Float,
    family: androidx.compose.ui.text.font.FontFamily, typeface: android.graphics.Typeface?
) {
    val width = right - left
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.0016f))
    drawRuleInside(Rect(left, top, right, top + height), palette.bandEdge, w * 0.0010f, inset = height * 0.10f)
    val pad = width * 0.014f
    val cartWidth = width * 0.44f
    val cartTop = top + height * 0.17f
    val cartHeight = height * 0.66f
    val rightCart = Rect(right - pad - cartWidth, cartTop, right - pad, cartTop + cartHeight)
    val leftCart = Rect(left + pad, cartTop, left + pad + cartWidth, cartTop + cartHeight)
    drawCartouche(rightCart, palette, w)
    drawCartouche(leftCart, palette, w)
    juzLabel?.let { drawInkedName(measurer, it, rightCart, family, typeface, palette.bandInk, 0.66f) }
    surahName?.let { drawInkedName(measurer, it, leftCart, family, typeface, palette.bandInk, 0.66f) }
    drawRosette(Offset((left + right) / 2f, top + height / 2f), height * 0.26f, palette)
}

/** No band at all: two red rules and the names set in red between them. */
private fun DrawScope.mistaraHeader(
    measurer: TextMeasurer, palette: PagePalette, juzLabel: String?, surahName: String?,
    left: Float, right: Float, top: Float, height: Float, w: Float,
    family: androidx.compose.ui.text.font.FontFamily, typeface: android.graphics.Typeface?
) {
    drawLine(palette.bandEdge, Offset(left, top + height * 0.10f), Offset(right, top + height * 0.10f), w * 0.0018f)
    drawLine(palette.bandEdge, Offset(left, top + height * 0.90f), Offset(right, top + height * 0.90f), w * 0.0018f)
    val inner = Rect(left, top + height * 0.12f, right, top + height * 0.88f)
    surahName?.let {
        drawInkedName(measurer, it, Rect(inner.left + inner.width * 0.02f, inner.top, inner.left + inner.width * 0.62f, inner.bottom), family, typeface, palette.bandInk, 0.60f)
    }
    juzLabel?.let {
        drawInkedName(measurer, it, Rect(inner.left + inner.width * 0.70f, inner.top, inner.right - inner.width * 0.02f, inner.bottom), family, typeface, palette.bandInk, 0.50f)
    }
}

/** A lacquer band with a gold shamsa holding the surah's name and a small gold cartouche. */
private fun DrawScope.lacquerHeader(
    measurer: TextMeasurer, palette: PagePalette, juzLabel: String?, surahName: String?,
    left: Float, right: Float, top: Float, height: Float, w: Float,
    family: androidx.compose.ui.text.font.FontFamily, typeface: android.graphics.Typeface?
) {
    val width = right - left
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.0018f))
    val nameRect = Rect(left + width * 0.06f, top + height * 0.10f, left + width * 0.66f, top + height * 0.90f)
    drawLobedShamsa(nameRect, palette, lobes = 26, depth = 0.11f)
    surahName?.let { drawInkedName(measurer, it, inset(nameRect, width * 0.05f, height * 0.05f), family, typeface, palette.bandInk, 0.52f) }
    val juzRect = Rect(right - width * 0.30f, top + height * 0.22f, right - width * 0.05f, top + height * 0.78f)
    drawCartouche(juzRect, palette, w)
    juzLabel?.let { drawInkedName(measurer, it, juzRect, family, typeface, palette.bandInk, 0.62f) }
}

/** A quiet header: the surah's name alone, centred, over a hairline, the juz' small at the end. */
private fun DrawScope.revivalHeader(
    measurer: TextMeasurer, palette: PagePalette, juzLabel: String?, surahName: String?,
    left: Float, right: Float, top: Float, height: Float, w: Float,
    family: androidx.compose.ui.text.font.FontFamily, typeface: android.graphics.Typeface?
) {
    val width = right - left
    val nameRect = Rect(left + width * 0.20f, top + height * 0.04f, right - width * 0.20f, top + height * 0.78f)
    surahName?.let { drawInkedName(measurer, it, nameRect, family, typeface, palette.bandInk, 0.56f) }
    juzLabel?.let {
        drawInkedName(measurer, it, Rect(right - width * 0.18f, top + height * 0.40f, right, top + height * 0.80f), family, typeface, palette.pageNumber, 0.34f)
    }
    drawLine(palette.frameInner, Offset(left, top + height * 0.90f), Offset(right, top + height * 0.90f), w * 0.0009f)
}

/** The illuminated surah head: a gold band and a shamsa, the page's one piece of illumination. */
private fun DrawScope.surahHeadHeader(
    measurer: TextMeasurer, palette: PagePalette, juzLabel: String?, surahName: String?,
    left: Float, right: Float, top: Float, height: Float, w: Float,
    family: androidx.compose.ui.text.font.FontFamily, typeface: android.graphics.Typeface?
) {
    val width = right - left
    drawRect(palette.band, Offset(left, top), Size(width, height))
    drawRect(palette.bandEdge, Offset(left, top), Size(width, height), style = Stroke(w * 0.0020f))
    // A row of small beads along the band's two edges, the way a surah head is worked.
    var beadX = left + width * 0.02f
    while (beadX < right - width * 0.02f) {
        drawCircle(palette.bandEdge, height * 0.035f, Offset(beadX, top + height * 0.13f))
        drawCircle(palette.bandEdge, height * 0.035f, Offset(beadX, top + height * 0.87f))
        beadX += height * 0.11f
    }
    // The shamsa: a many-lobed gold panel, the name set in the paper at its centre.
    val nameRect = Rect(left + width * 0.10f, top + height * 0.06f, left + width * 0.74f, top + height * 0.94f)
    drawLobedShamsa(nameRect, palette, lobes = 30, depth = 0.13f)
    surahName?.let { drawInkedName(measurer, it, inset(nameRect, width * 0.05f, height * 0.05f), family, typeface, palette.bandInk, 0.50f) }
    val juzRect = Rect(right - width * 0.24f, top + height * 0.26f, right - width * 0.03f, top + height * 0.74f)
    drawLobedShamsa(juzRect, palette, lobes = 16, depth = 0.12f)
    juzLabel?.let { drawInkedName(measurer, it, inset(juzRect, width * 0.02f, height * 0.03f), family, typeface, palette.bandInk, 0.44f) }
}

// ---------------------------------------------------------------- shared drawing

/** A box shrunk by a given amount on each axis. */
private fun inset(rect: Rect, dx: Float, dy: Float): Rect =
    Rect(rect.left + dx, rect.top + dy, rect.right - dx, rect.bottom - dy)

/** A gold rule set inside a band, its distance from the band's edge given. */
private fun DrawScope.drawRuleInside(rect: Rect, colour: Color, width: Float, inset: Float) {
    drawRect(
        colour,
        Offset(rect.left + inset, rect.top + inset),
        Size(rect.width - inset * 2f, rect.height - inset * 2f),
        style = Stroke(width)
    )
}

/**
 * A lobed panel: the many-pointed shamsa an Ottoman illuminator puts round a name. Filled with the
 * band's edge colour, with the paper showing inside it so the name stays legible.
 */
private fun DrawScope.drawLobedShamsa(rect: Rect, palette: PagePalette, lobes: Int, depth: Float, innerGround: Boolean = true) {
    val rx = rect.width / 2f
    val ry = rect.height / 2f
    val path = Path()
    val points = lobes * 2
    for (i in 0 until points) {
        val angle = 2.0 * PI * i / points
        val r = if (i % 2 == 0) 1f else 1f - depth
        val x = rect.center.x + (cos(angle) * rx * r).toFloat()
        val y = rect.center.y + (sin(angle) * ry * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, palette.bandEdge)
    if (innerGround) {
        drawOval(
            palette.ground,
            topLeft = Offset(rect.left + rect.width * 0.06f, rect.top + rect.height * 0.10f),
            size = Size(rect.width * 0.88f, rect.height * 0.80f)
        )
    }
}

/**
 * A name set in a box: its INK is what has to sit inside the box, so the size comes from the ink
 * the face draws, not from the advance box the layout reports - the same rule the page's own
 * cartouches are set by.
 */
private fun DrawScope.drawInkedName(
    measurer: TextMeasurer,
    text: String,
    rect: Rect,
    family: androidx.compose.ui.text.font.FontFamily,
    typeface: android.graphics.Typeface?,
    colour: Color,
    share: Float
) {
    if (text.isBlank() || rect.width <= 0f || rect.height <= 0f) return
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = 100f
        typeface?.let { this.typeface = it }
    }
    val inkAt100 = inkBounds(paint, text).height().toFloat().coerceAtLeast(1f)
    var size = 100f * (rect.height * share / inkAt100)
    var layout = measurer.measure(AnnotatedString(text), TextStyle(fontFamily = family, fontSize = size.toSp(), color = colour))
    if (layout.size.width > rect.width * 0.94f && layout.size.width > 0) {
        size *= rect.width * 0.94f / layout.size.width
        layout = measurer.measure(AnnotatedString(text), TextStyle(fontFamily = family, fontSize = size.toSp(), color = colour))
    }
    paint.textSize = size
    val ink = inkBounds(paint, text)
    val top = layout.firstBaseline + ink.top
    val bottom = layout.firstBaseline + ink.bottom
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(rect.center.x - layout.size.width / 2f, rect.center.y - (top + bottom) / 2f)
    )
}
