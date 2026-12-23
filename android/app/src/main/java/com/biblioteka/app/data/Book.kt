package com.biblioteka.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Trzy półki. Nazwy takie jak w wersji 1.x, bo trafiają do kopii zapasowych. */
@Serializable
enum class Shelf { TO_READ, READING, READ }

/** Jedno czytanie: kiedy się skończyło, ile trwało (0 = zmieniono tylko stronę) i ile przybyło stron. */
@Serializable
data class Session(val at: Long, val minutes: Int, val pages: Int)

/**
 * Książka. [pages] = 0 znaczy „nie wiadomo” (wersja 1.x nie pytała o liczbę stron), [rating] = 0 „bez oceny”.
 * [cover] to nazwa pliku w katalogu okładek ([Covers]); bez niego okładka rysuje się sama.
 */
@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String,
    @SerialName("status") val shelf: Shelf,
    val pages: Int = 0,
    @SerialName("currentPage") val page: Int = 0,
    val rating: Int = 0,
    val notes: String = "",
    val isbn: String = "",
    val addedAt: Long = 0,
    val finishedAt: Long? = null,
    val lastReadAt: Long = 0,
    val cover: String? = null,
    val sessions: List<Session> = emptyList(),
) {
    val minutes: Int get() = sessions.sumOf { it.minutes }

    /** 0..1 albo null, gdy nie wiadomo, ile książka ma stron. */
    val progress: Float? get() = if (pages > 0) (page.toFloat() / pages).coerceIn(0f, 1f) else null
}
