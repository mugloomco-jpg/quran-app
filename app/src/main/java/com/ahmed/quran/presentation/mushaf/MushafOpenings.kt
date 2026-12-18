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
 * The print draws the surah's ornamental band at EVERY opening, the ones that open a page
 * included: page 177 of the Madinah print carries the header, then the band سورة الأنفال
 * under it, then the basmala, then the first line. Page 187 carries the band سورة التوبة
 * and no basmala. So no opening gives its band's row up, whichever row the page reserves.
 */
internal data class OpeningFurniture(
    val bandRow: Int?,
    val basmalaRow: Int?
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
 * What to draw in an opening's reserved rows. No reserved row is ever left blank, and the
 * surah's band is drawn at every opening: the band and the basmala fill the two rows when
 * the page reserves two, and a page that reserves one gets its band there - At-Tawbah's
 * decorated head, which has no basmala under it, and Al-Fatiha's, whose basmala is its own
 * first ayah rather than furniture.
 */
internal fun furnitureFor(
    opening: SurahOpening,
    pageNumber: Int
): OpeningFurniture {
    // Page 1 reserves a single row above the Fatiha: it takes the surah's band, the way
    // every other page that opens with a surah does. Al-Fatiha's basmala is its first ayah
    // and is drawn as a line of text, not as furniture.
    if (pageNumber == 1 || opening.surahNumber == 1) {
        return OpeningFurniture(bandRow = opening.bandRow ?: opening.basmalaRow, basmalaRow = null)
    }
    val needsBasmala = opening.surahNumber != 9
    return when {
        // Two reserved rows: the band in the upper one, the basmala in the lower.
        opening.bandRow != null ->
            OpeningFurniture(opening.bandRow, if (needsBasmala) opening.basmalaRow else null)
        // One reserved row and a basmala: the print draws the basmala there and NO band - page
        // 208 of the Madinah print runs header, basmala, first line, with no band between them.
        needsBasmala -> OpeningFurniture(null, opening.basmalaRow)
        // One reserved row and no basmala (At-Tawbah): the band takes the row the basmala
        // would have had, which is what the print does on page 187.
        else -> OpeningFurniture(opening.basmalaRow, null)
    }
}
