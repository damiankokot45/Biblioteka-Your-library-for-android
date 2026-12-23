package com.biblioteka.app.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.toDate
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Teksty z liczbami i datami, w języku aplikacji. Używają ich też widżety. */
class Texts(private val r: Resources) {
    private val locale: Locale get() = r.configuration.locales[0]

    fun time(minutes: Int): String = when {
        minutes < 60 -> r.getString(R.string.time_min, minutes)
        minutes % 60 == 0 -> r.getString(R.string.time_h, minutes / 60)
        else -> r.getString(R.string.time_h_min, minutes / 60, minutes % 60)
    }

    fun pages(n: Int): String = r.getQuantityString(R.plurals.pages, n, n)
    fun books(n: Int): String = r.getQuantityString(R.plurals.books, n, n)

    /** „14 grudnia”, „14. Dezember”, „December 14”. Spacja nie łamie wiersza między liczbą a miesiącem. */
    fun day(date: LocalDate): String = format(date, "dMMMM")
    fun fullDay(date: LocalDate): String = format(date, "dMMMMyyyy")
    fun longDay(date: LocalDate): String = format(date, "EEEEdMMMM")
    private fun format(date: LocalDate, skeleton: String) = date.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)).replaceFirst(' ', '\u00A0')

    fun month(m: Int): String = Month.of(m).getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
    fun monthLetter(m: Int): String = Month.of(m).getDisplayName(TextStyle.FULL_STANDALONE, locale).take(1).lowercase(locale)
    fun weekday(date: LocalDate): String = r.getStringArray(R.array.weekdays)[date.dayOfWeek.value - 1]
    fun weekdayName(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }

    fun near(date: LocalDate, today: LocalDate): String = when (date) {
        today -> r.getString(R.string.today)
        today.minusDays(1) -> r.getString(R.string.yesterday)
        else -> day(date)
    }

    /** Druga linia książki na liście. */
    fun line(b: Book): String = when (b.shelf) {
        Shelf.READING -> if (b.pages > 0) r.getString(R.string.line_reading, b.page, b.pages) else r.getString(R.string.line_reading_no_total, b.page)
        Shelf.TO_READ -> if (b.pages > 0) r.getString(R.string.line_queue, pages(b.pages)) else r.getString(R.string.line_queue_only)
        Shelf.READ -> listOfNotNull("★".repeat(b.rating).ifEmpty { null }, b.finishedAt?.let { fullDay(it.toDate()) }).joinToString(", ").ifEmpty { r.getString(R.string.line_read) }
    }
}

@Composable
@ReadOnlyComposable
fun texts(): Texts {
    LocalConfiguration.current // zmiana języka przelicza teksty
    return Texts(LocalContext.current.resources)
}
