package com.ahmed.quran

import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import com.ahmed.quran.presentation.mushaf.WordInk
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The frame the ink is measured in, which has to be the frame the page draws a word in.
 *
 * The page positions a word by the TOP-LEFT corner of its layout box and the ink fills that box
 * from its left edge, so a word drawn at x occupies [x, x + advance]: inkLeft is about 0 and
 * inkRight about the advance. The pen origin of an Arabic word is the RIGHT edge of the same box,
 * so a rect read as [-advance, 0] is one whole advance away from where the word is drawn; that
 * mistake moved every line off the right edge of the paper and made the placement's span come out
 * one word too wide (16 Dec 2026).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class WordInkTest {

    @Test
    fun aWordsInkFillsTheBoxThePageDrawsItIn() {
        val context = RuntimeEnvironment.getApplication()
        val typeface = ResourcesCompat.getFont(context, R.font.amiri_quran)
        assertTrue("the bundled Amiri Quran face did not load", typeface != null)
        val sizePx = 45f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = sizePx
        }
        val words = listOf(
            "بِسْمِ", "ٱلْحَمْدُ", "لِلَّهِ", "رَبِّ", "ٱلْعَٰلَمِينَ", "مَٰلِكِ", "يَوْمِ", "ٱلدِّينِ",
            "نَسْتَعِينُ", "ٱلْمُسْتَقِيمَ"
        )
        for (word in words) {
            val advance = paint.measureText(word)
            val ink = WordInk.measure(word, typeface, sizePx)
            assertTrue(
                "'$word' measured ink " + ink.left + ".." + ink.right +
                    " for an advance of " + advance +
                    ": the ink must sit in [0, advance], the box the page draws the word in",
                abs(ink.left) < advance * 0.25f && abs(ink.right - advance) < advance * 0.25f
            )
        }
    }
}
