package com.biblioteka.app

import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Session
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.toMillis
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Książki z dema; „dziś” to środa, 23 grudnia 2026, 19:00. */
object Sample {
    val today: LocalDate = LocalDate.of(2026, 12, 23)
    val now: Long = LocalDateTime.of(2026, 12, 23, 19, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun ago(days: Long, minutes: Int, pages: Int) = Session(today.minusDays(days).toMillis(), minutes, pages)
    private fun read(id: String, title: String, author: String, pages: Int, date: LocalDate, rating: Int, vararg s: Session) =
        Book(id, title, author, Shelf.READ, pages, pages, rating, finishedAt = date.toMillis(), addedAt = 1, sessions = s.toList())

    val books = listOf(
        Book("lalka", "Lalka", "Bolesław Prus", Shelf.READING, 680, 214, notes = "Rzecki pisze o sklepie jak o domu. Wrócić do rozdziału z pamiętnikiem.", addedAt = 1, lastReadAt = now - 3_600_000,
            sessions = listOf(ago(6, 25, 18), ago(5, 40, 31), ago(4, 0, 12), ago(2, 55, 44), ago(1, 30, 22), ago(0, 35, 27))),
        Book("solaris", "Solaris", "Stanisław Lem", Shelf.READING, 340, 96, addedAt = 1, lastReadAt = now - 90_000_000, sessions = listOf(ago(3, 45, 38))),
        Book("stara", "Zapiski z martwego domu", "Fiodor Dostojewski", Shelf.READING, 0, 41, addedAt = 1),
        Book("rok", "Rok 1984", "George Orwell", Shelf.TO_READ, 328, addedAt = 1),
        Book("chlopi", "Chłopi", "Władysław Reymont", Shelf.TO_READ, 1024, addedAt = 1),
        Book("mis", "Mistrz i Małgorzata", "Michaił Bułhakow", Shelf.TO_READ, 520, addedAt = 1),
        Book("wehikul", "Wehikuł czasu", "Herbert George Wells", Shelf.TO_READ, addedAt = 1),
        Book("maly", "Mały Książę", "Antoine de Saint-Exupéry", Shelf.TO_READ, 96, addedAt = 1),
        read("rozm", "Rozmyślania", "Marek Aureliusz", 240, LocalDate.of(2026, 12, 14), 5, ago(12, 300, 140)),
        read("cyb", "Cyberiada", "Stanisław Lem", 420, LocalDate.of(2026, 12, 2), 5, ago(25, 610, 420)),
        read("dzuma", "Dżuma", "Albert Camus", 296, LocalDate.of(2026, 10, 18), 4),
        read("lord", "Lord Jim", "Joseph Conrad", 380, LocalDate.of(2026, 9, 5), 3),
        read("nie", "Niezwyciężony", "Stanisław Lem", 210, LocalDate.of(2026, 9, 20), 4),
        read("folw", "Folwark zwierzęcy", "George Orwell", 0, LocalDate.of(2026, 5, 9), 5),
        read("quo", "Quo vadis", "Henryk Sienkiewicz", 620, LocalDate.of(2026, 3, 30), 4),
        read("proces", "Proces", "Franz Kafka", 280, LocalDate.of(2026, 1, 12), 3),
        read("duma", "Duma i uprzedzenie", "Jane Austen", 410, LocalDate.of(2025, 11, 3), 4),
        read("zbr", "Zbrodnia i kara", "Fiodor Dostojewski", 610, LocalDate.of(2025, 4, 21), 5),
        read("ferd", "Ferdydurke", "Witold Gombrowicz", 290, LocalDate.of(2024, 7, 1), 3),
        Book("pan", "Pan Tadeusz", "Adam Mickiewicz", Shelf.READ, 0, addedAt = 1),
    )
}
