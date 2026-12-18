package com.ahmed.quran.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.R
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.domain.model.LastRead
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.presentation.theme.Gold
import com.ahmed.quran.presentation.theme.GoldDeep
import com.ahmed.quran.presentation.theme.TealDeep
import com.ahmed.quran.presentation.theme.TealSoft

private enum class CardState { BUILT, THIS_RELEASE, NEXT }

private data class HomeCard(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val state: CardState,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    onOpenMushaf: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenQibla: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenFavourites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onOpenSurah: (Int, Int) -> Unit
) {
    val locator = LocalServiceLocator.current
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    repository = locator.quranRepository,
                    audioRepository = locator.audioRepository,
                    prayerRepository = locator.prayerRepository
                )
            }
        }
    )
    val lastRead by viewModel.lastRead.collectAsStateWithLifecycle()
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val nextPrayer by viewModel.nextPrayerText.collectAsStateWithLifecycle()
    val bundledAudio by viewModel.bundledAudioSurahs.collectAsStateWithLifecycle()

    HomeContent(
        lastRead = lastRead,
        surahs = surahs,
        nextPrayer = nextPrayer,
        bundledAudioEmpty = bundledAudio.isEmpty(),
        // The approved mosque-interior photo. The screen used to point at the older
        // dusk scene, which is why the app did not match the render he approved.
        backgroundRes = R.drawable.home_photo_mosque_hall,
        onOpenMushaf = onOpenMushaf,
        onOpenSearch = onOpenSearch,
        onOpenPrayer = onOpenPrayer,
        onOpenQibla = onOpenQibla,
        onOpenAudio = onOpenAudio,
        onOpenBookmarks = onOpenBookmarks,
        onOpenFavourites = onOpenFavourites,
        onOpenSettings = onOpenSettings,
        onOpenAdhkar = onOpenAdhkar,
        onOpenSurah = onOpenSurah
    )
}

/** Warm paper for the cards, so the menus sit on the dusk scene as one design. */
// The chosen home palette: deep green cards with gold type, over the mosque hall.
private val CardGreen = Color(0xF20F3D2E)
private val GoldInk = Color(0xFFE8C87A)
private val GoldText = Color(0xFFEBD49A)
private val GoldSoft = Color(0xFFC8B487)
private val CardCream = Color(0xD6FBF3E6)
private val InkWarm = Color(0xFF2E2114)
private val InkSoft = Color(0xFF6B5636)
private val ChipCream = Color(0xFFEADBBE)

/**
 * The home screen's content, drawn over the mosque scene. It takes its data as
 * parameters so the same layout can be rendered headlessly for a design check.
 */
@Composable
fun HomeContent(
    lastRead: LastRead?,
    surahs: List<Surah>,
    nextPrayer: String,
    bundledAudioEmpty: Boolean,
    backgroundRes: Int,
    cardTint: Color = CardGreen,
    accent: Color = GoldInk,
    ink: Color = GoldText,
    inkSoft: Color = GoldSoft,
    onOpenMushaf: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenQibla: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenFavourites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onOpenSurah: (Int, Int) -> Unit
) {
    val cards = listOf(
        HomeCard("المصحف", "١١٤ سورة · مصحف المدينة · ٦٠٤ صفحات", Icons.Filled.MenuBook, CardState.BUILT, onOpenMushaf),
        HomeCard(
            "التلاوة",
            if (bundledAudioEmpty) "مشغل التلاوات" else "الفاتحة والبقرة · المنشاوي",
            Icons.Filled.Headphones, CardState.THIS_RELEASE, onOpenAudio
        ),
        HomeCard("مواقيت الصلاة", nextPrayer, Icons.Outlined.Mosque, CardState.BUILT, onOpenPrayer),
        HomeCard("القبلة", "بوصلة بمغناطيسية الجهاز", Icons.Outlined.Explore, CardState.THIS_RELEASE, onOpenQibla),
        HomeCard("بحث في القرآن", "بالكلمة أو الآية أو اسم السورة", Icons.Filled.Search, CardState.BUILT, onOpenSearch),
        HomeCard("العلامات المرجعية", "شاشة تجمع علاماتك", Icons.Filled.Bookmark, CardState.THIS_RELEASE, onOpenBookmarks),
        HomeCard("المفضلة", "آياتك المحفوظة في مكان واحد", Icons.Filled.Favorite, CardState.THIS_RELEASE, onOpenFavourites),
        HomeCard("الإعدادات", "المظهر · الخط · القارئ · المدينة", Icons.Filled.Settings, CardState.BUILT, onOpenSettings),
        HomeCard("الأذكار والأدعية", "١٣٤ باباً من حصن المسلم · بدون نت", Icons.Filled.Translate, CardState.THIS_RELEASE, onOpenAdhkar)
    )

    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(backgroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Android 15 draws the app edge to edge whatever we ask for, and this screen
                // had no inset handling at all: the last row of cards sat under the system
                // navigation bar, which is the screenshot he sent. The inset goes on the
                // scrolling content, not on the background, so the photo still runs to the
                // edge of the glass and the last card can scroll clear of the bar.
                .navigationBarsPadding()
        ) {
            HomeHeader()
            Column(Modifier.padding(horizontal = 16.dp)) {
                lastRead?.let { position ->
                    val surahName = surahs.firstOrNull { it.number == position.surahNumber }?.nameArabic
                        ?: "سورة ${position.surahNumber}"
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .clickable { onOpenSurah(position.surahNumber, position.ayahNumber) },
                        colors = CardDefaults.cardColors(
                            containerColor = cardTint,
                            contentColor = ink
                        ),
                        shape = RoundedCornerShape(24.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x40FFFFFF))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.18f)) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .size(28.dp)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 16.dp)
                            ) {
                                Text(
                                    "متابعة القراءة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                                Text(
                                    "$surahName · الآية ${ArabicText.toArabicDigits(position.ayahNumber)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ink
                                )
                                Text(
                                    "صفحة ${ArabicText.toArabicDigits(position.page)} من ٦٠٤",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = inkSoft
                                )
                            }
                        }
                    }
                }

                Column(Modifier.padding(top = 8.dp)) {
                    for (row in cards.chunked(2)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (card in row) {
                                FunctionCard(card, Modifier.weight(1f), cardTint, accent, ink, inkSoft)
                            }
                        }
                        Box(Modifier.height(12.dp))
                    }
                }
                Text(
                    text = "يعمل بدون إنترنت · ٦٢٣٦ آية · ١١ قارئاً",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFF6E8CC),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HomeHeader() {
    // A dark gradient, strongest at the very top: the title sits on bright brick in
    // every photograph, and a flat veil either washes the photo out or leaves the
    // title short of contrast.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xE6100D12),
                    0.55f to Color(0xA6100D12),
                    1.0f to Color(0x00100D12)
                ),
                RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 24.dp)
        ) {
            Text(
                "مصحفي",
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFFFDF4E3)
            )
            Text(
                "القرآن الكريم · يعمل بدون إنترنت",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFEFDDBB)
            )
        }
    }
}

@Composable
private fun FunctionCard(
    card: HomeCard,
    modifier: Modifier = Modifier,
    cardTint: Color = CardCream,
    accent: Color = GoldInk,
    ink: Color = InkWarm,
    inkSoft: Color = InkSoft
) {
    val enabled = card.state != CardState.NEXT
    val container = if (enabled) cardTint else cardTint.copy(alpha = 0.55f)
    val titleColor = if (enabled) ink else inkSoft
    val tint = when (card.state) {
        CardState.BUILT -> accent.copy(alpha = 0.18f)
        CardState.THIS_RELEASE -> accent.copy(alpha = 0.12f)
        CardState.NEXT -> Color.Transparent
    }
    Card(
        modifier = modifier
            .height(150.dp)
            .clickable(enabled = enabled, onClick = card.onClick),
        colors = CardDefaults.cardColors(containerColor = container),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x40FFFFFF))
    ) {
        Column(Modifier.padding(12.dp)) {
            Surface(shape = RoundedCornerShape(16.dp), color = tint) {
                Icon(
                    card.icon,
                    contentDescription = null,
                    tint = if (enabled) accent else inkSoft,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(22.dp)
                )
            }
            Text(
                card.title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                card.subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = inkSoft,
                modifier = Modifier.padding(top = 2.dp)
            )
            if (!enabled) {
                Text(
                    "قريباً",
                    style = MaterialTheme.typography.labelMedium,
                    color = inkSoft,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}
