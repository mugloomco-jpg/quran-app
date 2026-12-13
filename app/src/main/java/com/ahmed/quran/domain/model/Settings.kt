package com.ahmed.quran.domain.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class ReaderSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontSizeSp: Float = 26f,
    val reciterId: String = "minshawi",
    val adhanEnabled: Boolean = true,
    /** Ground of the mushaf page; the reader picked the gold one. */
    val pageTone: PageTone = PageTone.GOLD,
    /** Mushaf zoom, 1f is the printed page filling the width. */
    val mushafZoom: Float = 1f
)
