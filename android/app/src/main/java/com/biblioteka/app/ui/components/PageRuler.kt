package com.biblioteka.app.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblioteka.app.R
import com.biblioteka.app.ui.theme.numberStyle
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Położenie linijki w stronach. Po puszczeniu zawsze staje na pełnej stronie. */
@Stable
class RulerState(initial: Int, val from: Int, val to: Int) {
    var position by mutableFloatStateOf(initial.coerceIn(from, to).toFloat())
        private set
    val value: Int by derivedStateOf { position.roundToInt().coerceIn(from, to) }

    /** Ile pikseli ma jedna strona (ustawia [PageRuler]). */
    var step = 1f

    val scroll = ScrollableState { delta ->
        val before = position
        position = (position + delta / step).coerceIn(from.toFloat(), to.toFloat())
        (position - before) * step
    }

    suspend fun go(page: Int) {
        val target = page.coerceIn(from, to)
        scroll.scroll { glide(target, 0f) }
    }

    fun set(page: Int) {
        position = page.coerceIn(from, to).toFloat()
    }

    val fling = object : FlingBehavior {
        override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
            val far = exponentialDecay<Float>(frictionMultiplier = 0.7f).calculateTargetValue(position * step, initialVelocity)
            glide((far / step).roundToInt().coerceIn(from, to), initialVelocity)
            return 0f
        }
    }

    private suspend fun ScrollScope.glide(target: Int, velocity: Float) {
        var last = position * step
        AnimationState(last, velocity).animateTo(target * step, spring(1f, if (kotlin.math.abs(velocity) > 1500f) 60f else 500f)) {
            scrollBy(value - last)
            last = value
        }
        position = target.toFloat()
    }

    companion object {
        val Saver: Saver<RulerState, Any> = listSaver({ listOf(it.value, it.from, it.to) }, { RulerState(it[0], it[1], it[2]) })
    }
}

@Composable
fun rememberRuler(initial: Int, from: Int, to: Int, key: Any? = null): RulerState = rememberSaveable(key, saver = RulerState.Saver) { RulerState(initial, from, to) }

/** Duża liczba z − i + oraz linijka przesuwana palcem: liczbę stron i stronę wybiera się bez klawiatury. */
@Composable
fun PageRuler(state: RulerState, label: String, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    state.step = with(density) { 10.dp.toPx() }
    LaunchedEffect(state) { snapshotFlow { state.value }.drop(1).collect { haptics.tick() } }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftIconButton(R.drawable.ms_remove, stringResource(R.string.one_less), { scope.launch { state.go(state.value - 1) } }, Modifier.size(56.dp), tint = scheme.onSecondaryContainer, container = scheme.secondaryContainer)
            OneLineText(state.value.toString(), numberStyle(76.sp).copy(fontFeatureSettings = "tnum"), Modifier.weight(1f).testTag("ruler_value"), align = TextAlign.Center)
            SoftIconButton(R.drawable.ms_add, stringResource(R.string.one_more), { scope.launch { state.go(state.value + 1) } }, Modifier.size(56.dp), tint = scheme.onSecondaryContainer, container = scheme.secondaryContainer)
        }
        Ticks(state, label)
    }
}

@Composable
private fun Ticks(state: RulerState, label: String) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = cappedSp(14f), color = scheme.onSurfaceVariant)
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .fillMaxWidth()
            .height(76.dp)
            .testTag("ruler")
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(state.value.toFloat(), state.from.toFloat()..state.to.toFloat(), 0)
                setProgress { scope.launch { state.go(it.roundToInt()) }; true }
            }
            .scrollable(state.scroll, Orientation.Horizontal, reverseDirection = true, flingBehavior = state.fling)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val fade = Brush.horizontalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent)
                onDrawBehind {
                    val mid = size.width / 2
                    val reach = mid / state.step
                    val first = ceil(state.position - reach).toInt().coerceAtLeast(state.from)
                    val last = floor(state.position + reach).toInt().coerceAtMost(state.to)
                    for (p in first..last) {
                        val x = mid + (p - state.position) * state.step
                        val big = p % 10 == 0
                        val wide = (if (big) 3.dp else 2.dp).toPx()
                        drawRoundRect(if (big) scheme.onSurfaceVariant else scheme.outline, Offset(x - wide / 2, 8.dp.toPx()), Size(wide, (if (big) 28.dp else 16.dp).toPx()), CornerRadius(wide / 2))
                        if (big) {
                            val text = measurer.measure(p.toString(), style)
                            drawText(text, topLeft = Offset(x - text.size.width / 2, 46.dp.toPx()))
                        }
                    }
                    drawRect(fade, blendMode = BlendMode.DstIn)
                    drawRoundRect(scheme.primary, Offset(mid - 3.dp.toPx(), 0f), Size(6.dp.toPx(), 44.dp.toPx()), CornerRadius(3.dp.toPx()))
                }
            },
    )
}
