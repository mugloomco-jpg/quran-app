package com.ahmed.quran.presentation.mushaf

/** One word of a printed line, placed on the page. */
internal data class PlacedWord(
    val text: String,
    val left: Float,
    val width: Float,
    val marker: Int?,
    val markerCenterX: Float
) {
    val right: Float get() = left + width
}

/**
 * Places one line's words across the measure, right to left, the way Arabic is set:
 * the first word of the line takes the right margin and each following word is placed
 * to its left. A verse marker is a slot of its own immediately to the left of the word
 * it closes, so it always sits after that word's last letter.
 *
 * Pure arithmetic with no fonts and no Compose, so the same function that draws the
 * page can be checked on the JVM over every page of the mushaf.
 */
internal fun placeLine(
    words: List<Pair<String, Int?>>,
    widths: FloatArray,
    slot: Float,
    space: Float,
    left: Float,
    right: Float,
    justify: Boolean
): List<PlacedWord> {
    if (words.isEmpty()) return emptyList()
    val available = right - left
    val markers = words.count { it.second != null }
    val natural = widths.sum() + slot * markers + space * (words.size - 1)
    val leftover = available - natural
    val wanted = if (words.size > 1) (space + leftover / (words.size - 1)) / space else 1f
    val spread = justify && words.size > 1 && wanted <= 1.35f && wanted >= 0.85f
    val gap = if (spread) space * wanted else space
    // x is the right edge of the space still free; it moves leftwards as words are set.
    var x = if (spread) right else right - (available - natural) / 2f
    val out = ArrayList<PlacedWord>(words.size)
    for (i in words.indices) {
        x -= widths[i]
        val leftEdge = x
        var markerCenterX = 0f
        val marker = words[i].second
        if (marker != null) {
            markerCenterX = x - slot / 2f
            x -= slot
        }
        out.add(PlacedWord(words[i].first, leftEdge, widths[i], marker, markerCenterX))
        if (i < words.size - 1) x -= gap
    }
    return out
}
