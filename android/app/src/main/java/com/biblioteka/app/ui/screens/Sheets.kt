package com.biblioteka.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.domain.toDate
import com.biblioteka.app.domain.year
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Sheet
import com.biblioteka.app.ui.components.BookCover
import com.biblioteka.app.ui.components.BottomSheet
import com.biblioteka.app.ui.components.ChoiceRow
import com.biblioteka.app.ui.components.GrowButton
import com.biblioteka.app.ui.components.PageRuler
import com.biblioteka.app.ui.components.Springs
import com.biblioteka.app.ui.components.SoftButton
import com.biblioteka.app.ui.components.Stars
import com.biblioteka.app.ui.components.Tone
import com.biblioteka.app.ui.components.WholeWords
import com.biblioteka.app.ui.components.colors
import com.biblioteka.app.ui.components.rememberHaptics
import com.biblioteka.app.ui.components.rememberRuler
import com.biblioteka.app.ui.texts
import com.biblioteka.app.ui.theme.Blob
import com.biblioteka.app.ui.theme.addPolar
import kotlin.math.PI

@Composable
fun Sheets(vm: AppViewModel) {
    val sheet by vm.sheet.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    when (val s = sheet) {
        is Sheet.Page -> books.find { it.id == s.bookId }?.let { PageSheet(it, s.minutes, vm) }
        is Sheet.Pages -> books.find { it.id == s.bookId }?.let { PagesSheet(it, vm) }
        is Sheet.Finished -> books.find { it.id == s.bookId }?.let { FinishedSheet(it, s, vm) }
        null -> Unit
    }
}

@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier, center: Boolean = false) =
    WholeWords(text, MaterialTheme.typography.headlineSmall.copy(lineHeight = 29.sp, textAlign = if (center) TextAlign.Center else TextAlign.Start), modifier.semantics { heading() })

@Composable
private fun PageSheet(book: Book, minutes: Int, vm: AppViewModel) = BottomSheet(vm::dismissSheet) {
    val t = texts()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var time by rememberSaveable { mutableIntStateOf(minutes) }
    val from = remember { book.page }
    val ruler = rememberRuler(from, 0, if (book.pages > 0) book.pages else maxOf(RULER_PAGES, from))
    SheetTitle(stringResource(if (minutes > 0) R.string.which_page_end else R.string.which_page))
    WholeWords(if (minutes > 0) stringResource(R.string.title_and_time, book.title, t.time(time)) else book.title, MaterialTheme.typography.bodyLarge, Modifier.padding(top = 6.dp), muted)
    // Zegar zostawiony na noc: jednym dotknięciem poprawiamy czas.
    if (minutes > LONG_SESSION) {
        Text(stringResource(R.string.long_session), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
        ChoiceRow(listOf(30, 60, 120).map { it to t.time(it) } + (minutes to stringResource(R.string.long_all)), time, { time = it })
    }
    PageRuler(ruler, stringResource(R.string.page_title), Modifier.padding(top = 12.dp))
    val v = ruler.value
    val last = book.pages > 0 && v >= book.pages
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ms_trending_up), null, tint = MaterialTheme.colorScheme.primary)
        Text(
            when {
                last -> stringResource(R.string.last_page)
                v > from -> stringResource(R.string.pages_further, t.pages(v - from))
                v < from -> stringResource(R.string.pages_back, t.pages(from - v))
                else -> stringResource(R.string.was_page, from)
            },
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("delta"),
        )
    }
    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!last) SoftButton(stringResource(R.string.finished_it), { vm.setPage(book.id, v, time, last = true) }, Modifier.testTag("last"), colors = Tone.TONAL.colors())
        GrowButton(stringResource(if (last) R.string.finished_it_now else R.string.save), { vm.setPage(book.id, v, time, last) }, Modifier.testTag("save_page"))
    }
}

private const val LONG_SESSION = 180

@Composable
private fun PagesSheet(book: Book, vm: AppViewModel) = BottomSheet(vm::dismissSheet) {
    val ruler = rememberRuler(maxOf(300, book.page), maxOf(10, book.page), maxOf(RULER_PAGES, book.page))
    SheetTitle(stringResource(R.string.how_many_pages))
    WholeWords(book.title, MaterialTheme.typography.bodyLarge, Modifier.padding(top = 6.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    PageRuler(ruler, stringResource(R.string.page_count), Modifier.padding(top = 12.dp))
    SoftButton(stringResource(R.string.save), { vm.setPages(book.id, ruler.value); vm.dismissSheet() }, Modifier.fillMaxWidth().padding(top = 18.dp).testTag("save_pages"))
}

/** Skończona: kształt rozkwita za okładką, potem ocena. */
@Composable
private fun FinishedSheet(book: Book, sheet: Sheet.Finished, vm: AppViewModel) = BottomSheet(vm::dismissSheet) {
    val t = texts()
    val books by vm.books.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val color = MaterialTheme.colorScheme.tertiaryContainer
    val bloom = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { haptics.confirm(); bloom.animateTo(3f, androidx.compose.animation.core.tween(1500, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    LaunchedEffect(Unit) { rise.animateTo(1f, Springs.slow()) }
    Box(Modifier.fillMaxWidth().height(236.dp), contentAlignment = Alignment.Center) {
        val shapes = listOf(Blob.CIRCLE, Blob.SUN, Blob.COOKIE, Blob.SUN)
        Box(
            Modifier.size(236.dp).drawBehind {
                val at = bloom.value.toInt().coerceAtMost(2)
                val k = bloom.value - at
                val size = this.size.minDimension / 2 * (0.2f + 0.8f * bloom.value.coerceAtMost(1f))
                drawPath(Path().apply { addPolar(Offset(center.x, center.y), size, bloom.value * PI.toFloat() / 3) { shapes[at].radius(it) * (1 - k) + shapes[at + 1].radius(it) * k } }, color)
            },
        )
        BookCover(
            book,
            Modifier.width(112.dp).graphicsLayer {
                val k = rise.value
                scaleX = 0.5f + 0.5f * k
                scaleY = scaleX
                translationY = 60.dp.toPx() * (1 - k)
                rotationZ = -14f * (1 - k)
            },
            elevation = 6.dp,
        )
    }
    SheetTitle(stringResource(R.string.finished_title, book.title), Modifier.fillMaxWidth().padding(top = 8.dp), center = true)
    val year = vm.now().toDate().year
    val n = remember(books) { books.year(year).books.size }
    val facts = listOfNotNull(t.pages(book.pages).takeIf { book.pages > 0 }, stringResource(R.string.time_of_reading, t.time(book.minutes)).takeIf { book.minutes > 0 }).joinToString(", ")
    Text(
        listOf(facts.ifEmpty { null }, if (settings.goalOn && n == settings.goal) stringResource(R.string.goal_reached) else stringResource(R.string.nth_book, n)).filterNotNull().joinToString(".\n"),
        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
    Stars(book.rating, { vm.rate(book.id, it) }, Modifier.padding(top = 14.dp))
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SoftButton(stringResource(R.string.undo), { vm.sheet.value = null; sheet.undo() }, colors = Tone.TONAL.colors())
        GrowButton(stringResource(R.string.done), vm::dismissSheet, Modifier.testTag("done"))
    }
}
