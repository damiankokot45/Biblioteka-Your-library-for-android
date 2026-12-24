package com.biblioteka.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.biblioteka.app.Sample
import com.biblioteka.app.data.Book
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.data.ThemeMode
import com.biblioteka.app.data.AppSettings
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Cała aplikacja klikana palcem: czytanie, półki, dodawanie, ocena, cofanie, ustawienia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-w411dp-h914dp-mdpi")
class AppFlowTest {
    @get:org.junit.Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun click(text: String) = rule.onNodeWithText(text).performClick()
    private fun tag(tag: String) = rule.onNodeWithTag(tag)
    private fun book(vm: AppViewModel, id: String): Book = vm.books.value.first { it.id == id }
    private fun shown(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    @Test fun readingFromStartToTheNewPage() {
        val vm = rule.start()
        tag("read").performClick()
        rule.waitText("od strony 214")
        AppViewModel.clock = { Sample.now + 35 * 60_000 }
        tag("stop").performClick()
        rule.waitText("Na której stronie kończysz?")
        rule.onNodeWithText("Lalka, 35\u00A0min").assertIsDisplayed()
        repeat(3) { rule.onNodeWithContentDescription("O jedną więcej").performClick() }
        rule.waitText("3 strony dalej niż poprzednio")
        tag("save_page").performClick()
        rule.waitText("Zapisano stronę 217")
        assertEquals(217, book(vm, "lalka").page)
        assertEquals(35, book(vm, "lalka").sessions.last().minutes)
        click("Cofnij")
        rule.waitText("Na której stronie kończysz?")
        assertEquals(214, book(vm, "lalka").page)
    }

    @Test fun theBackGestureKeepsTheTimerRunning() {
        val vm = rule.start()
        tag("read").performClick()
        rule.waitText("od strony 214")
        AppViewModel.clock = { Sample.now + 12 * 60_000 }
        rule.systemBack()
        rule.waitText("Czytasz: 12\u00A0min")
        assertEquals("lalka", vm.running.value?.bookId)
        tag("read").performClick()
        rule.waitText("od strony 214")
        rule.onNodeWithContentDescription("Zamknij bez zapisu").performClick()
        rule.waitText("Nie zapisano czasu czytania")
        assertNull(vm.running.value)
        click("Cofnij")
        rule.waitText("od strony 214")
        assertEquals(12, vm.running.value?.minutes(vm.now()))
    }

    @Test fun theRulerFollowsTheFinger() {
        val vm = rule.start()
        click("Zmień stronę")
        rule.waitText("Na której stronie jesteś?")
        tag("ruler").performTouchInput { down(center); moveBy(Offset(-120f, 0f), 200); moveBy(Offset(0f, 0f), 200); up() }
        rule.waitText("dalej niż poprzednio")
        tag("save_page").performClick()
        rule.waitText("Zapisano stronę")
        assertTrue(book(vm, "lalka").page in 215..240)
    }

    @Test fun finishingABookAsksForStars() {
        val vm = rule.start()
        click("Zmień stronę")
        rule.waitText("Na której stronie jesteś?")
        tag("last").performClick()
        rule.waitText("Skończona: Lalka")
        rule.waitText("To 9. książka w tym roku")
        tag("star4").performClick()
        tag("done").performClick()
        rule.gone("Skończona: Lalka")
        assertEquals(4, book(vm, "lalka").rating)
        assertEquals(Shelf.READ, book(vm, "lalka").shelf)
        rule.waitText("Solaris")
    }

    @Test fun aBookWithoutPagesAsksForThem() {
        val vm = rule.start(Sample.books.filter { it.id == "stara" })
        click("Podaj liczbę stron")
        rule.waitText("Ile stron ma książka?")
        tag("save_pages").performClick()
        rule.waitText("z 300 stron")
        assertEquals(300, book(vm, "stara").pages)
    }

    @Test fun swipingTheCoversChangesTheBook() {
        val vm = rule.start()
        tag("carousel").performTouchInput { swipeLeft(centerX + 60, centerX - 90, durationMillis = 300) }
        rule.waitText("z 340 stron")
        assertEquals("solaris", vm.chosen.value)
        click("Zmień stronę")
        rule.waitText("Na której stronie jesteś?")
        assertEquals(Sheet.Page("solaris"), vm.sheet.value)
    }

    @Test fun aBookGoesToAnotherShelfUnderTheFinger() {
        val vm = rule.start()
        tag("tab1").performClick()
        rule.waitForIdle()
        val from = tag("shelf:solaris").fetchSemanticsNode().boundsInRoot
        val to = tag("shelf:mis").fetchSemanticsNode().boundsInRoot
        tag("shelves").performTouchInput {
            down(from.center)
            advanceEventTime(700)
            moveBy(Offset(5f, 5f))
        }
        rule.waitForIdle()
        tag("dragged").assertExists()
        java.io.File("build/shots").mkdirs()
        captureScreenRoboImage("build/shots/7_przenoszenie.png")
        tag("shelves").performTouchInput { moveTo(Offset(to.left + 10, to.center.y), 200); up() }
        rule.waitText("Solaris stoi teraz na półce „W kolejce”")
        assertEquals(listOf("rok", "chlopi", "solaris", "mis", "wehikul", "maly"), vm.books.value.filter { it.shelf == Shelf.TO_READ }.map { it.id })
        click("Cofnij")
        rule.waitForIdle()
        assertEquals(Sample.books, vm.books.value)
    }

    @Test fun aLongPressAloneDoesNotOpenOrMoveTheBook() {
        val vm = rule.start()
        tag("tab1").performClick()
        rule.waitForIdle()
        val at = tag("shelf:rok").fetchSemanticsNode().boundsInRoot.center
        tag("shelves").performTouchInput { down(at); advanceEventTime(800); up() }
        rule.waitForIdle()
        assertEquals(Sample.books, vm.books.value)
        tag("shelves").assertExists()
        assertNull(vm.snack.value)
    }

    @Test fun searchingShowsAListAndTheCrossClearsIt() {
        rule.start()
        tag("tab1").performClick()
        tag("search").performTextInput("lem")
        rule.waitText("Cyberiada")
        rule.gone("Rok 1984")
        rule.onNodeWithContentDescription("Wyczyść").performClick()
        rule.waitUntil(5_000) { shown("shelf:rok") }
        tag("search").performTextInput("qqq")
        rule.waitText("Nie ma takiej książki")
    }

    @Test fun addingABook() {
        val vm = rule.start()
        tag("tab1").performClick()
        tag("add").performClick()
        rule.waitText("Nowa książka")
        tag("save").assertIsNotEnabled()
        tag("title").performTextInput("Eden")
        tag("author").performTextInput("lem")
        click("Stanisław Lem") // podpowiedź z własnych książek
        tag("save").performClick()
        rule.waitText("Dodano: Eden")
        val b = vm.books.value.first()
        assertEquals(listOf("Eden", "Stanisław Lem", Shelf.TO_READ, 300), listOf(b.title, b.author, b.shelf, b.pages))
        click("Cofnij")
        rule.waitForIdle()
        assertEquals(Sample.books, vm.books.value)
    }

    @Test fun anUnfinishedFormSurvivesRotation() {
        rule.start()
        tag("add").performClick()
        rule.waitText("Nowa książka")
        tag("title").performTextInput("Eden")
        rule.waitForIdle()
        assertEquals("Eden", tag("title").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test fun editingDoesNotInventAPageCount() {
        val vm = rule.start()
        rule.runOnUiThread { vm.chosen.value = "stara" }
        rule.waitText("Podaj liczbę stron")
        tag("now:stara").performClick()
        rule.waitUntil(5_000) { shown("notes") }
        rule.onNodeWithContentDescription("Popraw książkę").performClick()
        rule.waitUntil(5_000) { shown("save") }
        tag("save").performClick()
        rule.waitText("Zapisano zmiany")
        assertEquals(0, book(vm, "stara").pages)
        assertEquals(41, book(vm, "stara").page)
    }

    @Test fun theBookPageNotesDeleteAndUndo() {
        val vm = rule.start()
        tag("now:lalka").performClick()
        rule.waitUntil(5_000) { shown("notes") }
        rule.onNodeWithText("na godzinę", substring = true).performScrollTo().assertIsDisplayed()
        tag("notes").performScrollTo().performTextInput("Nowe. ")
        assertTrue("Nowe. " in book(vm, "lalka").notes)
        rule.onNodeWithContentDescription("Usuń książkę").performClick()
        rule.waitText("Usunięto: Lalka")
        assertEquals(19, vm.books.value.size)
        click("Cofnij")
        rule.waitForIdle()
        assertEquals(20, vm.books.value.size)
        assertEquals("lalka", vm.chosen.value)
    }

    /** Data z kopii może być z przyszłości albo sprzed 1950: kalendarz ma się otworzyć, a nie zamknąć aplikację. */
    @Test fun anOddFinishDateStillOpensTheCalendar() {
        val vm = rule.start()
        listOf(Sample.now + 400L * 86_400_000, -900_000_000_000).forEach { at ->
            rule.runOnUiThread { vm.finishedOn("rozm", at) }
            tag("tab1").performClick()
            rule.waitForIdle()
            // Najstarsza książka schodzi na sam dół listy: trzeba do niej przewinąć.
            tag("shelves").performScrollToNode(androidx.compose.ui.test.hasTestTag("shelf:rozm"))
            tag("shelf:rozm").performClick()
            rule.waitText("Twoja ocena")
            rule.onNode(hasText("Skończona ", substring = true)).performScrollTo().performClick()
            rule.waitText("Gotowe")
            click("Gotowe")
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.waitForIdle()
        }
    }

    @Test fun theFinishDateOpensACalendar() {
        val vm = rule.start()
        tag("tab1").performClick()
        rule.waitForIdle()
        tag("shelf:rozm").performScrollTo().performClick()
        rule.waitText("Twoja ocena")
        rule.onNode(hasText("Skończona 14", substring = true)).performClick()
        rule.waitText("Gotowe")
        click("Gotowe")
        rule.waitForIdle()
        assertEquals("ta sama data", book(Sample.books, "rozm").finishedAt, book(vm, "rozm").finishedAt)
    }

    private fun book(list: List<Book>, id: String) = list.first { it.id == id }

    @Test fun theYearsSwitchAndMonthsOpen() {
        rule.start()
        tag("tab2").performClick()
        rule.waitText("z 12 książek w 2026 roku")
        rule.waitText("Rozmyślania")
        rule.onNodeWithContentDescription("Wrzesień: 2 książki").performClick()
        rule.waitText("Lord Jim")
        rule.onNodeWithContentDescription("Poprzedni rok").performClick()
        rule.waitText("książki w 2025 roku")
        rule.waitText("Duma i uprzedzenie")
        rule.onNodeWithContentDescription("Poprzedni rok").performClick()
        rule.waitText("książka w 2024 roku")
        rule.onNodeWithContentDescription("Poprzedni rok").assertIsNotEnabled()
    }

    @Test fun settingsChangeTheLookAndTheGoal() {
        val vm = rule.start()
        tag("settings").performClick()
        rule.waitText("Cel na rok")
        click("Czarno-białe")
        click("Ciemny")
        rule.onNodeWithContentDescription("O jedną więcej").performClick()
        assertEquals(AppSettings(mono = true, theme = ThemeMode.DARK, goalOn = true, goal = 13), vm.settings.value)
        tag("goal").performClick()
        rule.waitText("Wyłączony")
        rule.systemBack()
        rule.gone("Cel na rok")
        tag("tab2").performClick()
        rule.waitText("książek w 2026 roku")
        rule.gone("z 13")
    }

    @Test fun deletingEverythingAsksFirst() {
        val vm = rule.start()
        tag("settings").performClick()
        rule.waitText("Usuń wszystkie dane")
        click("Usuń wszystkie dane")
        rule.waitText("Usunąć wszystkie książki?")
        click("Anuluj")
        rule.gone("Usunąć wszystkie książki?")
        assertEquals(20, vm.books.value.size)
        click("Usuń wszystkie dane")
        rule.waitText("Usunąć wszystkie książki?")
        click("Usuń wszystko")
        rule.waitText("Usunięto wszystkie dane")
        assertEquals(0, vm.books.value.size)
        rule.systemBack()
        rule.waitText("Nic teraz nie czytasz")
    }

    @Test fun anEmptyLibraryInvitesToAddABook() {
        rule.start(emptyList())
        rule.waitText("Dodaj pierwszą książkę")
        tag("tab1").performClick()
        rule.waitText("Pusto. Przenieś tu książkę palcem.")
        tag("tab2").performClick()
        rule.waitText("W tym miesiącu bez skończonej książki.")
    }

    @Test fun aFailedMoveFromTheOldVersionCanBeRepeated() {
        val vm = rule.start()
        rule.runOnUiThread { vm.moving.value = Moving.FAILED }
        rule.waitText("Książki nie zostały jeszcze przeniesione")
        rule.onNodeWithText("Spróbuj ponownie").performScrollTo().assertIsDisplayed()
    }

    @Test fun startQueuedBookWithOneTap() {
        val vm = rule.start(Sample.books.filter { it.shelf != Shelf.READING })
        rule.onAllNodesWithTagText("Zacznij")
        assertEquals("rok", vm.chosen.value)
        rule.waitText("z 328 stron")
    }

    private fun Rule.onAllNodesWithTagText(text: String) {
        onAllNodes(hasText(text))[0].performScrollTo().performClick()
        waitForIdle()
    }
}
