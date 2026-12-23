package com.biblioteka.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.biblioteka.app.R

/**
 * Google Sans Flex – czcionka Pixela. Te same pliki o STAŁEJ grubości co w Finansach i Pogodzie:
 * zmienna czcionka z 1.12.2026 wyglądała na Samsungu za szeroko i ciężko, a pliki stałe wyglądają wszędzie tak samo.
 */
val AppFamily = FontFamily(
    Font(R.font.google_sans_flex_regular, FontWeight.Normal),
    Font(R.font.google_sans_flex_medium, FontWeight.Medium),
    Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_bold, FontWeight.Bold),
)

/** Zaokrąglone cyfry dużych liczb. */
val NumberFamily: FontFamily = FontFamily(Font(R.font.google_sans_flex_round, FontWeight.SemiBold))

private val base = Typography()

private fun TextStyle.app(weight: FontWeight? = null) = copy(fontFamily = AppFamily, fontWeight = weight ?: fontWeight)

val AppTypography = Typography(
    displayLarge = base.displayLarge.app(FontWeight.SemiBold),
    displayMedium = base.displayMedium.app(FontWeight.SemiBold),
    displaySmall = base.displaySmall.app(FontWeight.SemiBold),
    headlineLarge = base.headlineLarge.app(FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.app(FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.app(FontWeight.SemiBold),
    titleLarge = base.titleLarge.app(FontWeight.SemiBold),
    titleMedium = base.titleMedium.app(FontWeight.SemiBold),
    titleSmall = base.titleSmall.app(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.app(),
    bodyMedium = base.bodyMedium.app(),
    bodySmall = base.bodySmall.app(),
    labelLarge = base.labelLarge.app(FontWeight.SemiBold),
    labelMedium = base.labelMedium.app(),
    labelSmall = base.labelSmall.app(),
)

/** Styl dużej liczby (strona, minuty, cel): zaokrąglone cyfry, ciasno. */
fun numberStyle(size: TextUnit) = TextStyle(
    fontFamily = NumberFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = size,
    lineHeight = size * 1.12f,
    letterSpacing = size * -0.03f,
)
