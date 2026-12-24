package com.biblioteka.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** Zdjęcia okładek: pliki JPEG w prywatnym katalogu aplikacji (najdłuższy bok 800 px, jak w wersji 1.x). */
class Covers(private val context: Context) {
    private val dir = File(context.filesDir, "covers")
    private val cache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    fun file(name: String) = File(dir, name)

    /** Zdjęcie z pamięci, jeśli już wczytane. */
    fun cached(name: String): Bitmap? = cache.get(name)

    fun load(name: String): Bitmap? = cache.get(name)
        ?: runCatching { BitmapFactory.decodeFile(file(name).path) }.getOrNull()?.also { cache.put(name, it) }

    /** Okładka z kopii albo z wersji 1.x: bajty zapisujemy bez zmian, jeśli to naprawdę obraz. */
    fun saveBase64(text: String): String? = runCatching {
        val bytes = Base64.decode(text, Base64.DEFAULT)
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
        if (size.outWidth <= 0) return null
        if (max(size.outWidth, size.outHeight) > MAX_SIDE * 2) save(shrink(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))) else write(bytes)
    }.getOrNull()

    /** Zdjęcie z aparatu albo z galerii: obrócone jak trzeba i zmniejszone. */
    fun saveFrom(uri: Uri): String? = runCatching {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val k = MAX_SIDE.toFloat() / max(info.size.width, info.size.height)
                if (k < 1f) decoder.setTargetSize((info.size.width * k).roundToInt().coerceAtLeast(1), (info.size.height * k).roundToInt().coerceAtLeast(1))
            }
        } else {
            shrink(context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }!!)
        }
        save(bitmap)
    }.getOrNull()

    fun base64(name: String): String? = runCatching { Base64.encodeToString(file(name).readBytes(), Base64.NO_WRAP) }.getOrNull()

    /**
     * Zdjęcia, do których nie prowadzi żadna z tych książek. Dzisiejsze zostają: formularz mógł je zapisać, zanim system
     * zamknął aplikację w tle, i po powrocie wciąż ma je na ekranie.
     */
    fun orphans(books: List<Book>, now: Long = System.currentTimeMillis()): List<File> {
        val used = books.mapNotNull { it.cover }.toSet()
        return dir.listFiles()?.filterNot { it.name in used || now - it.lastModified() < DAY }.orEmpty()
    }

    fun clear() {
        cache.evictAll()
        dir.deleteRecursively()
    }

    private fun save(bitmap: Bitmap) = write(ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray())

    private fun write(bytes: ByteArray): String {
        dir.mkdirs()
        val name = "${UUID.randomUUID()}.jpg"
        file(name).writeBytes(bytes)
        return name
    }

    private fun shrink(b: Bitmap): Bitmap {
        val k = MAX_SIDE.toFloat() / max(b.width, b.height)
        return if (k >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * k).roundToInt().coerceAtLeast(1), (b.height * k).roundToInt().coerceAtLeast(1), true)
    }

    private companion object {
        const val MAX_SIDE = 800
        const val DAY = 86_400_000L
    }
}
