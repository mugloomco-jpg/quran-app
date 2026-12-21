package com.ahmed.quran.presentation.mushaf

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import com.ahmed.quran.presentation.theme.PagePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

/**
 * The illuminated ground the Madinah print sets across the foot of the mushaf's two
 * opening pages: a warm gold field under the last ayah, closed at its head by a
 * scalloped cloud edge and inside by a round-lobed border, with the page number
 * sitting inside that border.
 *
 * The field is not a picture and carries no motif of its own. It is the print's own
 * fill: a fine interlaced lattice of roundels, hex-packed, each roundel carrying a
 * small six-petal rosette, a three-leaf sprig in every interstice and a dot at each
 * crossing. It is generated across the whole field in one pass, so there is no tile
 * and therefore no repeat seam, and it is quiet enough that the ayat above it stay
 * the only thing on the page that pulls the eye.
 *
 * Every number below is measured on the app's own page render at 1233 x 2673 and
 * expressed in those units, so the drawing scales with the page and nothing is
 * hard-coded in device pixels.
 */
internal object MushafGround {

    const val REF_W = 1233f
    const val REF_H = 2673f

    /** The page frame's inner rule, measured on the render: x 53-54 and 1178-1179, foot 2618-2619. */
    private const val FX0 = 56f
    private const val FX1 = 1176f
    private const val FY1 = 2615f

    /** The scalloped border's distance from the field's edge. */
    private const val INSET = 40f

    /** The border's lobe radius, and the pitch its chains aim for. */
    private const val LOBE = 40f

    /** The cloud edge sits this far under the ink of the last ayah. */
    private const val EDGE_GAP = 18f

    /** The lattice starts this far below the cloud edge, so it is never pinched to a wedge at a cusp. */
    private const val LATTICE_MARGIN = 7f

    private const val BORDER_WIDTH = 3.2f
    private const val NET_WIDTH = 1.7f
    private const val ROSETTE_WIDTH = 1.0f
    private const val SPRIG_WIDTH = 0.9f

    private const val PITCH = 38f
    private const val ROW = 32.9f
    private const val ROUNDEL_R = 23f
    private const val PETAL = 9.5f

    /** The lattice is only ever drawn between these rows; the clip does the rest. */
    private const val LATTICE_TOP = 1050f

    // The approved colours. The ornament is drawn in the Gold tone he reads in; the other
    // tones take the page's own rule-work colours so the field never sits in the wrong key.
    private val GOLD = Color(0xFFC9A227)
    private val GOLD_DARK = Color(0xFFB8912F)
    private val TINT = Color(0xFFF2E7CC)

    private fun gold(palette: PagePalette) =
        if (palette == PagePalette.Gold) GOLD else palette.frameInner

    private fun goldDark(palette: PagePalette) =
        if (palette == PagePalette.Gold) GOLD_DARK else palette.frameOuter

    private fun tint(palette: PagePalette) =
        if (palette == PagePalette.Gold) TINT else lerp(palette.ground, palette.band, 0.18f)

    // ---------------------------------------------------------------- geometry

    /** A run of half-round lobes along a horizontal line, each one bulging downwards. */
    private fun horizontalChain(x0: Float, x1: Float, y: Float, target: Float): Path {
        val path = Path()
        val n = maxOf(1, round((x1 - x0) / (2 * target)).toInt())
        val step = (x1 - x0) / n
        val rr = step / 2f
        path.moveTo(x0, y)
        for (i in 0 until n) {
            val left = x0 + i * step
            // from the left point at 180deg, through the bottom, to the right point at 0deg
            path.arcTo(Rect(left, y - rr, left + step, y + rr), 180f, -180f, false)
        }
        return path
    }

    /** A run of half-round lobes down a vertical line, bulging right or left. */
    private fun verticalChain(x: Float, y0: Float, y1: Float, radius: Float, bulgeRight: Boolean): Path {
        val path = Path()
        val n = maxOf(1, round((y1 - y0) / (2 * radius)).toInt())
        val step = (y1 - y0) / n
        val rr = step / 2f
        path.moveTo(x, y0)
        for (i in 0 until n) {
            val top = y0 + i * step
            path.arcTo(Rect(x - rr, top, x + rr, top + step), 270f, if (bulgeRight) 180f else -180f, false)
        }
        return path
    }

    /** The field: the cloud edge across its head, the frame's sides, the frame's foot. */
    fun fieldPath(ytop: Float, ybot: Float = FY1): Path {
        val path = horizontalChain(FX0, FX1, ytop, LOBE)
        path.lineTo(FX1, ybot)
        path.lineTo(FX0, ybot)
        path.close()
        return path
    }

    /** The approved border: the cloud edge, the scalloped sides, the scalloped foot, closed corners. */
    fun borderPaths(ytop: Float, ybot: Float = FY1): List<Path> {
        val bx0 = FX0 + INSET
        val bx1 = FX1 - INSET
        val by1 = ybot - INSET
        val n = maxOf(1, round((by1 - (ytop + 8f)) / (2 * LOBE)).toInt())
        val rr = (by1 - (ytop + 8f)) / (2 * n)
        val out = ArrayList<Path>(6)
        out += horizontalChain(FX0, FX1, ytop, LOBE)
        out += verticalChain(bx0, ytop + 8f, by1 - rr, rr, bulgeRight = true)
        out += verticalChain(bx1, ytop + 8f, by1 - rr, rr, bulgeRight = false)
        out += horizontalChain(bx0 + rr, bx1 - rr, by1, LOBE)
        // the two corners, a quarter lobe each, so the frame closes instead of stopping
        out += Path().apply {
            moveTo(bx0, by1 - rr)
            arcTo(Rect(bx0, by1 - 2 * rr, bx0 + 2 * rr, by1), 180f, -90f, false)
        }
        out += Path().apply {
            moveTo(bx1, by1 - rr)
            arcTo(Rect(bx1 - 2 * rr, by1 - 2 * rr, bx1, by1), 0f, 90f, false)
        }
        return out
    }

    // ---------------------------------------------------------------- the lattice

    private fun petal(cx: Float, cy: Float, angleRad: Float, length: Float, width: Float): Path {
        val path = Path()
        val tx = cx + cos(angleRad) * length
        val ty = cy + sin(angleRad) * length
        val mx = cx + cos(angleRad) * length * 0.5f - sin(angleRad) * width
        val my = cy + sin(angleRad) * length * 0.5f + cos(angleRad) * width
        val mx2 = cx + cos(angleRad) * length * 0.5f + sin(angleRad) * width
        val my2 = cy + sin(angleRad) * length * 0.5f - cos(angleRad) * width
        path.moveTo(cx, cy)
        path.quadraticBezierTo(mx, my, tx, ty)
        path.quadraticBezierTo(mx2, my2, cx, cy)
        path.close()
        return path
    }

    /** One lattice pass over the field, calling [node] at every roundel and [gap] at every crossing. */
    private inline fun walkLattice(node: (Float, Float) -> Unit, gap: (Float, Float) -> Unit) {
        var row = 0
        var y = LATTICE_TOP - ROW
        while (y < FY1 + ROW) {
            val off = if (row % 2 == 0) 0f else PITCH / 2f
            var x = FX0 - PITCH + off
            while (x < FX1 + PITCH) {
                node(x, y)
                x += PITCH
            }
            var gx = FX0 - PITCH + off + PITCH / 2f
            while (gx < FX1 + PITCH) {
                gap(gx, y + ROW / 2f)
                gx += PITCH
            }
            y += ROW
            row++
        }
    }

    /** The roundels: one path, so the whole net is a single draw call. */
    private val rings: Path by lazy {
        val path = Path()
        walkLattice(
            node = { x, y ->
                path.addOval(Rect(x - ROUNDEL_R, y - ROUNDEL_R, x + ROUNDEL_R, y + ROUNDEL_R))
            },
            gap = { _, _ -> }
        )
        path
    }

    /** The six-petal rosette at every roundel's centre. */
    private val rosettes: Path by lazy {
        val path = Path()
        walkLattice(
            node = { x, y ->
                for (k in 0 until 6) {
                    path.addPath(petal(x, y, (2 * PI * k / 6).toFloat(), PETAL, 2.6f))
                }
            },
            gap = { _, _ -> }
        )
        path
    }

    /** The dot at every crossing. */
    private val dots: Path by lazy {
        val path = Path()
        walkLattice(
            node = { _, _ -> },
            gap = { x, y -> path.addOval(Rect(x - 1.1f, y - 1.1f, x + 1.1f, y + 1.1f)) }
        )
        path
    }

    /** The three-leaf sprig in every interstice. */
    private val sprigs: Path by lazy {
        val path = Path()
        walkLattice(
            node = { _, _ -> },
            gap = { x, y ->
                for (deg in intArrayOf(90, 210, 330)) {
                    val a = (deg * PI / 180.0).toFloat()
                    path.moveTo(x, y)
                    path.lineTo(x + cos(a) * 7.5f, y + sin(a) * 7.5f)
                }
            }
        )
        path
    }

    // ---------------------------------------------------------------- drawing

    fun draw(
        scope: DrawScope,
        palette: PagePalette,
        w: Float,
        h: Float,
        textInkBottom: Float
    ) {
        if (w <= 0f || h <= 0f || textInkBottom.isNaN()) return
        val sx = w / REF_W
        val sy = h / REF_H
        // the cloud edge is placed from the last ayah's ink, in the page's own pixels
        val ytop = textInkBottom / sy + EDGE_GAP
        val field = fieldPath(ytop)
        val latticeField = fieldPath(ytop + LATTICE_MARGIN)
        val border = borderPaths(ytop)
        val g = gold(palette)
        val gd = goldDark(palette)
        with(scope) {
            scale(sx, sy, pivot = Offset.Zero) {
                clipPath(field) {
                    drawRect(tint(palette), topLeft = Offset.Zero, size = Size(REF_W, REF_H))
                    clipPath(latticeField) {
                        drawPath(rings, g, alpha = 0.42f, style = Stroke(NET_WIDTH))
                        drawPath(rosettes, g, alpha = 0.24f, style = Stroke(ROSETTE_WIDTH))
                        drawPath(sprigs, gd, alpha = 0.30f, style = Stroke(SPRIG_WIDTH))
                        drawPath(dots, gd, alpha = 0.30f)
                    }
                }
                border.forEach {
                    drawPath(it, gd, style = Stroke(BORDER_WIDTH, cap = StrokeCap.Round))
                }
            }
        }
    }
}

/**
 * The print's illuminated ground across the foot of pages 1 and 2. [textInkBottom] is the
 * ink of the page's last ayah in page pixels; the cloud edge is placed from it.
 */
internal fun DrawScope.drawIlluminatedGround(
    palette: PagePalette,
    w: Float,
    h: Float,
    textInkBottom: Float
) = MushafGround.draw(this, palette, w, h, textInkBottom)
