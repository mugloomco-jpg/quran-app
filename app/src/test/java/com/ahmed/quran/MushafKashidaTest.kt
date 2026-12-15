package com.ahmed.quran

import com.ahmed.quran.presentation.mushaf.kashidaSites
import com.ahmed.quran.presentation.mushaf.stripKashida
import com.ahmed.quran.presentation.mushaf.withKashida
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The elongation is a drawing device and must never change the text.
 *
 * Every line of all 604 pages is elongated at every possible number of stretches, and the
 * tatweel is stripped back out: the result has to be the canonical line, character for
 * character. If this fails anywhere, the kashida is wrong, not the text.
 */
@RunWith(RobolectricTestRunner::class)
class MushafKashidaTest {

    private fun lines(): List<Pair<Int, List<String>>> {
        val root = JSONObject(File("src/main/assets/quran/pages.json").readText())
        val arr = root.getJSONArray("pages")
        val out = ArrayList<Pair<Int, List<String>>>()
        for (i in 0 until arr.length()) {
            val page = arr.getJSONObject(i)
            val pageNo = page.getInt("p")
            val ls = page.getJSONArray("l")
            for (li in 0 until ls.length()) {
                val line = ls.getJSONArray(li)
                val words = (0 until line.length()).map { line.getString(it) }.filter { !it.startsWith("#") }
                if (words.isNotEmpty()) out.add(pageNo to words)
            }
        }
        return out
    }

    @Test
    fun elongationNeverChangesTheText() {
        val all = lines()
        var words = 0
        var stretched = 0
        var sitesTotal = 0
        for ((page, wordsInLine) in all) {
            for (w in wordsInLine) {
                words++
                val sites = kashidaSites(w)
                sitesTotal += sites.size
                if (sites.isEmpty()) {
                    assertEquals("page $page: a word with no site must be drawn as it is", w, withKashida(w, sites, 1))
                    continue
                }
                for (count in 1..sites.size * 3) {
                    val drawn = withKashida(w, sites, count)
                    // The Uthmani text itself carries tatweel in words such as ٱلرَّحْمَـٰنِ,
                    // so both sides are compared with every tatweel removed: what the check
                    // proves is that the drawing added tatweel and changed nothing else.
                    assertEquals(
                        "page $page: stripping the elongation of «$w» must leave the text as it was",
                        stripKashida(w),
                        stripKashida(drawn)
                    )
                    assertEquals(
                        "page $page: «$w» gained characters other than tatweel",
                        w.length + count,
                        drawn.length
                    )
                    if (drawn != w) stretched++
                }
                assertTrue(
                    "page $page: an elongation appeared at the edge of «$w»",
                    withKashida(w, sites, sites.size).let { it.first() != '\u0640' && it.last() != '\u0640' }
                )
            }
        }
        println("kashida check: lines=${all.size} words=$words stretches=$stretched sites=$sitesTotal")
        assertTrue("no word offered an elongation site", sitesTotal > 0)
        assertEquals("every line was checked", 8820, all.size)
    }
}
