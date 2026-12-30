package com.biblioteka.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.Order
import com.biblioteka.app.domain.finishedBooks
import com.biblioteka.app.domain.search
import com.biblioteka.app.domain.toDate
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Kind
import com.biblioteka.app.ui.Spots
import com.biblioteka.app.ui.components.BookCover
import com.biblioteka.app.ui.components.BookSpine
import com.biblioteka.app.ui.components.ChoiceRow
import com.biblioteka.app.ui.components.EmptyNote
import com.biblioteka.app.ui.components.Pick
import com.biblioteka.app.ui.components.PillField
import com.biblioteka.app.ui.components.SectionTitle
import com.biblioteka.app.ui.components.SoftCard
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.components.Springs
import com.biblioteka.app.ui.components.morphsWith
import com.biblioteka.app.ui.components.rememberHaptics
import com.biblioteka.app.ui.components.spineWidth
import com.biblioteka.app.ui.label
import com.biblioteka.app.ui.texts
import com.biblioteka.app.ui.theme.OnCard

/** Książka trzymana palcem i miejsca, nad którymi może się znaleźć (wszystko we współrzędnych ekranu). */
@Stable
class ShelfDrag {
    var book by mutableStateOf<Book?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var over by mutableStateOf<Shelf?>(null)
    var grab = Offset.Zero
    var size = Rect.Zero
    var root = Offset.Zero
    var endedAt = 0L

    val books = HashMap<String, Rect>()
    val rows = HashMap<String, Pair<Shelf, Rect>>()

    fun bookAt(p: Offset): String? = books.entries.firstOrNull { it.value.contains(p) }?.key
    fun shelfAt(p: Offset): Shelf? = rows.values.firstOrNull { p.y in it.second.top..it.second.bottom }?.first
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShelvesTab(vm: AppViewModel, spots: Spots, list: LazyListState) {
    val books by vm.books.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var asList by rememberSaveable { mutableStateOf(false) }
    var order by rememberSaveable { mutableStateOf(Order.RECENT) }
    val drag = remember { ShelfDrag() }
    val haptics = rememberHaptics()
    val latest by rememberUpdatedState(books)
    val plain = asList || query.isNotBlank()
    val found = remember(books, query, order, plain) { if (plain) books.search(query, order) else emptyList() }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    fun follow(p: Offset) {
        drag.finger = p
        val shelf = drag.shelfAt(p)
        if (shelf != drag.over) {
            drag.over = shelf
            if (shelf != null && shelf != drag.book?.shelf) haptics.tick()
        }
    }

    fun drop() {
        val book = drag.book ?: return
        val shelf = drag.over
        drag.book = null
        drag.over = null
        drag.endedAt = System.currentTimeMillis()
        if (shelf == null) return
        // Miejsce w kolejce wyznacza książka, przed którą jest palec. „Przeczytane” układa się według dat.
        val before = if (shelf == Shelf.READ) null else latest.filter { it.shelf == shelf }.firstOrNull { b ->
            val r = drag.books[b.id] ?: return@firstOrNull false
            drag.finger.y < r.top || (drag.finger.y <= r.bottom && drag.finger.x < r.center.x)
        }?.id
        if (shelf == book.shelf && (shelf == Shelf.READ || before == null && latest.last { it.shelf == shelf }.id == book.id)) return
        haptics.confirm()
        vm.move(book.id, shelf, before)
    }

    // Przy górnej i dolnej krawędzi strona przewija się sama.
    if (drag.book != null) {
        val edge = with(LocalDensity.current) { 130.dp.toPx() }
        LaunchedEffect(Unit) {
            while (true) {
                withInfiniteAnimationFrameMillis { }
                val y = drag.finger.y - drag.root.y
                val by = if (y < edge) -14f else if (y > list.layoutInfo.viewportSize.height - edge) 14f else 0f
                if (by != 0f) {
                    list.scrollBy(by)
                    follow(drag.finger)
                }
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { drag.root = it.positionInRoot() }.pointerInput(plain) {
            if (plain) return@pointerInput
            detectDragGesturesAfterLongPress(
                onDragStart = { at ->
                    val p = at + drag.root
                    val id = drag.bookAt(p)
                    val book = latest.find { it.id == id }
                    if (book != null) {
                        val r = drag.books.getValue(book.id)
                        drag.grab = p - r.topLeft
                        drag.size = r
                        drag.finger = p
                        drag.over = book.shelf
                        drag.book = book
                        haptics.confirm()
                    }
                },
                onDragEnd = { drop() },
                onDragCancel = { drag.book = null; drag.over = null },
                onDrag = { change, by ->
                    if (drag.book != null) {
                        change.consume()
                        follow(drag.finger + by)
                    }
                },
            )
        },
    ) {
        // Strona 2 × 16, karta półki 2 × 12, deska 2 × 8.
        val room = maxWidth - 32.dp - 24.dp - 16.dp
        LazyColumn(state = list, modifier = Modifier.fillMaxSize().testTag("shelves"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 62.dp, bottom = dockSpace())) {
            item(key = "search") {
                Column {
                    PillField(
                        query, { query = it }, stringResource(R.string.search_hint), R.drawable.ms_search, Modifier.testTag("search"),
                        action = androidx.compose.ui.text.input.ImeAction.Search,
                        trailing = if (query.isEmpty()) null else ({ SoftIconButton(R.drawable.ms_close, stringResource(R.string.clear), { query = "" }) }),
                    )
                    ChoiceRow(listOf(false to stringResource(R.string.view_shelves), true to stringResource(R.string.view_list)), asList, { asList = it }, Modifier.padding(top = 10.dp), onPage = true)
                }
            }
            if (plain) {
                item(key = "order") {
                    FlowRow(Modifier.padding(top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(Order.RECENT to R.string.order_recent, Order.TITLE to R.string.title, Order.AUTHOR to R.string.author, Order.RATING to R.string.order_rating).forEach { (o, label) ->
                            Pick(stringResource(label), o == order, { order = o })
                        }
                    }
                }
                if (found.isEmpty()) {
                    item(key = "none") { SoftCard(padding = PaddingValues(0.dp)) { EmptyNote(stringResource(if (books.isEmpty()) R.string.no_books else R.string.not_found)) } }
                } else {
                    itemsIndexed(found, key = { _, b -> "list:${b.id}" }) { i, b ->
                        BookRow(b, i == 0, i == found.lastIndex, "list", vm, spots, texts().line(b), Modifier.padding(top = if (i == 0) 0.dp else 2.dp).animateItem())
                    }
                }
            } else {
                val reading = books.filter { it.shelf == Shelf.READING }
                val queue = books.filter { it.shelf == Shelf.TO_READ }
                val read = books.finishedBooks()
                val per = maxOf(4, (room / 110.dp).toInt())
                shelf(Shelf.READING, reading.size, listOf(null to reading.chunked(per)), drag) { CoverBoard(it, per, room, drag, spots) }
                shelf(Shelf.TO_READ, queue.size, listOf(null to queue.chunked(per)), drag) { CoverBoard(it, per, room, drag, spots) }
                shelf(Shelf.READ, read.size, read.groupBy { it.finishedAt?.toDate()?.year }.map { (year, l) -> (year?.toString() ?: "") to spineRows(l, room) }, drag) { SpineBoard(it, drag, spots) }
            }
        }
        // Książka w powietrzu, pod palcem.
        drag.book?.let { b ->
            var up by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { up = true }
            val lift by animateFloatAsState(if (up) 1f else 0f, Springs.fast(), label = "lift")
            val density = LocalDensity.current
            Box(
                Modifier.zIndex(5f).graphicsLayer {
                    val at = drag.finger - drag.root - drag.grab
                    translationX = at.x
                    translationY = at.y - 18.dp.toPx() * lift
                    scaleX = 1f + 0.12f * lift
                    scaleY = scaleX
                    rotationZ = -4f * lift
                }.testTag("dragged"),
            ) {
                if (b.shelf == Shelf.READ) BookSpine(b) else BookCover(b, Modifier.width(with(density) { drag.size.width.toDp() }), elevation = 12.dp)
            }
        }
    }
}

/** Półka jako kilka wierszy listy; podświetla się cała, gdy można na niej postawić trzymaną książkę. */
private fun LazyListScope.shelf(shelf: Shelf, count: Int, groups: List<Pair<String?, List<List<Book>>>>, drag: ShelfDrag, board: @Composable (List<Book>) -> Unit) {
    val rows = if (count == 0) emptyList() else groups.flatMap { (title, rows) -> rows.mapIndexed { i, r -> title.takeIf { i == 0 } to r } }
    item(key = "head:$shelf") {
        ShelfPart(shelf, "head", drag, first = true, last = false, Modifier.padding(top = 12.dp)) {
            SectionTitle(stringResource(shelf.label), Modifier.padding(top = 16.dp, bottom = 12.dp), count)
        }
    }
    if (rows.isEmpty()) {
        item(key = "none:$shelf") { ShelfPart(shelf, "none", drag, first = false, last = true) { EmptyNote(stringResource(R.string.shelf_empty)) } }
    }
    itemsIndexed(rows, key = { i, _ -> "row:$shelf:$i" }) { i, (title, row) ->
        ShelfPart(shelf, "row$i", drag, first = false, last = i == rows.lastIndex) {
            if (title != null) {
                Text(title.ifEmpty { stringResource(R.string.no_date) }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            }
            board(row)
        }
    }
}

@Composable
private fun ShelfPart(shelf: Shelf, name: String, drag: ShelfDrag, first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) = OnCard {
    val scheme = MaterialTheme.colorScheme
    val target = drag.over == shelf && drag.book != null && drag.book?.shelf != shelf
    val fill by animateColorAsState(if (target) scheme.surfaceContainerHighest else scheme.surface, Springs.effects(), label = "over")
    val key = "$shelf:$name"
    DisposableEffect(key) { onDispose { drag.rows.remove(key) } }
    Column(
        modifier.fillMaxWidth().onGloballyPositioned { drag.rows[key] = shelf to it.boundsInRoot() }
            .background(fill, RoundedCornerShape(if (first) 28.dp else 0.dp, if (first) 28.dp else 0.dp, if (last) 28.dp else 0.dp, if (last) 28.dp else 0.dp))
            .padding(start = 12.dp, end = 12.dp, bottom = if (last) 8.dp else 0.dp)
            .testTag(if (first) "shelf:$shelf" else ""),
    ) { content() }
}

@Composable
private fun Board(modifier: Modifier = Modifier, space: Dp, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(space), verticalAlignment = androidx.compose.ui.Alignment.Bottom) { content() }
        Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(5.dp)))
    }
}

/** Dotknięcie otwiera książkę, przytrzymanie podnosi ją (gest obsługuje cała strona). */
@Composable
private fun OnShelf(book: Book, drag: ShelfDrag, spots: Spots, modifier: Modifier, corner: Dp, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val up by animateFloatAsState(if (pressed) 1f else 0f, Springs.fast(), label = "up")
    val label = if (book.author.isBlank()) book.title else "${book.title}, ${book.author}"
    val key = "shelf:${book.id}"
    DisposableEffect(book.id) { onDispose { drag.books.remove(book.id) } }
    Box(
        modifier
            .onGloballyPositioned { drag.books[book.id] = it.boundsInRoot() }
            .graphicsLayer { translationY = -8.dp.toPx() * up }
            .alpha(if (drag.book?.id == book.id) 0.25f else 1f)
            .morphsWith(key, corner)
            .clickable(source, indication = null) { if (drag.book == null && System.currentTimeMillis() - drag.endedAt > 250) spots.open(Kind.BOOK, book.id, key) }
            .semantics { contentDescription = label }
            .testTag("shelf:${book.id}"),
    ) { content() }
}

@Composable
private fun CoverBoard(row: List<Book>, per: Int, room: Dp, drag: ShelfDrag, spots: Spots) {
    val width = (room - 12.dp * (per - 1)) / per
    Board(space = 12.dp) { row.forEach { b -> OnShelf(b, drag, spots, Modifier.width(width), 10.dp) { BookCover(b) } } }
}

@Composable
private fun SpineBoard(row: List<Book>, drag: ShelfDrag, spots: Spots) =
    Board(space = 3.dp) { row.forEach { b -> OnShelf(b, drag, spots, Modifier, 6.dp) { BookSpine(b) } } }

/** Tyle grzbietów w rzędzie, ile się zmieści. */
internal fun spineRows(books: List<Book>, room: Dp): List<List<Book>> {
    val rows = mutableListOf<MutableList<Book>>()
    var used = 0.dp
    for (b in books) {
        val w = spineWidth(b)
        if (rows.isEmpty() || used + w > room) {
            rows += mutableListOf<Book>()
            used = 0.dp
        }
        rows.last() += b
        used += w + 3.dp
    }
    return rows
}
