package com.ahmed.quran.di

import androidx.compose.runtime.staticCompositionLocalOf

val LocalServiceLocator = staticCompositionLocalOf<ServiceLocator> {
    error("ServiceLocator was not provided")
}
