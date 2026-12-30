@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.biblioteka.app.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblioteka.app.ui.theme.Blob
import com.biblioteka.app.ui.theme.BlobShape
import com.biblioteka.app.ui.theme.LocalLook
import com.biblioteka.app.ui.theme.OnCard
import kotlin.math.floor
import kotlin.math.min

// --- Sprężyny z Material 3 Expressive (te same liczby co w demie i w Finansach) ---

object Springs {
    fun <T> fast(): FiniteAnimationSpec<T> = spring(0.6f, 800f)
    fun <T> default(): FiniteAnimationSpec<T> = spring(0.8f, 380f)
    fun <T> slow(): FiniteAnimationSpec<T> = spring(0.8f, 200f)

    /** Kolory i przezroczystość: bez odbicia. */
    fun <T> effects(): FiniteAnimationSpec<T> = spring(1f, 1600f)
}

// --- Wibracje (delikatne, wg ustawień telefonu) ---

class Haptics(private val feedback: HapticFeedback) {
    /** Kolejna strona na linijce, wybór z kilku. */
    fun tick() = feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)

    fun confirm() = feedback.performHapticFeedback(HapticFeedbackType.Confirm)
}

@Composable
fun rememberHaptics(): Haptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { Haptics(feedback) }
}

// --- Przejście „kontener rośnie w ekran” ---

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalScreenScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Ten sam [key] na przycisku i na otwieranym ekranie: jedno zamienia się w drugie. Poza ekranami aplikacji nic nie robi. */
@Composable
fun Modifier.morphsWith(key: String?, corner: Dp): Modifier = sharedContainer(
    key,
    corner,
    SharedTransitionScope.ResizeMode.ScaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
    enter = fadeIn(tween(120, delayMillis = 170)),
    exit = fadeOut(tween(90)),
)

/** Druga strona przejścia: cały ekran. Treść od początku leży na swoim miejscu, a rosnący kontener ją tylko odsłania. */
@Composable
fun MorphingScreen(key: String?, content: @Composable () -> Unit) {
    val shared = LocalSharedScope.current
    Box(
        Modifier.fillMaxSize().sharedContainer(
            key, 36.dp, SharedTransitionScope.ResizeMode.RemeasureToBounds,
            enter = fadeIn(tween(110)), exit = fadeOut(tween(130, delayMillis = 130)),
        ),
    ) {
        val inner = if (key != null && shared != null) with(shared) { Modifier.skipToLookaheadSize() } else Modifier
        Box(inner.fillMaxSize()) { content() }
    }
}

@Composable
private fun Modifier.sharedContainer(key: String?, corner: Dp, resizeMode: SharedTransitionScope.ResizeMode, enter: EnterTransition, exit: ExitTransition): Modifier {
    val shared = LocalSharedScope.current
    val screen = LocalScreenScope.current
    if (key == null || shared == null || screen == null) return this
    return with(shared) {
        this@sharedContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = screen,
            enter = enter,
            exit = exit,
            boundsTransform = { _, _ -> Springs.default<Rect>() },
            resizeMode = resizeMode,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(corner)),
        )
    }
}

// --- Rozmiary, które nie rosną bez końca ---

/** [size] rośnie z czcionką telefonu, ale najwyżej [max] razy – dla ciasnych miejsc (kolumny tygodnia, dolny pasek). */
@Composable
fun cappedSp(size: Float, max: Float = 1.15f): TextUnit {
    val scale = LocalDensity.current.fontScale
    return (size * min(scale, max) / scale).sp
}

/** [style] tak zmniejszony, żeby [text] zmieścił się w [max] pikselach. Szerokość nie maleje równo z czcionką, więc sprawdzamy wynik. */
private fun fitted(text: String, style: TextStyle, max: Int, measurer: TextMeasurer): TextStyle {
    var k = 1f
    var s = style
    while (k > 0.4f && measurer.measure(text, s, softWrap = false, maxLines = 1).size.width > max) {
        k -= 0.03f
        s = style.copy(fontSize = style.fontSize * k, lineHeight = style.lineHeight * k)
    }
    return s
}

/** Tekst w jednej linii: za szeroki zmniejsza się, zamiast się złamać albo uciąć. */
@Composable
fun OneLineText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, align: TextAlign = TextAlign.Start) {
    BoxWithConstraints(modifier, contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
        val measurer = rememberTextMeasurer()
        val max = constraints.maxWidth
        val fitted = remember(text, style, max) {
            fitted(text, style, max, measurer)
        }
        Text(text, style = fitted, color = color, maxLines = 1, softWrap = false, textAlign = align)
    }
}

/**
 * Zwykły tekst, który łamie się tylko między słowami (i po łączniku). Gdy najdłuższe słowo nie mieści się w wierszu
 * (wąskie pole, większa czcionka), zmniejsza się całość; nigdy „Konstantynopolitańczykowianecz|ka”.
 */
@Composable
fun WholeWords(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE) {
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val measurer = rememberTextMeasurer()
        val max = constraints.maxWidth
        val breakable = remember(text) { text.replace("-", "-\u200B") }
        val fitted = remember(breakable, style, max) {
            val word = breakable.split(' ', '\u200B').maxBy { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width }
            fitted(word, style, max, measurer)
        }
        Text(breakable, style = fitted, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

// --- Przewijane cyfry ---

/**
 * Liczba, której cyfry przewijają się do nowej wartości (jak licznik). Pamięta ostatnio pokazaną wartość.
 * Za szeroka (duża czcionka) zmniejsza się, nigdy się nie łamie.
 */
@Composable
fun RollingNumber(value: String, style: TextStyle, modifier: Modifier = Modifier, animated: Boolean = true) {
    var shown by rememberSaveable { mutableStateOf(value) }
    BoxWithConstraints(modifier.clearAndSetSemantics { this.text = AnnotatedString(value) }) {
        val measurer = rememberTextMeasurer()
        val max = constraints.maxWidth
        val even = style.copy(fontFeatureSettings = "tnum")
        val fitted = remember(value, style, max) {
            // Każdy znak jest osobnym polem, więc liczy się suma ich szerokości.
            val width = value.toList().sumOf { measurer.measure(it.toString(), even, softWrap = false, maxLines = 1).size.width }
            if (width > max && width > 0) {
                val k = (max - value.length).toFloat().coerceAtLeast(1f) / width * 0.98f
                even.copy(fontSize = even.fontSize * k, lineHeight = even.lineHeight * k)
            } else {
                even
            }
        }
        // Cyfry równej szerokości (żeby nie skakały przy przewijaniu) stałyby za luźno, stąd lekkie zsunięcie.
        val closer = with(LocalDensity.current) { fitted.fontSize.toDp() * -0.045f }
        Row(horizontalArrangement = Arrangement.spacedBy(closer)) {
            value.forEachIndexed { i, c ->
                val fromEnd = value.length - 1 - i
                key(fromEnd) {
                    if (c.isDigit() && animated) {
                        val before = shown.getOrNull(shown.length - 1 - fromEnd)?.digitToIntOrNull() ?: 0
                        RollingDigit(c.digitToInt(), before, fitted)
                    } else {
                        Text(c.toString(), style = fitted, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
    LaunchedEffect(value) { shown = value }
}

@Composable
private fun RollingDigit(target: Int, initial: Int, style: TextStyle) {
    val position = remember { Animatable(initial.toFloat()) }
    LaunchedEffect(target) { if (position.value != target.toFloat()) position.animateTo(target.toFloat(), Springs.default()) }
    val low by remember { derivedStateOf { floor(position.value).toInt() } }
    Box(Modifier.clipToBounds()) {
        Text(Math.floorMod(low, 10).toString(), style = style, maxLines = 1, modifier = Modifier.graphicsLayer { translationY = -(position.value - low) * size.height })
        Text(Math.floorMod(low + 1, 10).toString(), style = style, maxLines = 1, modifier = Modifier.graphicsLayer { translationY = (1f - (position.value - low)) * size.height })
    }
}

// --- Kształty ---

/** Ikona na kształcie. */
@Composable
fun ShapeBadge(icon: Int, shape: Blob, container: Color, content: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).background(container, remember(shape) { BlobShape(shape) }), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
    }
}

// --- Przyciski ---

/** Okrągły przycisk z ikoną, który pod palcem robi się bardziej kwadratowy. */
@Composable
fun SoftIconButton(icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = LocalContentColor.current, container: Color = Color.Transparent) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 14.dp else 24.dp, Springs.fast(), label = "corner")
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        interactionSource = source,
        modifier = modifier.size(48.dp).semantics { contentDescription = description; role = Role.Button },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = if (enabled) tint else tint.copy(alpha = 0.3f), modifier = Modifier.size(24.dp))
        }
    }
}

/** Połączone przyciski z jednym wyborem; wybrany robi się okrągły i pełny. */
@Composable
fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier, onPage: Boolean = false) {
    val haptics = rememberHaptics()
    // Na tle każdy przycisk jest małą kartą, na karcie leży o ton dalej.
    val scheme = if (onPage) LocalLook.current.card else MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, (value, label) ->
            val on = value == selected
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val spec = Springs.fast<Dp>()
            val left by animateDpAsState(if (on || i == 0) 24.dp else 8.dp, spec, label = "left")
            val right by animateDpAsState(if (on || i == options.lastIndex) 24.dp else 8.dp, spec, label = "right")
            val grow by animateFloatAsState(if (pressed) 1.2f else 1f, Springs.fast(), label = "grow")
            val fill by animateColorAsState(if (on) scheme.primary else if (onPage) scheme.surfaceContainerHigh else scheme.surfaceContainerHighest, Springs.effects(), label = "fill")
            val l = left.coerceAtLeast(0.dp)
            val r = right.coerceAtLeast(0.dp)
            Box(
                Modifier
                    .weight(grow.coerceAtLeast(0.5f))
                    .heightIn(min = 48.dp)
                    .testTag("choice$i")
                    .clip(RoundedCornerShape(l, r, r, l))
                    .background(fill)
                    .selectable(selected = on, role = Role.RadioButton, interactionSource = source, indication = ripple()) {
                        if (!on) haptics.tick()
                        onSelect(value)
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                OneLineText(label, MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurface, align = TextAlign.Center)
            }
        }
    }
}

// --- Listy z połączonych wierszy ---

/** Wiersze oddalone o 2 dp: razem wyglądają jak karta, każdy z osobna reaguje na dotyk zmianą kształtu. */
@Composable
fun RowGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
}

@Composable
fun GroupRow(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    raised: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val spec = Springs.fast<Dp>()
    val top by animateDpAsState(if (pressed) 32.dp else if (first) 26.dp else 6.dp, spec, label = "top")
    val bottom by animateDpAsState(if (pressed) 32.dp else if (last) 26.dp else 6.dp, spec, label = "bottom")
    // Wiersz na tle jest kartą, a w arkuszu ([raised]) leży na karcie, więc musi być o ton dalej.
    val scheme = LocalLook.current.card
    val fill by animateColorAsState(if (raised) scheme.surfaceContainerHigh else scheme.surface, Springs.effects(), label = "row")
    val t = top.coerceAtLeast(0.dp)
    val b = bottom.coerceAtLeast(0.dp)
    val shape = RoundedCornerShape(t, t, b, b)
    val inner: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
    OnCard {
        if (onClick != null) {
            Surface(onClick = onClick, shape = shape, color = fill, contentColor = scheme.onSurface, interactionSource = source, modifier = modifier.fillMaxWidth(), content = inner)
        } else {
            Surface(shape = shape, color = fill, contentColor = scheme.onSurface, modifier = modifier.fillMaxWidth(), content = inner)
        }
    }
}
