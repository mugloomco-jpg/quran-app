package com.ahmed.quran.core

/**
 * Text helpers for Arabic search.
 *
 * The mushaf text in the database carries full tashkeel and uses the Uthmani
 * spelling, so a plain comparison would miss most queries: "الصلاة" is written
 * "ٱلصَّلَوٰة" there, "القرآن" carries a standalone hamza, and "الصابرين" has a
 * superscript alef instead of a full one. Both the stored copy and the query
 * are therefore reduced to a bare-letter form before they are compared.
 */
object ArabicText {

    private val DIACRITICS =
        Regex("[\u0610-\u061A\u064B-\u065F\u06D6-\u06DC\u06DF-\u06E8\u06EA-\u06ED\u08D3-\u08FF\uFEFF]")
    private val WHITESPACE = Regex("\\s+")

    private const val SUPERSCRIPT_ALEF = '\u0670'
    private const val STANDALONE_HAMZA = '\u0621'
    private const val TATWEEL = '\u0640'
    private const val ALEF = '\u0627'

    private fun base(raw: String, superscriptAlefAsAlif: Boolean): String {
        var s = DIACRITICS.replace(raw, "")
        s = if (superscriptAlefAsAlif) s.replace(SUPERSCRIPT_ALEF, ALEF)
        else s.replace(SUPERSCRIPT_ALEF.toString(), "")
        s = s.replace(STANDALONE_HAMZA.toString(), "")
            .replace('\u0623', ALEF) // أ
            .replace('\u0625', ALEF) // إ
            .replace('\u0622', ALEF) // آ
            .replace('\u0671', ALEF) // ٱ
            .replace('\u0649', '\u064A') // ى -> ي
            .replace('\u0626', '\u064A') // ئ -> ي
            .replace('\u0624', '\u0648') // ؤ -> و
            .replace('\u0629', '\u0647') // ة -> ه
        s = s.replace(TATWEEL.toString(), "")
        return WHITESPACE.replace(s.trim(), " ")
    }

    /** Query form: tashkeel and hamza removed, letter shapes unified. */
    fun normalize(raw: String): String = base(raw, superscriptAlefAsAlif = false)

    /**
     * Index form: the bare form plus the alternative spellings that the Uthmani
     * script hides, so a modern query still finds its ayahs.
     */
    fun searchableText(raw: String): String {
        val tokens = LinkedHashSet<String>()
        for (form in listOf(base(raw, false), base(raw, true))) {
            for (token in form.split(' ')) {
                if (token.isEmpty()) continue
                tokens.add(token)
                variantOf(token)?.let { tokens.add(it) }
            }
        }
        return tokens.joinToString(" ")
    }

    /** ـوة / ـوا in the Uthmani script are usually ـاة / ـا in modern spelling. */
    private fun variantOf(token: String): String? = when {
        token.length > 3 && token.endsWith("\u0648\u0647") -> token.dropLast(2) + "\u0627\u0647"
        token.length > 3 && token.endsWith("\u0648\u0627") -> token.dropLast(2) + "\u0627"
        else -> null
    }

    /** Builds an FTS4 MATCH expression: every token becomes a prefix query. */
    fun ftsQuery(raw: String): String? {
        val tokens = normalize(raw).split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }

    private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    /**
     * A clock reading as Arabic-Indic digits, "٠٥:٠٩".
     *
     * The whole value is wrapped in a left-to-right isolate (U+2066 ... U+2069)
     * because a plain "05:09" inside an Arabic paragraph is re-ordered by the
     * bidi algorithm and comes out as "09:05", which reads as a wrong time.
     */
    fun clock(hour: Int, minute: Int): String {
        val two = { value: Int -> if (value < 10) "0$value" else "$value" }
        return "\u2066" + toArabicDigits("${two(hour)}:${two(minute)}") + "\u2069"
    }

    private fun toArabicDigits(raw: String): String = buildString {
        for (c in raw) {
            if (c in '0'..'9') append(ARABIC_DIGITS[c - '0']) else append(c)
        }
    }

    fun toArabicDigits(value: Int): String = buildString {
        for (c in value.toString()) {
            if (c in '0'..'9') append(ARABIC_DIGITS[c - '0']) else append(c)
        }
    }
}
