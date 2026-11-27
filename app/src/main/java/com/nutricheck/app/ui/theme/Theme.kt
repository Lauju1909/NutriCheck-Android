package com.nutricheck.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.nutricheck.app.model.NutrientStatus

// Hoher Kontrast für gute Lesbarkeit & Barrierefreiheit
val OptimalGreen = Color(0xFF1B7A3E)
val OptimalGreenBg = Color(0xFFE3F6E9)
val WarningAmber = Color(0xFFA66300)
val WarningAmberBg = Color(0xFFFFF3DC)
val CriticalRed = Color(0xFFB3261E)
val CriticalRedBg = Color(0xFFFDE8E7)

val LocalHighContrast = staticCompositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = Color(0xFF146C43),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1F2E0),
    onPrimaryContainer = Color(0xFF062918),
    secondary = Color(0xFF0061A4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1E4FF),
    onSecondaryContainer = Color(0xFF001D36),
    background = Color(0xFFF7FAF8),
    onBackground = Color(0xFF141B17),
    surface = Color.White,
    onSurface = Color(0xFF141B17),
    surfaceVariant = Color(0xFFEAF1EC),
    onSurfaceVariant = Color(0xFF3A4740),
    error = CriticalRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AD9A6),
    onPrimary = Color(0xFF00381F),
    primaryContainer = Color(0xFF005230),
    onPrimaryContainer = Color(0xFFD1F2E0),
    secondary = Color(0xFF9ECAFF),
    onSecondary = Color(0xFF003258),
    secondaryContainer = Color(0xFF00497D),
    onSecondaryContainer = Color(0xFFD1E4FF),
    background = Color(0xFF101613),
    onBackground = Color(0xFFE6EFE9),
    surface = Color(0xFF171F1B),
    onSurface = Color(0xFFE6EFE9),
    surfaceVariant = Color(0xFF232E28),
    onSurfaceVariant = Color(0xFFC0CFC6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

// Extra hoher Kontrast (WCAG AAA >= 7:1 für sehbehinderte Menschen)
private val HighContrastLightColors = lightColorScheme(
    primary = Color(0xFF004D26),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F7DD),
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFF003875),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE2FF),
    onSecondaryContainer = Color.Black,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFECECEC),
    onSurfaceVariant = Color(0xFF111111),
    outline = Color.Black,
    error = Color(0xFF8C0009),
    onError = Color.White
)

private val HighContrastDarkColors = darkColorScheme(
    primary = Color(0xFF8CFFBE),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF004D26),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF99CCFF),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF003875),
    onSecondaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0E0E0E),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFFF0F0F0),
    outline = Color.White,
    error = Color(0xFFFF9E99),
    onError = Color.Black
)

@Composable
fun statusColor(status: NutrientStatus): Color {
    val dark = isSystemInDarkTheme()
    val hc = LocalHighContrast.current
    return when (status) {
        NutrientStatus.OPTIMAL -> when {
            hc && dark -> Color(0xFF8CFFBE)
            hc && !dark -> Color(0xFF004D26)
            dark -> Color(0xFF7AD9A6)
            else -> OptimalGreen
        }
        NutrientStatus.SLIGHTLY_LOW, NutrientStatus.SLIGHTLY_HIGH -> when {
            hc && dark -> Color(0xFFFFE066)
            hc && !dark -> Color(0xFF7A4400)
            dark -> Color(0xFFFFCA6B)
            else -> WarningAmber
        }
        NutrientStatus.CRITICAL_LOW, NutrientStatus.CRITICAL_HIGH -> when {
            hc && dark -> Color(0xFFFF8580)
            hc && !dark -> Color(0xFF8C0009)
            dark -> Color(0xFFFF8A80)
            else -> CriticalRed
        }
    }
}

@Composable
fun NutriCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = when {
        highContrast && darkTheme -> HighContrastDarkColors
        highContrast && !darkTheme -> HighContrastLightColors
        darkTheme -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalHighContrast provides highContrast) {
        MaterialTheme(
            colorScheme = scheme,
            content = content
        )
    }
}
