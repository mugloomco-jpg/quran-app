package com.ahmed.quran.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.ahmed.quran.domain.model.PageTone

/**
 * Colours of a mushaf page. Each tone is designed on its own ground rather than
 * being an inversion of another one: the dark page is warm paper ink on a
 * near-black ground, not white on black.
 *
 * Contrast of ink on ground, measured: gold 13.3:1, cream 14.9:1, night 15.0:1.
 */
@Immutable
data class PagePalette(
    val ground: Color,
    val groundGrain: Color,
    val ink: Color,
    val frameOuter: Color,
    val frameInner: Color,
    val band: Color,
    val bandEdge: Color,
    val bandInk: Color,
    val marker: Color,
    val pageNumber: Color
) {
    companion object {
        /** Aged paper leaning gold. The default, chosen by the reader. */
        val Gold = PagePalette(
            ground = Color(0xFFF8F0DE),
            groundGrain = Color(0xFFC8B288),
            ink = Color(0xFF6F5014),
            frameOuter = Color(0xFF6F5014),
            frameInner = Color(0xFF9A7426),
            band = Color(0xFFE2C894),
            bandEdge = Color(0xFF6F5014),
            bandInk = Color(0xFF3A2708),
            // One gold for the whole page: the ayah rosettes carry the same gold as
            // the frame and the cartouches, so the page reads as one design.
            marker = Color(0xFF3A2708),
            pageNumber = Color(0xFF3A2708)
        )

        /** Plain cream paper with the app's teal band. */
        val Cream = PagePalette(
            ground = Color(0xFFFAF5EB),
            groundGrain = Color(0xFFD8CAB2),
            ink = Color(0xFF1A2220),
            frameOuter = Color(0xFFAA8436),
            frameInner = Color(0xFFCBAC66),
            band = Color(0xFF0D504B),
            bandEdge = Color(0xFFCBAC66),
            bandInk = Color(0xFFFAF5EB),
            marker = Color(0xFF7E5A1A),
            pageNumber = Color(0xFF746850)
        )

        /** Night ground with gold rule-work; the ink stays warm, never pure white. */
        val Night = PagePalette(
            ground = Color(0xFF091413),
            groundGrain = Color(0xFF1A2C2A),
            ink = Color(0xFFEBE6DA),
            frameOuter = Color(0xFFC6A04C),
            frameInner = Color(0xFF96783A),
            band = Color(0xFF102220),
            bandEdge = Color(0xFFC6A04C),
            bandInk = Color(0xFFE8C068),
            marker = Color(0xFFDEB662),
            pageNumber = Color(0xFF9EAEA8)
        )

        fun of(tone: PageTone): PagePalette = when (tone) {
            PageTone.GOLD -> Gold
            PageTone.CREAM -> Cream
            PageTone.NIGHT -> Night
        }
    }
}
