package com.biblioteka.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.domain.Year
import com.biblioteka.app.domain.firstYear
import com.biblioteka.app.domain.year
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Kind
import com.biblioteka.app.ui.Spots
import com.biblioteka.app.ui.components.EmptyNote
import com.biblioteka.app.ui.components.GoalBody
import com.biblioteka.app.ui.components.GroupRow
import com.biblioteka.app.ui.components.OneLineText
import com.biblioteka.app.ui.components.SectionTitle
import com.biblioteka.app.ui.components.ShapeBadge
import com.biblioteka.app.ui.components.SoftCard
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.components.Springs
import com.biblioteka.app.ui.components.TabHead
import com.biblioteka.app.ui.components.WholeWords
import com.biblioteka.app.ui.components.cappedSp
import com.biblioteka.app.ui.components.rememberHaptics
import com.biblioteka.app.ui.texts
import com.biblioteka.app.ui.theme.Blob
import com.biblioteka.app.ui.theme.BlobShape
import com.biblioteka.app.ui.theme.LocalLook
import com.biblioteka.app.ui.theme.OnCard
import com.biblioteka.app.ui.theme.numberStyle
import java.text.NumberFormat
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun YearTab(vm: AppViewModel, spots: Spots, list: LazyListState) {
    val books by vm.books.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var month by rememberSaveable { mutableIntStateOf(today.monthValue) }
    val y = remember(books, year) { books.year(year) }
    val first = remember(books, today) { books.firstYear(today) }
    val t = texts()
    fun go(to: Int) {
        year = to
        // Inny rok otwiera się na ostatnim miesiącu z książką.
        month = if (to == today.year) today.monthValue else books.year(to).months.indexOfLast { it.isNotEmpty() }.let { if (it < 0) 12 else it + 1 }
    }
    LazyColumn(state = list, modifier = Modifier.fillMaxSize().testTag("year"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = dockSpace())) {
        item(key = "goal") {
            TabHead(side = 16.dp) {
                Box {
                    Box(Modifier.matchParentSize()) {
                        Box(Modifier.align(Alignment.TopEnd).offset(62.dp, 12.dp).size(210.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), BlobShape(Blob.COOKIE)))
                    }
                    Column {
                        Row(Modifier.padding(start = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(year.toString(), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp), modifier = Modifier.weight(1f).semantics { heading() })
                            SoftIconButton(R.drawable.ms_chevron_left, stringResource(R.string.previous_year), { go(year - 1) }, enabled = year > first)
                            SoftIconButton(R.drawable.ms_chevron_right, stringResource(R.string.next_year), { go(year + 1) }, enabled = year < today.year)
                        }
                        GoalBody(y.books.size, year, settings.goal.takeIf { settings.goalOn && year == today.year }, Modifier.padding(horizontal = 22.dp))
                    }
                }
            }
        }
        item(key = "months") {
            Column {
                SectionTitle(stringResource(R.string.months), Modifier.padding(bottom = 12.dp))
                SoftCard(padding = PaddingValues(12.dp)) { Months(y, month) { month = it } }
                SectionTitle(t.month(month), Modifier.padding(top = 26.dp, bottom = 12.dp), small = true)
                val inMonth = y.months[month - 1]
                if (inMonth.isEmpty()) {
                    SoftCard(padding = PaddingValues(0.dp)) { EmptyNote(stringResource(R.string.month_empty)) }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        inMonth.forEachIndexed { i, b -> BookRow(b, i == 0, i == inMonth.lastIndex, "year", vm, spots, t.line(b)) }
                    }
                }
            }
        }
        if (y.books.isNotEmpty()) item(key = "sum") {
            SectionTitle(stringResource(R.string.in_total), Modifier.padding(top = 26.dp, bottom = 12.dp))
            Totals(y, spots)
        }
        if (y.authors.isNotEmpty()) item(key = "authors") {
            val scheme = LocalLook.current.card
            Column {
                SectionTitle(stringResource(R.string.authors), Modifier.padding(top = 26.dp, bottom = 12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    y.authors.forEachIndexed { i, (name, n) ->
                        GroupRow(i == 0, i == y.authors.lastIndex) {
                            ShapeBadge(R.drawable.ms_person, listOf(Blob.SUN, Blob.COOKIE, Blob.CLOVER)[i], if (i == 0) scheme.primary else scheme.secondaryContainer, if (i == 0) scheme.onPrimary else scheme.onSecondaryContainer)
                            WholeWords(name, MaterialTheme.typography.titleMedium, Modifier.weight(1f))
                            Text(t.books(n), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

/** Dwanaście miesięcy; każda książka to jeden klocek, wysoki stos sam się ściska. */
@Composable
private fun Months(y: Year, selected: Int, onSelect: (Int) -> Unit) {
    val t = texts()
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().height(116.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        y.months.forEachIndexed { i, l ->
            val on = i + 1 == selected
            val corner by animateDpAsState(if (on) 18.dp else 12.dp, Springs.fast(), label = "corner")
            val fill by animateColorAsState(if (on) scheme.secondaryContainer else scheme.surface, Springs.effects(), label = "month")
            val said = "${t.month(i + 1)}: ${t.books(l.size)}"
            Column(
                Modifier.weight(1f).height(116.dp).clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(fill)
                    .selectable(selected = on, role = Role.RadioButton) { if (!on) haptics.tick(); onSelect(i + 1) }.semantics { contentDescription = said }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom),
            ) {
                val tall = min(24f, (78f - 3f * (l.size - 1)) / l.size.coerceAtLeast(1)).coerceAtLeast(2f)
                l.take(15).forEach { _ -> Box(Modifier.width(18.dp).height(tall.dp).background(scheme.primary, RoundedCornerShape(3.dp, 6.dp, 6.dp, 3.dp))) }
                Text(t.monthLetter(i + 1), style = MaterialTheme.typography.labelLarge.copy(fontSize = cappedSp(13f, 1.2f), lineHeight = cappedSp(16f, 1.2f)), color = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Totals(y: Year, spots: Spots) = OnCard {
    val scheme = MaterialTheme.colorScheme
    val number = NumberFormat.getIntegerInstance()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val counted = y.books.size - y.withoutPages
            Tile(
                stringResource(R.string.pages_title), if (counted > 0) number.format(y.pages) else "–",
                // Nie udajemy, że znamy strony wszystkich książek.
                if (counted == 0) stringResource(R.string.pages_unknown) else if (y.withoutPages > 0) pluralStringResource(R.plurals.in_n_of_books, y.books.size, counted, y.books.size) else stringResource(R.string.in_finished),
                BlobShape(Blob.COOKIE), scheme.primaryContainer, scheme.onPrimaryContainer, Modifier.weight(1f),
            )
            val hours = y.minutes >= 60
            Tile(
                stringResource(R.string.time_title), if (y.minutes == 0) "–" else number.format(if (hours) (y.minutes / 60.0).roundToInt() else y.minutes),
                if (y.minutes == 0) stringResource(R.string.time_unknown) else if (hours) pluralStringResource(R.plurals.hours_word, (y.minutes / 60.0).roundToInt()) else stringResource(R.string.minutes_word),
                BlobShape(Blob.FLOWER), scheme.tertiaryContainer, scheme.onTertiaryContainer, Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(
                stringResource(R.string.average), y.rating?.let { NumberFormat.getNumberInstance().apply { minimumFractionDigits = 1; maximumFractionDigits = 1 }.format(it) } ?: "–",
                stringResource(if (y.rating != null) R.string.out_of_5 else R.string.no_ratings), BlobShape(Blob.CIRCLE), scheme.surface, scheme.onSurface, Modifier.weight(1f),
            )
            val longest = y.longest
            Column(
                Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(36.dp)).background(scheme.surface)
                    .then(if (longest != null) Modifier.clickable { spots.open(Kind.BOOK, longest.id) } else Modifier).padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                OneLineText(stringResource(R.string.longest), MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                WholeWords(longest?.title ?: "–", MaterialTheme.typography.titleLarge.copy(fontSize = cappedSp(20f), lineHeight = cappedSp(23f)), maxLines = 3)
                OneLineText(if (longest != null) texts().pages(longest.pages) else stringResource(R.string.pages_unknown), MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, under: String, shape: Shape, color: Color, content: Color, modifier: Modifier) {
    Column(
        modifier.aspectRatio(1f).background(color, shape).padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        OneLineText(label, MaterialTheme.typography.titleSmall.copy(fontSize = cappedSp(14f), lineHeight = cappedSp(18f)), color = content, align = TextAlign.Center)
        OneLineText(value, numberStyle(cappedSp(36f)), Modifier.padding(vertical = 2.dp), color = content, align = TextAlign.Center)
        WholeWords(under, MaterialTheme.typography.bodyMedium.copy(fontSize = cappedSp(14f), lineHeight = cappedSp(17f), textAlign = TextAlign.Center), color = content)
    }
}
