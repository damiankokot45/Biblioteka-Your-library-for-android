package com.biblioteka.app.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Kształty Material 3 Expressive jako promień w funkcji kąta (1 = brzeg pola). Dzięki temu każdy przechodzi w każdy
 * przez zwykłe mieszanie promieni, bez dodatkowej biblioteki. Te same wzory są w demie i w widżetach (`shape_*.xml`).
 */
enum class Blob {
    CIRCLE, COOKIE, CLOVER, SUN, FLOWER, SQUARE;

    fun radius(a: Float): Float = when (this) {
        CIRCLE -> 1f
        COOKIE -> 0.95f + 0.05f * cos(9 * a)
        CLOVER -> 0.9f + 0.1f * cos(4 * a)
        SUN -> 0.92f + 0.08f * cos(12 * a)
        FLOWER -> 0.94f + 0.06f * cos(6 * a)
        SQUARE -> 0.97f / (abs(cos(a)).pow(5) + abs(sin(a)).pow(5)).pow(0.2f) // nie wychodzi poza kwadrat pola
    }
}

/** Dopisuje do [this] zamkniętą krzywą o promieniu [r]·radius(kąt). */
fun Path.addPolar(center: Offset, r: Float, turn: Float = 0f, steps: Int = 120, radius: (Float) -> Float) {
    for (i in 0..steps) {
        val a = (2 * PI * i / steps).toFloat()
        val q = r * radius(a)
        val x = center.x + q * cos(a + turn)
        val y = center.y + q * sin(a + turn)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** [from] w drodze do [to]; [turn] w stopniach obraca obrys (ikona w środku stoi). */
class BlobShape(private val from: Blob, private val to: Blob = from, private val progress: Float = 0f, private val turn: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = progress.coerceIn(0f, 1f)
        val path = Path().apply {
            addPolar(Offset(size.width / 2, size.height / 2), min(size.width, size.height) / 2, turn * PI.toFloat() / 180f) { a ->
                if (p == 0f) from.radius(a) else from.radius(a) * (1 - p) + to.radius(a) * p
            }
        }
        return Outline.Generic(path)
    }
}
