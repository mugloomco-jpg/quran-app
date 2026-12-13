package com.ahmed.quran.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ahmed.quran.presentation.audio.AudioScreen
import com.ahmed.quran.presentation.home.HomeScreen
import com.ahmed.quran.presentation.prayer.PrayerScreen
import com.ahmed.quran.presentation.reader.ReaderScreen
import com.ahmed.quran.presentation.search.SearchScreen
import com.ahmed.quran.presentation.settings.SettingsScreen

@Composable
fun QuranNavHost(
    openPrayerOnStart: Boolean,
    navController: NavHostController = rememberNavController()
) {
    LaunchedEffect(openPrayerOnStart) {
        if (openPrayerOnStart) navController.navigate(Destinations.PRAYER)
    }

    NavHost(navController = navController, startDestination = Destinations.HOME) {
        composable(Destinations.HOME) {
            HomeScreen(
                onOpenSurah = { surah, ayah -> navController.navigate(Destinations.reader(surah, ayah)) },
                onOpenSearch = { navController.navigate(Destinations.SEARCH) },
                onOpenPrayer = { navController.navigate(Destinations.PRAYER) },
                onOpenAudio = { navController.navigate(Destinations.AUDIO) },
                onOpenSettings = { navController.navigate(Destinations.SETTINGS) }
            )
        }

        composable(Destinations.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenAyah = { surah, ayah -> navController.navigate(Destinations.reader(surah, ayah)) }
            )
        }

        composable(Destinations.PRAYER) {
            PrayerScreen(onBack = { navController.popBackStack() })
        }

        composable(Destinations.AUDIO) {
            AudioScreen(
                onBack = { navController.popBackStack() },
                onOpenSurah = { surah -> navController.navigate(Destinations.reader(surah)) }
            )
        }

        composable(Destinations.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Destinations.READER_ROUTE,
            arguments = listOf(
                navArgument("surah") { type = NavType.IntType },
                navArgument("ayah") {
                    type = NavType.IntType
                    defaultValue = 1
                }
            )
        ) { entry ->
            val surahNumber = entry.arguments?.getInt("surah") ?: 1
            val ayahNumber = entry.arguments?.getInt("ayah") ?: 1
            ReaderScreen(
                surahNumber = surahNumber,
                startAyah = ayahNumber,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
