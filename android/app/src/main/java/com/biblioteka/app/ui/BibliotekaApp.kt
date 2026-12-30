package com.biblioteka.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.ui.components.LocalCovers
import com.biblioteka.app.ui.components.OneLineText
import com.biblioteka.app.ui.components.Paper
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.components.Springs
import com.biblioteka.app.ui.components.WholeWords
import com.biblioteka.app.ui.components.cappedSp
import com.biblioteka.app.ui.components.morphsWith
import com.biblioteka.app.ui.components.rememberHaptics
import com.biblioteka.app.ui.screens.BookScreen
import com.biblioteka.app.ui.screens.FormScreen
import com.biblioteka.app.ui.screens.NowTab
import com.biblioteka.app.ui.screens.SessionScreen
import com.biblioteka.app.ui.screens.SettingsScreen
import com.biblioteka.app.ui.screens.Sheets
import com.biblioteka.app.ui.screens.ShelvesTab
import com.biblioteka.app.ui.screens.YearTab
import com.biblioteka.app.ui.theme.LocalLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BibliotekaApp(vm: AppViewModel, onBars: (light: Boolean) -> Unit = {}) {
    // Ikony paska stanu idą za NARYSOWANYM tłem, nie za motywem.
    val light = LocalLook.current.lightPage
    SideEffect { onBars(light) }
    val spots = rememberSpots()
    val books by vm.books.collectAsStateWithLifecycle()
    val moving by vm.moving.collectAsStateWithLifecycle()
    val wanted by vm.openSession.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // Widżet „Czytaj” albo cofnięcie zamknięcia: od razu ekran czytania.
    LaunchedEffect(wanted, moving) {
        val id = wanted
        if (id != null && moving != Moving.READING) {
            vm.openSession.value = null
            if (vm.books.value.any { it.id == id }) {
                spots.home()
                tab = 0
                vm.read(id)
                spots.open(Kind.SESSION, id, "read:now")
            }
        }
    }
    // Zegar chodzi, a aplikacja startuje od nowa (np. system ją zamknął): wracamy prosto do czytania.
    LaunchedEffect(Unit) {
        val r = vm.running.value
        if (r != null && !r.paused && spots.current == Spot.HOME && wanted == null && vm.books.value.any { it.id == r.bookId }) spots.open(Kind.SESSION, r.bookId, "read:now")
    }

    CompositionLocalProvider(LocalCovers provides vm.covers) {
        val scheme = MaterialTheme.colorScheme
        Paper(scheme.surface, scheme.onSurface) {
            if (moving == Moving.READING) {
                Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.old_moving), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
                }
            } else {
                Box(Modifier.fillMaxSize()) {
                    SpotHost(spots) { spot ->
                        val book = books.find { it.id == spot.arg }
                        // Ekran znikającej (usuniętej) książki pokazuje ją do końca animacji.
                        val shown = remember { arrayOfNulls<com.biblioteka.app.data.Book>(1) }.also { if (book != null) it[0] = book }[0]
                        when (spot.kind) {
                            Kind.HOME -> Home(vm, spots, tab) { tab = it }
                            Kind.BOOK -> if (shown != null) BookScreen(shown, spot, vm, spots) else Gone(spots, spot)
                            Kind.SESSION -> if (shown != null) SessionScreen(shown, vm, spots) { tab = 0; spots.home(); vm.stop() } else Gone(spots, spot)
                            Kind.FORM -> FormScreen(shown.takeIf { spot.arg.isNotEmpty() }, if (tab == 0) Shelf.READING else Shelf.TO_READ, vm) {
                                spots.close(spot)
                                if (spot.arg.isEmpty() && tab == 2) tab = 1
                            }
                            Kind.SETTINGS -> SettingsScreen(vm) { spots.close(spot) }
                        }
                    }
                    SnackHost(vm, Modifier.align(Alignment.BottomCenter), aboveDock = spots.current == Spot.HOME)
                }
                Sheets(vm)
            }
        }
    }
}

/** Książki już nie ma (np. po wczytaniu kopii): zamykamy jej ekran. */
@Composable
private fun Gone(spots: Spots, spot: Spot) = LaunchedEffect(Unit) { spots.close(spot) }

@Composable
private fun Home(vm: AppViewModel, spots: Spots, tab: Int, onTab: (Int) -> Unit) {
    val lists = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
    val scope = rememberCoroutineScope()
    val shift = with(LocalDensity.current) { 36.dp.roundToPx() }
    fun go(to: Int) {
        if (to == tab) scope.launch { lists[to].animateScrollToItem(0) } else onTab(to)
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            tab, label = "tab",
            transitionSpec = {
                val side = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Springs.default()) { shift * side } + fadeIn(Springs.effects())) togetherWith fadeOut(Springs.effects()) using SizeTransform(clip = false)
            },
        ) {
            when (it) {
                0 -> NowTab(vm, spots, lists[0], ::go)
                1 -> ShelvesTab(vm, spots, lists[1])
                else -> YearTab(vm, spots, lists[2])
            }
        }
        TopBar(tab, lists[tab], spots)
        Dock(tab, ::go, spots, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun TopBar(tab: Int, list: LazyListState, spots: Spots) {
    val scheme = MaterialTheme.colorScheme
    val slack = with(LocalDensity.current) { (if (tab == 0) 40 else 8).dp.toPx() }
    val scrolled = list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > slack
    val back by animateFloatAsState(if (scrolled) 1f else 0f, Springs.effects(), label = "bar")
    Row(
        Modifier.fillMaxWidth().background(scheme.surface.copy(alpha = back)).statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(listOf(R.string.app_name, R.string.tab_shelves, R.string.my_year)[tab]), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        SoftIconButton(R.drawable.ms_settings, stringResource(R.string.settings), { spots.open(Kind.SETTINGS, from = "settings") }, Modifier.morphsWith("settings", 24.dp).testTag("settings"))
    }
}

/** Pływający pasek z trzema widokami i przycisk dodawania. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Dock(tab: Int, onTab: (Int) -> Unit, spots: Spots, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val card = LocalLook.current.card
    val haptics = rememberHaptics()
    // Przy pisaniu w wyszukiwarce klawiatura potrzebuje tego miejsca.
    if (androidx.compose.foundation.layout.WindowInsets.isImeVisible) return
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to scheme.surface.copy(alpha = 0f), 0.6f to scheme.surface)))
        Row(Modifier.navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 28.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoxWithConstraints(Modifier.weight(1f).height(68.dp).shadow(4.dp, RoundedCornerShape(34.dp)).background(card.surface, RoundedCornerShape(34.dp)).padding(6.dp)) {
                val one = maxWidth / 3
                val x by animateDpAsState(one * tab, Springs.fast(), label = "dock")
                Box(Modifier.offset(x).width(one).fillMaxHeight().background(scheme.primary, RoundedCornerShape(28.dp)))
                Row(Modifier.fillMaxSize().selectableGroup()) {
                    listOf(R.drawable.ms_auto_stories_fill to R.string.shelf_reading, R.drawable.ms_shelves_fill to R.string.tab_shelves, R.drawable.ms_calendar_month_fill to R.string.tab_year).forEachIndexed { i, (icon, label) ->
                        val color by animateColorAsState(if (i == tab) scheme.onPrimary else card.onSurfaceVariant, Springs.effects(), label = "tab")
                        Column(
                            Modifier.width(one).fillMaxHeight().clip(RoundedCornerShape(28.dp)).selectable(selected = i == tab, role = Role.Tab) { if (i != tab) haptics.tick(); onTab(i) }.testTag("tab$i").padding(horizontal = 4.dp),
                            Arrangement.spacedBy(2.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
                        ) {
                            Icon(painterResource(icon), null, tint = color)
                            OneLineText(stringResource(label), MaterialTheme.typography.labelLarge.copy(fontSize = cappedSp(13f), lineHeight = cappedSp(15f)), color = color, align = TextAlign.Center)
                        }
                    }
                }
            }
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val corner by animateDpAsState(if (pressed) 34.dp else 22.dp, Springs.fast(), label = "fab")
            val add = stringResource(R.string.add_book)
            Surface(
                onClick = { spots.open(Kind.FORM, from = "add") }, interactionSource = source,
                shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)), color = scheme.primary, contentColor = scheme.onPrimary, shadowElevation = 4.dp,
                modifier = Modifier.morphsWith("add", 22.dp).size(68.dp).testTag("add").semantics { contentDescription = add },
            ) { Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ms_add), null, Modifier.size(30.dp)) } }
        }
    }
}

@Composable
private fun SnackHost(vm: AppViewModel, modifier: Modifier, aboveDock: Boolean) {
    val snack by vm.snack.collectAsStateWithLifecycle()
    val access = LocalAccessibilityManager.current
    val scheme = MaterialTheme.colorScheme
    LaunchedEffect(snack) {
        val s = snack ?: return@LaunchedEffect
        delay(access?.calculateRecommendedTimeoutMillis(5000, containsIcons = false, containsText = true, containsControls = s.undo != null) ?: 5000)
        vm.snack.compareAndSet(s, null)
    }
    val last = remember { arrayOfNulls<Snack>(1) }.also { if (snack != null) it[0] = snack }
    AnimatedVisibility(
        snack != null, modifier.navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, bottom = if (aboveDock) 88.dp else 12.dp),
        enter = slideInVertically(Springs.default()) { it / 2 } + fadeIn(Springs.effects()) + scaleIn(Springs.default(), 0.94f), exit = fadeOut(Springs.effects()),
    ) {
        val s = last[0] ?: return@AnimatedVisibility
        Surface(shape = RoundedCornerShape(16.dp), color = scheme.inverseSurface, contentColor = scheme.inverseOnSurface, shadowElevation = 4.dp) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Nazwa półki przychodzi jako numer napisu, żeby była w języku aplikacji.
                val args = s.args.map { if (it is Int && s.text == R.string.said_moved) stringResource(it) else it }
                WholeWords(
                    if (s.text in COUNTED) texts().books(s.args[0] as Int).let { stringResource(s.text, it) } else stringResource(s.text, *args.toTypedArray()),
                    MaterialTheme.typography.bodyLarge, Modifier.weight(1f).padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
                s.undo?.let { undo ->
                    TextButton({ vm.snack.value = null; undo() }) { Text(stringResource(R.string.undo), color = scheme.inversePrimary, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}

/** Komunikaty z liczbą książek: liczba idzie razem z odmienionym rzeczownikiem. */
private val COUNTED = setOf(R.string.said_imported, R.string.said_old_moved)
