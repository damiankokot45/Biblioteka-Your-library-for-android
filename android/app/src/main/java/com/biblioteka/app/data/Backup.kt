package com.biblioteka.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Lista książek w JSON: ten sam format mają zapis wersji 1.x (localStorage), jej kopie zapasowe i nowe kopie.
 * Nowa kopia dokłada `pages` i `sessions`, których wersja 1.x nie zna i po prostu pomija.
 */
object Backup {
    /** Książka z pliku; [image] to treść okładki (`data:image/jpeg;base64,…` bez nagłówka). */
    data class Incoming(val book: Book, val image: String?)

    /** [skipped] = pozycje, z których nie da się zrobić książki (np. bez tytułu). */
    data class Parsed(val books: List<Incoming>, val skipped: Int)

    /** null = to nie jest lista książek. */
    fun parse(text: String, now: Long = System.currentTimeMillis()): Parsed? {
        val list = runCatching { Json.parseToJsonElement(text.removePrefix("\uFEFF")) }.getOrNull() as? JsonArray ?: return null
        val ids = HashSet<String>()
        var skipped = 0
        val books = list.mapNotNull { element ->
            val one = (element as? JsonObject)?.let { read(it, now) }
            if (one == null) {
                skipped++
                null
            } else if (ids.add(one.book.id)) {
                one
            } else {
                one.copy(book = one.book.copy(id = UUID.randomUUID().toString().also(ids::add)))
            }
        }
        return Parsed(books, skipped)
    }

    private fun read(o: JsonObject, now: Long): Incoming? {
        val title = o.text("title")?.trim().orEmpty()
        if (title.isEmpty()) return null
        val shelf = Shelf.entries.firstOrNull { it.name == o.text("status") } ?: Shelf.TO_READ
        val pages = o.number("pages")?.roundToInt()?.coerceIn(0, MAX_PAGES) ?: 0
        val page = o.number("currentPage")?.roundToInt()?.coerceIn(0, MAX_PAGES) ?: 0
        val sessions = (o["sessions"] as? JsonArray)?.mapNotNull { s ->
            val x = s as? JsonObject ?: return@mapNotNull null
            val at = x.number("at")?.toLong() ?: return@mapNotNull null
            Session(at, x.number("minutes")?.roundToInt()?.coerceAtLeast(0) ?: 0, x.number("pages")?.roundToInt()?.coerceAtLeast(0) ?: 0)
        }.orEmpty()
        return Incoming(
            Book(
                id = o.text("id")?.trim().takeUnless { it.isNullOrEmpty() } ?: UUID.randomUUID().toString(),
                title = title,
                author = o.text("author")?.trim().orEmpty(),
                shelf = shelf,
                pages = pages,
                page = if (pages > 0) page.coerceAtMost(pages) else page,
                rating = o.number("rating")?.roundToInt()?.coerceIn(0, 5) ?: 0,
                notes = o.text("notes").orEmpty(),
                isbn = o.text("isbn")?.trim().orEmpty(),
                addedAt = o.number("addedAt")?.toLong() ?: now,
                finishedAt = if (shelf == Shelf.READ) o.number("finishedAt")?.toLong()?.takeIf { it > 0 } else null,
                lastReadAt = o.number("lastReadAt")?.toLong() ?: 0,
                sessions = sessions,
            ),
            // Adres w internecie (http…) nic tu nie da: aplikacja działa bez sieci.
            o.text("coverImage")?.takeIf { it.startsWith("data:image/") && ";base64," in it }?.substringAfter(";base64,"),
        )
    }

    /** [image] zwraca okładkę książki w base64 albo null. */
    fun write(books: List<Book>, image: (Book) -> String?): String = buildJsonArray {
        books.forEach { b ->
            addJsonObject {
                put("id", b.id)
                put("title", b.title)
                put("author", b.author)
                put("status", b.shelf.name)
                put("addedAt", b.addedAt)
                if (b.rating > 0) put("rating", b.rating)
                if (b.notes.isNotEmpty()) put("notes", b.notes)
                if (b.isbn.isNotEmpty()) put("isbn", b.isbn)
                b.finishedAt?.let { put("finishedAt", it) }
                if (b.page > 0) put("currentPage", b.page)
                if (b.lastReadAt > 0) put("lastReadAt", b.lastReadAt)
                if (b.pages > 0) put("pages", b.pages)
                if (b.sessions.isNotEmpty()) putJsonArray("sessions") {
                    b.sessions.forEach { s ->
                        addJsonObject {
                            put("at", s.at)
                            put("minutes", s.minutes)
                            put("pages", s.pages)
                        }
                    }
                }
                image(b)?.let { put("coverImage", "data:image/jpeg;base64,$it") }
            }
        }
    }.toString()

    const val MAX_PAGES = 20_000

    private fun JsonObject.primitive(key: String): JsonPrimitive? = (this[key] as JsonElement?)?.takeUnless { it is JsonNull } as? JsonPrimitive
    private fun JsonObject.text(key: String): String? = primitive(key)?.contentOrNull
    private fun JsonObject.number(key: String): Double? = primitive(key)?.contentOrNull?.toDoubleOrNull()?.takeIf { it.isFinite() }
}
