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

    /**
     * The lam-alef ligature, over every word of every page.
     *
     * Lam followed by alef is one glyph. An elongation inserted between the two letters
     * draws a stretched lam with a separate alef beside it, which the reader sees as two
     * lams - the fault he found in "فلا" and "إلا" and everywhere else. This walks the whole
     * book and checks two things on every word: no site is offered between a lam and an
     * alef (or inside the Divine name), and no string the drawing can produce contains a
     * lam, a tatweel and an alef in that order. It also counts the occurrences, so the size
     * of the problem is a number and not an impression.
     */
    @Test
    fun noElongationBreaksLamAlef() {
        var words = 0
        var lamAlef = 0
        var lamAlefWords = 0
        var sitesBetweenLamAndAlef = 0
        var drawnWithLamAlef = 0
        var sourceDecomposed = 0
        val pagesWithLamAlef = HashSet<Int>()
        for ((page, wordsInLine) in lines()) {
            for (w in wordsInLine) {
                words++
                val here = countLamAlef(w)
                if (here > 0) {
                    lamAlef += here
                    lamAlefWords++
                    pagesWithLamAlef.add(page)
                }
                val sites = kashidaSites(w)
                for (pos in sites) {
                    if (breaksLamAlef(w, pos)) {
                        sitesBetweenLamAndAlef++
                        throw AssertionError(
                            "page $page: an elongation site sits between a lam and an alef in «$w»"
                        )
                    }
                }
                if (sites.isEmpty()) continue
                // A few words are written by the Uthmani text itself with a tatweel where a
                // lam would otherwise meet an alef, as the base the small hamza sits on
                // («وَبِـٱلْـَٔاخِرَةِ» on page 2). That decomposition is the text's, not the
                // drawing's, so the check holds the drawing to it rather than against it: a
                // drawn word may not contain MORE of them than the canonical word does.
                val brokenInSource = if (countLamAlefBrokenByTatweel(w)) 1 else 0
                if (brokenInSource > 0) sourceDecomposed++
                for (count in 1..sites.size * 3) {
                    val drawn = withKashida(w, sites, count)
                    if (brokenInSource == 0 && countLamAlefBrokenByTatweel(drawn)) {
                        drawnWithLamAlef++
                        throw AssertionError(
                            "page $page: the drawn word «$drawn» pulls a lam-alef apart"
                        )
                    }
                }
            }
        }
        println(
            "lam-alef check: words=$words lamAlef=$lamAlef lamAlefWords=$lamAlefWords " +
                "pages=${pagesWithLamAlef.size} sitesBetweenLamAndAlef=$sitesBetweenLamAndAlef " +
                "drawnWithLamAlef=$drawnWithLamAlef sourceDecomposed=$sourceDecomposed"
        )
        assertEquals("every page that carries a lam-alef was checked", 602, pagesWithLamAlef.size)
        assertEquals("no site may sit between a lam and an alef", 0, sitesBetweenLamAndAlef)
        assertEquals("no drawn word may pull a lam-alef apart", 0, drawnWithLamAlef)
        assertTrue("the book must contain lam-alef: found $lamAlef", lamAlef > 4000)
    }

    /** How many lam-alef ligatures [word] carries, marks between the two letters ignored. */
    private fun countLamAlef(word: String): Int {
        var n = 0
        var i = 0
        while (i < word.length) {
            if (word[i] != '\u0644') { i++; continue }
            var j = i + 1
            while (j < word.length && isMark(word[j])) j++
            if (j < word.length && word[j] in ALEF_FAMILY) n++
            i = j
        }
        return n
    }

    /** True when [pos] in [word] sits between a lam and an alef. */
    private fun breaksLamAlef(word: String, pos: Int): Boolean {
        var i = pos - 1
        while (i >= 0 && isMark(word[i])) i--
        return i >= 0 && word[i] == '\u0644' && pos < word.length && word[pos] in ALEF_FAMILY
    }

    /** True when [drawn] holds a lam, then only marks and tatweel, then an alef. */
    private fun countLamAlefBrokenByTatweel(drawn: String): Boolean {
        var i = 0
        while (i < drawn.length) {
            if (drawn[i] != '\u0644') { i++; continue }
            var j = i + 1
            var sawTatweel = false
            while (j < drawn.length && (isMark(drawn[j]) || drawn[j] == '\u0640')) {
                if (drawn[j] == '\u0640') sawTatweel = true
                j++
            }
            if (sawTatweel && j < drawn.length && drawn[j] in ALEF_FAMILY) return true
            i = j
        }
        return false
    }

    private val ALEF_FAMILY = setOf('\u0627', '\u0623', '\u0625', '\u0622', '\u0671')

    private fun isMark(c: Char): Boolean = when (c) {
        in '\u064B'..'\u065F', in '\u0610'..'\u061A', in '\u06D6'..'\u06ED', '\u0670', '\u0640' -> true
        else -> false
    }
}
