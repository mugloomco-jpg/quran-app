package com.ahmed.quran.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.domain.model.Ayah
import com.ahmed.quran.domain.model.Surah
import com.ahmed.quran.presentation.theme.QuranFontFamily

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun NumberBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(36.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun SurahRow(
    surah: Surah,
    hasBundledAudio: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NumberBadge(ArabicText.toArabicDigits(surah.number))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(surah.nameArabic, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${surah.englishTranslation} · ${ArabicText.toArabicDigits(surah.ayahCount)} آية · " +
                    if (surah.isMeccan) "مكية" else "مدنية",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (hasBundledAudio) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "تلاوة",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = "ص ${ArabicText.toArabicDigits(surah.startPage)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AyahRow(
    ayah: Ayah,
    fontSizeSp: Float,
    bookmarked: Boolean,
    favourite: Boolean = false,
    onClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleBookmark: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleFavourite: () -> Unit = {}
) {
    // Nothing sits beside the text: no badge column, no icons in the margin. The
    // ayah number rides at the end of the text the way a mushaf prints it, and
    // its colour is the only mark that a bookmark or a favourite is set.
    val markerColor = when {
        bookmarked -> MaterialTheme.colorScheme.secondary
        favourite -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    // The ayah number rides inside the text in ornate brackets, the way a printed
    // mushaf marks it, so nothing sits beside or over the ayat.
    val body = buildAnnotatedString {
        append(ayah.text)
        // A no-break space keeps the marker glued to the last word, so the number
        // can never be stranded alone on a line of its own.
        append("\u00A0")
        withStyle(SpanStyle(color = markerColor, fontSize = (fontSizeSp * 0.72f).sp)) {
            append("\uFD3F")
            append(ArabicText.toArabicDigits(ayah.numberInSurah))
            append("\uFD3E")
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = body,
            fontFamily = QuranFontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 2f).sp,
            textAlign = TextAlign.Right,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (ayah.sajda) {
            Text(
                text = "۩ موضع سجدة",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** The unnumbered basmala that stands at the head of a surah. */
@Composable
fun BasmalaLine(modifier: Modifier = Modifier) {
    Text(
        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        fontFamily = QuranFontFamily,
        fontSize = 26.sp,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun InfoPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun OutlinedBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .border(
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
fun VerticalSpacer(height: Int = 8) {
    Spacer(Modifier.height(height.dp))
}

@Composable
fun RowSpacer(width: Int = 8) {
    Spacer(Modifier.width(width.dp))
}

@Composable
fun RowOfPills(texts: List<String>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        texts.forEach { InfoPill(it) }
    }
}
