package com.ahmed.quran

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.quran.core.DefaultAppDispatchers
import com.ahmed.quran.data.mushaf.MushafPageRepositoryImpl
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.MushafPage
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.prayer.Prayer
import com.ahmed.quran.domain.prayer.PrayerTimesCalculator
import com.ahmed.quran.presentation.components.AyahRow
import com.ahmed.quran.presentation.components.BasmalaLine
import com.ahmed.quran.presentation.home.HomeContent
import com.ahmed.quran.presentation.mushaf.MushafPageView
import com.ahmed.quran.presentation.mushaf.MushafTopBar
import com.ahmed.quran.presentation.prayer.PrayerTimeRow
import com.ahmed.quran.presentation.reader.AyahActionSheetContent
import com.ahmed.quran.presentation.theme.PagePalette
import com.ahmed.quran.presentation.theme.QuranTheme
import com.ahmed.quran.core.ArabicText
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Headless render of the app's own composables with the app's own data, so a
 * screen can be looked at without a device. It proves layout, text and order.
 * It does not boot the app.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    private fun render(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply { setContent { QuranTheme { content() } } }
        activity.setContentView(view)
        ShadowLooper.idleMainLooper()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        val heightPx = (891 * density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        ShadowLooper.idleMainLooper()
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun ayahsOf(surah: Int, count: Int): List<Ayah> {
        val raw = RuntimeEnvironment.getApplication().assets.open("quran/quran.json")
            .bufferedReader().use { it.readText() }
        val surahs = JSONObject(raw).getJSONArray("surahs")
        for (i in 0 until surahs.length()) {
            val s = surahs.getJSONObject(i)
            if (s.getInt("number") != surah) continue
            val list = s.getJSONArray("ayahs")
            return (0 until minOf(count, list.length())).map { index ->
                val a = list.getJSONObject(index)
                Ayah(
                    id = surah * 1000 + a.getInt("n"),
                    surahNumber = surah,
                    numberInSurah = a.getInt("n"),
                    text = a.getString("t"),
                    juz = a.getInt("j"),
                    page = a.getInt("p"),
                    hizbQuarter = a.getInt("h"),
                    sajda = a.getBoolean("s")
                )
            }
        }
        return emptyList()
    }

    private fun page(number: Int): MushafPage = runBlocking {
        MushafPageRepositoryImpl(RuntimeEnvironment.getApplication(), DefaultAppDispatchers).page(number)
    }

    /** The reader's header: bookmark, favourite, recitation, index. */
    @androidx.compose.runtime.Composable
    private fun ReaderHeader(title: String) {
        Surface(color = MaterialTheme.colorScheme.primary) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colorScheme.onPrimary)
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                listOf(
                    Icons.Filled.BookmarkBorder,
                    Icons.Filled.FavoriteBorder,
                    Icons.Filled.PlayArrow,
                    Icons.AutoMirrored.Filled.List
                ).forEach { icon ->
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp).padding(horizontal = 3.dp)
                    )
                }
            }
        }
    }

    private fun surah(number: Int, nameArabic: String) = Surah(
        number = number,
        nameArabic = nameArabic,
        nameEnglish = "",
        englishTranslation = "",
        revelationType = "Meccan",
        ayahCount = 0,
        startPage = 0
    )

    @Test
    fun mushaf_page_two() {
        val p = page(2)
        render("1-mushaf-page-2") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(2, "سُورَةُ البَقَرَةِ"), juz = 1)
            }
        }
    }

    @Test
    fun mushaf_page_one() {
        val p = page(1)
        render("6-mushaf-page-1") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(
                    page = p, palette = PagePalette.Gold, surah = surah(1, "سُورَةُ الفَاتِحَةِ"), juz = 1,
                    ayahCounts = mapOf(1 to 7)
                )
            }
        }
    }

    @Test
    fun mushaf_page_three() {
        val p = page(3)
        render("7-mushaf-page-3") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(2, "سُورَةُ البَقَرَةِ"), juz = 1)
            }
        }
    }

    @Test
    fun reader_baqarah_head() {
        val ayahs = ayahsOf(2, 3)
        render("2-reader-baqarah-head") {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                ReaderHeader("سُورَةُ البَقَرَةِ")
                BasmalaLine()
                ayahs.forEach { ayah ->
                    AyahRow(
                        ayah = ayah,
                        fontSizeSp = 26f,
                        bookmarked = false,
                        onClick = {},
                        onToggleBookmark = {}
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }

    @Test
    fun reader_fatiha() {
        // The whole surah, not a head shot: the capture has to show that every ayah
        // of الفاتحة draws, which is what the earlier three-row capture could not say.
        val ayahs = ayahsOf(1, 99)
        render("3-reader-fatiha") {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                ReaderHeader("سُورَةُ الفَاتِحَةِ")
                ayahs.forEach { ayah ->
                    AyahRow(ayah = ayah, fontSizeSp = 26f, bookmarked = false, onClick = {}, onToggleBookmark = {})
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }

    @Test
    fun prayer_times() {
        val times = PrayerTimesCalculator.calculate(
            date = LocalDate.of(2026, 12, 13),
            latitude = 30.0444,
            longitude = 31.2357,
            zoneId = ZoneId.of("Africa/Cairo"),
            method = CalculationMethod.EGYPTIAN
        )
        render("4-prayer-times") {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Text(
                    "مواقيت اليوم · القاهرة",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp)
                )
                HorizontalDivider()
                Prayer.entries.forEach { prayer ->
                    val t = times.times[prayer] ?: return@forEach
                    PrayerTimeRow(
                        label = prayer.labelArabic,
                        clock = ArabicText.clock(t.hour, t.minute),
                        isNext = prayer == Prayer.ASR
                    )
                }
            }
        }
    }

    @Test
    fun ayah_action_sheet() {
        val ayah = ayahsOf(2, 1).first()
        render("5-ayah-sheet") {
            Box(Modifier.fillMaxSize().background(Color(0x66000000))) {
                Surface(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    AyahActionSheetContent(
                        ayah = ayah,
                        bookmarked = false,
                        favourite = false,
                        onToggleBookmark = {},
                        onToggleFavourite = {},
                        onPlay = {}
                    )
                }
            }
        }
    }

    private fun renderHome(
        name: String,
        background: Int,
        cardTint: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xF2FBF3E6),
        accent: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF6F5014),
        ink: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF2E2114),
        inkSoft: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF6B5636)
    ) {
        render(name) {
            HomeContent(
                lastRead = LastRead(surahNumber = 2, ayahNumber = 5, page = 3, updatedAt = 0L),
                surahs = listOf(surah(2, "سُورَةُ البَقَرَةِ")),
                nextPrayer = "العصر ٣:٤٧ م",
                bundledAudioEmpty = true,
                backgroundRes = background,
                cardTint = cardTint,
                accent = accent,
                ink = ink,
                inkSoft = inkSoft,
                onOpenMushaf = {},
                onOpenSearch = {},
                onOpenPrayer = {},
                onOpenQibla = {},
                onOpenAudio = {},
                onOpenBookmarks = {},
                onOpenFavourites = {},
                onOpenSettings = {},
                onOpenAdhkar = {},
                onOpenSurah = { _, _ -> }
            )
        }
    }

    @Test
    fun home_screen_flat() = renderHome("8-home-flat", R.drawable.home_bg_mosque)

    @Test
    fun home_screen_rich() = renderHome("9-home-rich", R.drawable.home_bg_mosque_rich)

    /** Page 3 at the phone's own resolution, with the reader's header over it. */
    @Test
    fun mushaf_page_three_phone() {
        val p = page(3)
        render("10-mushaf-page-3-phone") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(2, "سُورَةُ البَقَرَةِ"), juz = 1)
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(20.dp))
                        Text("صفحة ٣", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.BookmarkBorder, null, modifier = Modifier.size(20.dp))
                        Icon(Icons.Filled.FavoriteBorder, null, modifier = Modifier.size(20.dp))
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Icon(Icons.AutoMirrored.Filled.List, null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    /**
     * Two pages whose words the word-by-word check found on the wrong side of the page break:
     * 120 (Al-Ma'idah, juz 6) and 144 (Al-An'am, juz 8). Rendered so the printed order can be seen.
     */
    @Test
    fun mushaf_page_120_phone() {
        val p = page(120)
        render("11-mushaf-page-120-phone") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(5, "سُورَةُ المَائـِدَةِ"), juz = 6)
            }
        }
    }

    @Test
    fun mushaf_page_144_phone() {
        val p = page(144)
        render("12-mushaf-page-144-phone") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(6, "سُورَةُ الأَنۡعَامِ"), juz = 8)
            }
        }
    }

    /** Page 585 (Abasa, juz 30) and the last page, 604 (Al-Ikhlas, Al-Falaq, An-Nas). */
    @Test
    fun mushaf_page_585_phone() {
        val p = page(585)
        render("13-mushaf-page-585-phone") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(
                    page = p, palette = PagePalette.Gold, surah = surah(80, "سُورَةُ عَبَسَ"), juz = 30,
                    ayahCounts = mapOf(80 to 42)
                )
            }
        }
    }

    @Test
    fun mushaf_page_604_phone() {
        val p = page(604)
        render("14-mushaf-page-604-phone") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(
                    page = p,
                    palette = PagePalette.Gold,
                    surah = surah(112, "سُورَةُ الإِخْلَاصِ"),
                    juz = 30,
                    surahNames = mapOf(
                        112 to "سُورَةُ الإِخْلَاصِ",
                        113 to "سُورَةُ الفَلَقِ",
                        114 to "سُورَةُ النَّاسِ"
                    ),
                    ayahCounts = mapOf(112 to 4, 113 to 5, 114 to 6)
                )
            }
        }
    }

    /** The longest surah names in the book, each in the band where it really appears. */
    private fun bandCase(name: String, page: Int, number: Int, arabic: String) {
        val p = page(page)
        render(name) {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(number, arabic), juz = 30)
            }
        }
    }

    @Test
    fun band_mutaffifin() = bandCase("15-band-mutaffifin", 587, 83, "سُورَةُ المُطَفِّفِينَ")

    @Test
    fun band_tariq() = bandCase("16-band-tariq", 591, 86, "سُورَةُ الطَّارِقِ")

    @Test
    fun band_ala() = bandCase("17-band-ala", 592, 87, "سُورَةُ الأَعۡلَىٰ")

    @Test
    fun band_sharh() = bandCase("18-band-sharh", 596, 94, "سُورَةُ الشَّرۡحِ")

    @Test
    fun band_qadr() = bandCase("19-band-qadr", 598, 97, "سُورَةُ القَدۡرِ")

    @Test
    fun band_bayyinah() = bandCase("20-band-bayyinah", 598, 98, "سُورَةُ البَيِّنَةِ")

    @Test
    fun band_takathur() = bandCase("21-band-takathur", 600, 102, "سُورَةُ التَّكَاثُرِ")

    @Test
    fun band_asr() = bandCase("22-band-asr", 601, 103, "سُورَةُ العَصۡرِ")

    @Test
    fun home_photo_sultanahmet() = renderHome(
        "11-home-sultanahmet",
        R.drawable.home_photo_sultanahmet,
        androidx.compose.ui.graphics.Color(0xFFF6EBDD),
        androidx.compose.ui.graphics.Color(0xFF7A4A1E)
    )

    @Test
    fun home_photo_putra() = renderHome(
        "12-home-putra",
        R.drawable.home_photo_putra,
        androidx.compose.ui.graphics.Color(0xFFFBF0DC),
        androidx.compose.ui.graphics.Color(0xFF8A5A0A)
    )

    @Test
    fun home_photo_badshahi() = renderHome(
        "13-home-badshahi",
        R.drawable.home_photo_badshahi,
        androidx.compose.ui.graphics.Color(0xFFF4EFEA),
        androidx.compose.ui.graphics.Color(0xFF6B3A2A)
    )

    /** DESIGN ONLY, not a build: the proposed bottom bar over a full page. */
    @Test
    fun reading_screen_bottom_bar_design() {
        val p = page(3)
        val palette = PagePalette.Gold
        render("14-reading-design-bottombar") {
            Box(Modifier.fillMaxSize().background(palette.ground)) {
                MushafPageView(page = p, palette = palette, surah = surah(2, "سُورَةُ البَقَرَةِ"), juz = 1)
                Surface(
                    color = palette.band,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 26.dp)
                        .padding(horizontal = 22.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(26.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Icons.Filled.Search,
                            Icons.Filled.Headphones,
                            Icons.Filled.Favorite,
                            Icons.Filled.Bookmark,
                            Icons.Filled.Home
                        ).forEach { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = palette.bandInk,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    /** Putra pulled back, with the cards translucent over the photo. */
    @Test
    fun home_putra_wide_translucent() = renderHome(
        "15-home-putra-wide",
        R.drawable.home_photo_putra_wide,
        androidx.compose.ui.graphics.Color(0xD6FBF0DC),
        androidx.compose.ui.graphics.Color(0xFF8A5A0A)
    )

    /** Sultanahmet pulled in close, cards translucent over it. */
    @Test
    fun home_sultanahmet_close() = renderHome(
        "16-home-sultanahmet-close",
        R.drawable.home_photo_sultanahmet_close,
        androidx.compose.ui.graphics.Color(0xD6FBF3E6),
        androidx.compose.ui.graphics.Color(0xFF7A4A1E)
    )

    /** Page 585: the densest page of ayah marks in the mushaf, 40 of them. */
    @Test
    fun reading_page_585_dense_rosettes() {
        val p = page(585)
        render("17-reading-page-585") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(
                    page = p, palette = PagePalette.Gold, surah = surah(80, "سُورَةُ عَبَسَ"), juz = 30,
                    ayahCounts = mapOf(80 to 42)
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(20.dp))
                        Text("صفحة ٥٨٥ · عبس", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.BookmarkBorder, null, modifier = Modifier.size(20.dp))
                        Icon(Icons.Filled.FavoriteBorder, null, modifier = Modifier.size(20.dp))
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Icon(Icons.AutoMirrored.Filled.List, null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    /** The reading screen's real header, over the page, as a tap shows it. */
    @Test
    fun mushaf_reader_header_real() {
        val p = page(585)
        render("25-mushaf-reader-header") {
            Column(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafTopBar(pageNumber = 585, onBack = {}, onOpenIndex = {})
                Box(Modifier.weight(1f)) {
                    MushafPageView(
                    page = p, palette = PagePalette.Gold, surah = surah(80, "سُورَةُ عَبَسَ"), juz = 30,
                    ayahCounts = mapOf(80 to 42)
                )
                }
            }
        }
    }

    /** A two digit page: the footer lozenge has to hold "٤٢" as well as "٥٨٥". */
    @Test
    fun reading_page_42_footer() {
        val p = page(42)
        render("18-reading-page-42") {
            Box(Modifier.fillMaxSize().background(PagePalette.Gold.ground)) {
                MushafPageView(page = p, palette = PagePalette.Gold, surah = surah(3, "سُورَةُ آل عِمْرَانَ"), juz = 3)
            }
        }
    }

    /** Five card palettes over the mosque prayer hall, so he can pick by number. */
    @Test
    fun palette_1_green_gold() = renderHome(
        "19-home-palette-1-green-gold",
        R.drawable.home_photo_mosque_hall,
        androidx.compose.ui.graphics.Color(0xF20F3D2E),
        androidx.compose.ui.graphics.Color(0xFFE8C87A),
        androidx.compose.ui.graphics.Color(0xFFEBD49A),
        androidx.compose.ui.graphics.Color(0xFFC8B487)
    )

    @Test
    fun palette_2_navy_cream() = renderHome(
        "20-home-palette-2-navy-cream",
        R.drawable.home_photo_mosque_hall,
        androidx.compose.ui.graphics.Color(0xF210233D),
        androidx.compose.ui.graphics.Color(0xFFE4C88A),
        androidx.compose.ui.graphics.Color(0xFFF6EEDC),
        androidx.compose.ui.graphics.Color(0xFFC9C0AE)
    )

    @Test
    fun palette_3_ivory_brown() = renderHome(
        "21-home-palette-3-ivory-brown",
        R.drawable.home_photo_mosque_hall,
        androidx.compose.ui.graphics.Color(0xF5F3E9D4),
        androidx.compose.ui.graphics.Color(0xFF8A5A0A),
        androidx.compose.ui.graphics.Color(0xFF3A2A18),
        androidx.compose.ui.graphics.Color(0xFF6B573C)
    )

    @Test
    fun palette_4_charcoal_gold() = renderHome(
        "22-home-palette-4-charcoal-gold",
        R.drawable.home_photo_mosque_hall,
        androidx.compose.ui.graphics.Color(0xF21C1C1A),
        androidx.compose.ui.graphics.Color(0xFFD9B86A),
        androidx.compose.ui.graphics.Color(0xFFE3C27E),
        androidx.compose.ui.graphics.Color(0xFFB9A98A)
    )

    @Test
    fun palette_5_teal_cream() = renderHome(
        "23-home-palette-5-teal-cream",
        R.drawable.home_photo_mosque_hall,
        androidx.compose.ui.graphics.Color(0xF210453F),
        androidx.compose.ui.graphics.Color(0xFFD8BE85),
        androidx.compose.ui.graphics.Color(0xFFF2E9D6),
        androidx.compose.ui.graphics.Color(0xFFBFB49B)
    )

    /** The shipped home screen: green cards, gold type, header scrim over the photo. */
    @Test
    fun home_final_green_gold() {
        render("24-home-final-green-gold") {
            HomeContent(
                lastRead = LastRead(surahNumber = 2, ayahNumber = 5, page = 3, updatedAt = 0L),
                surahs = listOf(surah(2, "سُورَةُ البَقَرَةِ")),
                nextPrayer = "العصر ٣:٤٧ م",
                bundledAudioEmpty = true,
                backgroundRes = R.drawable.home_photo_mosque_hall,
                onOpenMushaf = {},
                onOpenSearch = {},
                onOpenPrayer = {},
                onOpenQibla = {},
                onOpenAudio = {},
                onOpenBookmarks = {},
                onOpenFavourites = {},
                onOpenSettings = {},
                onOpenAdhkar = {},
                onOpenSurah = { _, _ -> }
            )
        }
    }
}
