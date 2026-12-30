package com.biblioteka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.biblioteka.app.ui.theme.LocalLook
import com.biblioteka.app.ui.theme.OnHead

/** Wysokość paska z tytułem nad zakładkami. */
val BAR = 64.dp

/** Promień rogów czarnej części. */
private val ROUND = 36.dp

/** Szara góra zakładki. Zaraz po niej idzie [SheetTop], a potem już zwykła treść na czarnym. */
@Composable
fun Head(modifier: Modifier = Modifier, side: Dp = 16.dp, bottom: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) = OnHead {
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding().padding(top = BAR, start = side, end = side, bottom = bottom), content = content)
}

/**
 * Cała góra zakładki jako pierwszy element listy, która ma boczne odstępy [side]: nagłówek od krawędzi do krawędzi i pod nim
 * początek czarnej części. [gap] = odstęp między elementami listy, wliczony w miejsce nad pierwszą rzeczą.
 */
@Composable
fun TabHead(side: Dp = 14.dp, gap: Dp = 0.dp, bottom: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.layout { measurable, constraints ->
        val more = side.roundToPx()
        val wide = constraints.maxWidth + 2 * more
        val p = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
        layout(constraints.maxWidth, p.height) { p.place(-more, 0) }
    },
) {
    Head(side = side, bottom = bottom, content = content)
    SheetTop(26.dp - gap)
}

/** Zaokrąglony początek czarnej części: [height] to odstęp do pierwszej rzeczy na niej. */
@Composable
fun SheetTop(height: Dp = 26.dp) {
    val gray = LocalLook.current.head.surface
    val black = MaterialTheme.colorScheme.surface
    Spacer(
        Modifier.fillMaxWidth().height(height).drawBehind {
            drawRect(black, size = Size(size.width, ROUND.toPx()))
            corners(gray, 0f)
        },
    )
}

/**
 * Nieruchomy pasek z tytułem. Rysuje pod sobą rogi czarnej części, więc po przewinięciu góra zostaje szara,
 * a treść chowa się pod nią jak pod okrągłą krawędź. Dotknięcie paska nie trafia w to, co się pod nim schowało.
 */
@Composable
fun HeadBar(modifier: Modifier = Modifier, end: Dp = 8.dp, content: @Composable RowScope.() -> Unit) = OnHead {
    val gray = MaterialTheme.colorScheme.surface
    Row(
        modifier.fillMaxWidth().drawBehind {
            drawRect(gray)
            corners(gray, size.height)
        }.pointerInput(Unit) {}.statusBarsPadding().height(BAR).padding(start = 20.dp, end = end),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Dwa szare rogi od [top] w dół, wycięte promieniem [ROUND]. */
private fun DrawScope.corners(gray: Color, top: Float) {
    val r = ROUND.toPx()
    drawPath(
        Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset(0f, top), Size(size.width, r)))
            addRoundRect(RoundRect(Rect(Offset(0f, top), Size(size.width, r)), topLeft = CornerRadius(r), topRight = CornerRadius(r)))
        },
        gray,
    )
}

/** Postęp i fala: na szarej górze ciemny atrament, wszędzie indziej mocny kolor tapety. */
@Composable
fun waveInk(): Color = with(MaterialTheme.colorScheme) { if (surface == LocalLook.current.head.surface) onSurface else primary }
