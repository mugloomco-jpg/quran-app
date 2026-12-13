package com.ahmed.quran.presentation.adhkar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.data.adhkar.AdhkarCategory
import com.ahmed.quran.data.adhkar.AdhkarRepository
import androidx.compose.ui.platform.LocalContext
import com.ahmed.quran.presentation.theme.QuranFontFamily

private data class AdhkarHit(
    val category: AdhkarCategory,
    val text: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhkarScreen(initialCategory: String? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { AdhkarRepository(context) }
    val categories = remember { repository.categories() }
    var query by remember { mutableStateOf("") }
    var selected by remember {
        mutableStateOf(categories.firstOrNull { it.name == initialCategory })
    }

    val normalizedQuery = remember(query) { ArabicText.normalize(query) }

    val filtered = remember(normalizedQuery, categories) {
        if (normalizedQuery.isBlank()) categories
        else categories.filter { ArabicText.normalize(it.name).contains(normalizedQuery) }
    }

    // A phrase from the middle of a dhikr has to find it, so the search reads the
    // text of every item and keeps the chapter it came from beside each hit.
    val textHits = remember(normalizedQuery, categories) {
        if (normalizedQuery.isBlank()) emptyList()
        else categories.flatMap { category ->
            category.paragraphs
                .filter { ArabicText.normalize(it).contains(normalizedQuery) }
                .map { paragraph -> AdhkarHit(category, paragraph) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { if (selected != null) selected = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text(selected?.name ?: "الأذكار والأدعية") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        val category = selected
        if (category != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = category.paragraphs, key = { it.take(40) + it.length }) { paragraph ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Text(
                            text = paragraph,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            fontFamily = QuranFontFamily,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Right
                        )
                    }
                }
                if (category.footnote.isNotBlank()) {
                    item(key = "footnote") {
                        Text(
                            text = category.footnote,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    label = { Text("ابحث في الأذكار") },
                    singleLine = true
                )
                Text(
                    text = if (normalizedQuery.isBlank())
                        "${ArabicText.toArabicDigits(categories.size)} باباً من حصن المسلم · بدون إنترنت"
                    else
                        "${ArabicText.toArabicDigits(textHits.size)} نتيجة في ${ArabicText.toArabicDigits(filtered.size)} باباً",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyColumn(Modifier.fillMaxSize()) {
                    if (normalizedQuery.isNotBlank()) {
                        items(items = textHits, key = { it.category.name + "|" + it.text }) { hit ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selected = hit.category }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = hit.category.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = hit.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 4,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                    items(items = filtered, key = { it.name }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = item }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                ArabicText.toArabicDigits(item.paragraphs.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}
