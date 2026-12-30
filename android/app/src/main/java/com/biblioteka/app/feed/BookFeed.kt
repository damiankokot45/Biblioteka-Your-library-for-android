package com.biblioteka.app.feed

import android.content.Context
import com.biblioteka.app.app
import com.biblioteka.app.data.Book
import com.biblioteka.app.domain.current
import com.biblioteka.app.domain.toDate
import com.myownlauncher.szyna.CardAction
import com.myownlauncher.szyna.DayCard
import com.myownlauncher.szyna.DayFeedProvider
import com.myownlauncher.szyna.Gain
import com.myownlauncher.szyna.Kind
import com.myownlauncher.szyna.Size
import com.myownlauncher.szyna.State
import java.time.ZoneId
import kotlin.math.roundToInt

/** Biblioteka na „Szynie dnia”: czytana książka jako jedna karta oraz strony i minuty z minionych dni. Tylko do odczytu; przycisk otwiera aplikację. */
class BookFeed : DayFeedProvider() {
    override fun cards(context: Context): List<DayCard> = listOfNotNull(BookCards.build(context.app.library.books.value, System.currentTimeMillis()))

    override fun gains(context: Context, from: Long): List<Gain> = BookCards.gains(context.app.library.books.value, from)
}

object BookCards {
    /** Przypomnienie na wieczór, a po czytaniu „zrobione” do końca dnia. */
    fun build(books: List<Book>, now: Long, zone: ZoneId = ZoneId.systemDefault()): DayCard? {
        val today = now.toDate(zone)
        val evening = today.atTime(EVENING, 0).atZone(zone).toInstant().toEpochMilli()
        val read = books.filter { b -> b.sessions.any { it.at.toDate(zone) == today } }.maxByOrNull { it.lastReadAt }
        if (read != null) {
            val sessions = books.flatMap { it.sessions }.filter { it.at.toDate(zone) == today }
            val pages = sessions.sumOf { it.pages }
            return DayCard(ID, Kind.READ, quoted(read), "dzisiaj " + if (pages > 0) pages(pages) else "${sessions.sumOf { it.minutes }} min", at = evening, state = State.DONE, open = "book", updatedAt = read.lastReadAt)
        }
        val book = books.current()?.takeIf { it.title.isNotBlank() } ?: return null
        val started = book.page > 0
        return DayCard(
            ID, Kind.READ, quoted(book), if (started) "od strony ${book.page}" else "od początku",
            at = evening,
            effortMin = usual(books),
            actions = listOf(CardAction(CardAction.OPEN, "Czytaj")),
            open = "book",
            updatedAt = book.lastReadAt,
            first = if (started) "Otwórz na stronie ${book.page}." else "Otwórz na pierwszej stronie.",
            least = Size("2 strony", 5),
        )
    }

    /**
     * Dla celów i nawyków: „strony” (każda dopisana strona) i „czytanie” (minuty). Czytanie bez zegara liczymy z własnego tempa;
     * gdy zegar nigdy nie chodził, tempa nie ma i zamiast wymyślonych minut idą same strony.
     */
    fun gains(books: List<Book>, from: Long, zone: ZoneId = ZoneId.systemDefault()): List<Gain> {
        val timed = books.flatMap { it.sessions }.filter { it.minutes > 0 && it.pages > 0 }
        val minutesPerPage = timed.sumOf { it.pages }.takeIf { it > 0 }?.let { timed.sumOf { s -> s.minutes } / it.toDouble() }
        return books.flatMap { it.sessions }.groupBy { it.at.toDate(zone).toEpochDay() }.filterKeys { it >= from }.flatMap { (day, sessions) ->
            val pages = sessions.sumOf { it.pages }
            val minutes = sessions.sumOf { if (it.minutes > 0) it.minutes.toDouble() else it.pages * (minutesPerPage ?: 0.0) }.roundToInt()
            listOfNotNull(
                Gain(day, "strony", pages, "str.").takeIf { pages > 0 },
                if (minutes > 0) Gain(day, "czytanie", minutes, "min") else Gain(day, "czytanie", pages, "str.").takeIf { pages > 0 },
            )
        }
    }

    /** Ile zwykle trwa czytanie: środkowy z ostatnich pomiarów, zaokrąglony do 5 minut; bez pomiarów kwadrans. */
    private fun usual(books: List<Book>): Int {
        val last = books.flatMap { it.sessions }.filter { it.minutes > 0 }.sortedByDescending { it.at }.take(7).map { it.minutes }.sorted()
        return if (last.isEmpty()) 15 else ((last[last.size / 2] + 2) / 5 * 5).coerceIn(10, 60)
    }

    private fun quoted(book: Book) = "„${book.title.ifBlank { "Książka" }}”"

    private fun pages(n: Int) = "$n " + when {
        n == 1 -> "strona"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "strony"
        else -> "stron"
    }

    private const val ID = "biblioteka:reading"
    private const val EVENING = 21
}
