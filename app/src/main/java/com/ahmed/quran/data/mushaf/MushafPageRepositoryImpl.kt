package com.ahmed.quran.data.mushaf

import android.content.Context
import com.ahmed.quran.core.AppDispatchers
import com.ahmed.quran.domain.model.MushafLine
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.domain.model.MushafToken
import com.ahmed.quran.domain.repository.MushafPageRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Reads the bundled Madani page data: 604 pages, fifteen lines each, per-word
 * line breaks taken from the printed mushaf. The file is parsed once and kept
 * in memory, about two megabytes of tokens, so paging stays instant offline.
 */
class MushafPageRepositoryImpl(
    private val context: Context,
    private val dispatchers: AppDispatchers
) : MushafPageRepository {

    private val mutex = Mutex()
    private var cache: List<MushafPage>? = null
    private var ayahPages: Map<Long, Int>? = null

    override val pageCount: Int = PAGE_COUNT

    override suspend fun page(number: Int): MushafPage {
        val pages = load()
        return pages[number.coerceIn(1, pages.size) - 1]
    }

    override suspend fun allPages(): List<MushafPage> = load()

    override suspend fun pageOfAyah(surahNumber: Int, ayahNumber: Int): Int {
        load()
        return ayahPages?.get(key(surahNumber, ayahNumber)) ?: 1
    }

    private fun key(surah: Int, ayah: Int): Long = surah.toLong() * 1000L + ayah

    private suspend fun load(): List<MushafPage> {
        cache?.let { return it }
        return mutex.withLock {
            cache ?: withContext(dispatchers.io) { parse() }.also { parsed ->
                val map = HashMap<Long, Int>(8_000)
                for (page in parsed) {
                    for (line in page.lines) {
                        for (token in line.tokens) {
                            if (token is MushafToken.AyahMarker) {
                                map[key(token.surahNumber, token.ayahNumber)] = page.number
                            }
                        }
                    }
                }
                ayahPages = map
                cache = parsed
            }
        }
    }

    private fun parse(): List<MushafPage> {
        val raw = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val pagesArray = root.getJSONArray("pages")
        val pages = ArrayList<MushafPage>(pagesArray.length())
        for (i in 0 until pagesArray.length()) {
            val pageJson = pagesArray.getJSONObject(i)
            val linesJson = pageJson.getJSONArray("l")
            val lines = ArrayList<MushafLine>(linesJson.length())
            for (l in 0 until linesJson.length()) {
                val tokensJson = linesJson.getJSONArray(l)
                val tokens = ArrayList<MushafToken>(tokensJson.length())
                for (t in 0 until tokensJson.length()) {
                    val token = tokensJson.getString(t)
                    if (token.startsWith("#")) {
                        val split = token.substring(1).split(':')
                        if (split.size == 2) {
                            tokens.add(
                                MushafToken.AyahMarker(
                                    surahNumber = split[0].toIntOrNull() ?: 0,
                                    ayahNumber = split[1].toIntOrNull() ?: 0
                                )
                            )
                        }
                    } else if (token.isNotBlank()) {
                        tokens.add(MushafToken.Word(token))
                    }
                }
                lines.add(MushafLine(tokens))
            }
            pages.add(MushafPage(number = pageJson.getInt("p"), lines = lines))
        }
        return pages
    }

    private companion object {
        const val ASSET = "quran/pages.json"
        const val PAGE_COUNT = 604
    }
}
