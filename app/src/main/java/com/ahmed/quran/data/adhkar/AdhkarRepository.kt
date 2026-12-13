package com.ahmed.quran.data.adhkar

import android.content.Context
import org.json.JSONObject

data class AdhkarCategory(
    val name: String,
    val paragraphs: List<String>,
    val footnote: String
)

/**
 * Hisn al-Muslim, bundled as assets/adhkar/hisn.json so the adhkar work with no
 * network. 134 categories, read once and cached in memory.
 */
class AdhkarRepository(private val context: Context) {

    @Volatile
    private var cache: List<AdhkarCategory>? = null

    fun categories(): List<AdhkarCategory> {
        cache?.let { return it }
        val root = JSONObject(
            context.assets.open(ASSET).bufferedReader().use { it.readText() }
        )
        val array = root.getJSONArray("categories")
        val result = ArrayList<AdhkarCategory>(array.length())
        for (i in 0 until array.length()) {
            val category = array.getJSONObject(i)
            val items = category.getJSONArray("items")
            val paragraphs = ArrayList<String>()
            val footnotes = ArrayList<String>()
            for (j in 0 until items.length()) {
                val item = items.getJSONObject(j)
                val text = item.optString("t")
                if (text.isNotBlank()) paragraphs += text
                val note = item.optString("f")
                if (note.isNotBlank()) footnotes += note
            }
            result += AdhkarCategory(
                name = category.getString("name"),
                paragraphs = paragraphs,
                footnote = footnotes.joinToString("\n")
            )
        }
        cache = result
        return result
    }

    private companion object {
        const val ASSET = "adhkar/hisn.json"
    }
}
