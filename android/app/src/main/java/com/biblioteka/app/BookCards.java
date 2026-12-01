package com.biblioteka.app;

import java.util.ArrayList;
import java.util.List;

/** Pure: the book you read as ONE card of "Szyna dnia" (kind READ). Rows are in the common wire format ([DayFeed.COLUMNS]). */
final class BookCards {
    static final class Book {
        final String title;
        final String author;
        final int page;
        final long lastReadAt;

        Book(String title, String author, int page, long lastReadAt) {
            this.title = title;
            this.author = author;
            this.page = page;
            this.lastReadAt = lastReadAt;
        }
    }

    private static final long HOUR = 3_600_000L;
    private static final long DAY = 24 * HOUR;

    private BookCards() {}

    /** [dayStartMs] = local midnight. The most recently read book is the one; read today = DONE, else a reminder for 21:00. */
    static List<Object[]> build(List<Book> books, long dayStartMs) {
        List<Object[]> rows = new ArrayList<>();
        Book best = null;
        for (Book b : books) if (best == null || b.lastReadAt > best.lastReadAt) best = b;
        if (best == null || best.title == null || best.title.isEmpty()) return rows;
        boolean readToday = best.lastReadAt >= dayStartMs && best.lastReadAt < dayStartMs + DAY;
        String detail = "„" + best.title + "”" + (best.page > 0 ? " · s. " + best.page : "");
        rows.add(new Object[] {
            "biblioteka:reading", "READ", readToday ? "Czytanie" : "Poczytaj dziś", detail,
            dayStartMs + 21 * HOUR, 0L, 0, readToday ? "DONE" : "TODO", "NORMAL", "OPEN",
            readToday ? "" : "open:Czytaj", "book", best.lastReadAt,
        });
        return rows;
    }
}
