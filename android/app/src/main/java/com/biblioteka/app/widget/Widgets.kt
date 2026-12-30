package com.biblioteka.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.biblioteka.app.MainActivity
import com.biblioteka.app.R
import com.biblioteka.app.app
import com.biblioteka.app.data.AppLanguage
import com.biblioteka.app.data.AppSettings
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.ThemeMode
import com.biblioteka.app.domain.current
import com.biblioteka.app.domain.lastWeek
import com.biblioteka.app.domain.year
import com.biblioteka.app.ui.Texts
import com.biblioteka.app.ui.components.coverArt
import com.biblioteka.app.ui.components.coverColors
import com.biblioteka.app.ui.theme.BookColors
import com.biblioteka.app.ui.theme.schemeFor
import java.time.LocalDate
import kotlin.math.max

/**
 * Cztery widżety na ekran główny, zwykłe RemoteViews (bez dodatkowej biblioteki i bez uprawnień).
 * Odświeżają się po każdym zapisie książek i co pół godziny (nowy dzień).
 */
object Widgets {
    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        listOf(NowWidget::class.java, GoalWidget::class.java, ReadWidget::class.java, WeekWidget::class.java).forEach { type ->
            val ids = manager.getAppWidgetIds(ComponentName(context, type))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, type).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}

/** Kolor w widżecie: zasób z tapety, zasób czarno-biały i ten sam kolor z motywu aplikacji (gdy motyw jest wymuszony). */
enum class Role(val dynamic: Int, val mono: Int, val of: (ColorScheme) -> Color) {
    CARD(R.color.widget_card, R.color.widget_mono_card, { it.surfaceContainer }),
    ON_CARD(R.color.widget_on_card, R.color.widget_mono_on_card, { it.onSurface }),
    MUTED(R.color.widget_muted, R.color.widget_mono_muted, { it.onSurfaceVariant }),
    PRIMARY(R.color.widget_primary, R.color.widget_mono_primary, { it.primary }),
    ON_PRIMARY(R.color.widget_on_primary, R.color.widget_mono_on_primary, { it.onPrimary }),
    GOAL(R.color.widget_goal, R.color.widget_mono_goal, { it.primaryContainer }),
    ON_GOAL(R.color.widget_on_goal, R.color.widget_mono_on_goal, { it.onPrimaryContainer }),
    BAR(R.color.widget_bar, R.color.widget_mono_bar, { lerp(it.secondaryContainer, it.primary, 0.14f) }),
}

/** Rysuje jeden widżet: teksty w języku aplikacji, kolory z tapety, czarno-białe albo wymuszony motyw. */
class Painter(base: Context, private val settings: AppSettings) {
    val context: Context = AppLanguage.wrap(base)
    val texts = Texts(context.resources)
    private val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> night
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    private val scheme = schemeFor(settings.mono, dark, context)
    private val density = context.resources.displayMetrics.density

    private fun RemoteViews.color(id: Int, method: String, role: Role) {
        if (settings.theme == ThemeMode.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Zasób rozwiązuje launcher, więc zmiana tapety i tryb nocny działają bez odświeżania widżetu.
            setColor(id, method, if (settings.mono) role.mono else role.dynamic)
        } else {
            setInt(id, method, role.of(scheme).toArgb())
        }
    }

    private fun RemoteViews.tint(id: Int, role: Role) = color(id, "setColorFilter", role)
    private fun RemoteViews.ink(id: Int, role: Role) = color(id, "setTextColor", role)

    private fun RemoteViews.opens(id: Int, read: Boolean) = setOnClickPendingIntent(
        id,
        PendingIntent.getActivity(
            context, if (read) 1 else 0,
            Intent(context, MainActivity::class.java).setAction(if (read) MainActivity.ACTION_READ else Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ),
    )

    fun now(books: List<Book>): RemoteViews = RemoteViews(context.packageName, R.layout.widget_now).apply {
        val book = books.current()
        tint(R.id.back, Role.CARD)
        ink(R.id.empty, Role.ON_CARD)
        opens(android.R.id.background, read = false)
        setViewVisibility(R.id.content, if (book != null) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.empty, if (book == null) View.VISIBLE else View.GONE)
        if (book == null) return@apply
        setImageViewBitmap(R.id.cover, cover(book))
        setTextViewText(R.id.title, book.title)
        setTextViewText(R.id.author, book.author)
        setViewVisibility(R.id.author, if (book.author.isBlank()) View.GONE else View.VISIBLE)
        setTextViewText(R.id.page, texts.line(book).let { if (book.pages > 0) context.getString(R.string.widget_page_of, book.page, book.pages) else context.getString(R.string.widget_page, book.page) })
        val progress = book.progress
        setViewVisibility(R.id.progress, if (progress == null) View.GONE else View.VISIBLE)
        if (progress != null) {
            setImageViewBitmap(R.id.track, line(1f))
            setImageViewBitmap(R.id.done, line(progress.coerceAtLeast(0.03f)))
        }
        ink(R.id.title, Role.ON_CARD)
        ink(R.id.author, Role.MUTED)
        ink(R.id.page, Role.ON_CARD)
        tint(R.id.track, Role.BAR)
        tint(R.id.done, Role.PRIMARY)
        tint(R.id.pill, Role.PRIMARY)
        tint(R.id.play, Role.ON_PRIMARY)
        ink(R.id.read_text, Role.ON_PRIMARY)
        setTextViewText(R.id.read_text, context.getString(R.string.read))
        opens(R.id.read, read = true)
    }

    fun goal(books: List<Book>, today: LocalDate): RemoteViews = RemoteViews(context.packageName, R.layout.widget_goal).apply {
        val n = books.year(today.year).books.size
        val under = if (settings.goalOn) context.resources.getQuantityString(R.plurals.widget_of_goal, settings.goal, settings.goal) else context.resources.getQuantityString(R.plurals.books_word, n)
        tint(R.id.back, Role.GOAL)
        setImageViewBitmap(R.id.count, number(n.toString()))
        tint(R.id.count, Role.ON_GOAL)
        setTextViewText(R.id.of, under)
        ink(R.id.of, Role.ON_GOAL)
        setContentDescription(android.R.id.background, "$n $under")
        opens(android.R.id.background, read = false)
    }

    fun read(books: List<Book>): RemoteViews = RemoteViews(context.packageName, R.layout.widget_read).apply {
        val book = books.current()
        tint(R.id.back, Role.PRIMARY)
        tint(R.id.play, Role.ON_PRIMARY)
        ink(R.id.read_text, Role.ON_PRIMARY)
        ink(R.id.title, Role.ON_PRIMARY)
        setTextViewText(R.id.read_text, context.getString(R.string.read))
        setTextViewText(R.id.title, book?.title ?: context.getString(R.string.widget_choose))
        opens(android.R.id.background, read = book != null)
    }

    fun week(books: List<Book>, today: LocalDate): RemoteViews = RemoteViews(context.packageName, R.layout.widget_week).apply {
        val week = books.lastWeek(today)
        tint(R.id.back, Role.CARD)
        ink(R.id.title, Role.ON_CARD)
        ink(R.id.sum, Role.ON_CARD)
        setTextViewText(R.id.title, context.getString(R.string.last_7_days))
        setTextViewText(R.id.sum, texts.time(week.sumOf { it.minutes }))
        val minutes = week.map { it.minutes }
        setImageViewBitmap(R.id.bars, bars(minutes, 0..5))
        setImageViewBitmap(R.id.today, bars(minutes, 6..6))
        tint(R.id.bars, Role.BAR)
        tint(R.id.today, Role.PRIMARY)
        DAYS.forEachIndexed { i, id ->
            setTextViewText(id, texts.weekday(week[i].date))
            ink(id, if (i == 6) Role.ON_CARD else Role.MUTED)
        }
        setContentDescription(R.id.bars, week.joinToString { "${texts.weekdayName(it.date)}: ${texts.time(it.minutes)}" })
        opens(android.R.id.background, read = false)
    }

    // --- Rysunki: białe na przezroczystym, kolor nadaje launcher ---

    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

    private fun line(part: Float): Bitmap = Bitmap.createBitmap(600, 24, Bitmap.Config.ARGB_8888).also { Canvas(it).drawRoundRect(RectF(0f, 0f, 600 * part, 24f), 12f, 12f, white) }

    private fun bars(minutes: List<Int>, which: IntRange): Bitmap {
        val w = 1050
        val h = 330
        val most = max(30, minutes.max())
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b)
            val one = w / 7f
            for (i in which) {
                val tall = 26f + (h - 26f) * minutes[i] / most
                c.drawRoundRect(RectF(one * i + 9, h - tall, one * (i + 1) - 9, h.toFloat()), 36f.coerceAtMost(tall / 2), 36f.coerceAtMost(tall / 2), white)
            }
        }
    }

    /** Zaokrąglone cyfry aplikacji: RemoteViews nie umie użyć jej czcionki, więc liczba jest obrazkiem. */
    private fun number(text: String): Bitmap {
        val paint = Paint(white).apply {
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_round)
            textSize = 200f
            letterSpacing = -0.03f
        }
        val r = android.graphics.Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        return Bitmap.createBitmap(r.width() + 8, r.height() + 8, Bitmap.Config.ARGB_8888).also { Canvas(it).drawText(text, 4f - r.left, 4f - r.top, paint) }
    }

    fun cover(book: Book): Bitmap {
        val w = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 120f, context.resources.displayMetrics).toInt().coerceAtMost(400)
        val size = Size(w.toFloat(), w * 1.5f)
        val image = ImageBitmap(w, (w * 1.5f).toInt())
        val photo = book.cover?.let { context.app.library.covers.load(it) }
        val measure = Density(density, 1f)
        val outline = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, androidx.compose.ui.geometry.CornerRadius(w * 0.04f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))) }
        CanvasDrawScope().draw(measure, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), size) {
            clipPath(outline) {
                if (photo != null) {
                    val k = max(size.width / photo.width, size.height / photo.height)
                    val dx = (size.width - photo.width * k) / 2
                    val dy = (size.height - photo.height * k) / 2
                    drawIntoCanvas { it.nativeCanvas.drawBitmap(photo, null, RectF(dx, dy, dx + photo.width * k, dy + photo.height * k), Paint(Paint.FILTER_BITMAP_FLAG)) }
                } else {
                    val art = coverArt(book.title, book.author, size, coverColors(book.title, book.author, BookColors(scheme, dark, settings.mono)), measure, TextMeasurer(createFontFamilyResolver(context), measure, LayoutDirection.Ltr))
                    with(art) { paint() }
                }
            }
        }
        return image.asAndroidBitmap()
    }

    companion object {
        val DAYS = listOf(R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6)
    }
}

abstract class BaseWidget(private val draw: Painter.(List<Book>, LocalDate) -> RemoteViews) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.app
        val views = Painter(context, app.settings.settings.value).draw(app.library.books.value, LocalDate.now())
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}

class NowWidget : BaseWidget({ books, _ -> now(books) })
class GoalWidget : BaseWidget({ books, today -> goal(books, today) })
class ReadWidget : BaseWidget({ books, _ -> read(books) })
class WeekWidget : BaseWidget({ books, today -> week(books, today) })
