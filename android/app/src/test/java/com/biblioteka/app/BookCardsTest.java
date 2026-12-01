package com.biblioteka.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** Biblioteka on "Szyna dnia": the book you read as a card. Java mirror of the common wire format (szyna/ in the main repository). */
public class BookCardsTest {
    private static final long DAY_START = 1_000_000_000_000L;
    private static final long HOUR = 3_600_000L;

    private static List<BookCards.Book> books(BookCards.Book... b) { return Arrays.asList(b); }

    @Test public void theColumnsAreTheCommonWireFormat() {
        // Same names and order as com.myownlauncher.szyna.Codec.COLUMNS (CodecTest in the main repository pins the same list).
        assertArrayEquals(
            new String[] {"id", "kind", "title", "detail", "at", "until", "effort", "state", "weight", "privacy", "actions", "open", "updated"},
            DayFeed.COLUMNS);
    }

    @Test public void aBookNotReadTodayIsATodoReminderForTheEvening() {
        List<Object[]> rows = BookCards.build(books(new BookCards.Book("Medytacje", "Marek Aureliusz", 84, DAY_START - 5 * HOUR)), DAY_START);
        Object[] r = rows.get(0);
        assertEquals("biblioteka:reading", r[0]);
        assertEquals("READ", r[1]);
        assertEquals("Poczytaj dziś", r[2]);
        assertEquals("„Medytacje” · s. 84", r[3]);
        assertEquals(DAY_START + 21 * HOUR, r[4]);
        assertEquals("TODO", r[7]);
        assertEquals("NORMAL", r[8]);
        assertEquals("OPEN", r[9]);
        assertEquals("open:Czytaj", r[10]);
        assertEquals("book", r[11]);
    }

    @Test public void aBookReadTodayIsDone() {
        Object[] r = BookCards.build(books(new BookCards.Book("Medytacje", "Marek Aureliusz", 90, DAY_START + 2 * HOUR)), DAY_START).get(0);
        assertEquals("Czytanie", r[2]);
        assertEquals("DONE", r[7]);
        assertEquals("", r[10]);
        assertEquals("„Medytacje” · s. 90", r[3]);
    }

    @Test public void theMostRecentlyReadBookIsTheOne() {
        List<Object[]> rows = BookCards.build(books(
            new BookCards.Book("Stara", "A", 10, DAY_START - 80 * HOUR),
            new BookCards.Book("Nowa", "B", 20, DAY_START - 10 * HOUR),
            new BookCards.Book("Nigdy", "C", 0, 0)), DAY_START);
        assertEquals(1, rows.size());
        assertEquals("„Nowa” · s. 20", rows.get(0)[3]);
    }

    @Test public void noBooksNoCard() {
        assertTrue(BookCards.build(Collections.<BookCards.Book>emptyList(), DAY_START).isEmpty());
    }

    @Test public void aBookWithoutAPageHasJustTheTitle() {
        assertEquals("„Nowa”", BookCards.build(books(new BookCards.Book("Nowa", "B", 0, 0)), DAY_START).get(0)[3]);
    }

    @Test public void onlyTheOwnersReadersAreLetIn() {
        assertTrue(DayFeed.isReader("com.myownlauncher.minimalizm"));
        assertTrue(DayFeed.isReader("com.myownlauncher.island.debug"));
        assertTrue(DayFeed.isReader("com.myownlauncher"));
        assertEquals(false, DayFeed.isReader("com.evil.app"));
    }
}
