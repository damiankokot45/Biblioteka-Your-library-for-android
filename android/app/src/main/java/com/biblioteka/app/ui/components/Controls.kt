package com.biblioteka.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblioteka.app.R
import com.biblioteka.app.ui.theme.Blob
import com.biblioteka.app.ui.theme.BlobShape
import com.biblioteka.app.ui.theme.LocalLook
import com.biblioteka.app.ui.theme.OnCard
import com.biblioteka.app.ui.theme.numberStyle

/** Na karcie spokojny przycisk to [TONAL], na tle [CARD] (mała karta). */
enum class Tone { PRIMARY, TONAL, CARD }

@Composable
fun Tone.colors(): Pair<Color, Color> = with(MaterialTheme.colorScheme) {
    when (this@colors) {
        Tone.PRIMARY -> primary to onPrimary
        Tone.TONAL -> secondaryContainer to onSecondaryContainer
        Tone.CARD -> LocalLook.current.card.let { it.surface to it.onSurface }
    }
}

/** Przycisk-pigułka, który pod palcem robi się bardziej kwadratowy. */
@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    colors: Pair<Color, Color> = Tone.PRIMARY.colors(),
    height: Dp = 60.dp,
    enabled: Boolean = true,
    source: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) height * 0.27f else height / 2, Springs.fast(), label = "corner")
    val small = height < 56.dp
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = if (enabled) colors.first else colors.first.copy(alpha = 0.4f),
        contentColor = colors.second,
        interactionSource = source,
        modifier = modifier.heightIn(min = height).semantics { role = Role.Button },
    ) {
        Row(Modifier.padding(horizontal = if (small) 14.dp else 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(if (small) 6.dp else 9.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(if (small) 20.dp else 24.dp))
            OneLineText(text, MaterialTheme.typography.labelLarge.copy(fontSize = if (small) 15.sp else 17.sp, lineHeight = 22.sp), Modifier.weight(1f, fill = false), align = TextAlign.Center)
        }
    }
}

/** Ten sam przycisk w rzędzie: naciśnięty rozpycha się kosztem sąsiada. */
@Composable
fun RowScope.GrowButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Int? = null, colors: Pair<Color, Color> = Tone.PRIMARY.colors(), height: Dp = 60.dp, weight: Float = 1f) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val grow by animateFloatAsState(if (pressed) 1.14f else 1f, Springs.fast(), label = "grow")
    SoftButton(text, onClick, modifier.weight(weight * grow.coerceAtLeast(0.5f)), icon, colors, height, source = source)
}

/** Fala postępu: przeczytana część faluje, reszta to prosta kreska. Rośnie od poprzedniej wartości. */
@Composable
fun WaveProgress(progress: Float, modifier: Modifier = Modifier, color: Color = waveInk(), track: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(progress) { shown.animateTo(progress.coerceIn(0f, 1f), Springs.slow()) }
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        val line = 5.dp.toPx()
        val mid = size.height / 2
        val end = line + (size.width - 2 * line) * shown.value.coerceIn(0f, 1f)
        if (end + 2 * line < size.width) drawLine(track, Offset(end + 1.8f * line, mid), Offset(size.width - line / 2, mid), line, StrokeCap.Round)
        val wave = Path().apply {
            moveTo(line / 2, mid)
            var x = line / 2
            while (x < end) {
                x = (x + 1.dp.toPx()).coerceAtMost(end)
                lineTo(x, mid - 4.5f.dp.toPx() * kotlin.math.sin((x - line / 2) / 40.dp.toPx() * 2 * Math.PI).toFloat())
            }
        }
        drawPath(wave, color, style = Stroke(line, cap = StrokeCap.Round))
    }
}

/** Nagłówek części strony. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, count: Int? = null, small: Boolean = false) {
    Row(modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        WholeWords(text, MaterialTheme.typography.titleLarge.copy(fontSize = if (small) 18.sp else 22.sp), Modifier.weight(1f, fill = false).semantics { heading() })
        if (count != null) Text(count.toString(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SoftCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(16.dp), content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) = OnCard {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface).padding(padding), content = content)
}

/** Pusta półka, pusty miesiąc, brak wyników. */
@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp))
}

/** Duża karta z liczbą przeczytanych książek; z celem także fala postępu. */
@Composable
fun GoalCard(count: Int, year: Int, goal: Int?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) = OnCard {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(scheme.surface).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(Modifier.matchParentSize().clipToBounds()) {
            Box(Modifier.align(Alignment.TopEnd).offset(46.dp, (-40).dp).size(210.dp).background(scheme.primary.copy(alpha = 0.16f), BlobShape(Blob.COOKIE)))
        }
        GoalBody(count, year, goal, Modifier.padding(22.dp))
    }
}

/** Ile książek z ilu i fala; na karcie albo wprost na nagłówku. */
@Composable
fun GoalBody(count: Int, year: Int, goal: Int?, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    val scheme = MaterialTheme.colorScheme
    RollingNumber(count.toString(), numberStyle(104.sp).copy(color = scheme.onSurface))
    Text(
        if (goal != null) pluralStringResource(R.plurals.of_goal, goal, goal, year) else pluralStringResource(R.plurals.books_in_year, count, year),
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = scheme.onSurface,
    )
    if (goal != null) {
        Spacer(Modifier.height(16.dp))
        WaveProgress(count.toFloat() / goal, track = scheme.onSurface.copy(alpha = 0.2f))
    }
}

/** Pięć gwiazdek; dotknięcie zapala je jedna po drugiej. */
@Composable
fun Stars(rating: Int, onRate: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.Center) {
        for (i in 1..5) {
            val on = i <= rating
            val size = remember { Animatable(1f) }
            LaunchedEffect(on) {
                if (on) {
                    size.snapTo(0.6f)
                    kotlinx.coroutines.delay(i * 40L)
                    size.animateTo(1.1f, Springs.fast())
                } else {
                    size.snapTo(1f)
                }
            }
            val tint by animateColorAsState(if (on) scheme.tertiary else scheme.outline, Springs.effects(), label = "star")
            val label = stringResource(R.string.stars_of, i)
            Box(
                Modifier.weight(1f, fill = false).widthInStar().height(56.dp).clip(RoundedCornerShape(20.dp))
                    .selectable(selected = i == rating, role = Role.RadioButton) { haptics.confirm(); onRate(i) }
                    .semantics { contentDescription = label }.testTag("star$i"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(if (on) R.drawable.ms_star_fill else R.drawable.ms_star), null, tint = tint, modifier = Modifier.size(40.dp).scale(size.value))
            }
        }
    }
}

private fun Modifier.widthInStar() = this.width(56.dp)

/** Pole tekstowe o ton dalej od tła, na którym leży: w kształcie pigułki (jedna linia) albo zwykła ([lines] > 1). */
@Composable
fun PillField(
    value: String,
    onValue: (String) -> Unit,
    hint: String,
    icon: Int,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    capital: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    action: ImeAction = if (lines > 1) ImeAction.Default else ImeAction.Done,
    onAction: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface)
    BasicTextField(
        value = value,
        onValueChange = onValue,
        textStyle = style,
        singleLine = lines == 1,
        minLines = lines,
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = capital, imeAction = action),
        keyboardActions = if (onAction != null) KeyboardActions(onAny = { onAction() }) else KeyboardActions.Default,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = hint },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(if (lines == 1) 28.dp else 24.dp)).background(scheme.surfaceContainerHigh).heightIn(min = 56.dp).padding(start = 18.dp, end = if (trailing != null) 6.dp else 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = if (lines == 1) Alignment.CenterVertically else Alignment.Top,
            ) {
                Icon(painterResource(icon), null, tint = scheme.onSurfaceVariant, modifier = Modifier.padding(top = if (lines == 1) 0.dp else 16.dp).size(24.dp))
                Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
                    if (value.isEmpty()) Text(hint, style = style, color = scheme.onSurfaceVariant)
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}

/** Mały wybór w rzędzie (kolejność na liście, podpowiedzi autorów). */
@Composable
fun Pick(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = LocalLook.current.card
    val corner by animateDpAsState(if (on) 22.dp else 12.dp, Springs.fast(), label = "corner")
    Box(
        modifier.clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(if (on) scheme.primary else scheme.surface)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurface) }
}

/** Siedem słupków z minutami; dotknięty dzień robi się okrągły i pełny. */
@Composable
fun WeekBars(minutes: List<Int>, labels: List<String>, descriptions: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val most = maxOf(30, minutes.max())
    val haptics = rememberHaptics()
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        minutes.forEachIndexed { i, m ->
            val on = i == selected
            val height by animateDpAsState((8 + m * 104f / most).dp, Springs.slow(), label = "bar")
            val corner by animateDpAsState(if (on) 20.dp else 12.dp, Springs.fast(), label = "corner")
            val fill by animateColorAsState(if (on) scheme.primary else lerp(scheme.secondaryContainer, scheme.primary, 0.14f), Springs.effects(), label = "fill")
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).selectable(selected = on, role = Role.RadioButton) { if (!on) haptics.tick(); onSelect(i) }.semantics { contentDescription = descriptions[i] }.height(148.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
            ) {
                Box(Modifier.fillMaxWidth().height(height.coerceAtLeast(0.dp)).background(fill, RoundedCornerShape(corner.coerceAtLeast(0.dp))))
                Spacer(Modifier.height(6.dp))
                OneLineText(labels[i], MaterialTheme.typography.labelLarge.copy(fontSize = cappedSp(14f), lineHeight = cappedSp(18f)), color = if (on) scheme.onSurface else scheme.onSurfaceVariant, align = TextAlign.Center)
            }
        }
    }
}

/** Wypełnia ekran kolorem i ustawia na nim pasującą barwę tekstu. */
@Composable
fun Paper(color: Color, content: Color, body: @Composable () -> Unit) = Surface(color = color, contentColor = content, modifier = Modifier.fillMaxSize(), content = body)
