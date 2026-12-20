package com.cineviewfinder.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Palette "Moniteur de tournage" — sobre, contrastée et douce en basse lumière
val CineAmber = Color(0xFFF59E0B)
val CineAmberDark = Color(0xFFB45309)
val CineCyan = Color(0xFF38BDF8)
val CineGreenLevel = Color(0xFF22C55E)
val CineRecordRed = Color(0xFFEF4444)

private val DarkColorScheme = darkColorScheme(
    primary = CineAmber,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = Color(0xFF422C00),
    onPrimaryContainer = Color(0xFFFFDEA6),
    secondary = CineCyan,
    onSecondary = Color(0xFF002030),
    secondaryContainer = Color(0xFF0B354B),
    onSecondaryContainer = Color(0xFFBAE6FD),
    background = Color(0xFF0B0D11),
    onBackground = Color(0xFFE6EAF0),
    surface = Color(0xFF12151C),
    onSurface = Color(0xFFE6EAF0),
    surfaceVariant = Color(0xFF1B202B),
    onSurfaceVariant = Color(0xFF9AA4B2),
    outline = Color(0xFF2F3747),
    error = Color(0xFFF87171)
)

private val LightColorScheme = lightColorScheme(
    primary = CineAmberDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFF0369A1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    background = Color(0xFFF5F6F8),
    onBackground = Color(0xFF11141A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF11141A),
    surfaceVariant = Color(0xFFE8ECF2),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
)

val CineTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = 0.2.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun CineViewfinderTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CineTypography,
        content = content
    )
}
