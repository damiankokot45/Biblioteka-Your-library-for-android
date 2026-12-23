package com.biblioteka.app.domain

import com.biblioteka.app.Sample
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Session
import com.biblioteka.app.data.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate

class ReadingTest {
    private val today = Sample.today
    private val now = Sample.now
    private fun ago(days: Long, minutes: Int, pages: Int) = Session(today.minusDays(days).toMillis(), minutes, pages)
    private fun book(vararg s: Session, pages: Int = 300, page: Int = 100, shelf: Shelf = Shelf.READING) = Book("a", "A", "", shelf, pages, page, sessions = s.toList())
    private fun List<Book>.ids(shelf: Shelf) = filter { it.shelf == shelf }.map { it.id }

    @Test fun oneEveningDoesNotPromiseTooMuch() {
        // 60 stron w jeden wieczór to 20 dziennie, nie 60.
        assertEquals(20.0, book(ago(0, 60, 60)).pagesPerDay(today), 0.001)
        assertEquals(today.plusDays(10), book(ago(0, 60, 60)).finishDate(today))
    }

    @Test fun theLastTwoWeeksSetThePace() {
        assertEquals(10.0, book(ago(40, 60, 900), ago(10, 60, 70), ago(1, 60, 70)).pagesPerDay(today), 0.001)
    }

    @Test fun noPromiseWithoutAPaceAPageCountOrWithinReason() {
        assertNull(book().finishDate(today))
        assertNull(book(ago(1, 30, 20), pages = 0).finishDate(today))
        assertNull(book(ago(30, 30, 200)).finishDate(today))
        assertNull(book(ago(1, 1, 1), pages = 2000).finishDate(today))
        assertNull(book(ago(1, 30, 20), page = 300).finishDate(today))
    }

    @Test fun aNewPageAddsASession() {
        val b = book().atPage(130, 40, now)
        assertEquals(130, b.page)
        assertEquals(listOf(Session(now, 40, 30)), b.sessions)
        assertEquals(now, b.lastReadAt)
    }

    @Test fun aCorrectionBackwardsTakesThePagesBack() {
        val b = book(ago(2, 0, 10), ago(1, 30, 20)).atPage(75, 0, now)
        assertEquals(75, b.page)
        // 25 stron mniej: 20 z ostatniego (czas zostaje), 5 z wcześniejszego.
        assertEquals(listOf(5, 0), b.sessions.map { it.pages })
        assertEquals(30, b.minutes)
        assertEquals("poprawka to nie czytanie", 0L, b.lastReadAt)
    }

    @Test fun aCorrectionRemovesEmptySessions() = assertEquals(emptyList<Session>(), book(ago(1, 0, 20)).atPage(80, 0, now).sessions)

    @Test fun thePageStaysInsideTheBook() {
        assertEquals(300, book().atPage(999, 0, now).page)
        assertEquals(999, book(pages = 0).atPage(999, 0, now).page)
        assertEquals(0, book().atPage(-5, 0, now).page)
    }

    @Test fun finishingMovesToReadOnTheLastPage() {
        val b = book().finished(25, now)
        assertEquals(Shelf.READ, b.shelf)
        assertEquals(300, b.page)
        assertEquals(now, b.finishedAt)
        assertEquals(Session(now, 25, 200), b.sessions.single())
    }

    @Test fun aFinishedBookStartsAgainFromTheBeginning() {
        val b = book().finished(0, now).onShelf(Shelf.READING, now)
        assertEquals(0, b.page)
        assertNull(b.finishedAt)
    }

    @Test fun aPausedBookRemembersItsPage() = assertEquals(100, book().onShelf(Shelf.TO_READ, now).page)

    @Test fun thePageCountCannotBeSmallerThanThePage() {
        assertEquals(80, book().withPages(80).page)
        assertEquals(500, book(shelf = Shelf.READ).withPages(500).page)
    }

    @Test fun movingPutsTheBookBeforeTheOneUnderTheFinger() {
        val l = Sample.books.move("solaris", Shelf.TO_READ, now, before = "chlopi")
        assertEquals(listOf("rok", "solaris", "chlopi", "mis", "wehikul", "maly"), l.ids(Shelf.TO_READ))
        assertEquals(listOf("rok", "chlopi", "mis", "maly", "wehikul"), Sample.books.move("maly", Shelf.TO_READ, now, "wehikul").ids(Shelf.TO_READ))
        assertEquals("maly", Sample.books.move("rok", Shelf.TO_READ, now).ids(Shelf.TO_READ).let { it[it.size - 2] })
        assertSame(Sample.books, Sample.books.move("nie ma", Shelf.READ, now))
        assertSame(Sample.books, Sample.books.move("rok", Shelf.TO_READ, now, "rok"))
        assertEquals(listOf("a"), listOf(book()).move("a", Shelf.READ, now).ids(Shelf.READ))
    }

    @Test fun theWeekEndsToday() {
        val w = Sample.books.lastWeek(today)
        assertEquals(7, w.size)
        assertEquals(today, w.last().date)
        assertEquals(listOf(25, 40, 0, 45, 55, 30, 35), w.map { it.minutes })
        assertEquals(27, w.last().pages)
    }

    @Test fun theYearCountsOnlyWhatItKnows() {
        val y = Sample.books.year(2026)
        assertEquals(8, y.books.size)
        assertEquals(1, y.withoutPages)
        assertEquals(2446, y.pages)
        assertEquals(910, y.minutes)
        assertEquals(33.0 / 8, y.rating!!, 0.001)
        assertEquals("quo", y.longest?.id)
        assertEquals(listOf("Stanisław Lem" to 2), y.authors)
        assertEquals(listOf(1, 0, 1, 0, 1, 0, 0, 0, 2, 1, 0, 2), y.months.map { it.size })
        assertEquals(2024, Sample.books.firstYear(today))
        assertEquals(2026, emptyList<Book>().firstYear(today))
        assertNull(emptyList<Book>().year(2026).rating)
    }

    @Test fun booksWithoutADateComeLastAndBelongToNoYear() {
        assertEquals("pan", Sample.books.finishedBooks().last().id)
        assertEquals(0, Sample.books.year(1970).books.size)
    }

    @Test fun theCurrentBookIsTheLastOneRead() {
        assertEquals("lalka", Sample.books.current()?.id)
        assertNull(Sample.books.filter { it.shelf != Shelf.READING }.current())
    }

    @Test fun pagesPerHourCountOnlyTimedReading() {
        assertEquals(40, book(ago(1, 30, 20), ago(2, 0, 500)).pagesPerHour())
        assertNull(book(ago(2, 0, 500)).pagesPerHour())
    }

    @Test fun searchIgnoresPolishLettersAndCase() {
        assertEquals(listOf("chlopi"), Sample.books.search("chlopi", Order.RECENT).map { it.id })
        assertEquals(listOf("solaris", "cyb", "nie"), Sample.books.search(" LEM ", Order.RECENT).map { it.id })
        assertEquals("po notatkach", listOf("lalka"), Sample.books.search("rzecki", Order.RECENT).map { it.id })
        assertEquals("Bułhakow", Sample.books.search("", Order.AUTHOR).map { it.author.substringAfterLast(' ') }.first { it.startsWith("Bu") })
        assertEquals(5, Sample.books.search("", Order.RATING).first().rating)
        assertEquals("Chłopi", Sample.books.search("", Order.TITLE).first().title)
    }

    @Test fun aChosenDateSurvivesTheTimeZone() = assertEquals(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 2, 28).toMillis().toDate())
}
