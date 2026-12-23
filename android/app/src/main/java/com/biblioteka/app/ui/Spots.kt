@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.biblioteka.app.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.biblioteka.app.ui.components.LocalScreenScope
import com.biblioteka.app.ui.components.LocalSharedScope
import com.biblioteka.app.ui.components.MorphingScreen
import com.biblioteka.app.ui.components.Springs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** ekrany otwierane nad stroną główną. */
enum class Kind { HOME, BOOK, SESSION, FORM, SETTINGS }

/**
 * Ekran na stosie. [arg] to id książki, [from] – klucz elementu, z którego ekran wyrósł
 * (i do którego wróci), [depth] – jak głęboko leży (0 = strona główna). Ten sam mechanizm co w Finansach 1.18.
 */
data class Spot(val kind: Kind, val arg: String = "", val from: String = "", val depth: Int = 0) {
    fun encode() = listOf(kind.name, arg, from, depth.toString()).joinToString(SEP)

    companion object {
        private const val SEP = "\u001F"
        val HOME = Spot(Kind.HOME)

        fun decode(s: String): Spot? {
            val p = s.split(SEP)
            if (p.size != 4) return null
            return Spot(Kind.entries.firstOrNull { it.name == p[0] } ?: return null, p[1], p[2], p[3].toIntOrNull() ?: return null)
        }
    }
}

/** Stos otwartych ekranów; przeżywa obrót i zamknięcie procesu. */
class Spots(private val get: () -> List<String>, private val set: (List<String>) -> Unit) {
    val stack: List<Spot> get() = get().mapNotNull(Spot::decode)
    val current: Spot get() = stack.lastOrNull() ?: Spot.HOME
    val previous: Spot get() = stack.getOrNull(stack.size - 2) ?: Spot.HOME

    fun open(kind: Kind, arg: String = "", from: String = "") {
        val top = current
        if (top.kind == kind && top.arg == arg) return // podwójne dotknięcie
        set(get() + Spot(kind, arg, from, stack.size + 1).encode())
    }

    fun back() = set(get().dropLast(1))

    /** Zamyka [spot], tylko jeśli nadal jest na wierzchu (ekran w trakcie znikania nie cofa drugi raz). */
    fun close(spot: Spot) {
        if (current == spot) back()
    }

    fun home() = set(emptyList())
}

@Composable
fun rememberSpots(): Spots {
    var saved by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    return remember { Spots({ saved }, { saved = ArrayList(it) }) }
}

/** Ile milisekund przejścia pokazuje gest „wstecz”, zanim puścisz palec. */
private const val BACK_PREVIEW_MS = 120f

/**
 * Pokazuje bieżący ekran. Wyrasta on z dotkniętego elementu i tam wraca; gest „wstecz” najpierw podgląda
 * poprzedni ekran (Android 14+), a puszczenie palca kończy albo cofa ruch.
 */
@Composable
fun SpotHost(spots: Spots, content: @Composable (Spot) -> Unit) {
    val current = spots.current
    val previous = spots.previous
    val state = remember { SeekableTransitionState(current) }
    val transition = rememberTransition(state, label = "spots")
    var gesture by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    PredictiveBackHandler(enabled = current != Spot.HOME) { events ->
        try {
            events.collect {
                progress = it.progress
                gesture = true
            }
            spots.back()
        } catch (_: CancellationException) {
            // Palec wrócił na krawędź: ekran zostaje (dokańcza to efekt niżej).
        } finally {
            gesture = false
        }
    }

    if (gesture) {
        LaunchedEffect(progress) {
            val total = transition.totalDurationNanos / 1_000_000f
            state.seekTo(if (total > 0f) (progress * BACK_PREVIEW_MS / total).coerceIn(0f, 1f) else 0f, previous)
        }
    } else {
        LaunchedEffect(current) {
            if (state.currentState != current) {
                state.animateTo(current)
            } else if (state.targetState != current || state.fraction > 0f) {
                animate(state.fraction, 0f) { value, _ ->
                    this@LaunchedEffect.launch { if (value > 0f) state.seekTo(value) else state.snapTo(current) }
                }
            }
        }
    }

    val saved = rememberSaveableStateHolder()
    val remembered = remember { mutableSetOf<String>() }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        transition.AnimatedContent(
            transitionSpec = {
                val opening = targetState.depth > initialState.depth
                val enter = if (opening) fadeIn(Springs.effects()) + scaleIn(Springs.default(), initialScale = 0.94f) else EnterTransition.None
                val exit = if (opening) ExitTransition.KeepUntilTransitionsFinished else fadeOut(Springs.effects()) + scaleOut(Springs.default(), targetScale = 0.9f)
                ContentTransform(enter, exit, targetContentZIndex = targetState.depth.toFloat(), sizeTransform = null)
            },
            contentKey = { it.encode() },
        ) { spot ->
            CompositionLocalProvider(LocalSharedScope provides this@SharedTransitionLayout, LocalScreenScope provides this@AnimatedContent) {
                MorphingScreen(spot.from.ifEmpty { null }) {
                    saved.SaveableStateProvider(spot.encode()) { content(spot) }
                }
            }
        }
    }
    // Zamknięte ekrany nie trzymają stanu (otwarte ponownie zaczynają od góry).
    LaunchedEffect(spots.stack) {
        val alive = spots.stack.map { it.encode() }.toSet() + Spot.HOME.encode()
        remembered.filterNot { it in alive }.forEach { saved.removeState(it); remembered.remove(it) }
        remembered.addAll(alive)
    }
}
