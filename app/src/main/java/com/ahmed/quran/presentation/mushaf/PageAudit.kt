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

    fun reset() {
        markers.clear()
    }

    fun recordMarker(cx: Float, cy: Float, slot: Float, fill: Int, ring: Int, digit: Int) {
        // One entry per distinct position: the page is drawn twice, so the same marker is
        // recorded twice and only the second pass is the one on screen.
        markers.removeAll { it.cx == cx && it.cy == cy && it.slot == slot }
        markers.add(Marker(cx, cy, slot, fill, ring, digit))
    }
}
