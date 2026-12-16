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
/**
 * What closing the lines cost, so the report can count it rather than describe it.
 */
internal object LineFit {
    var squeezed = 0
    var atHardFloor = 0
    var tightestGap = Float.MAX_VALUE
    val unplaceable = ArrayList<String>()
    fun reset() {
        squeezed = 0
        atHardFloor = 0
        tightestGap = Float.MAX_VALUE
        unplaceable.clear()
    }
}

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

/**
 * Places one line by the ink it draws, choosing the word gap so the line's INK, not its
 * boxes, spans the measure exactly.
 *
 * Tiling by ink widths is not the same thing as setting a line of type. Two neighbouring
 * words share the space between them: the left one's final letter overhangs its box into
 * the gap that is already there, and counting that overhang as width pushes every word
 * after it further left. On a line of eight or nine words that adds up to 10-30px, which
 * is what put the left end of a line through the frame while the right end sat correctly
 * on its margin.
 *
 * So the words are laid out by their advances, the way type is set, and only the two ENDS
 * of the line are corrected by ink: the gap is chosen so that the rightmost ink lands on
 * the right margin and the leftmost ink lands on the left margin. Everything in between
 * keeps its natural spacing.
 *
 * [inkLefts] and [inkRights] are the words' ink offsets from the LEFT EDGE of their own layout
 * box - the point the page hands `drawText` - so a letter that overhangs its advance
 * contributes to the end correction and nothing else. They are not pen-origin offsets: an
 * Arabic word's pen origin is the right edge of that box, and reading them as pen offsets is
 * what made every line's span come out one word too wide.
 */
internal fun placeLineByInk(
    words: List<Pair<String, Int?>>,
    advances: FloatArray,
    inkLefts: FloatArray,
    inkRights: FloatArray,
    slot: Float,
    space: Float,
    left: Float,
    right: Float,
    justify: Boolean,
    minGap: Float,
    hardMinGap: Float = minGap,
    label: String = ""
): List<PlacedWord> {
    if (words.isEmpty()) return emptyList()
    val n = words.size
    val available = right - left
    val gaps = n - 1
    // The box each word is drawn into, at zero gap, relative to the first word's box left.
    //
    // This is the whole of the line's arithmetic, and it is where the fault of 15-16 Dec lived.
    // The page does not position a word's PEN, it positions the top-left corner of the word's
    // layout box, and the ink fills that box from its left edge: a word drawn at x occupies
    // [x, x + advance]. So the next word's box starts one step of ITS OWN advance to the left,
    // `- advances[i]`, not the previous word's. Stepping by the previous word's advance (which
    // is what this did until 16 Dec) leaves every pair of words overlapping or gapped by
    // advances[i] - advances[i-1], and makes the line's span come out at
    // advances[0] + advanceSum - advances[last]: the "135px too wide at the right end" that
    // three sessions chased through getBoundingBox, the ink measurement and the size ratio.
    // It is not a bearing and no ink figure can correct it; it is one word counted twice.
    val boxLeft = FloatArray(n)
    for (i in 1 until n) {
        boxLeft[i] = boxLeft[i - 1] - advances[i] - (if (words[i - 1].second != null) slot else 0f)
    }
    fun inkMin(g: Float): Float {
        var m = Float.MAX_VALUE
        for (i in 0 until n) {
            val p = boxLeft[i] - g * i
            val l = p + inkLefts[i]
            if (l < m) m = l
            if (words[i].second != null && p - slot < m) m = p - slot
        }
        return m
    }
    fun inkMax(g: Float): Float {
        var m = -Float.MAX_VALUE
        for (i in 0 until n) {
            val p = boxLeft[i] - g * i
            val r = p + inkRights[i]
            if (r > m) m = r
        }
        return m
    }
    val span0 = inkMax(0f) - inkMin(0f)
    val needGap = if (gaps > 0) (available - span0) / gaps else space
    var gap = when {
        !justify || gaps == 0 -> space
        else -> maxOf(needGap, minGap)
    }
    var overflow = span0 + gap * gaps - available
    if (justify && gaps > 0 && overflow > 0f) {
        // Wider than the measure even at the page's gap floor. Close it on its own gaps,
        // and only its own, down to the hard floor. A line slightly tight is a blemish; a
        // line drawn off the paper is a fault.
        gap = maxOf(needGap, hardMinGap)
        overflow = span0 + gap * gaps - available
        if (overflow > 0f) {
            LineFit.unplaceable.add(label + " needs gap " + needGap + "px, still over by " + overflow + "px")
        } else {
            LineFit.squeezed++
            if (gap < LineFit.tightestGap) LineFit.tightestGap = gap
            if (gap <= hardMinGap + 0.0001f) LineFit.atHardFloor++
        }
    }
    val span = span0 + gap * gaps
    val lo = inkMin(gap)
    // Anchored on the measure's RIGHT for a right-to-left line: the line starts at its right
    // end, and pinning the left end instead threw the first word off the page whenever a
    // line came out wider than the measure. A centred line takes half of what it leaves.
    val shift = if (justify && gaps > 0) right - inkMax(gap) else left + (available - span) / 2f - lo
    if (label == "page 7 row 13" || label == "page 8 row 8" || label == "page 19 row 3" || label == "page 7 row 14") {
        println(
            "INKDBG " + label + " words=" + n + " markers=" + words.count { it.second != null } + " slot=" + slot +
                " space=" + space + " justify=" + justify + " advSum=" + advances.sum() +
                " span0=" + span0 + " needGap=" + needGap + " gap=" + gap +
                " minGap=" + minGap + " hardMinGap=" + hardMinGap + " span=" + span +
                " available=" + available + " shift=" + shift +
                " inkMin=" + inkMin(gap) + " inkMax=" + inkMax(gap) +
                " left=" + left + " right=" + right
        )
        // The per-word figures behind span0, so the frame the ink was measured in can be read
        // off the report instead of inferred from the totals: a word's inkLeft must be about
        // -advance and its inkRight a few px. If inkLeft is ~0 and inkRight ~advance, the
        // measurement is left-anchored and the whole line is placed by a width it does not have.
        println(
            "INKWORDS " + label + " adv=[" + advances.joinToString(",") +
                "] inkL=[" + inkLefts.joinToString(",") +
                "] inkR=[" + inkRights.joinToString(",") + "]"
        )
    }
    val out = ArrayList<PlacedWord>(n)
    for (i in 0 until n) {
        val p = boxLeft[i] - gap * i + shift
        out.add(
            PlacedWord(
                text = words[i].first,
                left = p,
                width = advances[i],
                marker = words[i].second,
                markerCenterX = p - slot / 2f
            )
        )
    }
    return out
}
