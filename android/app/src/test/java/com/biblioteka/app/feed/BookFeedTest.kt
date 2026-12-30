package com.biblioteka.app.feed

import com.biblioteka.app.Sample
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Session
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.atPage
import com.biblioteka.app.domain.finished
import com.myownlauncher.szyna.CardAction
import com.myownlauncher.szyna.Gain
import com.myownlauncher.szyna.Kind
import com.myownlauncher.szyna.State
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Biblioteka na „Szynie dnia”: karta dla launchera i Planu dnia oraz strony i minuty dla celów. */
class BookFeedTest {
    private val zone: ZoneId = ZoneId.of("Europe/Warsaw")
    private val day = 24 * 3_600_000L
    private val now = Sample.today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    private val today = Sample.today.toEpochDay()

    private fun book(page: Int = 84, vararg sessions: Session) = Book("m", "Medytacje", "Marek Aureliusz", Shelf.READING, 240, page, lastReadAt = sessions.maxOfOrNull { it.at } ?: 0, sessions = sessions.toList())

    @Test fun aBookNotReadTodayWaitsForTheEvening() {
        val c = BookCards.build(listOf(book(84, Session(now - day, 20, 12))), now, zone)!!
        assertEquals("biblioteka:reading", c.id)
        assertEquals(Kind.READ, c.kind)
        assertEquals("„Medytacje”", c.title)
        assertEquals("od strony 84", c.detail)
        assertEquals("Otwórz na stronie 84.", c.first)
        assertEquals("2 strony", c.least.text)
        assertEquals(20, c.effortMin)
        assertEquals(Sample.today.atTime(21, 0).atZone(zone).toInstant().toEpochMilli(), c.at)
        assertEquals(State.TODO, c.state)
        assertEquals(listOf(CardAction(CardAction.OPEN, "Czytaj")), c.actions)
    }

    @Test fun aNewBookStartsFromTheBeginningAndAQuarterOfAnHour() {
        val c = BookCards.build(listOf(book(0)), now, zone)!!
        assertEquals("od początku", c.detail)
        assertEquals("Otwórz na pierwszej stronie.", c.first)
        assertEquals(15, c.effortMin)
    }

    @Test fun readingTodayIsDoneAlsoWhenTheBookWasFinished() {
        val read = book(84).atPage(90, 0, now)
        val c = BookCards.build(listOf(read), now, zone)!!
        assertEquals(State.DONE, c.state)
        assertEquals("dzisiaj 6 stron", c.detail)
        assertTrue(c.actions.isEmpty())
        val end = BookCards.build(listOf(book(238).finished(4, now), book(3).copy(id = "x", title = "Inna")), now, zone)!!
        assertEquals("„Medytacje”", end.title)
        assertEquals("dzisiaj 2 strony", end.detail)
        assertEquals("dzisiaj 1 strona", BookCards.build(listOf(book(84).atPage(85, 0, now)), now, zone)!!.detail)
        assertEquals("samo czytanie bez nowej strony też się liczy", "dzisiaj 12 min", BookCards.build(listOf(book(84).atPage(84, 12, now)), now, zone)!!.detail)
        assertEquals("jutro znowu do przeczytania", State.TODO, BookCards.build(listOf(read), now + day, zone)!!.state)
    }

    @Test fun theMostRecentlyReadBookIsTheOne() {
        val old = book(10, Session(now - 5 * day, 0, 10)).copy(id = "a", title = "Stara")
        val new = book(20, Session(now - day, 0, 20)).copy(id = "b", title = "Nowa")
        assertEquals("„Nowa”", BookCards.build(listOf(old, new, book(0).copy(id = "c", title = "Nigdy")), now, zone)!!.title)
    }

    @Test fun nothingToReadMeansNoCard() {
        assertNull(BookCards.build(emptyList(), now, zone))
        assertNull(BookCards.build(listOf(book(0).copy(shelf = Shelf.TO_READ)), now, zone))
        assertNull(BookCards.build(listOf(book(0).copy(title = "")), now, zone))
    }

    @Test fun pagesAndMinutesCountForGoals() {
        val books = listOf(book(84, Session(now, 30, 20), Session(now - day, 0, 10)), book(5, Session(now, 0, 4)).copy(id = "x"))
        assertEquals(
            listOf(Gain(today, "strony", 24, "str."), Gain(today, "czytanie", 36, "min"), Gain(today - 1, "strony", 10, "str."), Gain(today - 1, "czytanie", 15, "min")),
            BookCards.gains(books, 0, zone).sortedByDescending { it.day },
        )
        assertEquals("tylko od podanego dnia", setOf(today), BookCards.gains(books, today, zone).map { it.day }.toSet())
    }

    @Test fun withoutTheTimerThereAreOnlyPages() {
        assertEquals(listOf(Gain(today, "strony", 10, "str."), Gain(today, "czytanie", 10, "str.")), BookCards.gains(listOf(book(84, Session(now, 0, 10))), 0, zone))
        assertEquals(listOf(Gain(today, "czytanie", 25, "min")), BookCards.gains(listOf(book(84, Session(now, 25, 0))), 0, zone))
    }
}
