package com.biblioteka.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.domain.finishDate
import com.biblioteka.app.domain.lastWeek
import com.biblioteka.app.domain.year
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Kind
import com.biblioteka.app.ui.Moving
import com.biblioteka.app.ui.Sheet
import com.biblioteka.app.ui.Spots
import com.biblioteka.app.ui.components.BookCover
import com.biblioteka.app.ui.components.EmptyNote
import com.biblioteka.app.ui.components.GoalCard
import com.biblioteka.app.ui.components.GroupRow
import com.biblioteka.app.ui.components.GrowButton
import com.biblioteka.app.ui.components.RollingNumber
import com.biblioteka.app.ui.components.SectionTitle
import com.biblioteka.app.ui.components.SoftButton
import com.biblioteka.app.ui.components.SoftCard
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.components.Springs
import com.biblioteka.app.ui.components.Tone
import com.biblioteka.app.ui.components.WaveProgress
import com.biblioteka.app.ui.components.WeekBars
import com.biblioteka.app.ui.components.WholeWords
import com.biblioteka.app.ui.components.colors
import com.biblioteka.app.ui.components.morphsWith
import com.biblioteka.app.ui.components.rememberHaptics
import com.biblioteka.app.ui.texts
import com.biblioteka.app.ui.theme.numberStyle
import kotlinx.coroutines.flow.drop
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Miejsce na pływający pasek na dole. */
@Composable
fun dockSpace() = 116.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun NowTab(vm: AppViewModel, spots: Spots, list: LazyListState, onTab: (Int) -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val moving by vm.moving.collectAsStateWithLifecycle()
    val chosen by vm.chosen.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val reading = remember(books) { books.filter { it.shelf == Shelf.READING } }
    val queue = remember(books) { books.filter { it.shelf == Shelf.TO_READ } }
    val book = reading.find { it.id == chosen } ?: reading.firstOrNull()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(state = list, modifier = Modifier.fillMaxSize().testTag("now"), contentPadding = PaddingValues(bottom = dockSpace())) {
        item(key = "hero") {
            Column(Modifier.fillMaxWidth().background(scheme.primaryContainer).padding(top = top + 58.dp, bottom = 16.dp)) {
                if (book == null) {
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 14.dp)) {
                        WholeWords(stringResource(R.string.nothing_now), MaterialTheme.typography.headlineMedium, color = scheme.onPrimaryContainer)
                        Text(
                            stringResource(if (queue.isEmpty()) R.string.nothing_now_add else R.string.nothing_now_hint),
                            style = MaterialTheme.typography.bodyLarge, color = scheme.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                } else {
                    Carousel(reading, book, vm, spots)
                    Now(book, vm, spots)
                }
            }
        }
        item(key = "sheet") {
            // Zaokrąglona kartka wchodzi na kolorowe tło.
            Box(Modifier.fillMaxWidth().background(scheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)).background(scheme.surface).padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
                    if (moving == Moving.FAILED) MoveFailed(vm)
                    Week(books, today, Modifier)
                }
            }
        }
        item(key = "queue") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(stringResource(R.string.next_in_queue), Modifier.padding(top = 28.dp, bottom = 12.dp))
                if (queue.isEmpty()) {
                    SoftCard(padding = PaddingValues(0.dp)) { EmptyNote(stringResource(R.string.queue_empty)) }
                } else {
                    val shown = queue.take(3)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        shown.forEachIndexed { i, b -> BookRow(b, i == 0, i == shown.lastIndex, "queue", vm, spots, if (b.pages > 0) texts().pages(b.pages) else null) }
                    }
                    if (queue.size > 3) {
                        SoftButton(stringResource(R.string.whole_queue, queue.size), { onTab(1) }, Modifier.fillMaxWidth().padding(top = 8.dp), colors = Tone.TONAL.colors(), height = 48.dp)
                    }
                }
            }
        }
        item(key = "year") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(stringResource(R.string.this_year), Modifier.padding(top = 28.dp, bottom = 12.dp))
                GoalCard(remember(books, today) { books.year(today.year).books.size }, today.year, settings.goal.takeIf { settings.goalOn }, onClick = { onTab(2) })
            }
        }
    }
}

@Composable
private fun MoveFailed(vm: AppViewModel) {
    SoftCard(Modifier.padding(bottom = 24.dp)) {
        Text(stringResource(R.string.old_failed), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.old_failed_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        SoftButton(stringResource(R.string.try_again), { vm.moveOldBooks() }, height = 48.dp)
    }
}

/** Okładki czytanych książek; środkowa jest wybrana. */
@Composable
private fun Carousel(reading: List<Book>, book: Book, vm: AppViewModel, spots: Spots) {
    val cover = (LocalConfiguration.current.screenHeightDp * 0.18f).coerceIn(116f, 164f).dp
    val pager = rememberPagerState(reading.indexOf(book).coerceAtLeast(0)) { reading.size }
    val haptics = rememberHaptics()
    val ids = reading.map { it.id }
    // Przejazd do wskazanej książki mija po drodze inne: nie są wybierane.
    var moving by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(ids) {
        snapshotFlow { pager.currentPage }.drop(1).collect { p ->
            ids.getOrNull(p)?.let { if (!moving && it != vm.chosen.value) { vm.chosen.value = it; haptics.tick() } }
        }
    }
    LaunchedEffect(book.id, ids) {
        val at = ids.indexOf(book.id)
        if (at >= 0 && at != pager.currentPage && !pager.isScrollInProgress) {
            moving = true
            try {
                pager.animateScrollToPage(at)
            } finally {
                moving = false
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        HorizontalPager(
            pager, Modifier.fillMaxWidth().testTag("carousel"),
            contentPadding = PaddingValues(start = (maxWidth - cover) / 2, end = (maxWidth - cover) / 2, top = 6.dp, bottom = 20.dp),
            pageSize = PageSize.Fixed(cover), pageSpacing = 18.dp, key = { ids.getOrNull(it) ?: it }, // po usunięciu książki pager jeszcze przez chwilę zna starą liczbę stron
        ) { page ->
            val b = reading.getOrNull(page) ?: return@HorizontalPager
            val label = stringResource(R.string.open_book, b.title)
            BookCover(
                b,
                Modifier
                    .width(cover)
                    .graphicsLayer {
                        val away = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue
                        val k = 1f - (away * 0.2f).coerceAtMost(0.2f)
                        scaleX = k
                        scaleY = k
                    }
                    .morphsWith("now:${b.id}", 14.dp)
                    .clickable(interactionSource = null, indication = null) { spots.open(Kind.BOOK, b.id, "now:${b.id}") }
                    .semantics { contentDescription = label }
                    .testTag("now:${b.id}"),
                elevation = 8.dp,
            )
        }
    }
}

@Composable
private fun Now(book: Book, vm: AppViewModel, spots: Spots) {
    val scheme = MaterialTheme.colorScheme
    val today by vm.today.collectAsStateWithLifecycle()
    val t = texts()
    val alpha = remember { Animatable(1f) }
    var last by rememberSaveable { androidx.compose.runtime.mutableStateOf(book.id) }
    LaunchedEffect(book.id) {
        if (last != book.id) {
            last = book.id
            alpha.snapTo(0.1f)
            alpha.animateTo(1f, Springs.default())
        }
    }
    Column(Modifier.padding(horizontal = 24.dp)) {
        Column(Modifier.graphicsLayer { this.alpha = alpha.value }) {
            WholeWords(book.title, MaterialTheme.typography.headlineMedium.copy(lineHeight = 33.sp), color = scheme.onPrimaryContainer)
            if (book.author.isNotBlank()) Text(book.author, style = MaterialTheme.typography.bodyLarge, color = scheme.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
        }
        PageLine(book, Modifier.padding(top = 12.dp), scheme.onPrimaryContainer, scheme.onPrimaryContainer.copy(alpha = 0.2f), onPages = { vm.sheet.value = Sheet.Pages(book.id) })
        val finish = remember(book, today) { book.finishDate(today) }
        val left = book.pages - book.page
        if (book.pages > 0) {
            Text(
                if (finish != null) stringResource(R.string.finish_about, t.day(finish)) else pluralStringResource(R.plurals.pages_left, left, left),
                style = MaterialTheme.typography.bodyLarge, color = scheme.onPrimaryContainer, modifier = Modifier.padding(top = 10.dp),
            )
        }
        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReadButton(book, vm, spots, "read:now")
            GrowButton(stringResource(R.string.change_page), { vm.sheet.value = Sheet.Page(book.id) }, icon = R.drawable.ms_bookmark, colors = Tone.SURFACE.colors(), weight = 1.08f)
        }
    }
}

/** „Czytaj”, a gdy zegar już chodzi: ile minut minęło (powrót do czytania). */
@Composable
fun androidx.compose.foundation.layout.RowScope.ReadButton(book: Book, vm: AppViewModel, spots: Spots, key: String) {
    val running by vm.running.collectAsStateWithLifecycle()
    val on = running?.bookId == book.id
    var minutes by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        while (on) {
            minutes = running?.minutes(vm.now()) ?: 0
            kotlinx.coroutines.delay(1000)
        }
    }
    GrowButton(
        if (on) stringResource(R.string.reading_for, texts().time(minutes)) else stringResource(R.string.read),
        { vm.read(book.id); spots.open(Kind.SESSION, book.id, key) },
        Modifier.morphsWith(key, 30.dp).testTag("read"), icon = R.drawable.ms_play_arrow_fill,
    )
}

/** „214 z 680 stron 31%” i fala; bez liczby stron prosi o jej podanie. */
@Composable
fun PageLine(book: Book, modifier: Modifier, content: androidx.compose.ui.graphics.Color, track: androidx.compose.ui.graphics.Color, onPages: () -> Unit) {
    val body = MaterialTheme.typography.bodyLarge
    Column(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).alignByBaseline(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RollingNumber(book.page.toString(), numberStyle(56.sp).copy(color = content), Modifier.alignByBaseline().testTag("page"))
                Text(
                    if (book.pages > 0) pluralStringResource(R.plurals.of_pages, book.pages, book.pages) else pluralStringResource(R.plurals.page_word, book.page),
                    style = body, color = content, modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                )
            }
            book.progress?.let { Text("${(it * 100).roundToInt()}%", style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = content, modifier = Modifier.alignByBaseline()) }
        }
        val progress = book.progress
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            WaveProgress(progress, track = track)
        } else {
            SoftButton(stringResource(R.string.give_pages), onPages, Modifier.padding(top = 10.dp), colors = Tone.TONAL.colors(), height = 48.dp)
        }
    }
}

@Composable
private fun Week(books: List<Book>, today: java.time.LocalDate, modifier: Modifier) {
    val t = texts()
    val week = remember(books, today) { books.lastWeek(today) }
    var day by rememberSaveable { mutableIntStateOf(6) }
    val names = week.mapIndexed { i, d -> if (i >= 5) t.near(d.date, today) else t.weekdayName(d.date) }
    val said = week.mapIndexed { i, d ->
        stringResource(R.string.day_line, names[i], when {
            d.minutes > 0 -> t.time(d.minutes)
            i == 6 && d.pages == 0 -> stringResource(R.string.not_yet)
            else -> stringResource(R.string.no_reading)
        })
    }
    Column(modifier) {
        SectionTitle(stringResource(R.string.last_7_days), Modifier.padding(bottom = 12.dp))
        SoftCard {
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (week[day].minutes == 0 && week[day].pages > 0) names[day] else said[day], style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).testTag("day"))
                if (week[day].pages > 0) Text(t.pages(week[day].pages), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            WeekBars(week.map { it.minutes }, week.map { t.weekday(it.date) }, said, day, { day = it }, Modifier.padding(top = 10.dp))
            Text(stringResource(R.string.together, t.time(week.sumOf { it.minutes })), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 2.dp, top = 14.dp))
        }
    }
}

/** Książka na liście: mała okładka, tytuł, autor, [line]; książka z kolejki ma przycisk „Zacznij”. */
@Composable
fun BookRow(book: Book, first: Boolean, last: Boolean, where: String, vm: AppViewModel, spots: Spots, line: String?, modifier: Modifier = Modifier) {
    val key = "$where:${book.id}"
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GroupRow(first, last, modifier, onClick = { spots.open(Kind.BOOK, book.id, key) }, contentPadding = PaddingValues(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
        BookCover(book, Modifier.width(52.dp).morphsWith(key, 8.dp))
        Column(Modifier.weight(1f)) {
            WholeWords(book.title, MaterialTheme.typography.titleMedium)
            if (book.author.isNotBlank()) WholeWords(book.author, MaterialTheme.typography.bodyMedium, color = muted)
            if (line != null) WholeWords(line, MaterialTheme.typography.bodyMedium, color = muted)
        }
        if (book.shelf == Shelf.TO_READ) {
            val start = stringResource(R.string.start)
            val (container, content) = Tone.TONAL.colors()
            // Duży tekst na wąskim ekranie: sama ikona, żeby tytuł miał miejsce.
            if (LocalConfiguration.current.let { it.screenWidthDp / it.fontScale } < 330) {
                SoftIconButton(R.drawable.ms_play_arrow_fill, start, { vm.move(book.id, Shelf.READING) }, tint = content, container = container)
            } else {
                SoftButton(start, { vm.move(book.id, Shelf.READING) }, colors = container to content, height = 48.dp)
            }
        }
    }
}
