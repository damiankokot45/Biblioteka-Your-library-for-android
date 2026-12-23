package com.biblioteka.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.biblioteka.app.data.AppSettings
import com.biblioteka.app.data.ThemeMode

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

val MonoLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF0A0A0A), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFDEDEDE), onPrimaryContainer = Color(0xFF0A0A0A),
    secondary = Color(0xFF525252), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFECECEC), onSecondaryContainer = Color(0xFF0A0A0A),
    tertiary = Color(0xFF404040), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFD4D4D4), onTertiaryContainer = Color(0xFF0A0A0A),
    error = Color(0xFF0A0A0A), onError = Color(0xFFFFFFFF), errorContainer = Color(0xFFE5E5E5), onErrorContainer = Color(0xFF0A0A0A),
    background = Color(0xFFFFFFFF), onBackground = Color(0xFF0A0A0A), surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFFDEDEDE), onSurfaceVariant = Color(0xFF5C5C5C), outline = Color(0xFF737373), outlineVariant = Color(0xFFD4D4D4),
    inverseSurface = Color(0xFF171717), inverseOnSurface = Color(0xFFFAFAFA), inversePrimary = Color(0xFFD4D4D4), scrim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7F7F7), surfaceContainer = Color(0xFFF3F3F3), surfaceContainerHigh = Color(0xFFECECEC),
    surfaceContainerHighest = Color(0xFFDEDEDE), surfaceBright = Color(0xFFFFFFFF), surfaceDim = Color(0xFFDEDEDE),
)

val MonoDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFFAFAFA), onPrimary = Color(0xFF0A0A0A), primaryContainer = Color(0xFF373737), onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFFD4D4D4), onSecondary = Color(0xFF0A0A0A), secondaryContainer = Color(0xFF2B2B2B), onSecondaryContainer = Color(0xFFFAFAFA),
    tertiary = Color(0xFFD4D4D4), onTertiary = Color(0xFF0A0A0A), tertiaryContainer = Color(0xFFD4D4D4), onTertiaryContainer = Color(0xFF0A0A0A),
    error = Color(0xFFFAFAFA), onError = Color(0xFF0A0A0A), errorContainer = Color(0xFF373737), onErrorContainer = Color(0xFFFAFAFA),
    background = Color(0xFF000000), onBackground = Color(0xFFFAFAFA), surface = Color(0xFF000000), onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF303030), onSurfaceVariant = Color(0xFFA3A3A3), outline = Color(0xFF737373), outlineVariant = Color(0xFF373737),
    inverseSurface = Color(0xFFFAFAFA), inverseOnSurface = Color(0xFF0A0A0A), inversePrimary = Color(0xFF404040), scrim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF0F0F0F), surfaceContainer = Color(0xFF171717), surfaceContainerHigh = Color(0xFF1F1F1F),
    surfaceContainerHighest = Color(0xFF303030), surfaceBright = Color(0xFF303030), surfaceDim = Color(0xFF000000),
)

/** Kolory z tapety (Android 12+) albo czarno-białe. Używają tego także widżety, które nie widzą [MaterialTheme]. */
fun schemeFor(mono: Boolean, dark: Boolean, context: Context): ColorScheme = when {
    mono -> if (dark) MonoDark else MonoLight
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    else -> if (dark) DarkColors else LightColors
}

/** Paleta razem z tym, czego nie ma w Material 3: czy jest ciemno, czy czarno-biało, i kolor ekranu czytania. */
@Immutable
data class Look(val scheme: ColorScheme, val dark: Boolean, val mono: Boolean) {
    /** Tło ekranu czytania: ciemne w obu motywach. */
    val night: Color = if (dark) scheme.primaryContainer else Color.Black.copy(alpha = 0.2f).compositeOver(scheme.primary)
    val onNight: Color = if (dark) scheme.onPrimaryContainer else scheme.onPrimary
}

val LocalLook = staticCompositionLocalOf { Look(LightColors, dark = false, mono = false) }

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun BibliotekaTheme(settings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
    val dark = isDarkTheme(settings.theme)
    val context = LocalContext.current
    val scheme = schemeFor(settings.mono, dark, context)
    val look = remember(scheme, dark, settings.mono) { Look(scheme, dark, settings.mono) }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
