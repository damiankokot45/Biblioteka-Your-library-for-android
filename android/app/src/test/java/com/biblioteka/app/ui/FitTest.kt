package com.biblioteka.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.biblioteka.app.Sample
import com.biblioteka.app.data.AppSettings
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.data.ThemeMode
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Czy wszystko się MIEŚCI (telefon właściciela pokazuje tekst ok. 1,2× większy). Każdy ekran i arkusz, czcionka 1,0 / 1,15 /
 * 1,3, szerokość 411 i 360 dp i najdłuższe słowa (niemiecki), na bardzo wysokim ekranie, więc widać całą stronę.
 * Błąd = słowo złamane w środku, ucięcie „…”, tekst wystający poza pole albo ekran, czarny tekst w ciemnym motywie.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-w411dp-h3000dp-mdpi")
class FitTest(private val screen: String, private val font: Float) {
    @get:org.junit.Rule val rule = createAndroidComposeRule<ComponentActivity>()

    companion object {
        private val SCREENS = listOf("czytam", "czytam-pusto", "polki", "polki-lista", "rok", "ksiazka", "ksiazka-przeczytana", "czytanie", "formularz", "ustawienia", "ustawienia-kopia", "arkusz-strony", "arkusz-skonczona", "komunikat")

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun data(): List<Array<Any>> = SCREENS.flatMap { s -> listOf(1f, 1.15f, 1.3f).map { arrayOf<Any>(s, it) } }
    }

    private fun check(where: String) {
        RuntimeEnvironment.setFontScale(font)
        val books = Sample.books.map { if (it.id == "lalka") it.copy(title = "Przedwiośnie Nieprawdopodobnych Konstantynopolitańczyków", page = 1214, pages = 1680) else it }
        val vm = rule.start(if (screen == "czytam-pusto") books.filter { it.shelf == Shelf.READ } else books, AppSettings(mono = true, theme = ThemeMode.DARK))
        fun tag(t: String) = rule.onNodeWithTag(t).performClick()
        val settings = vm.now()
        when (screen) {
            "polki" -> tag("tab1")
            "polki-lista" -> { tag("tab1"); rule.runOnIdle { }; rule.onNodeWithTag("choice1").performClick() }
            "rok" -> tag("tab2")
            "ksiazka" -> rule.onNodeWithTag("now:lalka").performClick()
            "ksiazka-przeczytana" -> { tag("tab1"); rule.waitForIdle(); tag("shelf:rozm") }
            "czytanie" -> {
                AppViewModel.clock = { settings - 135 * 60_000 }
                rule.runOnUiThread { vm.openSession.value = "lalka" }
                rule.waitForIdle()
                AppViewModel.clock = { settings }
                rule.runOnUiThread { vm.pause() }
            }
            "formularz" -> tag("add")
            "ustawienia" -> tag("settings")
            "ustawienia-kopia" -> { tag("settings"); rule.waitForIdle(); tag("link:${com.biblioteka.app.R.drawable.ms_upload}") }
            "arkusz-strony" -> rule.runOnUiThread { vm.sheet.value = Sheet.Page("lalka", 200) }
            "arkusz-skonczona" -> rule.runOnUiThread { vm.setPage("lalka", 1680, 200, true) }
            "komunikat" -> rule.runOnUiThread { vm.move("lalka", Shelf.READ) }
        }
        rule.waitForIdle()
        File("build/shots").mkdirs()
        captureScreenRoboImage("build/shots/fit_${screen}_${where}_$font.png")
        val problems = problems()
        assertTrue("$screen, $where, czcionka $font:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun problems(): List<String> {
        val found = mutableListOf<String>()
        val wide = rule.onAllNodes(isRoot()).fetchSemanticsNodes().maxOf { it.size.width }
        val nodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("za mało tekstów (${nodes.size})", nodes.size > 3)
        nodes.forEach { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val r = results.firstOrNull() ?: return@forEach
            val text = r.layoutInput.text.text
            if (text.isBlank() || node.boundsInRoot.isEmpty) return@forEach
            for (line in 1 until r.lineCount) {
                val s = r.getLineStart(line)
                if (s in 1 until text.length && text[s - 1].isLetterOrDigit() && text[s].isLetterOrDigit()) found += "słowo złamane w środku: „$text”"
            }
            if (r.layoutInput.style.color == androidx.compose.ui.graphics.Color.Black) found += "czarny tekst w ciemnym motywie: „$text”"
            if (r.lineCount > 0 && r.isLineEllipsized(r.lineCount - 1)) found += "ucięte („…”): „$text”"
            if (r.lineCount == 1 && r.multiParagraph.intrinsics.maxIntrinsicWidth > node.size.width + 2) found += "nie mieści się w polu: „$text”"
            val shown = node.boundsInRoot
            if (shown.width + 2 < node.size.width || shown.height + 2 < node.size.height) found += "obcięte przez pole: „$text” ${shown.width}×${shown.height} z ${node.size}"
            for (line in 0 until r.lineCount) if (r.getLineRight(line) - r.getLineLeft(line) > node.size.width + 2) found += "szersze niż pole: „$text”"
            if (node.positionInRoot.x < 0 || node.positionInRoot.x + node.size.width > wide + 1) found += "poza ekranem: „$text”"
        }
        return found
    }

    @Test fun wide() = check("411")
    @Test @Config(qualifiers = "pl-w360dp-h3000dp-mdpi") fun narrow() = check("360")
    @Test @Config(qualifiers = "de-w360dp-h3000dp-mdpi") fun german() = check("de360")
}
