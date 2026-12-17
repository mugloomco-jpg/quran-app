package com.ahmed.quran.presentation.mushaf

/**
 * Kashida: the elongation the printed mushaf uses to fill a line.
 *
 * The elongation is a rendering device only. It is added to the string that is drawn and
 * never to the page data: nothing here is stored, searched or compared, and
 * [stripKashida] turns any drawn line back into the canonical text it came from.
 */
internal const val KASHIDA = '\u0640'

/** Letters that do not join to the letter after them, so no elongation can start there. */
private val NON_JOINING = setOf(
    '\u0627', '\u0623', '\u0625', '\u0622', '\u0671', // alif, alif with hamza above/below, madda, wasla
    '\u062F', '\u0630', '\u0631', '\u0632',           // dal, dhal, ra, zay
    '\u0648', '\u0624',                                // waw, waw with hamza
    '\u0629', '\u0649', '\u0621'                       // ta marbuta, alif maqsura, hamza
)

/** The alef family: alef, alef with hamza above and below, alef with madda, alef wasla. */
private val ALEF_FAMILY = setOf('\u0627', '\u0623', '\u0625', '\u0622', '\u0671')

/**
 * True when an elongation at this point would pull apart letters the script joins into one
 * glyph of its own.
 *
 * Lam followed by alef is the lam-alef ligature: it is ONE shape, and a tatweel between the
 * two letters draws a stretched lam with a separate alef beside it, which reads as two lams.
 * The same goes for the lam-lam-heh of the Divine name. This is what put two lams in every
 * "فلا" and every "إلا" in the mushaf: the elongation was offered between the lam and the
 * alef because both are letters and the lam joins forward. The canonical text was never
 * wrong, and the face shapes the ligature correctly; the drawn string was wrong.
 */
private fun breaksLigature(before: Char, after: Char): Boolean =
    before == '\u0644' && (after in ALEF_FAMILY || after == '\u0644' || after == '\u0647')

private fun isMark(c: Char): Boolean = when (c) {
    in '\u064B'..'\u065F', in '\u0610'..'\u061A', in '\u06D6'..'\u06ED', '\u0670', '\u0640' -> true
    else -> false
}

private fun isArabicLetter(c: Char): Boolean =
    (c in '\u0621'..'\u063A') || (c in '\u0641'..'\u064A') || (c in '\u0671'..'\u06D3')

/**
 * The places inside [word] where an elongation can be inserted: after a letter that joins
 * forward, and after that letter's vowel marks. Boundaries at a word's ends are never
 * offered, so an elongation never runs across a word boundary.
 */
internal fun kashidaSites(word: String): List<Int> {
    val sites = ArrayList<Int>()
    var i = 0
    while (i < word.length) {
        val c = word[i]
        if (!isArabicLetter(c)) { i++; continue }
        var j = i + 1
        while (j < word.length && isMark(word[j])) j++
        if (j < word.length && isArabicLetter(word[j]) && c !in NON_JOINING &&
            !breaksLigature(c, word[j])
        ) sites.add(j)
        i = j
    }
    return sites
}

/** The canonical text of a drawn line: every elongation taken back out. */
internal fun stripKashida(text: String): String = text.replace(KASHIDA.toString(), "")

/**
 * [word] with [count] elongations spread evenly over [sites]. An elongation is only ever
 * inserted at a site, so it never crosses a word boundary and never starts where the
 * script cannot join.
 */
internal fun withKashida(word: String, sites: List<Int>, count: Int): String {
    if (sites.isEmpty() || count <= 0) return word
    val take = count
    val perSite = take / sites.size
    val extra = take % sites.size
    val at = HashMap<Int, Int>(sites.size)
    sites.forEachIndexed { j, pos -> at[pos] = perSite + if (j < extra) 1 else 0 }
    val sb = StringBuilder(word.length + take)
    for ((i, ch) in word.withIndex()) {
        val k = at[i]
        if (k != null) repeat(k) { sb.append(KASHIDA) }
        sb.append(ch)
    }
    return sb.toString()
}
