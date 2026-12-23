package com.biblioteka.app.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.R
import com.biblioteka.app.data.Book
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Spots
import com.biblioteka.app.ui.components.BookCover
import com.biblioteka.app.ui.components.GrowButton
import com.biblioteka.app.ui.components.Paper
import com.biblioteka.app.ui.components.RollingNumber
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.components.WholeWords
import com.biblioteka.app.ui.components.rememberHaptics
import com.biblioteka.app.ui.texts
import com.biblioteka.app.ui.theme.Blob
import com.biblioteka.app.ui.theme.LocalLook
import com.biblioteka.app.ui.theme.addPolar
import com.biblioteka.app.ui.theme.numberStyle
import kotlin.math.PI

/** Trwa czytanie: jeden zegar i dwa przyciski. Wyjście gestem „wstecz” nie przerywa zegara, krzyżyk kończy bez zapisu. */
@Composable
fun SessionScreen(book: Book, vm: AppViewModel, spots: Spots, onStop: () -> Unit) {
    val look = LocalLook.current
    val running by vm.running.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val paused = running?.paused == true
    var minutes by remember { mutableIntStateOf(running?.minutes(vm.now()) ?: 0) }
    LaunchedEffect(running) {
        while (true) {
            running?.let { minutes = it.minutes(vm.now()) }
            kotlinx.coroutines.delay(500)
        }
    }
    LightBars(look.dark)
    val soft = look.onNight.copy(alpha = 0.18f).compositeOver(look.night)
    Paper(look.night, look.onNight) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("session"), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp)) {
                SoftIconButton(R.drawable.ms_close, stringResource(R.string.close_unsaved), { spots.home(); vm.discard() })
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val size = min(330.dp, min(maxHeight * 0.94f, maxWidth * 0.86f))
                Living(!paused, look.onNight.copy(alpha = 0.14f).compositeOver(look.night), Modifier.size(size))
                BookCover(book, Modifier.width(size * 0.4f))
            }
            WholeWords(book.title, MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center), Modifier.padding(horizontal = 24.dp))
            Text(stringResource(R.string.from_page, book.page), style = MaterialTheme.typography.bodyLarge, color = look.onNight.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 4.dp, start = 16.dp, end = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val hours = minutes / 60
                if (hours > 0) {
                    RollingNumber(hours.toString(), numberStyle(84.sp), Modifier.alignByBaseline())
                    Text(stringResource(R.string.h), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.alignByBaseline())
                }
                RollingNumber((minutes % 60).toString(), numberStyle(if (hours > 0) 84.sp else 104.sp), Modifier.alignByBaseline().testTag("minutes"))
                Text(stringResource(R.string.min), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.alignByBaseline())
            }
            Text(stringResource(if (paused) R.string.paused else R.string.you_read), style = MaterialTheme.typography.bodyLarge, color = look.onNight.copy(alpha = 0.85f))
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GrowButton(stringResource(if (paused) R.string.resume else R.string.pause), { haptics.confirm(); if (paused) vm.resume() else vm.pause() }, icon = if (paused) R.drawable.ms_play_arrow_fill else R.drawable.ms_pause_fill, colors = soft to look.onNight, height = 72.dp)
                GrowButton(stringResource(R.string.finish), { haptics.confirm(); onStop() }, Modifier.testTag("stop"), icon = R.drawable.ms_stop_fill, colors = look.onNight to look.night, height = 72.dp)
            }
        }
    }
}

/** Kształt za okładką: powoli się obraca i przechodzi w kolejne kształty, a w pauzie zastyga. */
@Composable
private fun Living(moving: Boolean, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    var turn by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        var last = -1L
        while (moving) withInfiniteAnimationFrameMillis { now ->
            if (last >= 0) turn += (now - last) / 6000f
            last = now
        }
    }
    val shapes = listOf(Blob.COOKIE, Blob.FLOWER, Blob.SUN, Blob.CLOVER)
    Box(
        modifier.drawBehind {
            val at = turn.toInt()
            val k = (turn - at).let { it * it * (3 - 2 * it) }
            val a = shapes[at % 4]
            val b = shapes[(at + 1) % 4]
            drawPath(Path().apply { addPolar(Offset(size.width / 2, size.height / 2), size.minDimension / 2, turn * PI.toFloat() / 2) { a.radius(it) * (1 - k) + b.radius(it) * k } }, color)
        },
    )
}

/** Ekran czytania jest ciemny także w jasnym motywie: ikony na pasku stanu muszą być wtedy jasne. */
@Composable
private fun LightBars(dark: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(dark) {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
}
