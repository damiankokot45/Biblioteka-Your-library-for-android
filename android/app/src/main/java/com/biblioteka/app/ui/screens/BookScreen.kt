package com.biblioteka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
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
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.finishDate
import com.biblioteka.app.domain.pagesPerHour
import com.biblioteka.app.domain.toDate
import com.biblioteka.app.domain.toMillis
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Kind
import com.biblioteka.app.ui.Sheet
import com.biblioteka.app.ui.Spot
import com.biblioteka.app.ui.Spots
import com.biblioteka.app.ui.components.BookCover
import com.biblioteka.app.ui.components.ChoiceRow
import com.biblioteka.app.ui.components.GroupRow
import com.biblioteka.app.ui.components.GrowButton
import com.biblioteka.app.ui.components.OneLineText
import com.biblioteka.app.ui.components.PillField
import com.biblioteka.app.ui.components.ScreenFrame
import com.biblioteka.app.ui.components.SectionTitle
import com.biblioteka.app.ui.components.SoftCard
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.components.Stars
import com.biblioteka.app.ui.components.Tone
import com.biblioteka.app.ui.components.WholeWords
import com.biblioteka.app.ui.components.colors
import com.biblioteka.app.ui.components.morphsWith
import com.biblioteka.app.ui.texts
import com.biblioteka.app.ui.theme.OnCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun BookScreen(book: Book, spot: Spot, vm: AppViewModel, spots: Spots) {
    val t = texts()
    val today by vm.today.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ScreenFrame(
        "", { spots.close(spot) },
        actions = {
            SoftIconButton(R.drawable.ms_edit, stringResource(R.string.edit_book), { spots.open(Kind.FORM, book.id, "edit:${book.id}") }, Modifier.morphsWith("edit:${book.id}", 24.dp))
            SoftIconButton(R.drawable.ms_delete, stringResource(R.string.delete_book), { spots.close(spot); vm.delete(book.id) })
        },
    ) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
            BookCover(book, Modifier.width(128.dp), elevation = 8.dp)
            Column(Modifier.weight(1f)) {
                WholeWords(book.title, MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 30.sp), Modifier.semantics { heading() })
                val muted = Modifier.padding(top = 6.dp)
                if (book.author.isNotBlank()) WholeWords(book.author, MaterialTheme.typography.bodyLarge, muted, scheme.onSurfaceVariant)
                if (book.pages > 0) Text(t.pages(book.pages), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = muted)
            }
        }
        ChoiceRow(listOf(Shelf.TO_READ to stringResource(R.string.shelf_to_read), Shelf.READING to stringResource(R.string.shelf_reading), Shelf.READ to stringResource(R.string.status_read)), book.shelf, { vm.move(book.id, it) }, Modifier.padding(bottom = 12.dp), onPage = true)
        when (book.shelf) {
            Shelf.READING -> SoftCard(padding = PaddingValues(18.dp)) {
                PageLine(book) { vm.sheet.value = Sheet.Pages(book.id) }
                if (book.pages > 0) {
                    val finish = book.finishDate(today)
                    val left = book.pages - book.page
                    Text(if (finish != null) stringResource(R.string.finish_about, t.day(finish)) else pluralStringResource(R.plurals.pages_left, left, left), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp))
                }
                Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadButton(book, vm, spots, "read:book")
                    GrowButton(stringResource(R.string.change_page), { vm.sheet.value = Sheet.Page(book.id) }, colors = Tone.TONAL.colors())
                }
            }
            Shelf.READ -> SoftCard(padding = PaddingValues(horizontal = 12.dp, vertical = 16.dp)) {
                Text(stringResource(if (book.rating > 0) R.string.your_rating else R.string.rate_book), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Stars(book.rating, { vm.rate(book.id, it) })
                FinishedOn(book.finishedAt?.toDate(), today, Modifier.align(Alignment.CenterHorizontally)) { vm.finishedOn(book.id, it.toMillis()) }
            }
            Shelf.TO_READ -> Row { ReadButton(book, vm, spots, "read:book") }
        }
        SectionTitle(stringResource(R.string.notes), Modifier.padding(top = 28.dp, bottom = 12.dp))
        var notes by rememberSaveable(book.id) { mutableStateOf(book.notes) }
        PillField(notes, { notes = it; vm.note(book.id, it) }, stringResource(R.string.notes_hint), R.drawable.ms_edit_note, Modifier.testTag("notes"), lines = if (notes.isEmpty()) 2 else 3)
        val sessions = book.sessions.sortedByDescending { it.at }
        if (sessions.isNotEmpty()) {
            SectionTitle(stringResource(R.string.reading_title), Modifier.padding(top = 28.dp, bottom = 12.dp))
            val pace = book.pagesPerHour()
            if (book.minutes > 0) Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Fact(t.time(book.minutes), stringResource(R.string.together_word), RoundedCornerShape(24.dp, if (pace == null) 24.dp else 6.dp, if (pace == null) 24.dp else 6.dp, 24.dp), Modifier.weight(1f))
                if (pace != null) Fact(pace.toString(), stringResource(R.string.pages_an_hour), RoundedCornerShape(6.dp, 24.dp, 24.dp, 6.dp), Modifier.weight(1f))
            }
            val shown = sessions.take(5)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shown.forEachIndexed { i, s ->
                    GroupRow(i == 0, i == shown.lastIndex) {
                        Text(t.near(s.at.toDate(), today), style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(t.time(s.minutes).takeIf { s.minutes > 0 }, t.pages(s.pages).takeIf { s.pages > 0 || s.minutes == 0 }).joinToString(", "), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (book.isbn.isNotBlank()) Text("ISBN ${book.isbn}", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 20.dp))
    }
}

@Composable
private fun Fact(value: String, label: String, shape: RoundedCornerShape, modifier: Modifier) = OnCard {
    Column(modifier.clip(shape).background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        OneLineText(value, MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), align = TextAlign.Center)
        OneLineText(label, MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, align = TextAlign.Center)
    }
}

/** „Skończona 14 grudnia 2026”; dotknięcie otwiera kalendarz. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinishedOn(date: LocalDate?, today: LocalDate, modifier: Modifier = Modifier, onDate: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Row(modifier.clip(RoundedCornerShape(24.dp)).clickable { open = true }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ms_event), null, tint = scheme.primary)
        Text(if (date != null) stringResource(R.string.finished_on, texts().fullDay(date)) else stringResource(R.string.give_date), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
    }
    if (open) {
        val max = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState((date ?: today).coerceIn(LocalDate.of(1950, 1, 1), today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 1950..today.year, selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= max
        })
        OnCard { DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { TextButton({ open = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state, showModeToggle = false) } }
    }
}
