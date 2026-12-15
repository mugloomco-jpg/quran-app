package com.ahmed.quran

import com.ahmed.quran.presentation.mushaf.placeLine
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Every line of every page, checked against the function that actually draws it.
 *
 * The page data was right while the render came out mirrored, because nothing checked
 * the placement. This walks all 604 pages through [placeLine] with synthetic word
 * widths and asserts the invariants the print has: the line's first word is its
 * rightmost, each following word sits to the left of the one before, and a verse marker
 * sits to the left of the last word of its verse. It counts words and markers too, so a
 * dropped token cannot pass.
 */
@RunWith(RobolectricTestRunner::class)
class MushafLineLayoutTest {

    private fun pages(): List<Pair<Int, List<List<String>>>> {
        val file = File("src/main/assets/quran/pages.json")
        val root = JSONObject(file.readText())
        val arr = root.getJSONArray("pages")
        return (0 until arr.length()).map { i ->
            val page = arr.getJSONObject(i)
            val lines = page.getJSONArray("l")
            page.getInt("p") to (0 until lines.length()).map { li ->
                val line = lines.getJSONArray(li)
                (0 until line.length()).map { ti -> line.getString(ti) }
            }
        }
    }

    private fun widthOf(text: String) = 0.55f * text.length

    @Test
    fun everyLineIsSetRightToLeftAndKeepsEveryWordAndMarker() {
        val all = pages()
        assertEquals("604 pages", 604, all.size)

        var words = 0
        var markers = 0
        var lines = 0
        val problems = ArrayList<String>()

        for ((pageNumber, pageLines) in all) {
            for ((lineIndex, tokens) in pageLines.withIndex()) {
                if (tokens.isEmpty()) continue
                lines++
                val texts = ArrayList<String>()
                val markerOf = ArrayList<Int?>()
                for (t in tokens) {
                    if (t.startsWith("#")) {
                        if (markerOf.isEmpty()) {
                            problems.add("page $pageNumber line ${lineIndex + 1}: marker $t opens the line")
                            continue
                        }
                        markerOf[markerOf.size - 1] = t.removePrefix("#").substringAfter(':').toInt()
                        markers++
                    } else {
                        texts.add(t)
                        markerOf.add(null)
                    }
                }
                words += texts.size
                val widths = FloatArray(texts.size) { widthOf(texts[it]) }
                val placed = placeLine(
                    words = texts.zip(markerOf),
                    widths = widths,
                    slot = 24f,
                    space = 9f,
                    left = 105f,
                    right = 1128f,
                    justify = true
                )
                val where = "page $pageNumber line ${lineIndex + 1}"

                if (placed.size != texts.size) {
                    problems.add("$where: ${placed.size} words placed of ${texts.size}")
                    continue
                }
                if (placed.first().right > 1128f + 0.5f) {
                    problems.add("$where: first word overhangs the right margin by ${placed.first().right - 1128f}")
                }
                if (placed.last().left < 105f - 0.5f) {
                    problems.add("$where: last word overhangs the left margin by ${105f - placed.last().left}")
                }
                for (i in 1 until placed.size) {
                    if (placed[i].left >= placed[i - 1].left) {
                        problems.add(
                            "$where: word ${i + 1} («${placed[i].text}») is not left of word $i " +
                                "(«${placed[i - 1].text}»): ${placed[i].left} vs ${placed[i - 1].left}"
                        )
                    }
                }
                for ((i, p) in placed.withIndex()) {
                    val m = p.marker ?: continue
                    if (p.markerCenterX >= p.left) {
                        problems.add("$where: marker $m of «${p.text}» is not left of its word")
                    }
                    val after = texts.subList(i + 1, texts.size)
                    if (after.any { widthOf(it) <= 0f }) problems.add("$where: empty word after marker $m")
                }
                for (p in placed) {
                    if (p.width <= 0f) problems.add("$where: word «${p.text}» has no width")
                }
            }
        }

        println("mushaf layout check: pages=${all.size} lines=$lines words=$words markers=$markers")
        assertTrue(
            "placement problems:\n" + problems.take(20).joinToString("\n") + "\n(${problems.size} total)",
            problems.isEmpty()
        )
        assertEquals("every verse carries its marker", 6236, markers)
    }
}
