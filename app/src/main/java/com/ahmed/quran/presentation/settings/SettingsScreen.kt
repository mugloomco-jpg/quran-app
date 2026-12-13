package com.ahmed.quran.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.domain.model.ThemeMode
import com.ahmed.quran.domain.prayer.AsrJuristic
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.presentation.theme.QuranFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val locator = LocalServiceLocator.current
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository = locator.settingsRepository,
                    audioRepository = locator.audioRepository
                )
            }
        }
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val method by viewModel.method.collectAsStateWithLifecycle()
    val asrJuristic by viewModel.asrJuristic.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()

    var showMethodDialog by remember { mutableStateOf(false) }
    var showAsrDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text("الإعدادات") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("المظهر", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> "تلقائي"
                                    ThemeMode.LIGHT -> "نهاري"
                                    ThemeMode.DARK -> "ليلي"
                                }
                            )
                        }
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            Text("حجم خط المصحف", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                fontFamily = QuranFontFamily,
                fontSize = settings.fontSizeSp.sp,
                textAlign = TextAlign.Right,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
            Slider(
                value = settings.fontSizeSp,
                onValueChange = { viewModel.setFontSize(it) },
                valueRange = 18f..44f,
                steps = 12
            )

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            Text("مواقيت الصلاة", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMethodDialog = true }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("طريقة الحساب")
                Text(method.labelArabic, color = MaterialTheme.colorScheme.primary)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAsrDialog = true }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("مذهب العصر")
                Text(
                    if (asrJuristic == AsrJuristic.HANAFI) "الحنفي" else "الشافعي",
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("تنبيه الأذان", modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.adhanEnabled,
                    onCheckedChange = { viewModel.setAdhanEnabled(it) }
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            Text("التخزين", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "التلاوات المحملة: ${"%.1f".format(storageBytes / (1024.0 * 1024.0))} ميجابايت",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            Text("عن التطبيق", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "تطبيق القرآن الكريم - يعمل بدون إنترنت. نص المصحف برواية حفص عن عاصم " +
                    "(الرسم العثماني) مدمج في التطبيق، ومواقيت الصلاة تُحسب على الجهاز.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = "النسخة 1.0.0",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            title = { Text("طريقة حساب المواقيت") },
            text = {
                Column {
                    CalculationMethod.entries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showMethodDialog = false
                                    viewModel.setMethod(entry)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = entry == method,
                                onClick = {
                                    showMethodDialog = false
                                    viewModel.setMethod(entry)
                                }
                            )
                            Text(entry.labelArabic)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMethodDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showAsrDialog) {
        AlertDialog(
            onDismissRequest = { showAsrDialog = false },
            title = { Text("مذهب حساب العصر") },
            text = {
                Column {
                    listOf(AsrJuristic.SHAFI to "الشافعي (ظل واحد)", AsrJuristic.HANAFI to "الحنفي (ظلان)")
                        .forEach { (juristic, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAsrDialog = false
                                        viewModel.setAsrJuristic(juristic)
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = juristic == asrJuristic,
                                    onClick = {
                                        showAsrDialog = false
                                        viewModel.setAsrJuristic(juristic)
                                    }
                                )
                                Text(label)
                            }
                        }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAsrDialog = false }) { Text("إغلاق") }
            }
        )
    }
}
