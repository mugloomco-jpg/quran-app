package com.ahmed.quran.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ahmed.quran.presentation.adhkar.AdhkarScreen
import com.ahmed.quran.presentation.audio.AudioScreen
import com.ahmed.quran.presentation.home.HomeScreen
import com.ahmed.quran.presentation.library.LibraryScreen
import com.ahmed.quran.presentation.mushaf.MushafScreen
import com.ahmed.quran.presentation.prayer.PrayerScreen
import com.ahmed.quran.presentation.qibla.QiblaScreen
import com.ahmed.quran.presentation.reader.ReaderScreen
import com.ahmed.quran.presentation.search.SearchScreen
import com.ahmed.quran.presentation.settings.SettingsScreen

@Composable
fun QuranNavHost(
    openPrayerOnStart: Boolean,
    openMushafOnStart: Boolean = false,
    navController: NavHostController = rememberNavController()
) {
    LaunchedEffect(openPrayerOnStart) {
        if (openPrayerOnStart) navController.navigate(Destinations.PRAYER)
    }
    LaunchedEffect(openMushafOnStart) {
        if (openMushafOnStart) navController.navigate(Destinations.mushaf())
    }

    NavHost(navController = navController, startDestination = Destinations.HOME) {
        composable(Destinations.HOME) {
            HomeScreen(
                onOpenMushaf = { navController.navigate(Destinations.mushaf()) },
                onOpenSearch = { navController.navigate(Destinations.SEARCH) },
                onOpenPrayer = { navController.navigate(Destinations.PRAYER) },
                onOpenQibla = { navController.navigate(Destinations.QIBLA) },
                onOpenAudio = { navController.navigate(Destinations.AUDIO) },
                onOpenBookmarks = { navController.navigate(Destinations.library(0)) },
                onOpenFavourites = { navController.navigate(Destinations.library(1)) },
                onOpenSettings = { navController.navigate(Destinations.SETTINGS) },
                onOpenAdhkar = { navController.navigate(Destinations.adhkar()) },
                onOpenSurah = { surah, ayah ->
                    navController.navigate(Destinations.mushaf(surah = surah, ayah = ayah))
                }
            )
        }

        composable(
            route = Destinations.MUSHAF_ROUTE,
            arguments = listOf(
                navArgument("index") {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument("surah") {
                    type = NavType.IntType
                    defaultValue = 0
                },
                navArgument("ayah") {
                    type = NavType.IntType
                    defaultValue = 1
                }
            )
        ) { entry ->
            MushafScreen(
                startWithIndex = entry.arguments?.getBoolean("index") ?: false,
                startAtSurah = entry.arguments?.getInt("surah") ?: 0,
                startAtAyah = entry.arguments?.getInt("ayah") ?: 1,
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Destinations.SEARCH) }
            )
        }

        composable(Destinations.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenAyah = { surah, ayah ->
                    navController.navigate(Destinations.mushaf(surah = surah, ayah = ayah))
                }
            )
        }

        composable(Destinations.PRAYER) {
            PrayerScreen(onBack = { navController.popBackStack() })
        }

        composable(Destinations.QIBLA) {
            QiblaScreen(onBack = { navController.popBackStack() })
        }

        composable(Destinations.AUDIO) {
            AudioScreen(
                onBack = { navController.popBackStack() },
                onOpenSurah = { surah -> navController.navigate(Destinations.mushaf(surah = surah)) }
            )
        }

        composable(
            route = Destinations.ADHKAR_ROUTE,
            arguments = listOf(
                navArgument("category") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            val category = entry.arguments?.getString("category").orEmpty()
            AdhkarScreen(
                initialCategory = category.ifBlank { null },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Destinations.LIBRARY_ROUTE,
            arguments = listOf(
                navArgument("tab") {
                    type = NavType.IntType
                    defaultValue = 0
                }
            )
        ) { entry ->
            LibraryScreen(
                initialTab = entry.arguments?.getInt("tab") ?: 0,
                onBack = { navController.popBackStack() },
                onOpenAyah = { surah, ayah ->
                    navController.navigate(Destinations.mushaf(surah = surah, ayah = ayah))
                }
            )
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
                onBack = { navController.popBackStack() },
                onOpenIndex = { navController.navigate(Destinations.mushaf(openIndex = true)) }
            )
        }
    }
}
