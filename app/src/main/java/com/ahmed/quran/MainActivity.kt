package com.ahmed.quran

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.domain.model.ReaderSettings
import com.ahmed.quran.presentation.navigation.QuranNavHost
import com.ahmed.quran.presentation.theme.QuranTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val locator = (application as QuranApp).serviceLocator
        val openPrayer = intent?.getBooleanExtra(EXTRA_OPEN_PRAYER, false) == true

        setContent {
            CompositionLocalProvider(
                LocalServiceLocator provides locator,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                val settings by locator.settingsRepository.settings
                    .collectAsStateWithLifecycle(initialValue = ReaderSettings())

                QuranTheme(themeMode = settings.themeMode) {
                    QuranNavHost(openPrayerOnStart = openPrayer)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val permissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission(),
                        onResult = { }
                    )
                    LaunchedEffect(Unit) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    companion object {
        const val EXTRA_OPEN_PRAYER = "extra_open_prayer"
    }
}
