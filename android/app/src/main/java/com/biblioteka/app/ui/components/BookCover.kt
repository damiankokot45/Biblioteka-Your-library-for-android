package com.biblioteka.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Covers
import com.biblioteka.app.ui.theme.AppFamily
import com.biblioteka.app.ui.theme.Blob
import com.biblioteka.app.ui.theme.BookColors
import com.biblioteka.app.ui.theme.LocalLook
import com.biblioteka.app.ui.theme.addPolar
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Skąd brać zdjęcia okładek (null w podglądach). */
val LocalCovers = staticCompositionLocalOf<Covers?> { null }

/** Stały „los” książki: ta sama okładka na każdym ekranie, w widżecie i po ponownej instalacji. Te same wzory co w demie. */
private fun seed(text: String): Long = text.fold(7L) { a, c -> (a * 31 + c.code) and 0xFFFFFFFFL }

class CoverColors(val paper: Color, val ink: Color, val shape: Color)

fun coverColors(title: String, author: String, look: BookColors): CoverColors {
    val c = look.scheme
    val n = (seed("d445x$title$author") % 5).toInt()
    val (paper, ink, shape) = when (n) {
        0 -> Triple(c.primary, c.onPrimary, c.primaryContainer)
        1 -> Triple(c.tertiaryContainer, c.onTertiaryContainer, c.tertiary)
        2 -> Triple(c.secondaryContainer, c.onSecondaryContainer, c.primary)
        3 -> Triple(c.tertiary, c.onTertiary, c.tertiaryContainer)
        else -> Triple(look.night, look.onNight, c.tertiaryContainer)
    }
    return CoverColors(paper, ink, if (look.mono || (look.dark && n % 2 == 1)) ink.copy(alpha = 0.42f).compositeOver(paper) else shape)
}

/** Narysowana okładka, gotowa do malowania na ekranie i na bitmapie widżetu. */
class CoverArt(private val size: Size, private val colors: CoverColors, private val big: Path, private val small: Path, private val title: TextLayoutResult, private val author: TextLayoutResult) {
    fun DrawScope.paint() {
        val w = size.width
        drawRect(colors.paper, size = size)
        clipRect(0f, 0f, size.width, size.height) {
            drawPath(big, colors.shape)
            drawPath(small, colors.ink.copy(alpha = 0.9f))
        }
        drawText(title, colors.ink, Offset(w * 0.12f, w * 0.09f))
        drawText(author, colors.ink, Offset(w * 0.12f, size.height - w * 0.08f - author.size.height))
        paintSpine(size)
    }
}

/** Załamanie światła przy grzbiecie. */
fun DrawScope.paintSpine(size: Size) = drawRect(
    Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.16f), 0.7f to Color.Black.copy(alpha = 0.02f), 1f to Color.White.copy(alpha = 0.18f), endX = size.width * 0.07f),
    size = Size(size.width * 0.07f, size.height),
)

fun coverArt(title: String, author: String, size: Size, colors: CoverColors, density: Density, measurer: TextMeasurer): CoverArt {
    val w = size.width
    val h = seed(title + author)
    fun pick(n: Int) = (h % n).toInt()
    val room = Constraints(maxWidth = (w * 0.81f).toInt().coerceAtLeast(1))
    fun style(px: Float, weight: FontWeight, line: Float) = with(density) { TextStyle(fontFamily = AppFamily, fontWeight = weight, fontSize = px.toSp(), lineHeight = (px * line).toSp(), letterSpacing = (px * -0.02f).toSp()) }
    // Najdłuższe słowo mieści się w wierszu, a długi tytuł maleje, zamiast wejść na autora.
    val longest = title.split(' ', '-').maxOf { it.length }.coerceAtLeast(1)
    var px = w * min(if (title.length > 16) 14f else 19f, 140f / longest) / 100
    var measured = measurer.measure(title, style(px, FontWeight.Bold, 1.08f), constraints = room)
    while (measured.size.height > w * 0.95f && px > w * 0.06f) {
        px *= 0.9f
        measured = measurer.measure(title, style(px, FontWeight.Bold, 1.08f), constraints = room)
    }
    val by = measurer.measure(author, style(w * 0.076f, FontWeight.SemiBold, 1.15f), overflow = TextOverflow.Ellipsis, maxLines = 2, constraints = room)
    // Rysunek mieści się między tytułem a autorem, więc nigdy nie zasłania liter.
    val top = w * 0.12f + measured.size.height
    val bottom = size.height - w * 0.11f - by.size.height
    fun blob(shape: Blob, x: Float, y: Float, d: Float): Path {
        val fit = min(d, (bottom - top).coerceAtLeast(w * 0.1f))
        val at = y.coerceIn(top, max(top, bottom - fit))
        return Path().apply { addPolar(Offset(x + d - fit / 2, at + fit / 2), fit / 2, radius = shape::radius) }
    }
    val z = w * (62 + pick(4) * 9) / 100
    val big = blob(
        listOf(Blob.COOKIE, Blob.CLOVER, Blob.SUN, Blob.FLOWER, Blob.SQUARE, Blob.CIRCLE)[pick(7) % 6],
        w - z - w * (-14 + pick(3) * 7) / 100, size.height - z - w * (14 + pick(5) * 3) / 100, z,
    )
    val s = w * (17 + pick(5) * 3) / 100
    val small = blob(if (h % 2 == 1L) Blob.CIRCLE else Blob.CLOVER, w * (12 + pick(4) * 5) / 100, size.height - s - w * (24 + pick(3) * 7) / 100, s)
    return CoverArt(size, colors, big, small, measured, by)
}

/** Okładka: zdjęcie albo rysunek z tytułem w kolorach tapety. Szerokość nadaje [modifier], proporcje są stałe 2:3. */
@Composable
fun BookCover(book: Book, modifier: Modifier = Modifier, elevation: Dp = 0.dp) {
    BoxWithConstraints(modifier.aspectRatio(2f / 3f)) {
        val right = (maxWidth * 0.09f).coerceIn(5.dp, 14.dp)
        val left = right * 0.45f
        val shape = RoundedCornerShape(left, right, right, left)
        val covers = LocalCovers.current
        val photo by produceState(book.cover?.let { covers?.cached(it) }, book.cover) {
            value = book.cover?.let { name -> covers?.cached(name) ?: withContext(Dispatchers.IO) { covers?.load(name) } }
        }
        val frame = Modifier.fillMaxSize().then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier).clip(shape)
        val image = photo
        if (image != null) {
            Image(image.asImageBitmap(), null, frame.drawWithCache { onDrawWithContent { drawContent(); paintSpine(size) } }, contentScale = ContentScale.Crop)
        } else {
            val look = LocalLook.current.books
            val measurer = rememberTextMeasurer()
            val title = book.title.ifBlank { stringResource(R.string.title) }
            Box(
                frame.drawWithCache {
                    val art = coverArt(title, book.author, size, coverColors(title, book.author, look), this, measurer)
                    onDrawBehind { with(art) { paint() } }
                },
            )
        }
    }
}

/** Szerokość grzbietu rośnie z liczbą stron. */
fun spineWidth(book: Book): Dp = (17 + (if (book.pages > 0) book.pages else 300) / 30f).coerceIn(26f, 38f).dp

/** Przeczytana książka na półce: sam grzbiet z tytułem z dołu do góry. */
@Composable
fun BookSpine(book: Book, modifier: Modifier = Modifier) {
    val look = LocalLook.current.books
    val measurer = rememberTextMeasurer()
    val pages = if (book.pages > 0) book.pages else 300
    val tall = max(146 + min(36f, pages / 16f), book.title.length * 7.4f + 34).coerceAtMost(204f)
    Box(
        modifier.width(spineWidth(book)).height(tall.dp).clip(RoundedCornerShape(6.dp, 6.dp, 2.dp, 2.dp)).drawWithCache {
            val colors = coverColors(book.title, book.author, look)
            val fit = min(15f, min((tall - 34) / (book.title.length * 0.54f), spineWidth(book).value * 0.6f)).coerceAtLeast(11.5f)
            val text = measurer.measure(
                book.title,
                TextStyle(fontFamily = AppFamily, fontWeight = FontWeight.SemiBold, fontSize = fit.dp.toPx().toSp(), lineHeight = fit.dp.toPx().toSp()),
                overflow = TextOverflow.Ellipsis, maxLines = 1, softWrap = false,
                constraints = Constraints(maxWidth = (size.height - 34.dp.toPx()).toInt().coerceAtLeast(1)),
            )
            onDrawBehind {
                drawRect(colors.paper)
                val bottom = 10.dp.toPx() + text.size.width
                rotate(-90f, Offset(0f, bottom)) { drawText(text, colors.ink, Offset(0f, bottom + (size.width - text.size.height) / 2)) }
                drawRoundRect(colors.shape, Offset(size.width * 0.2f, size.height - 12.dp.toPx()), Size(size.width * 0.6f, 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        },
    )
}
