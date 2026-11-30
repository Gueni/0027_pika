package com.pika.gallery.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pika.gallery.data.Settings

val PikaViolet = Color(0xFF5B4BFF)
val PikaPink = Color(0xFFFF6FA8)
val PikaAmber = Color(0xFFFFB547)
val PikaGradient = Brush.linearGradient(listOf(PikaViolet, PikaPink))

private val Light = lightColorScheme(
    primary = Color(0xFF4F3FE6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3DFFF),
    onPrimaryContainer = Color(0xFF140A66),
    secondary = Color(0xFFC2407A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E6),
    onSecondaryContainer = Color(0xFF3E0021),
    tertiary = Color(0xFF8A5A00),
    tertiaryContainer = Color(0xFFFFDDAE),
    background = Color(0xFFFBF9FF),
    onBackground = Color(0xFF1B1A22),
    surface = Color(0xFFFBF9FF),
    onSurface = Color(0xFF1B1A22),
    surfaceVariant = Color(0xFFE5E1EF),
    onSurfaceVariant = Color(0xFF48454F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F3FC),
    surfaceContainer = Color(0xFFF0EDF7),
    surfaceContainerHigh = Color(0xFFEAE7F2),
    surfaceContainerHighest = Color(0xFFE4E1EC),
    outlineVariant = Color(0xFFCAC5D4),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC4BCFF),
    onPrimary = Color(0xFF24139A),
    primaryContainer = Color(0xFF3B2BCF),
    onPrimaryContainer = Color(0xFFE3DFFF),
    secondary = Color(0xFFFFB0CC),
    onSecondary = Color(0xFF5F1138),
    secondaryContainer = Color(0xFF7E2A51),
    onSecondaryContainer = Color(0xFFFFD9E6),
    tertiary = Color(0xFFFFB94C),
    tertiaryContainer = Color(0xFF684300),
    background = Color(0xFF0F0E14),
    onBackground = Color(0xFFE5E1EA),
    surface = Color(0xFF0F0E14),
    onSurface = Color(0xFFE5E1EA),
    surfaceVariant = Color(0xFF48454F),
    onSurfaceVariant = Color(0xFFCAC5D4),
    surfaceContainerLowest = Color(0xFF0A090E),
    surfaceContainerLow = Color(0xFF17161D),
    surfaceContainer = Color(0xFF1C1B22),
    surfaceContainerHigh = Color(0xFF26252D),
    surfaceContainerHighest = Color(0xFF312F38),
    outlineVariant = Color(0xFF48454F),
)

private fun ColorScheme.amoled() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0D),
    surfaceContainer = Color(0xFF121214),
    surfaceContainerHigh = Color(0xFF1A1A1D),
)

private val base = Typography()
private val PikaType = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium,
    labelSmall = base.labelSmall,
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall,
)

@Composable
fun isAppInDarkTheme(settings: Settings): Boolean = when (settings.themeMode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun PikaTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isAppInDarkTheme(settings)
    val ctx = LocalContext.current
    val dynamic = settings.dynamicColor && android.os.Build.VERSION.SDK_INT >= 31
    var scheme = when {
        dynamic && dark -> dynamicDarkColorScheme(ctx)
        dynamic -> dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    if (dark && settings.amoled) scheme = scheme.amoled()
    MaterialTheme(colorScheme = scheme, typography = PikaType, content = content)
}

val CaptionOnImage = TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
