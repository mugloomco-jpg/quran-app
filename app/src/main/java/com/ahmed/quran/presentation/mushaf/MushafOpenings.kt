package com.ahmed.quran.presentation.mushaf

import com.ahmed.quran.domain.model.MushafLine
import com.ahmed.quran.domain.model.MushafToken

/**
 * A surah opening on a page: the row its text starts on, and the rows the printed page
 * reserves above it for its decorated head and its basmala.
 *
 * The reservation is part of the page data and is never invented here: [bandRow] is the
 * row above the basmala and is null when the page reserves only one row, which is what the
 * print does when the surah opens the page itself and the running header carries its head.
 */
internal data class SurahOpening(
    val surahNumber: Int,
    val firstTextRow: Int,
    val bandRow: Int?,
    val basmalaRow: Int?
)

/**
 * What is drawn in an opening's reserved rows: its band, its basmala, or neither.
 *
 * [dropBandRow] is set when the surah opens the page itself: its name is already in the
 * running header, so the page draws no band of its own and gives the band's row up - the
 * basmala then sits at the top of the text area and the text follows it.
 */
internal data class OpeningFurniture(
    val bandRow: Int?,
    val basmalaRow: Int?,
    val dropBandRow: Boolean = false
)

/**
 * Every surah that opens on this page, in order, with the rows the page reserves for it.
 *
 * The opening is the first row of the run of text the surah begins. Keying it on the row
 * where ayah 1 CLOSES - which is what this did - found nothing whenever ayah 1 ran over
 * more than one line, because the row above that one is text: 22 of the book's 114
 * openings then drew no basmala and left the reserved row white, page 177 among them.
 */
internal fun surahOpenings(lines: List<MushafLine>): List<SurahOpening> {
    val out = ArrayList<SurahOpening>()
    val seen = HashSet<Int>()
    var runStart = -1
    lines.forEachIndexed { index, line ->
        if (line.tokens.isEmpty()) {
            runStart = -1
            return@forEachIndexed
        }
        if (runStart < 0) runStart = index
        val first = line.tokens.filterIsInstance<MushafToken.AyahMarker>()
            .firstOrNull { it.ayahNumber == 1 && it.surahNumber !in seen }
            ?: return@forEachIndexed
        seen.add(first.surahNumber)
        // A run starts after a blank row, so the row above the first text row is the
        // basmala's; the one above that, when the page has one, is the band's.
        val basmalaRow = (runStart - 1).takeIf { it >= 0 }
        val bandRow = (runStart - 2).takeIf { it >= 0 && lines[it].tokens.isEmpty() }
        out.add(SurahOpening(first.surahNumber, runStart, bandRow, basmalaRow))
    }
    return out
}

/**
 * The surah whose name the page's own band carries: the one the page OPENS with.
 *
 * The header used to name the surah that begins on the page, so on the 58 pages that hold
 * the end of one surah and the start of another it named the later one: page 221 opens
 * with Yunus 107-109 and its header read سورة هود.
 */
internal fun openingSurahOf(lines: List<MushafLine>): Int? =
    lines.asSequence()
        .flatMap { it.tokens.asSequence() }
        .filterIsInstance<MushafToken.AyahMarker>()
        .firstOrNull()
        ?.surahNumber

/**
 * What to draw in an opening's reserved rows. No reserved row is ever left blank: the
 * band and the basmala fill the two when the page reserves two, and a page that reserves
 * one gets its basmala there - or, for At-Tawbah, which has none, its decorated head.
 */
internal fun furnitureFor(
    opening: SurahOpening,
    pageNumber: Int,
    opensThePage: Boolean = false
): OpeningFurniture {
    // Page 1 is the display page: its block is placed from the band's foot, so its one
    // reserved row is not furniture. Al-Fatiha's basmala is its own first ayah.
    if (pageNumber == 1) return OpeningFurniture(null, null)
    if (opening.surahNumber == 1) return OpeningFurniture(null, null)
    val needsBasmala = opening.surahNumber != 9
    return when {
        // The page opens with this surah: no second band under the header, and the row it
        // would have taken is not left white - the block starts where the band's foot is.
        opening.bandRow != null && opensThePage ->
            OpeningFurniture(null, opening.basmalaRow, dropBandRow = true)
        opening.bandRow != null ->
            OpeningFurniture(opening.bandRow, if (needsBasmala) opening.basmalaRow else null)
        needsBasmala -> OpeningFurniture(null, opening.basmalaRow)
        else -> OpeningFurniture(opening.basmalaRow, null)
    }
}
