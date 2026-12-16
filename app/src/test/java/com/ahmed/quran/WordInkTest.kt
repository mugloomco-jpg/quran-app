package com.ahmed.quran

import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import com.ahmed.quran.presentation.mushaf.WordInk
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The frame the ink is measured in, which has to be the frame the page places words in.
 *
 * A mushaf word is right-to-left and its pen origin is its RIGHT edge: a line is set from the
 * right margin leftwards, so a word's ink hangs to the LEFT of that origin. Measure it the other
 * way round - `Canvas.drawText` does that by default, anchoring a run at its LEFT edge - and the
 * ink comes back one advance to the right of where the page will draw it. Every line's right end
 * is then inflated by about its first word's advance, `needGap` goes negative, the line is placed
 * wider than the measure and the drawn line ends short at the left.
 *
 * That is the fault of 16 Dec 2026: 3511 of 8820 lines short, 2512 unplaceable, and a 131px
 * inflation on page 8 row 8, a row that carries no ayah marker and whose advances total 1066.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class WordInkTest {

    @Test
    fun aWordsInkHangsLeftOfItsPenOrigin() {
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
                    ": the ink must hang to the left of the pen origin",
                ink.left < 0f && ink.right < advance * 0.5f
            )
            assertTrue(
                "'$word' measured ink " + ink.width() + "px wide for an advance of " + advance + "px",
                ink.width() > advance * 0.4f && ink.width() < advance * 1.6f
            )
        }
    }
}
