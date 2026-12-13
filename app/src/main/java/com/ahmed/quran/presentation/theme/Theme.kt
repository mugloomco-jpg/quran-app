package com.ahmed.quran.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.ahmed.quran.domain.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = TealDeep,
    onPrimary = Paper,
    primaryContainer = TealSoft,
    onPrimaryContainer = Ink,
    secondary = GoldDeep,
    onSecondary = Paper,
    secondaryContainer = Gold,
    onSecondaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = TealSoft,
    onSurfaceVariant = TealDeep
)

private val DarkColors = darkColorScheme(
    primary = TealSoft,
    onPrimary = Night,
    primaryContainer = TealMid,
    onPrimaryContainer = NightInk,
    secondary = Gold,
    onSecondary = Night,
    secondaryContainer = GoldDeep,
    onSecondaryContainer = NightInk,
    background = Night,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = TealDeep,
    onSurfaceVariant = TealSoft
)

@Composable
fun QuranTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        val context = LocalContext.current
        SideEffect {
            val window = (context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
