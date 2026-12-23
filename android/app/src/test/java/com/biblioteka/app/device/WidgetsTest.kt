package com.biblioteka.app.device

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.biblioteka.app.MainActivity
import com.biblioteka.app.R
import com.biblioteka.app.Sample
import com.biblioteka.app.data.AppSettings
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.data.ThemeMode
import com.biblioteka.app.widget.Painter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Cztery widżety złożone tak, jak zrobi to launcher: teksty, przyciski i zrzuty (build/shots). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-w411dp-h914dp-xhdpi")
class WidgetsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val sizes = mapOf("now" to (364 to 172), "goal" to (172 to 172), "read" to (172 to 172), "week" to (364 to 172))

    private fun make(kind: String, books: List<Book>, settings: AppSettings, scale: Float = 1f): View {
        val p = Painter(context, settings)
        val views = when (kind) {
            "now" -> p.now(books)
            "goal" -> p.goal(books, Sample.today)
            "read" -> p.read(books)
            else -> p.week(books, Sample.today)
        }
        val (w, h) = sizes.getValue(kind).let { (a, b) -> (a * 2 * scale).toInt() to (b * 2 * scale).toInt() }
        val box = FrameLayout(context)
        val v = views.apply(context, box)
        box.addView(v)
        repeat(2) {
            box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            box.layout(0, 0, w, h)
        }
        return box
    }

    /** Obrazki do wyboru widżetu (res/drawable-nodpi/widget_*_preview.png) robi ten sam kod, który rysuje widżety. */
    @Test fun previews() {
        for (kind in sizes.keys) shot("widget_${kind}_preview", make(kind, Sample.books, AppSettings(theme = ThemeMode.LIGHT)), Color.TRANSPARENT)
    }

    private fun shot(name: String, v: View, back: Int = Color.rgb(120, 130, 140)) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b).apply { drawColor(back) })
        File("build/shots").mkdirs()
        File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun texts(v: View): List<String> = when {
        v.visibility != View.VISIBLE -> emptyList()
        v is TextView -> listOf(v.text.toString())
        v is android.view.ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }.filter { it.isNotEmpty() }

    /** Tekst, który nie mieści się w swoim polu (ucięty z dołu albo z boku). */
    private fun cut(v: View): List<String> = when {
        v.visibility != View.VISIBLE -> emptyList()
        v is TextView -> v.layout?.let { l -> if (l.height > v.height + 1 || (l.lineCount > 0 && l.getEllipsisCount(l.lineCount - 1) > 0 && v.id != R.id.title)) listOf("${v.text} ${l.height}>${v.height}") else emptyList() } ?: listOf("bez układu: ${v.text}")
        v is android.view.ViewGroup -> (0 until v.childCount).flatMap { cut(v.getChildAt(it)) }
        else -> emptyList()
    }

    private val looks = mapOf(
        "color" to AppSettings(), "light" to AppSettings(theme = ThemeMode.LIGHT), "dark" to AppSettings(theme = ThemeMode.DARK),
        "mono" to AppSettings(mono = true, theme = ThemeMode.LIGHT), "monodark" to AppSettings(mono = true, theme = ThemeMode.DARK),
    )

    @Test fun everyWidgetInEveryLook() {
        for ((look, s) in looks) for (kind in sizes.keys) shot("widget_${kind}_$look", make(kind, Sample.books, s))
    }

    @Test @Config(qualifiers = "pl-w411dp-h914dp-night-xhdpi") fun nightFollowsThePhone() {
        for (kind in sizes.keys) {
            shot("widget_${kind}_night", make(kind, Sample.books, AppSettings()))
            shot("widget_${kind}_mononight", make(kind, Sample.books, AppSettings(mono = true)))
        }
    }

    @Test fun theyShowTheBookTheGoalAndTheWeek() {
        val now = texts(make("now", Sample.books, AppSettings()))
        assertEquals(listOf("Lalka", "Bolesław Prus", "strona 214 z 680", "Czytaj"), now)
        assertEquals(listOf("z 12 książek"), texts(make("goal", Sample.books, AppSettings())))
        assertEquals(listOf("książek"), texts(make("goal", Sample.books, AppSettings(goalOn = false))))
        assertEquals(listOf("Czytaj", "Lalka"), texts(make("read", Sample.books, AppSettings())))
        assertEquals(listOf("Ostatnie 7 dni", "3\u00A0godz. 50\u00A0min", "cz", "pt", "so", "nd", "pn", "wt", "śr"), texts(make("week", Sample.books, AppSettings())))
    }

    @Test fun withoutABookTheyInviteToChooseOne() {
        val none = Sample.books.filter { it.shelf != Shelf.READING }
        assertEquals(listOf("Nic teraz nie czytasz"), texts(make("now", none, AppSettings())))
        assertEquals(listOf("Czytaj", "Wybierz książkę"), texts(make("read", none, AppSettings())))
        make("week", emptyList(), AppSettings())
        make("goal", emptyList(), AppSettings())
        shot("widget_now_empty", make("now", none, AppSettings()))
        // Bez liczby stron nie ma paska postępu.
        assertEquals("strona 41", texts(make("now", Sample.books.filter { it.id == "stara" }, AppSettings()))[2])
    }

    @Test fun nothingIsCutWithLargeText() {
        for (font in listOf(1f, 1.15f, 1.3f)) {
            org.robolectric.RuntimeEnvironment.setFontScale(font)
            for (kind in sizes.keys) {
                val v = make(kind, Sample.books, AppSettings())
                shot("widget_${kind}_font$font", v)
                assertEquals("$kind, czcionka $font", emptyList<String>(), cut(v))
            }
        }
    }

    @Test fun theButtonsOpenReadingOrTheApp() {
        val v = make("now", Sample.books, AppSettings())
        v.findViewById<View>(R.id.read).performClick()
        assertEquals(MainActivity.ACTION_READ, shadowOf(context).nextStartedActivity.action)
        v.findViewById<View>(android.R.id.background).performClick()
        assertEquals("android.intent.action.MAIN", shadowOf(context).nextStartedActivity.action)
        make("read", Sample.books, AppSettings()).findViewById<View>(android.R.id.background).performClick()
        assertEquals(MainActivity.ACTION_READ, shadowOf(context).nextStartedActivity.action)
        assertTrue(shadowOf(context).nextStartedActivity == null)
    }
}
