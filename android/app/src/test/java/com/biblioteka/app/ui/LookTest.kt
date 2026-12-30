package com.biblioteka.app.ui

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.biblioteka.app.ui.theme.Look
import com.biblioteka.app.ui.theme.MonoDark
import com.biblioteka.app.ui.theme.MonoLight
import com.biblioteka.app.ui.theme.lookOf
import com.biblioteka.app.ui.theme.schemeFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Jasne tło idzie z tapety, więc tekst musi być czytelny na każdej: kontrast co najmniej 4,5. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LookTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun contrast(a: Color, b: Color): Float = (maxOf(a.luminance(), b.luminance()) + 0.05f) / (minOf(a.luminance(), b.luminance()) + 0.05f)

    /** Palety jak z różnych tapet: odcień po odcieniu, nasycone i prawie szare, także te, których system by nie wybrał. */
    private fun wallpapers(): List<Triple<String, ColorScheme, Boolean>> = (0 until 360 step 15).flatMap { hue ->
        listOf(0.06f, 0.25f, 0.6f, 1f).flatMap { sat ->
            fun c(l: Float, s: Float = sat) = Color.hsl(hue.toFloat(), s, l)
            listOf(
                Triple("jasny $hue/$sat", lightColorScheme(primary = c(0.35f), onPrimary = c(1f), primaryContainer = c(0.86f), onPrimaryContainer = c(0.2f), surface = c(0.98f, 0.1f), onSurface = c(0.1f, 0.1f)), false),
                Triple("ciemny $hue/$sat", darkColorScheme(primary = c(0.82f), onPrimary = c(0.16f), primaryContainer = c(0.3f), onPrimaryContainer = c(0.88f), surface = c(0.07f, 0.1f), onSurface = c(0.9f, 0.1f)), true),
                Triple("ciemny, jasne tło $hue/$sat", darkColorScheme(primary = c(0.85f), onPrimary = c(0.15f), primaryContainer = c(0.6f), onPrimaryContainer = c(0.08f), surface = c(0.07f, 0.1f), onSurface = c(0.92f, 0.1f)), true),
            )
        }
    }

    private fun all(): List<Pair<String, Look>> = listOf("czarno-biały jasny" to lookOf(MonoLight, false, true), "czarno-biały ciemny" to lookOf(MonoDark, true, true)) +
        listOf(false, true).map { "tapeta telefonu, ciemny=$it" to lookOf(schemeFor(false, it, context), it, false) } +
        wallpapers().map { (n, s, dark) -> n to lookOf(s, dark, false) }

    private fun pairs(s: ColorScheme) = listOf(
        "tekst" to (s.onSurface to s.surface), "przygaszony" to (s.onSurfaceVariant to s.surface), "na polu" to (s.onSurface to s.surfaceContainerHigh), "na mocniejszym polu" to (s.onSurface to s.surfaceContainerHighest),
        "przygaszony na polu" to (s.onSurfaceVariant to s.surfaceContainerHigh), "przygaszony na mocniejszym polu" to (s.onSurfaceVariant to s.surfaceContainerHighest),
        "przycisk" to (s.onPrimary to s.primary), "przycisk spokojny" to (s.onSecondaryContainer to s.secondaryContainer), "komunikat" to (s.inverseOnSurface to s.inverseSurface), "przycisk komunikatu" to (s.inversePrimary to s.inverseSurface),
    )

    @Test fun everyTextIsReadableOnEveryWallpaper() {
        val bad = all().flatMap { (name, look) ->
            listOf("nagłówek" to look.head, "tło" to look.page, "karta" to look.card, "mocna karta" to look.accent).flatMap { (where, s) ->
                pairs(s).filter { (_, p) -> contrast(p.first, p.second) < 4.5f }.map { (what, p) -> "$name, $where, $what: ${contrast(p.first, p.second)}" }
            }
        }
        assertTrue("${bad.size}:\n" + bad.take(30).joinToString("\n"), bad.isEmpty())
    }

    @Test fun cardsAndButtonsStandOut() {
        all().forEach { (name, look) ->
            assertTrue("$name: przycisk na karcie", contrast(look.card.primary, look.card.surface) >= 3f)
            assertTrue("$name: karta na tle", look.card.surface != look.page.surface)
            assertTrue("$name: szara góra odcina się od czarnego dołu", if (look.dark) contrast(look.head.surface, look.page.surface) >= 1.2f else look.head.surface != look.page.surface)
            assertTrue("$name: przycisk na nagłówku", contrast(look.head.primary, look.head.surface) >= 1.5f)
            assertEquals("$name: ikony paska stanu nad nagłówkiem", contrast(Color.Black, look.head.surface) > contrast(Color.White, look.head.surface), look.lightHead)
            assertEquals("$name: ikony paska stanu na innych ekranach", contrast(Color.Black, look.page.surface) > contrast(Color.White, look.page.surface), look.lightPage)
        }
    }
}
