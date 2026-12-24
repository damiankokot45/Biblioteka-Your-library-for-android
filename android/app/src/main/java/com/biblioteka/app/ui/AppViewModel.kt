package com.biblioteka.app.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.biblioteka.app.R
import com.biblioteka.app.app
import com.biblioteka.app.data.Backup
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.OldApp
import com.biblioteka.app.data.Running
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.atPage
import com.biblioteka.app.domain.back
import com.biblioteka.app.domain.change
import com.biblioteka.app.domain.current
import com.biblioteka.app.domain.finished
import com.biblioteka.app.domain.move
import com.biblioteka.app.domain.onShelf
import com.biblioteka.app.domain.toDate
import com.biblioteka.app.domain.withPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Komunikat na dole; [undo] = co zrobi „Cofnij”. */
class Snack(@StringRes val text: Int, val args: List<Any> = emptyList(), val undo: (() -> Unit)? = null)

/** Arkusz wysuwany z dołu. */
sealed interface Sheet {
    /** Na której stronie jesteś; [minutes] > 0 = koniec czytania mierzonego zegarem. */
    data class Page(val bookId: String, val minutes: Int = 0) : Sheet
    data class Pages(val bookId: String) : Sheet
    class Finished(val bookId: String, val undo: () -> Unit) : Sheet
}

/** Przenoszenie książek z wersji 1.x. */
enum class Moving { NO, READING, FAILED }

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val library = application.app.library
    private val store = application.app.settings

    val books: StateFlow<List<Book>> = library.books
    val settings = store.settings
    val running: StateFlow<Running?> = store.running
    val covers = library.covers

    val snack = MutableStateFlow<Snack?>(null)
    val sheet = MutableStateFlow<Sheet?>(null)
    val moving = MutableStateFlow(Moving.NO)

    /** Książka na środku karuzeli. */
    val chosen = MutableStateFlow(library.books.value.current()?.id)

    /** Język zapisany w wersji 1.x, do ustawienia przez aktywność. */
    val oldLanguage = MutableStateFlow("")

    /** Widżet „Czytaj” prosi o ekran czytania tej książki. */
    val openSession = MutableStateFlow<String?>(null)

    val today = MutableStateFlow(now().toDate())

    fun now(): Long = clock()

    init {
        if (library.damaged) say(R.string.said_damaged)
        viewModelScope.launch { library.unsaved.collect { if (it) say(R.string.said_unsaved) } }
    }

    /** Po powrocie do aplikacji mógł się zmienić dzień, a w telefonie znaleźć miejsce na zapis. */
    fun refreshToday() {
        today.value = now().toDate()
        library.retry()
    }

    private fun say(@StringRes text: Int, vararg args: Any, undo: (() -> Unit)? = null) {
        snack.value = Snack(text, args.toList(), undo)
    }

    private fun find(id: String) = books.value.find { it.id == id }

    /** Zmienia książki i oddaje przepis na cofnięcie. */
    private fun edit(change: (List<Book>) -> List<Book>): () -> Unit {
        val before = books.value
        val chosenBefore = chosen.value
        library.update(change)
        val after = books.value
        return {
            library.update { it.back(before, after) }
            chosen.value = chosenBefore
        }
    }

    /** Zatrzymuje zegar czytania i oddaje przepis, jak go przywrócić (chyba że ktoś włączył już nowy). */
    private fun stopClock(): () -> Unit {
        val r = running.value ?: return {}
        store.run(null)
        return { if (running.value == null) store.run(r) }
    }

    // --- Książki ---

    fun save(book: Book, isNew: Boolean) {
        val undo = edit { list -> if (isNew) listOf(book) + list else list.change(book.id) { book } }
        if (book.shelf == Shelf.READING && isNew) chosen.value = book.id
        if (isNew) say(R.string.said_added, book.title, undo = undo) else say(R.string.said_saved, undo = undo)
    }

    fun delete(id: String) {
        val book = find(id) ?: return
        val clock = if (running.value?.bookId == id) stopClock() else ({})
        val books = edit { list -> list.filterNot { it.id == id } }
        say(R.string.said_deleted, book.title) {
            books()
            clock()
        }
    }

    /** Na inną półkę; [before] = przed którą książkę wstawić (przeciąganie). Zmiana kolejności na tej samej półce nie potrzebuje komunikatu. */
    fun move(id: String, to: Shelf, before: String? = null) {
        val book = find(id) ?: return
        if (book.shelf == to && before == id) return
        val undo = edit { it.move(id, to, now(), before) }
        if (book.shelf == to) return
        if (to == Shelf.READING) chosen.value = id
        say(R.string.said_moved, book.title, to.label, undo = undo)
    }

    fun rate(id: String, stars: Int) = library.update { list -> list.change(id) { it.copy(rating = stars) } }
    fun note(id: String, text: String) = library.update { list -> list.change(id) { it.copy(notes = text) } }
    fun finishedOn(id: String, at: Long) = library.update { list -> list.change(id) { it.copy(finishedAt = at) } }
    fun setPages(id: String, count: Int) = library.update { list -> list.change(id) { it.withPages(count) } }

    // --- Czytanie ---

    /** Włącza zegar (albo wraca do już włączonego). Czytanie innej książki zostaje zapisane, nic nie przepada. */
    fun read(id: String) {
        val book = find(id) ?: return
        val old = running.value
        if (old != null && old.bookId == id) {
            store.run(old.resume(now()))
        } else {
            old?.let { r ->
                val minutes = r.minutes(now())
                val other = find(r.bookId)
                if (minutes > 0 && other != null) {
                    library.update { list -> list.change(r.bookId) { it.atPage(it.page, minutes, now()) } }
                    say(R.string.said_other_saved, other.title)
                }
            }
            if (book.shelf != Shelf.READING) library.update { list -> list.change(id) { it.onShelf(Shelf.READING, now()) } }
            store.run(Running(id, now()))
        }
        chosen.value = id
    }

    fun pause() = store.run(running.value?.pause(now()))
    fun resume() = store.run(running.value?.resume(now()))

    /** „Kończę”: zegar staje, pytamy o stronę. */
    fun stop() {
        val r = running.value?.pause(now()) ?: return
        store.run(r)
        sheet.value = Sheet.Page(r.bookId, r.minutes(now()).coerceAtLeast(1))
    }

    /** Zamknięcie bez zapisu. */
    fun discard() {
        val r = running.value ?: return
        store.run(null)
        if (r.minutes(now()) > 0) {
            say(R.string.said_not_saved) {
                store.run(r)
                openSession.value = r.bookId
            }
        }
    }

    /** Arkusz ze stroną zamknięty bez „Zapisz”. */
    fun dismissSheet() {
        val s = sheet.value
        sheet.value = null
        val r = running.value
        if (s is Sheet.Page && s.minutes > 0 && r != null) {
            store.run(null)
            say(R.string.said_not_saved) {
                store.run(r)
                sheet.value = s
            }
        }
    }

    fun setPage(id: String, page: Int, minutes: Int, last: Boolean) {
        val book = find(id) ?: return
        val r = running.value.takeIf { minutes > 0 }
        val again = sheet.value
        val done = last || (book.pages > 0 && page >= book.pages)
        val undoBooks = edit { list -> list.change(id) { if (done) it.finished(minutes, now()) else it.atPage(page, minutes, now()) } }
        // Cofnięcie końca czytania wraca do pytania o stronę, żeby zmierzony czas nie przepadł.
        val undo = {
            undoBooks()
            // Ocena z arkusza końca książki należy do tej samej czynności.
            if (done) rate(id, book.rating)
            if (r != null) {
                store.run(r)
                sheet.value = again
            }
        }
        if (minutes > 0) store.run(null)
        chosen.value = id
        if (done) {
            sheet.value = Sheet.Finished(id, undo)
        } else {
            sheet.value = null
            if (page != book.page || minutes > 0) say(R.string.said_page, page, undo = undo)
        }
    }

    // --- Ustawienia i kopia ---

    fun change(f: (com.biblioteka.app.data.AppSettings) -> com.biblioteka.app.data.AppSettings) {
        store.update(f)
        com.biblioteka.app.widget.Widgets.updateAll(getApplication())
    }

    fun export(uri: Uri) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching { getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(library.export().toByteArray()) } }.isSuccess
        }
        say(if (ok) R.string.said_exported else R.string.said_export_failed)
    }

    /** Wczytanie kopii zastępuje całą bibliotekę (jak w 1.x), ale można je cofnąć. */
    fun import(uri: Uri) = viewModelScope.launch {
        val list = withContext(Dispatchers.IO) {
            runCatching { getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()
                ?.let { Backup.parse(it, now()) }?.takeIf { it.books.isNotEmpty() }?.let { library.unpack(it.books) }
        }
        if (list == null) return@launch say(R.string.said_import_failed)
        val clock = stopClock()
        val books = edit { list }
        chosen.value = list.current()?.id
        say(R.string.said_imported, list.size) {
            books()
            clock()
        }
    }

    fun clearAll() {
        store.run(null)
        library.update { emptyList() }
        covers.clear()
        chosen.value = null
        store.moved = true
        OldApp.delete(getApplication())
        say(R.string.said_cleared)
    }

    // --- Wersja 1.x ---

    /** Raz po aktualizacji: książki z dawnego zapisu do nowego. Stary zapis zostaje nietknięty. */
    fun moveOldBooks(reader: suspend () -> OldApp.Saved? = { OldApp.read(getApplication()) }) {
        if (store.moved || moving.value == Moving.READING) return
        if (!OldApp.exists(getApplication())) {
            store.moved = true
            return
        }
        moving.value = Moving.READING
        viewModelScope.launch {
            val saved = reader()
            val count = if (saved == null) null else withContext(Dispatchers.IO) { take(saved) }
            if (saved == null || count == null) {
                moving.value = Moving.FAILED
                return@launch
            }
            store.moved = true
            OldApp.settings(saved.settings)?.let { old ->
                if (!old.wallpaper) store.update { it.copy(mono = true) }
                oldLanguage.value = old.language
            }
            chosen.value = books.value.current()?.id
            moving.value = Moving.NO
            if (count > 0) say(R.string.said_old_moved, count)
        }
    }

    /** Ile książek przyszło; null = zapis nieczytelny albo nie zmieścił się na dysku. */
    private fun take(saved: OldApp.Saved): Int? {
        val text = saved.books ?: return 0
        val parsed = Backup.parse(text, now()) ?: return null
        val list = library.unpack(parsed.books)
        library.update { have -> have + list.filter { b -> have.none { it.id == b.id } } }
        return if (library.save()) list.size else null
    }

    companion object {
        /** W testach podstawiany. */
        var clock: () -> Long = System::currentTimeMillis
    }
}

val Shelf.label: Int
    @StringRes get() = when (this) {
        Shelf.TO_READ -> R.string.shelf_to_read
        Shelf.READING -> R.string.shelf_reading
        Shelf.READ -> R.string.shelf_read
    }
