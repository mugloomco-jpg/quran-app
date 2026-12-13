package com.ahmed.quran.domain.model

/**
 * One page of the Madani mushaf, kept exactly as it is printed: a fixed grid of
 * fifteen lines, each line carrying the words that belong to it. The page is
 * never re-flowed from the running text, because a mushaf page is a layout, not
 * a paragraph.
 */
data class MushafPage(
    val number: Int,
    val lines: List<MushafLine>
) {
    /** Lines that carry text. A short surah leaves the rest of the grid empty. */
    val contentLines: List<MushafLine> get() = lines.filter { it.tokens.isNotEmpty() }

    /** Surahs that begin on this page, in the order they appear. */
    val startingSurahs: List<Int>
        get() = contentLines
            .flatMap { it.tokens }
            .filterIsInstance<MushafToken.AyahMarker>()
            .filter { it.ayahNumber == 1 }
            .map { it.surahNumber }
            .distinct()
}

data class MushafLine(
    val tokens: List<MushafToken>
)

sealed interface MushafToken {

    /** A word as printed, with its tashkeel and Uthmani spelling. */
    data class Word(val text: String) : MushafToken

    /** The ayah marker printed at the end of an ayah, a rosette with its number. */
    data class AyahMarker(val surahNumber: Int, val ayahNumber: Int) : MushafToken
}

/** Ground of the mushaf page. Chosen in settings, gold is the default. */
enum class PageTone { GOLD, CREAM, NIGHT }
