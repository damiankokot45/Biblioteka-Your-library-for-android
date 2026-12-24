package com.biblioteka.app.device

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.biblioteka.app.R
import com.biblioteka.app.Sample
import com.biblioteka.app.app
import com.biblioteka.app.data.Backup
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Library
import com.biblioteka.app.data.OldApp
import com.biblioteka.app.data.Running
import com.biblioteka.app.data.SettingsStore
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.data.ThemeMode
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Moving
import com.biblioteka.app.ui.Sheet
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** Zapis na dysku, przeniesienie z wersji 1.x, kopie i „Cofnij” (prawdziwe pliki, bez ekranu). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl")
class LibraryTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val library get() = context.app.library
    private val oldDir get() = File(context.dataDir, "app_webview")

    @Before fun clock() {
        AppViewModel.clock = { Sample.now }
    }

    private fun vm(books: List<Book> = Sample.books): AppViewModel {
        library.update { books }
        context.app.settings.moved = true
        return AppViewModel(context)
    }

    private fun picture(): String = ByteArrayOutputStream().also { Bitmap.createBitmap(20, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, it) }.let { Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP) }

    private fun until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!what() && System.currentTimeMillis() < end) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertTrue("nie doczekano się", what())
    }

    private fun text(vm: AppViewModel) = vm.snack.value?.text

    @Test fun savedBooksAreThereAfterARestart() {
        library.update { Sample.books }
        assertTrue(library.save())
        assertEquals(Sample.books, Library(context).books.value)
    }

    @Test fun everyChangeSavesItself() {
        // Także zmiana zrobiona w tej samej chwili, w której wstaje aplikacja.
        for (n in 1..25) {
            val books = Sample.books.take(n % 5 + 1)
            Library(context).update { books }
            // Czytamy sam plik: druga Library otwarta w trakcie zapisu usunęłaby jego plik roboczy (w aplikacji jest zawsze jedna).
            until { runCatching { JSONArray(File(context.filesDir, "books.json").readText()).length() }.getOrNull() == books.size }
            assertEquals(books, Library(context).books.value)
        }
    }

    @Test fun aDamagedFileIsKeptAside() {
        File(context.filesDir, "books.json").writeText("[{\"id\":")
        assertEquals(emptyList<Book>(), Library(context).books.value)
        assertEquals("[{\"id\":", context.filesDir.listFiles()!!.single { it.name.startsWith("books-uszkodzone") }.readText())
    }

    @Test fun theLauncherStillSeesWhatIsRead() {
        library.update { Sample.books }
        library.save()
        val list = JSONArray(context.getSharedPreferences("glance", 0).getString("reading", null))
        assertEquals(3, list.length())
        assertEquals("Lalka", list.getJSONObject(0).getString("title"))
        assertEquals("Bolesław Prus", list.getJSONObject(0).getString("author"))
        assertEquals(214, list.getJSONObject(0).getInt("page"))
        assertEquals(Sample.now - 3_600_000, list.getJSONObject(0).getLong("lastReadAt"))
    }

    // --- Wersja 1.x ---

    private val old = """[{"id":"k1","title":"Lalka","author":"Prus","status":"READING","currentPage":7,"coverImage":"data:image/jpeg;base64,PIC"},{"id":"k2","title":"Dżuma","author":"Camus","status":"READ","rating":4,"finishedAt":1760000000000}]"""

    @Test fun theOldBooksMoveOnce() {
        oldDir.mkdirs()
        val vm = AppViewModel(context)
        vm.moveOldBooks { OldApp.Saved(old.replace("PIC", picture()), """{"language":"de","wallpaperColors":false}""") }
        until { vm.moving.value == Moving.NO && context.app.settings.moved }
        assertEquals(listOf("Lalka", "Dżuma"), library.books.value.map { it.title })
        val cover = library.books.value[0].cover!!
        assertNotNull(library.covers.load(cover))
        assertEquals("zapisane, zanim uznamy je za przeniesione", library.books.value, Library(context).books.value)
        assertEquals(R.string.said_old_moved, text(vm))
        assertEquals("de", vm.oldLanguage.value)
        assertTrue(vm.settings.value.mono)
        assertEquals("k1", vm.chosen.value)
        assertTrue("stary zapis zostaje", oldDir.exists())
        vm.moveOldBooks { error("drugi raz") }
        AppViewModel(context).moveOldBooks { error("po ponownym starcie") }
        assertEquals(2, library.books.value.size)
    }

    @Test fun aFailedMoveCanBeRepeatedWithoutDoubles() {
        oldDir.mkdirs()
        val vm = AppViewModel(context)
        vm.moveOldBooks { null }
        until { vm.moving.value == Moving.FAILED }
        assertFalse(context.app.settings.moved)
        vm.moveOldBooks { OldApp.Saved("to nie jest lista", null) }
        until { vm.moving.value == Moving.FAILED }
        assertFalse(context.app.settings.moved)
        // W międzyczasie ktoś dodał książkę.
        vm.save(Book("nowa", "Nowa", "", Shelf.READING), isNew = true)
        vm.moveOldBooks { OldApp.Saved(old, null) }
        until { context.app.settings.moved && vm.moving.value == Moving.NO }
        assertEquals(listOf("Nowa", "Lalka", "Dżuma"), library.books.value.map { it.title })
    }

    @Test fun aNewPhoneHasNothingToMove() {
        val vm = AppViewModel(context)
        vm.moveOldBooks { error("nie ma czego czytać") }
        assertTrue(context.app.settings.moved)
        assertEquals(Moving.NO, vm.moving.value)
    }

    @Test fun anEmptyOldLibraryIsNotAnError() {
        oldDir.mkdirs()
        val vm = AppViewModel(context)
        vm.moveOldBooks { OldApp.Saved(null, null) }
        until { context.app.settings.moved }
        assertNull(vm.snack.value)
        assertFalse(vm.settings.value.mono)
    }

    // --- Kopie ---

    @Test fun aBackupGoesOutAndComesBackWithCovers() {
        val cover = library.covers.saveBase64(picture())
        assertNull("to nie jest obraz", library.covers.saveBase64("QUJD"))
        val vm = vm(Sample.books.map { if (it.id == "lalka") it.copy(cover = cover) else it })
        val file = File(context.cacheDir, "kopia.json")
        vm.export(Uri.fromFile(file))
        until { text(vm) == R.string.said_exported }
        assertNotNull(Backup.parse(file.readText())!!.books.first().image)

        library.update { it.take(1) }
        vm.import(Uri.fromFile(file))
        until { text(vm) == R.string.said_imported }
        assertEquals(20, vm.snack.value!!.args[0])
        assertEquals(20, library.books.value.size)
        assertNotNull(library.covers.load(library.books.value[0].cover!!))
        vm.snack.value!!.undo!!()
        assertEquals(1, library.books.value.size)
    }

    @Test fun aWrongFileChangesNothing() {
        val vm = vm()
        val file = File(context.cacheDir, "zdjecie.json").apply { writeText("[]") }
        vm.import(Uri.fromFile(file))
        until { text(vm) == R.string.said_import_failed }
        assertEquals(Sample.books, library.books.value)
        vm.export(Uri.parse("content://nie.ma/pliku"))
        until { text(vm) == R.string.said_export_failed }
    }

    @Test fun deletingEverythingAlsoDeletesTheOldVersion() {
        oldDir.mkdirs()
        library.covers.saveBase64(picture())
        val vm = vm()
        vm.clearAll()
        assertEquals(emptyList<Book>(), library.books.value)
        assertFalse(oldDir.exists())
        assertFalse(File(context.filesDir, "covers").exists())
    }

    @Test fun picturesWithoutABookAreRemovedAtStart() {
        val used = library.covers.saveBase64(picture())!!
        val old = library.covers.saveBase64(picture())!!
        val form = library.covers.saveBase64(picture())!!
        File(context.filesDir, "covers/$old").setLastModified(System.currentTimeMillis() - 2 * 86_400_000L)
        library.update { listOf(Book("a", "A", "", Shelf.READING, cover = used)) }
        library.save()
        Library(context)
        // Dzisiejsze zdjęcie może być z formularza, który wróci po zamknięciu aplikacji przez system.
        until { File(context.filesDir, "covers").list()!!.toSet() == setOf(used, form) }
    }

    @Test fun aPictureSavedRightAfterStartIsNotRemoved() {
        library.update { listOf(Book("a", "A", "", Shelf.READING)) }
        library.save()
        for (n in 1..25) {
            val fresh = Library(context)
            val name = fresh.covers.saveBase64(picture())!!
            fresh.update { it.map { b -> b.copy(cover = name, page = n) } }
            until { runCatching { File(context.filesDir, "books.json").readText().contains(name) }.getOrDefault(false) }
            assertTrue(fresh.covers.file(name).exists())
        }
    }

    @Test fun aDamagedFileDoesNotTakeThePicturesWithIt() {
        val name = library.covers.saveBase64(picture())!!
        File(context.filesDir, "books.json").writeText("[{")
        val fresh = Library(context)
        fresh.update { Sample.books }
        until { runCatching { JSONArray(File(context.filesDir, "books.json").readText()).length() }.getOrNull() == Sample.books.size }
        assertTrue(fresh.covers.file(name).exists())
    }

    /** Plik jest, ale nie da się go odczytać: to nie jest pusta biblioteka, którą wolno nadpisać. */
    @Test fun anUnreadableFileIsNotOverwritten() {
        assertFalse("pierwsze uruchomienie to nie awaria", Library(context).damaged)
        val file = File(context.filesDir, "books.json")
        file.mkdirs() // odczyt katalogu kończy się błędem wejścia/wyjścia
        val lib = Library(context)
        assertTrue(lib.damaged)
        assertFalse("stary plik leży pod inną nazwą", file.exists())
        assertTrue(context.filesDir.listFiles()!!.any { it.name.startsWith("books-uszkodzone") })
        assertTrue(lib.save(Sample.books))
    }

    @Test fun aFullPhoneSaysSoAndSavesLater() {
        val vm = vm()
        library.save()
        until { File(context.filesDir, "books.json").isFile }
        // Katalog w miejscu pliku roboczego: zapis nie ma dokąd pójść, jak przy braku miejsca.
        val blocked = File(context.filesDir, "books.json.new").also { File(it, "x").mkdirs() }
        vm.note("lalka", "ważne")
        until { text(vm) == R.string.said_unsaved }
        assertEquals("ważne", library.books.value.first().notes)
        blocked.deleteRecursively()
        vm.refreshToday()
        until { !library.unsaved.value }
        assertEquals("ważne", Library(context).books.value.first().notes)
    }

    // --- Cofnij i zegar ---

    @Test fun undoTakesBackOnlyItsOwnChange() {
        val vm = vm()
        vm.read("lalka")
        AppViewModel.clock = { Sample.now + 5 * 60_000 }
        vm.delete("lalka")
        val undo = vm.snack.value!!.undo!!
        vm.rate("solaris", 5)
        vm.save(Book("nowa", "Nowa", "", Shelf.TO_READ), isNew = true)
        undo()
        val books = library.books.value
        assertEquals("nowa książka i ocena zostają", listOf("nowa") + Sample.books.map { it.id }, books.map { it.id })
        assertEquals(5, books.first { it.id == "solaris" }.rating)
        assertEquals(Sample.books[0], books.first { it.id == "lalka" })
        assertEquals("zegar czytania wraca", 5, vm.running.value!!.minutes(vm.now()))
        vm.move("rok", Shelf.READING)
        val moved = vm.snack.value!!.undo!!
        vm.note("rok", "Wielki Brat")
        moved()
        val rok = library.books.value.first { it.id == "rok" }
        assertEquals(Sample.books.first { it.id == "rok" }.copy(notes = "Wielki Brat"), rok)
        assertEquals(listOf("nowa") + Sample.books.map { it.id }, library.books.value.map { it.id })
    }

    @Test fun deleteMoveAndEditCanBeUndone() {
        val vm = vm()
        vm.delete("solaris")
        assertNull(library.books.value.find { it.id == "solaris" })
        vm.snack.value!!.undo!!()
        assertEquals("to samo miejsce na półce", Sample.books, library.books.value)
        vm.move("rok", Shelf.READING)
        assertEquals("rok", vm.chosen.value)
        vm.snack.value!!.undo!!()
        assertEquals(Sample.books, library.books.value)
        vm.save(Sample.books[0].copy(title = "Inna"), isNew = false)
        vm.snack.value!!.undo!!()
        assertEquals(Sample.books, library.books.value)
    }

    @Test fun readingIsTimedAndSaved() {
        val vm = vm()
        vm.read("lalka")
        AppViewModel.clock = { Sample.now + 20 * 60_000 }
        vm.pause()
        AppViewModel.clock = { Sample.now + 60 * 60_000 }
        vm.resume()
        AppViewModel.clock = { Sample.now + 65 * 60_000 }
        vm.stop()
        assertEquals(Sheet.Page("lalka", 25), vm.sheet.value)
        vm.setPage("lalka", 230, 25, last = false)
        val b = library.books.value.first()
        assertEquals(230, b.page)
        assertEquals(25, b.sessions.last().minutes)
        assertNull(vm.running.value)
        // Cofnięcie wraca do pytania o stronę, z tym samym czasem.
        vm.snack.value!!.undo!!()
        assertEquals(Sheet.Page("lalka", 25), vm.sheet.value)
        assertEquals(214, library.books.value.first().page)
        assertEquals(25, vm.running.value!!.minutes(vm.now()))
    }

    @Test fun theTimerSurvivesARestartOfTheApp() {
        val store = SettingsStore(context)
        store.run(Running("lalka", 5_000, 1_000, paused = true))
        store.update { it.copy(mono = true, theme = ThemeMode.DARK, goal = 999, goalOn = false) }
        val again = SettingsStore(context)
        assertEquals(Running("lalka", 5_000, 1_000, paused = true), again.running.value)
        assertEquals(200, again.settings.value.goal)
        assertEquals(ThemeMode.DARK, again.settings.value.theme)
        assertFalse(again.settings.value.goalOn)
        store.run(null)
        assertNull(SettingsStore(context).running.value)
    }

    @Test fun startingAnotherBookSavesTheTimeOfTheFirst() {
        val vm = vm()
        vm.read("lalka")
        AppViewModel.clock = { Sample.now + 12 * 60_000 }
        vm.read("rok")
        assertEquals(12, library.books.value.first { it.id == "lalka" }.sessions.last().minutes)
        assertEquals("rok", vm.running.value!!.bookId)
        assertEquals("książka z kolejki przechodzi do czytanych", Shelf.READING, library.books.value.first { it.id == "rok" }.shelf)
        assertEquals(R.string.said_other_saved, text(vm))
    }

    @Test fun closingWithoutSavingCanBeUndone() {
        val vm = vm()
        vm.read("lalka")
        AppViewModel.clock = { Sample.now + 12 * 60_000 }
        vm.discard()
        assertNull(vm.running.value)
        vm.snack.value!!.undo!!()
        assertEquals("lalka", vm.running.value!!.bookId)
        assertEquals("lalka", vm.openSession.value)
        vm.stop()
        vm.dismissSheet()
        assertNull(vm.running.value)
        vm.snack.value!!.undo!!()
        assertEquals(Sheet.Page("lalka", 12), vm.sheet.value)
    }

    @Test fun aSessionUnderAMinuteClosesSilently() {
        val vm = vm()
        vm.read("lalka")
        vm.discard()
        assertNull(vm.snack.value)
    }

    @Test fun finishingAsksForARatingAndCanBeUndone() {
        val vm = vm()
        vm.setPage("lalka", 680, 0, last = false)
        val done = vm.sheet.value as Sheet.Finished
        assertEquals(Shelf.READ, library.books.value.first { it.id == "lalka" }.shelf)
        vm.rate("lalka", 4)
        done.undo()
        assertEquals(Sample.books, library.books.value)
    }

    @Test fun deletingTheBookBeingReadStopsTheTimer() {
        val vm = vm()
        vm.read("lalka")
        vm.delete("lalka")
        assertNull(vm.running.value)
    }
}
