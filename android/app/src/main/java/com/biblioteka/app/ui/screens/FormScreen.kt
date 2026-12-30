package com.biblioteka.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.onShelf
import com.biblioteka.app.domain.plain
import com.biblioteka.app.domain.toDate
import com.biblioteka.app.domain.toMillis
import com.biblioteka.app.domain.withPages
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.components.BookCover
import com.biblioteka.app.ui.components.ChoiceRow
import com.biblioteka.app.ui.components.PageRuler
import com.biblioteka.app.ui.components.Pick
import com.biblioteka.app.ui.components.PillField
import com.biblioteka.app.ui.components.ScreenFrame
import com.biblioteka.app.ui.components.SectionTitle
import com.biblioteka.app.ui.components.SoftButton
import com.biblioteka.app.ui.components.SoftCard
import com.biblioteka.app.ui.components.Tone
import com.biblioteka.app.ui.components.colors
import com.biblioteka.app.ui.components.rememberRuler
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Najwięcej stron na linijce (dłuższa książka z kopii poszerza zakres). */
const val RULER_PAGES = 3000

/** Nowa książka albo poprawki. [old] = null to nowa, od razu na półce [shelf]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormScreen(old: Book?, shelf: Shelf, vm: AppViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val books by vm.books.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var author by rememberSaveable { mutableStateOf(old?.author.orEmpty()) }
    var on by rememberSaveable { mutableStateOf(old?.shelf ?: shelf) }
    var cover by rememberSaveable { mutableStateOf(old?.cover) }
    var finished by rememberSaveable { mutableStateOf(old?.finishedAt) }
    // Książka z wersji 1.x nie ma liczby stron: nie zapisujemy domysłu, dopóki ktoś jej nie poda.
    var pagesKnown by rememberSaveable { mutableStateOf(old == null || old.pages > 0) }
    val ruler = rememberRuler(old?.pages?.takeIf { it > 0 } ?: 300, 10, maxOf(RULER_PAGES, old?.pages ?: 0))
    var camera by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun take(uri: Uri) = scope.launch { withContext(Dispatchers.IO) { vm.covers.saveFrom(uri) }?.let { cover = it } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::take) }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) camera?.let(::take) }

    val preview = Book("preview", title.trim(), author.trim(), on, cover = cover)
    fun save() {
        val now = vm.now()
        val base = old ?: Book(UUID.randomUUID().toString(), "", "", on, addedAt = now)
        var book = base.copy(title = title.trim(), author = author.trim(), cover = cover).onShelf(on, now)
        if (pagesKnown) book = book.withPages(ruler.value)
        if (on == Shelf.READ) book = book.copy(finishedAt = finished ?: if (old?.shelf == Shelf.READ) null else now)
        vm.save(book, old == null)
        onClose()
    }

    ScreenFrame(
        stringResource(if (old == null) R.string.new_book else R.string.edit_book), onClose, close = true,
        bottom = { SoftButton(stringResource(if (old == null) R.string.add_to_shelf else R.string.save_changes), ::save, Modifier.fillMaxWidth().testTag("save"), enabled = title.isNotBlank()) },
    ) {
        Row(Modifier.padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(preview, Modifier.width(112.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val canShoot = remember { android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(context.packageManager) != null }
                if (canShoot) {
                    SoftButton(stringResource(R.string.take_photo), {
                        val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("okladka.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        camera = uri
                        runCatching { photo.launch(uri) }
                    }, Modifier.fillMaxWidth(), icon = R.drawable.ms_photo_camera, colors = Tone.CARD.colors(), height = 48.dp)
                }
                SoftButton(stringResource(R.string.from_gallery), { runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }, Modifier.fillMaxWidth(), icon = R.drawable.ms_image, colors = Tone.CARD.colors(), height = 48.dp)
                if (cover != null) {
                    SoftButton(stringResource(R.string.remove_photo), { cover = null }, Modifier.fillMaxWidth(), colors = Tone.CARD.colors(), height = 48.dp)
                } else {
                    Text(stringResource(R.string.cover_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        PillField(title, { title = it }, stringResource(R.string.title), R.drawable.ms_book_2, Modifier.testTag("title"), action = ImeAction.Next, onAction = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next) })
        PillField(author, { author = it }, stringResource(R.string.author), R.drawable.ms_person, Modifier.padding(top = 10.dp).testTag("author"), capital = KeyboardCapitalization.Words, onAction = { focus.clearFocus() })
        val typed = plain(author.trim())
        val known = remember(books) { books.map { it.author }.filter { it.isNotBlank() }.distinct() }
        val hints = if (typed.isEmpty()) emptyList() else known.filter { plain(it) != typed && typed in plain(it) }.take(3)
        if (hints.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            hints.forEach { Pick(it, false, { author = it; focus.clearFocus() }) }
        }
        SectionTitle(stringResource(R.string.shelf), Modifier.padding(top = 26.dp, bottom = 12.dp))
        ChoiceRow(listOf(Shelf.TO_READ to stringResource(R.string.shelf_to_read), Shelf.READING to stringResource(R.string.shelf_reading), Shelf.READ to stringResource(R.string.status_read)), on, { on = it }, onPage = true)
        if (on == Shelf.READ) {
            val shown = finished?.toDate() ?: if (old?.shelf == Shelf.READ) null else today
            FinishedOn(shown, today, Modifier.padding(top = 6.dp)) { finished = it.toMillis() }
        }
        SectionTitle(stringResource(R.string.page_count), Modifier.padding(top = 26.dp, bottom = 12.dp))
        if (pagesKnown) {
            SoftCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) { PageRuler(ruler, stringResource(R.string.page_count)) }
        } else {
            SoftButton(stringResource(R.string.give_pages), { pagesKnown = true }, Modifier.fillMaxWidth(), colors = Tone.CARD.colors(), height = 48.dp)
        }
    }
}
