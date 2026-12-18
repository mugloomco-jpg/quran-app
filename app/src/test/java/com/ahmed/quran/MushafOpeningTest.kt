package com.ahmed.quran

import com.ahmed.quran.domain.model.MushafLine
import com.ahmed.quran.domain.model.MushafToken
import com.ahmed.quran.presentation.mushaf.furnitureFor
import com.ahmed.quran.presentation.mushaf.openingSurahOf
import com.ahmed.quran.presentation.mushaf.surahOpenings
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The surah openings of the whole book: the basmala is drawn at every one of them, the
 * rows the page reserves for it are filled rather than left white, and the band at the top
 * of a page names the surah that page opens with.
 *
 * This walks the same two functions the page draws with - [surahOpenings] and
 * [furnitureFor] - so the numbers cannot drift from the render. Before they were one
 * function, the opening was keyed on the row where ayah 1 closes; 22 of the 114 openings
 * then drew no basmala, 46 pages carried a white row at an opening, and 58 pages named the
 * wrong surah in their band.
 */
@RunWith(RobolectricTestRunner::class)
class MushafOpeningTest {

    private fun pages(): List<Pair<Int, List<MushafLine>>> {
        val root = JSONObject(File("src/main/assets/quran/pages.json").readText())
        val arr = root.getJSONArray("pages")
        return (0 until arr.length()).map { i ->
            val page = arr.getJSONObject(i)
            val lines = page.getJSONArray("l")
            page.getInt("p") to (0 until lines.length()).map { li ->
                val line = lines.getJSONArray(li)
                MushafLine(
                    (0 until line.length()).map { ti ->
                        val token = line.getString(ti)
                        if (token.startsWith("#")) {
                            val parts = token.substring(1).split(":")
                            MushafToken.AyahMarker(parts[0].toInt(), parts[1].toInt())
                        } else {
                            MushafToken.Word(token)
                        }
                    }
                )
            }
        }
    }

    @Test
    fun everyOpeningDrawsItsBasmalaAndFillsItsRows() {
        var openings = 0
        var openingThePage = 0
        val missingBasmala = ArrayList<String>()
        val whiteRows = ArrayList<String>()
        val onText = ArrayList<String>()
        val missingBand = ArrayList<String>()
        pages().forEach { (number, lines) ->
            val firstContent = lines.indexOfFirst { it.tokens.isNotEmpty() }
            surahOpenings(lines).forEach { opening ->
                openings++
                val opensThePage = opening.firstTextRow == firstContent
                if (opensThePage) openingThePage++
                val furniture = furnitureFor(opening, number)
                val needsBasmala = opening.surahNumber != 1 && opening.surahNumber != 9
                if (needsBasmala && furniture.basmalaRow == null) {
                    missingBasmala.add("page $number surah ${opening.surahNumber}")
                }
                // The print draws the band wherever the page reserves a row for it, the pages
                // that open with a surah included: page 177 carries the header, the band
                // سورة الأنفال, the basmala, then the first line, and page 187 carries the band
                // سورة التوبة with no basmala. Where the page reserves only the basmala's row
                // it draws no band - page 208 runs header, basmala, first line.
                if (opening.bandRow != null || !needsBasmala) {
                    if (furniture.bandRow == null) {
                        missingBand.add("page $number surah ${opening.surahNumber}")
                    }
                }
                // Every row the page reserves for an opening is filled by that opening's own
                // furniture: a reserved row left white is the defect the user saw on page 177.
                val reserved = listOfNotNull(opening.bandRow, opening.basmalaRow).toSet()
                val filled = listOfNotNull(furniture.bandRow, furniture.basmalaRow).toSet()
                if (!filled.containsAll(reserved)) {
                    whiteRows.add(
                        "page $number surah ${opening.surahNumber}: reserved $reserved filled $filled"
                    )
                }
                listOfNotNull(furniture.bandRow, furniture.basmalaRow).forEach { row ->
                    if (lines[row].tokens.isNotEmpty()) {
                        onText.add("page $number surah ${opening.surahNumber} row $row")
                    }
                }
            }
        }
        assertEquals("114 surah openings", 114, openings)
        assertEquals("openings that begin at the top of a page", 56, openingThePage)
        assertEquals("openings with no basmala", emptyList<String>(), missingBasmala)
        assertEquals("openings with no surah band", emptyList<String>(), missingBand)
        assertEquals("openings with a reserved row left white", emptyList<String>(), whiteRows)
        assertEquals("furniture drawn on a row that carries text", emptyList<String>(), onText)
    }

    @Test
    fun theBandAtTheTopNamesTheSurahThePageOpensWith() {
        val wrong = ArrayList<String>()
        pages().forEach { (number, lines) ->
            val firstContent = lines.indexOfFirst { it.tokens.isNotEmpty() }
            val named = openingSurahOf(lines)
            assertNotNull("page $number names a surah", named)
            surahOpenings(lines)
                .filter { it.firstTextRow > firstContent }
                .forEach { later ->
                    if (later.surahNumber == named) {
                        wrong.add("page $number names ${later.surahNumber}, which begins part-way down it")
                    }
                }
        }
        assertEquals("pages naming the surah that begins part-way down", emptyList<String>(), wrong)
    }

    @Test
    fun aPageThatOpensWithASurahNamesIt() {
        val unnamed = ArrayList<Int>()
        pages().forEach { (number, lines) ->
            val opening = surahOpenings(lines).firstOrNull() ?: return@forEach
            val firstContent = lines.indexOfFirst { it.tokens.isNotEmpty() }
            if (opening.firstTextRow == firstContent && openingSurahOf(lines) != opening.surahNumber) {
                unnamed.add(number)
            }
        }
        assertTrue("pages whose first surah is not the one they open with: $unnamed", unnamed.isEmpty())
    }
}
