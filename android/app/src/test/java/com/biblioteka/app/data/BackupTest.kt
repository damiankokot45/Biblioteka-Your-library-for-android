package com.biblioteka.app.data

import com.biblioteka.app.Sample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    /** Zapis dokładnie taki, jaki robiła wersja 1.2 (localStorage i plik kopii mają ten sam format). */
    private val old = """[
      {"id":"k1","title":"Lalka","author":"Bolesław Prus","status":"READING","addedAt":1765000000000,"currentPage":214,"lastReadAt":1766000000000,"notes":"Rzecki","coverImage":"data:image/jpeg;base64,QUJD"},
      {"id":"k2","title":"Dżuma","author":"Albert Camus","status":"READ","addedAt":1700000000000,"finishedAt":1760000000000,"rating":4,"isbn":"9788308"},
      {"id":"k3","title":"Rok 1984","author":"George Orwell","status":"TO_READ","addedAt":1700000000001,"coverImage":"https://example.com/a.jpg"}
    ]"""

    @Test fun theOldFormatIsRead() {
        val p = Backup.parse(old)!!
        assertEquals(0, p.skipped)
        val (lalka, dzuma, rok) = p.books
        assertEquals(Book("k1", "Lalka", "Bolesław Prus", Shelf.READING, page = 214, notes = "Rzecki", addedAt = 1765000000000, lastReadAt = 1766000000000), lalka.book)
        assertEquals("QUJD", lalka.image)
        assertEquals(Shelf.READ, dzuma.book.shelf)
        assertEquals(4, dzuma.book.rating)
        assertEquals(1760000000000, dzuma.book.finishedAt)
        assertEquals("9788308", dzuma.book.isbn)
        assertNull("okładka z internetu", rok.image)
        assertEquals("nieznana liczba stron", 0, rok.book.pages)
    }

    @Test fun oneBadEntryDoesNotLoseTheRest() {
        val p = Backup.parse("""[null, 5, {"author":"bez tytułu"}, {"title":"  "}, {"id":7,"title":"Tylko tytuł","status":"dziwny","rating":"11","currentPage":-3,"addedAt":null,"sessions":[{"at":1},{"minutes":3},4]}]""", now = 99)!!
        assertEquals(4, p.skipped)
        val b = p.books.single().book
        assertEquals("7", b.id)
        assertEquals(Shelf.TO_READ, b.shelf)
        assertEquals(5, b.rating)
        assertEquals(0, b.page)
        assertEquals(99, b.addedAt)
        assertEquals(listOf(Session(1, 0, 0)), b.sessions)
    }

    @Test fun booksWithTheSameIdBothStay() {
        val p = Backup.parse("""[{"id":"x","title":"A"},{"id":"x","title":"B"},{"title":"C"}]""")!!
        assertEquals(listOf("A", "B", "C"), p.books.map { it.book.title })
        assertEquals(3, p.books.map { it.book.id }.toSet().size)
        assertNotEquals("", p.books[2].book.id)
    }

    @Test fun aFileThatIsNotABackupIsRefused() {
        listOf("", "{}", "\"tekst\"", "<html>", "[1,2", "{\"books\":[]}").forEach { assertNull(it, Backup.parse(it)) }
        assertEquals(1, Backup.parse("\uFEFF[{\"title\":\"A\"}]")!!.books.size)
    }

    @Test fun aNewBackupReturnsEverything() {
        val text = Backup.write(Sample.books) { if (it.id == "lalka") "QUJD" else null }
        val back = Backup.parse(text)!!
        assertEquals(Sample.books, back.books.map { it.book })
        assertEquals("QUJD", back.books.first().image)
        // Wersja 1.x sprawdza tylko, czy to lista; nazwy pól są te same.
        assertTrue(text.startsWith("[{\"id\":\"lalka\",\"title\":\"Lalka\""))
        assertTrue("\"status\":\"READING\"" in text && "\"currentPage\":214" in text)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun theOldAppSavesInPieces() {
        val parts = OldApp.Parts()
        val text = old + "🎄".repeat(1000)
        text.chunked(777).forEach { parts.part("biblioteka_books", it) }
        parts.part("biblioteka_settings", "{}")
        assertFalse(parts.result.isCompleted)
        parts.done("")
        assertEquals(OldApp.Saved(text, "{}"), parts.result.getCompleted())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun anErrorInTheOldPageIsNotAnEmptyLibrary() {
        assertNull(OldApp.Parts().also { it.part("biblioteka_books", "[]"); it.done("SecurityError") }.result.getCompleted())
        assertEquals(OldApp.Saved(null, null), OldApp.Parts().also { it.done("") }.result.getCompleted())
    }

    @Test fun theOldSettingsGiveTheLanguageAndColours() {
        assertEquals(OldApp.OldSettings("de", false), OldApp.settings("""{"language":"de","wallpaperColors":false,"theme":"light"}"""))
        assertEquals(OldApp.OldSettings("", true), OldApp.settings("{}"))
        assertNull(OldApp.settings(null))
        assertNull(OldApp.settings("[]"))
    }

    @Test fun theTimerSurvivesPausesAndAClockMovedBack() {
        val r = Running("a", 1_000_000)
        assertEquals(10, r.minutes(1_000_000 + 600_000))
        val p = r.pause(1_600_000)
        assertEquals(10, p.minutes(99_000_000))
        assertEquals(15, p.resume(5_000_000).minutes(5_300_000))
        assertEquals(0, r.minutes(0))
        assertEquals(p, p.pause(8_000_000))
    }
}
