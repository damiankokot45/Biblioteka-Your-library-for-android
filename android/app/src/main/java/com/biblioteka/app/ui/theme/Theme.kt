package com.biblioteka.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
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

/** Kolory rysowanych okładek prosto z palety, bez jasnego tła: okładka wygląda tak samo na każdym ekranie i w widżecie. */
@Immutable
data class BookColors(val scheme: ColorScheme, val dark: Boolean, val mono: Boolean) {
    /** Najciemniejsza z okładek. */
    val night: Color = if (dark) scheme.primaryContainer else Color.Black.copy(alpha = 0.2f).compositeOver(scheme.primary)
    val onNight: Color = if (dark) scheme.onPrimaryContainer else scheme.onPrimary
}

/**
 * Szara góra, czarny dół: nagłówek zakładki leży na `primaryContainer` z tapety ([head]), pod nim zaczyna się prawie czarna
 * część ([page]) z kartami o ton jaśniejszymi ([card]). Każda z tych powierzchni ma własny komplet kolorów tekstu:
 * [OnHead], [OnCard], a jedyna mocna karta [OnAccent].
 */
@Immutable
class Look(val dark: Boolean, val mono: Boolean, val head: ColorScheme, val page: ColorScheme, val card: ColorScheme, val accent: ColorScheme, val books: BookColors) {
    /** Szary nagłówek prosi o ciemne ikony paska stanu, także w ciemnym motywie. */
    val lightHead: Boolean get() = head.surface.luminance() > LIGHT
    val lightPage: Boolean get() = page.surface.luminance() > LIGHT

    /** Drugi przycisk na nagłówku ma kolor czarnej części, żeby nie mylił się z głównym. */
    val side: Pair<Color, Color> get() = page.surfaceContainerHighest to page.onSurface
}

/** Powyżej tej jasności czarny tekst jest czytelniejszy od białego. */
private const val LIGHT = 0.179f

private fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return if (x > y) x / y else y / x
}

/** [wish], a gdy na którymś z [on] byłby za słabo widoczny, coraz bliższy bieli albo czerni. */
fun readable(wish: Color, on: List<Color>): Color {
    val end = if (on.minOf { contrast(Color.White, it) } >= on.minOf { contrast(Color.Black, it) }) Color.White else Color.Black
    var k = 0f
    while (k < 1f) {
        val c = lerp(wish, end, k)
        if (on.all { contrast(c, it) >= READABLE }) return c
        k += 0.05f
    }
    return end
}

fun readable(wish: Color, on: Color): Color = readable(wish, listOf(on))

/** Ton o [k] od [back] w stronę [ink]; gdyby tekst przestał być na nim czytelny, idzie w drugą stronę. */
private fun tone(back: Color, ink: Color, k: Float): Color {
    val best = if (contrast(Color.White, back) >= contrast(Color.Black, back)) Color.White else Color.Black
    val wish = lerp(back, ink, k)
    return if (contrast(best, wish) >= READABLE) wish else lerp(back, if (best == Color.White) Color.Black else Color.White, k)
}

private const val READABLE = 4.6f

/** Zestaw kolorów jednej powierzchni: tekst, przygaszony tekst i dwa tony na rzeczy leżące na niej. */
private fun ColorScheme.on(back: Color, ink: Color, quiet: Float, up: Color, up2: Color, main: Color, onMain: Color): ColorScheme {
    val text = readable(ink, listOf(back, up, up2))
    val muted = readable(lerp(text, back, quiet), listOf(back, up, up2))
    return copy(
        primary = main, onPrimary = readable(onMain, main),
        background = back, onBackground = text, surface = back, onSurface = text, surfaceVariant = up, onSurfaceVariant = muted,
        surfaceContainerLowest = back, surfaceContainerLow = back, surfaceContainer = back, surfaceContainerHigh = up, surfaceContainerHighest = up2,
        surfaceBright = up2, surfaceDim = back, surfaceTint = Color.Transparent,
        secondaryContainer = up2, onSecondaryContainer = text,
        outline = lerp(back, text, 0.45f), outlineVariant = lerp(back, text, 0.2f),
    )
}

/** Mocny kolor musi odcinać się od powierzchni, na której leży; prawie zawsze już tak jest. */
private fun strong(wish: Color, on: Color, least: Float): Color = if (contrast(wish, on) >= least) wish else readable(wish, on)

fun lookOf(s: ColorScheme, dark: Boolean, mono: Boolean): Look {
    val main = strong(s.primary, s.surfaceContainer, 3f)
    val grounds = listOf(s.surface, s.surfaceContainer, s.surfaceContainerHigh, s.surfaceContainerHighest)
    val page = s.copy(
        primary = main, onPrimary = readable(s.onPrimary, main),
        onSurface = readable(s.onSurface, grounds), onSurfaceVariant = readable(s.onSurfaceVariant, grounds),
        onPrimaryContainer = readable(s.onPrimaryContainer, s.primaryContainer),
        onSecondaryContainer = readable(s.onSecondaryContainer, s.secondaryContainer), onTertiaryContainer = readable(s.onTertiaryContainer, s.tertiaryContainer),
        inverseOnSurface = readable(s.inverseOnSurface, s.inverseSurface), inversePrimary = readable(s.inversePrimary, s.inverseSurface), surfaceTint = Color.Transparent,
    )
    val back = s.primaryContainer
    // Pole i niewybrany przycisk na nagłówku mają jeden ton, a limonka musi się od niego odcinać.
    val field = tone(back, s.onPrimaryContainer, 0.13f)
    val lime = strong(s.tertiaryContainer, back, 1.5f)
    return Look(
        dark,
        mono,
        head = page.on(back, s.onPrimaryContainer, 0.16f, field, field, strong(s.primary, back, 1.5f), s.onPrimary).copy(tertiaryContainer = lime, onTertiaryContainer = readable(s.onTertiaryContainer, lime)),
        page = page,
        card = page.copy(background = s.surfaceContainer, surface = s.surfaceContainer, surfaceContainerLowest = s.surfaceContainer, surfaceContainerLow = s.surfaceContainer, surfaceDim = s.surfaceContainer),
        accent = page.on(main, s.onPrimary, 0.2f, tone(main, s.onPrimary, 0.1f), tone(main, s.onPrimary, 0.16f), readable(s.onPrimary, main), main),
        books = BookColors(s, dark, mono),
    )
}

val LocalLook = staticCompositionLocalOf<Look> { error("Brak BibliotekaTheme") }

@Composable
private fun Surfaced(scheme: ColorScheme, content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme) { CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content) }

/** Treść szarego nagłówka. */
@Composable
fun OnHead(content: @Composable () -> Unit) = Surfaced(LocalLook.current.head, content)

/** Treść karty, arkusza i dolnego paska. */
@Composable
fun OnCard(content: @Composable () -> Unit) = Surfaced(LocalLook.current.card, content)

/** Treść mocnej karty. */
@Composable
fun OnAccent(content: @Composable () -> Unit) = Surfaced(LocalLook.current.accent, content)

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
    val look = remember(settings.mono, dark, context, LocalConfiguration.current) { lookOf(schemeFor(settings.mono, dark, context), dark, settings.mono) }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = look.page, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
