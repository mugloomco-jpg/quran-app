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
 * Places one line's words across the measure, right to left, the way Arabic is set.
 *
 * The widths handed in are the words' INK widths, not the widths the text engine reports
 * for them: an Arabic word's final letter overhangs the box it is measured in, so placing
 * by the box leaves the line's ink short of the margin on one end and past it on the other.
 * Placing by the ink is what makes every line end exactly on the measure.
 *
 * The line is set as:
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
    justify: Boolean,
    minGap: Float = 0f
): List<PlacedWord> {
    if (words.isEmpty()) return emptyList()
    val available = right - left
    val markers = words.count { it.second != null }
    val natural = widths.sum() + slot * markers + space * (words.size - 1)
    val leftover = available - natural
    // Every line is set to the measure: the gaps between its words take up whatever the
    // words and the rosettes leave, so the first word starts at the right margin and the
    // last ends at the left, on every line of every page. A line of one word has no gap
    // to give, so it alone is centred.
    // The gap a line may use: whatever fills it, but never less than the floor that keeps
    // two words visibly apart. A line that cannot reach the measure at that floor stays
    // short at the left margin rather than running its words together.
    val spread = justify && words.size > 1
    val fitted = if (spread) (available - (natural - space * (words.size - 1))) / (words.size - 1) else space
    val gap = if (spread) maxOf(fitted, minGap) else space
    // x is the right edge of the space still free; it moves leftwards as words are set.
    var x = right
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
