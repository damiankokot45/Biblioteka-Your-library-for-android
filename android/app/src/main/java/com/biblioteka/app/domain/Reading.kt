package com.biblioteka.app.domain

import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Session
import com.biblioteka.app.data.Shelf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Czyste liczenie i zmiany na liście książek; nic tu nie zna Androida ani ekranów.

fun Long.toDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

/** Południe wybranego dnia: data zostaje ta sama także po zmianie strefy o kilka godzin. */
fun LocalDate.toMillis(zone: ZoneId = ZoneId.systemDefault()): Long = atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

// --- Zmiany ---

fun List<Book>.change(id: String, f: (Book) -> Book): List<Book> = map { if (it.id == id) f(it) else it }

/** Ta sama książka na innej półce. */
fun Book.onShelf(to: Shelf, now: Long): Book = when {
    shelf == to -> this
    to == Shelf.READ -> copy(shelf = to, finishedAt = now, page = if (pages > 0) pages else page)
    // Skończona książka wraca na początek; przerwana pamięta stronę.
    else -> copy(shelf = to, finishedAt = null, page = if (shelf == Shelf.READ) 0 else page)
}

/** Przenosi książkę na półkę [to]; [before] = id książki, przed którą ma stanąć (null = na końcu półki). */
fun List<Book>.move(id: String, to: Shelf, now: Long, before: String? = null): List<Book> {
    val book = find { it.id == id } ?: return this
    if (before == id) return this
    val moved = book.onShelf(to, now)
    val rest = filterNot { it.id == id }
    val at = rest.indexOfFirst { it.id == before }.takeIf { before != null && it >= 0 } ?: (rest.indexOfLast { it.shelf == to } + 1).takeIf { it > 0 } ?: rest.size
    return rest.take(at) + moved + rest.drop(at)
}

/**
 * Nowa strona, z czasem czytania albo bez. Cofnięcie strony to poprawka pomyłki: odejmujemy ją od ostatnich czytań,
 * żeby statystyki nie liczyły stron, których nie było.
 */
fun Book.atPage(target: Int, minutes: Int, now: Long): Book {
    val to = if (pages > 0) target.coerceIn(0, pages) else target.coerceAtLeast(0)
    val diff = to - page
    val sessions = when {
        diff > 0 || minutes > 0 -> sessions + Session(now, minutes, max(0, diff))
        diff < 0 -> takeBack(sessions, -diff)
        else -> sessions
    }
    return copy(page = to, sessions = sessions, lastReadAt = if (diff > 0 || minutes > 0) now else lastReadAt)
}

private fun takeBack(sessions: List<Session>, pages: Int): List<Session> {
    var left = pages
    val out = ArrayDeque<Session>()
    for (s in sessions.asReversed()) {
        val k = min(left, s.pages)
        left -= k
        val kept = s.copy(pages = s.pages - k)
        if (kept.pages > 0 || kept.minutes > 0) out.addFirst(kept)
    }
    return out
}

/** Ostatnia strona: książka idzie na półkę „Przeczytane”. */
fun Book.finished(minutes: Int, now: Long): Book = atPage(if (pages > 0) pages else page, minutes, now).copy(shelf = Shelf.READ, finishedAt = now)

/** Znana liczba stron nie może być mniejsza niż strona, na której jesteś. */
fun Book.withPages(count: Int): Book = copy(pages = count, page = if (shelf == Shelf.READ) count else min(page, count))

// --- Liczenie ---

data class ReadDay(val date: LocalDate, val minutes: Int, val pages: Int)

/** Siedem ostatnich dni, dzisiejszy na końcu. */
fun List<Book>.lastWeek(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<ReadDay> {
    val byDay = flatMap { it.sessions }.groupBy { it.at.toDate(zone) }
    return (6L downTo 0L).map { back ->
        val day = today.minusDays(back)
        val s = byDay[day].orEmpty()
        ReadDay(day, s.sumOf { it.minutes }, s.sumOf { it.pages })
    }
}

/** Ile stron dziennie przybywa ostatnio (do 14 dni wstecz; na początku liczymy co najmniej 3 dni, żeby jeden wieczór nie obiecywał za dużo). */
fun Book.pagesPerDay(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Double {
    val recent = sessions.map { ChronoUnit.DAYS.between(it.at.toDate(zone), today) to it.pages }.filter { it.first in 0..13 && it.second > 0 }
    if (recent.isEmpty()) return 0.0
    val days = if (sessions.any { it.at.toDate(zone) < today.minusDays(13) }) 14L else (recent.maxOf { it.first } + 1).coerceIn(3, 14)
    return recent.sumOf { it.second } / days.toDouble()
}

/** Kiedy skończysz w swoim tempie; null, gdy nie ma z czego policzyć albo to dalej niż 200 dni. */
fun Book.finishDate(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
    val pace = pagesPerDay(today, zone)
    if (pages <= 0 || pace <= 0 || page >= pages) return null
    val days = ceil((pages - page) / pace).toLong()
    return if (days > 200) null else today.plusDays(days)
}

/** Stron na godzinę, tylko z czytań mierzonych zegarem. */
fun Book.pagesPerHour(): Int? {
    val timed = sessions.filter { it.minutes > 0 }
    val pages = timed.sumOf { it.pages }
    return if (pages == 0) null else (pages * 60.0 / timed.sumOf { it.minutes }).roundToInt().coerceAtLeast(1)
}

/** Przeczytane, najnowsze pierwsze; bez daty na końcu. */
fun List<Book>.finishedBooks(): List<Book> = filter { it.shelf == Shelf.READ }.sortedByDescending { it.finishedAt ?: 0 }

data class Year(val year: Int, val books: List<Book>, val months: List<List<Book>>) {
    val pages = books.sumOf { it.pages }
    /** Książki bez liczby stron nie wchodzą do sumy; ekran mówi, ile ich jest. */
    val withoutPages = books.count { it.pages == 0 }
    val minutes = books.sumOf { it.minutes }
    val rating: Double? = books.filter { it.rating > 0 }.takeIf { it.isNotEmpty() }?.map { it.rating }?.average()
    val longest: Book? = books.filter { it.pages > 0 }.maxByOrNull { it.pages }
    /** Autorzy co najmniej dwóch książek, najwyżej trzech. */
    val authors: List<Pair<String, Int>> = books.filter { it.author.isNotBlank() }.groupingBy { it.author }.eachCount().filter { it.value > 1 }.toList().sortedByDescending { it.second }.take(3)
}

fun List<Book>.year(year: Int, zone: ZoneId = ZoneId.systemDefault()): Year {
    val dated = finishedBooks().mapNotNull { b -> b.finishedAt?.toDate(zone)?.let { it to b } }.filter { it.first.year == year }
    return Year(year, dated.map { it.second }, (1..12).map { m -> dated.filter { it.first.monthValue == m }.map { it.second } })
}

fun List<Book>.firstYear(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Int =
    min(today.year, mapNotNull { if (it.shelf == Shelf.READ) it.finishedAt?.toDate(zone)?.year else null }.minOrNull() ?: today.year)

/** Książka na pierwszy ekran i do widżetu: ostatnio czytana z półki „Czytam”. */
fun List<Book>.current(): Book? = filter { it.shelf == Shelf.READING }.maxByOrNull { it.lastReadAt }

// --- Szukanie ---

enum class Order { RECENT, TITLE, AUTHOR, RATING }

/** Bez polskich znaków i wielkości liter: „zolc” znajduje „Żółć”. */
fun plain(text: String): String = java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('ł', 'l')

fun List<Book>.search(query: String, order: Order): List<Book> {
    val q = plain(query.trim())
    val all = filter { it.shelf == Shelf.READING } + filter { it.shelf == Shelf.TO_READ } + finishedBooks()
    val found = if (q.isEmpty()) all else all.filter { q in plain("${it.title} ${it.author} ${it.isbn} ${it.notes}") }
    val letters = java.text.Collator.getInstance()
    return when (order) {
        Order.RECENT -> found
        Order.TITLE -> found.sortedWith { a, b -> letters.compare(a.title, b.title) }
        Order.AUTHOR -> found.sortedWith { a, b -> letters.compare(a.author.substringAfterLast(' '), b.author.substringAfterLast(' ')) }
        Order.RATING -> found.sortedByDescending { it.rating }
    }
}

/**
 * Cofa jedną czynność ([before] → [after]) na liście, która mogła się już od tego czasu zmienić: oddaje tylko to, co ta czynność
 * ruszyła, a ocena, notatka czy książka dodana później zostają.
 */
fun List<Book>.back(before: List<Book>, after: List<Book>): List<Book> {
    val old = before.associateBy { it.id }
    val new = after.associateBy { it.id }
    val out = mapNotNull { b ->
        val was = old[b.id]
        val then = new[b.id]
        when {
            was == null -> if (then == null) b else null // tę książkę dodała cofana czynność
            then == null -> was
            else -> b.back(was, then)
        }
    }.toMutableList()
    val here = out.mapTo(HashSet()) { it.id }
    // Usunięte wracają za książkę, za którą stały.
    before.forEachIndexed { i, b ->
        if (b.id in new || b.id in here) return@forEachIndexed
        val at = before.subList(0, i).asReversed().firstNotNullOfOrNull { p -> out.indexOfFirst { it.id == p.id }.takeIf { it >= 0 } }
        // Stała pierwsza: wraca przed następną, a nie przed książkę dodaną w międzyczasie.
        val next = before.subList(i + 1, before.size).firstNotNullOfOrNull { p -> out.indexOfFirst { it.id == p.id }.takeIf { it >= 0 } }
        out.add(at?.plus(1) ?: next ?: 0, b)
        here += b.id
    }
    val order = before.map { it.id }
    if (order.filter { it in new } == after.map { it.id }.filter { it in old }) return out
    // Czynność zmieniła kolejność: stare książki stają jak przedtem, dodane później zostają na początku.
    val (known, added) = out.partition { it.id in old }
    return added + known.sortedBy { order.indexOf(it.id) }
}

private fun Book.back(was: Book, then: Book): Book {
    if (was == then) return this
    fun <T> of(field: (Book) -> T): T = if (field(was) == field(then)) field(this) else field(was)
    return Book(
        id = id, title = of { it.title }, author = of { it.author }, shelf = of { it.shelf }, pages = of { it.pages }, page = of { it.page },
        rating = of { it.rating }, notes = of { it.notes }, isbn = of { it.isbn }, addedAt = of { it.addedAt }, finishedAt = of { it.finishedAt },
        lastReadAt = of { it.lastReadAt }, cover = of { it.cover }, sessions = of { it.sessions },
    )
}
