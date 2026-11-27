package com.nutricheck.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.nutricheck.app.model.NutrientStatus

// Hoher Kontrast für gute Lesbarkeit & Barrierefreiheit
val OptimalGreen = Color(0xFF1B7A3E)
val OptimalGreenBg = Color(0xFFE3F6E9)
val WarningAmber = Color(0xFFA66300)
val WarningAmberBg = Color(0xFFFFF3DC)
val CriticalRed = Color(0xFFB3261E)
val CriticalRedBg = Color(0xFFFDE8E7)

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

@Composable
fun statusColor(status: NutrientStatus): Color = when (status) {
    NutrientStatus.OPTIMAL -> if (isSystemInDarkTheme()) Color(0xFF7AD9A6) else OptimalGreen
    NutrientStatus.SLIGHTLY_LOW, NutrientStatus.SLIGHTLY_HIGH ->
        if (isSystemInDarkTheme()) Color(0xFFFFCA6B) else WarningAmber
    NutrientStatus.CRITICAL_LOW, NutrientStatus.CRITICAL_HIGH ->
        if (isSystemInDarkTheme()) Color(0xFFFF8A80) else CriticalRed
}

@Composable
fun NutriCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
