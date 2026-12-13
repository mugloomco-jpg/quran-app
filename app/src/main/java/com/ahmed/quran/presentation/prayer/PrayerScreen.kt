package com.ahmed.quran.presentation.prayer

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
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.domain.model.City
import com.ahmed.quran.domain.prayer.AsrJuristic
import com.ahmed.quran.domain.prayer.CalculationMethod
import com.ahmed.quran.domain.prayer.Prayer
import com.ahmed.quran.presentation.components.LoadingState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerScreen(onBack: () -> Unit) {
    val locator = LocalServiceLocator.current
    val viewModel: PrayerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                PrayerViewModel(
                    prayerRepository = locator.prayerRepository,
                    settingsRepository = locator.settingsRepository,
                    alarmScheduler = locator.alarmScheduler
                )
            }
        }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCityDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showAsrDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val text = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text("مواقيت الصلاة") },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث")
                    }
                    IconButton(onClick = { viewModel.useDeviceLocation() }) {
                        Icon(Icons.Filled.Place, contentDescription = "استخدم موقعي")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        if (state.loading) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item(key = "next") {
                val next = state.nextPrayer
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = state.locationLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = state.dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (next != null) {
                            val remaining = next.at.toInstant().toEpochMilli() - state.nowMillis
                            Text(
                                text = "الصلاة القادمة: ${next.prayer.labelArabic}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Text(
                                text = "باقي ${formatRemaining(remaining)}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item(key = "times_header") {
                Text(
                    "مواقيت اليوم",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            items(items = state.times, key = { it.first.name }) { entry ->
                val isNext = state.nextPrayer?.prayer == entry.first
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.first.labelArabic,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = ArabicText.toArabicDigits(entry.second.hour) + ":" +
                            entry.second.minute.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isNext) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onBackground
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }

            item(key = "settings") {
                Column(Modifier.padding(16.dp)) {
                    SettingRow(
                        title = "المدينة",
                        value = state.locationLabel,
                        onClick = { showCityDialog = true }
                    )
                    SettingRow(
                        title = "طريقة الحساب",
                        value = state.method.labelArabic,
                        onClick = { showMethodDialog = true }
                    )
                    SettingRow(
                        title = "مذهب العصر",
                        value = if (state.asrJuristic == AsrJuristic.HANAFI) "الحنفي" else "الشافعي",
                        onClick = { showAsrDialog = true }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تنبيه الأذان", modifier = Modifier.weight(1f))
                        Switch(
                            checked = state.adhanEnabled,
                            onCheckedChange = { viewModel.setAdhanEnabled(it) }
                        )
                    }
                    Text(
                        text = "اتجاه القبلة: ${ArabicText.toArabicDigits(state.qiblaDegrees.toInt())} درجة من الشمال",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        text = "الحساب يتم على الجهاز بدون إنترنت باستخدام إحداثيات الموقع المحفوظة.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (showCityDialog) {
        CityPickerDialog(
            cities = state.cities,
            selectedCityId = state.selectedCityId,
            onDismiss = { showCityDialog = false },
            onSelect = { cityId ->
                showCityDialog = false
                viewModel.selectCity(cityId)
            }
        )
    }

    if (showMethodDialog) {
        OptionsDialog(
            title = "طريقة حساب المواقيت",
            options = CalculationMethod.entries.map { it.labelArabic },
            selectedIndex = CalculationMethod.entries.indexOf(state.method),
            onDismiss = { showMethodDialog = false },
            onSelect = { index ->
                showMethodDialog = false
                viewModel.setMethod(CalculationMethod.entries[index])
            }
        )
    }

    if (showAsrDialog) {
        OptionsDialog(
            title = "مذهب حساب العصر",
            options = listOf("الشافعي (ظل واحد)", "الحنفي (ظلان)"),
            selectedIndex = if (state.asrJuristic == AsrJuristic.HANAFI) 1 else 0,
            onDismiss = { showAsrDialog = false },
            onSelect = { index ->
                showAsrDialog = false
                viewModel.setAsrJuristic(if (index == 1) AsrJuristic.HANAFI else AsrJuristic.SHAFI)
            }
        )
    }
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title)
        Text(value, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun CityPickerDialog(
    cities: List<City>,
    selectedCityId: Long?,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر المدينة") },
        text = {
            LazyColumn {
                items(items = cities, key = { it.id }) { city ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(city.id) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = city.id == selectedCityId,
                            onClick = { onSelect(city.id) }
                        )
                        Text(city.displayName)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun OptionsDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { index, option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(index) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = index == selectedIndex, onClick = { onSelect(index) })
                        Text(option)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

private fun formatRemaining(millis: Long): String {
    if (millis <= 0L) return "الآن"
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return ArabicText.toArabicDigits(hours.toInt()) + ":" +
        minutes.toString().padStart(2, '0') + ":" +
        seconds.toString().padStart(2, '0')
}
