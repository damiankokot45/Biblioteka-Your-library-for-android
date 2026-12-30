package com.biblioteka.app.data

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Wszystkie książki: w pamięci jako jedna lista, na dysku jako jeden plik zapisywany w całości (stary albo nowy, nigdy pół). */
class Library(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "books.json"))
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(Book.serializer())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** Zapis był, ale nie dało się go odczytać. Plik leży obok pod nazwą „books-uszkodzone-…”. */
    var damaged = false
        private set
    private val _unsaved = MutableStateFlow(false)

    /** Telefon nie przyjął ostatniego zapisu (zwykle brak miejsca); zmiany są w pamięci, [save] spróbuje znowu. */
    val unsaved: StateFlow<Boolean> = _unsaved
    private val _books = MutableStateFlow(load())

    val covers = Covers(context)
    val books: StateFlow<List<Book>> = _books

    /** Wołane po każdym zapisie (widżety). */
    var onSaved: () -> Unit = {}

    init {
        // Zmiana może przyjść, zanim ten wątek ruszy, więc porównujemy z tym, co było na dysku, zamiast pomijać pierwszą wartość.
        val onDisk = _books.value
        // Lista powstaje od razu: zdjęcie zapisane chwilę później nie ma jeszcze książki, a nie jest osierocone.
        // Pusta lista to może być uszkodzony plik, wtedy zdjęcia zostają do uratowania.
        val orphans = if (onDisk.isEmpty()) emptyList() else covers.orphans(onDisk)
        scope.launch {
            orphans.forEach { it.delete() }
            _books.dropWhile { it === onDisk }.collectLatest { save(it) }
        }
    }

    /** Ponowny zapis po tym, jak zabrakło miejsca. */
    fun retry() {
        if (_unsaved.value) scope.launch { save() }
    }

    fun update(change: (List<Book>) -> List<Book>) {
        while (true) {
            val old = _books.value
            if (_books.compareAndSet(old, change(old))) return
        }
    }

    /** Zapis od razu; false = nie udało się (np. brak miejsca). Potrzebne przy przenoszeniu książek z wersji 1.x. */
    @Synchronized
    fun save(books: List<Book> = _books.value): Boolean {
        val out = try {
            file.startWrite()
        } catch (e: IOException) {
            Log.e(TAG, "Nie można zapisać książek", e)
            _unsaved.value = true
            return false
        }
        try {
            out.write(json.encodeToString(serializer, books).toByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            Log.e(TAG, "Nie można zapisać książek", e)
            _unsaved.value = true
            return false
        }
        _unsaved.value = false
        publish(books)
        onSaved()
        return true
    }

    /** Dokłada okładki do książek z kopii i zamienia je na zwykłe książki. */
    fun unpack(incoming: List<Backup.Incoming>): List<Book> = incoming.map { (book, image) -> book.copy(cover = image?.let(covers::saveBase64)) }

    fun export(): String = Backup.write(_books.value) { b -> b.cover?.let(covers::base64) }

    private fun load(): List<Book> {
        val base = file.baseFile
        // Nie ma pliku = nie ma jeszcze książek. Plik, którego nie da się odczytać, to co innego: pusta lista nadpisałaby go przy pierwszej zmianie.
        if (!base.exists() && !File(base.path + ".bak").exists()) return emptyList()
        fun read() = json.decodeFromString(serializer, file.readFully().decodeToString())
        return runCatching { read() }.recoverCatching { if (it is IOException) read() else throw it }.getOrElse {
            Log.e(TAG, "Uszkodzony plik książek", it)
            damaged = true
            // Zmiana nazwy udaje się także wtedy, gdy treści nie da się przeczytać albo skopiować.
            base.renameTo(File(context.filesDir, "books-uszkodzone-${System.currentTimeMillis()}.json"))
            emptyList()
        }
    }

    /** „Teraz czytam” dla launchera, Wyspy i Minimalizmu: ten sam zapis co w wersji 1.x ([com.biblioteka.app.GlanceProvider]); czytających „Szynę dnia” tylko budzi. */
    private fun publish(books: List<Book>) {
        val list = JSONArray()
        books.filter { it.shelf == Shelf.READING }.forEach {
            list.put(JSONObject().put("title", it.title).put("author", it.author).put("page", it.page).put("lastReadAt", it.lastReadAt))
        }
        val prefs = context.getSharedPreferences("glance", Context.MODE_PRIVATE)
        val text = list.toString()
        if (prefs.getString("reading", null) == text) return
        prefs.edit().putString("reading", text).putLong("updated", System.currentTimeMillis()).apply()
        context.contentResolver.notifyChange(Uri.parse("content://com.biblioteka.app.glance/reading"), null)
        context.contentResolver.notifyChange(Uri.parse("content://${context.packageName}.dayfeed/cards"), null)
    }

    private companion object {
        const val TAG = "Biblioteka"
    }
}
