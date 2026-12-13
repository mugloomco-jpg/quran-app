package com.ahmed.quran.domain.repository

import com.ahmed.quran.domain.model.MushafPage

/**
 * The printed mushaf: page data bundled with the app, so the page view works
 * with no network and no download.
 */
interface MushafPageRepository {

    /** Number of pages in the Madani division, 604. */
    val pageCount: Int

    suspend fun page(number: Int): MushafPage

    suspend fun allPages(): List<MushafPage>

    /** Which page an ayah is printed on, used to jump from search or a bookmark. */
    suspend fun pageOfAyah(surahNumber: Int, ayahNumber: Int): Int
}
