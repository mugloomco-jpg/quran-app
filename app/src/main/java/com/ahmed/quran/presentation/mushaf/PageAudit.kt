package com.ahmed.quran.presentation.mushaf

/**
 * What each page actually drew for its ayah markers, recorded at the moment of drawing.
 *
 * The whole-book check renders all 604 pages; this is how it can say, as a number, that the
 * gold pill and the green number are the same on every one of them instead of arguing from
 * a single constant. [reset] is called before each page.
 */
internal object PageAudit {

    /** One ayah marker: where its centre is, the slot it was given, and the colours handed to it. */
    internal class Marker(
        val cx: Float,
        val cy: Float,
        val slot: Float,
        val fill: Int,
        val ring: Int,
        val digit: Int
    )

    val markers = ArrayList<Marker>()

    /** The vertical gaps around the page's furniture, in pixels, measured where it is drawn. */
    var bandRowIndex: Int = -1
    var bandTop: Float = Float.NaN
    var bandBottom: Float = Float.NaN
    var bandGapAbove: Float = Float.NaN
    var bandGapBelow: Float = Float.NaN

    var bandToBasmala: Float = Float.NaN
    var pendingBandToBasmala: Boolean = false

    var basmalaRowIndex: Int = -1
    var basmalaInkTop: Float = Float.NaN
    var basmalaInkBottom: Float = Float.NaN
    var basmalaGapAbove: Float = Float.NaN
    var basmalaGapBelow: Float = Float.NaN

    var headerBottom: Float = Float.NaN
    var firstTextInkTop: Float = Float.NaN
    var lastTextInkBottom: Float = Float.NaN

    fun reset() {
        markers.clear()
        bandRowIndex = -1
        bandTop = Float.NaN
        bandBottom = Float.NaN
        bandGapAbove = Float.NaN
        bandGapBelow = Float.NaN
        bandToBasmala = Float.NaN
        pendingBandToBasmala = false
        basmalaRowIndex = -1
        basmalaInkTop = Float.NaN
        basmalaInkBottom = Float.NaN
        basmalaGapAbove = Float.NaN
        basmalaGapBelow = Float.NaN
        headerBottom = Float.NaN
        firstTextInkTop = Float.NaN
        lastTextInkBottom = Float.NaN
    }

    fun recordMarker(cx: Float, cy: Float, slot: Float, fill: Int, ring: Int, digit: Int) {
        // One entry per distinct position: the page is drawn twice, so the same marker is
        // recorded twice and only the second pass is the one on screen.
        markers.removeAll { it.cx == cx && it.cy == cy && it.slot == slot }
        markers.add(Marker(cx, cy, slot, fill, ring, digit))
    }
}
