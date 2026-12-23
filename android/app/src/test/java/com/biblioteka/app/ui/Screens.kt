package com.biblioteka.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.biblioteka.app.Sample
import com.biblioteka.app.app
import com.biblioteka.app.data.AppSettings
import com.biblioteka.app.data.Book
import com.biblioteka.app.ui.theme.BibliotekaTheme

typealias Rule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

val application: Application get() = ApplicationProvider.getApplicationContext()

/** Cała aplikacja z książkami z dema, zegar stoi na 23 grudnia 2026, 19:00. */
fun Rule.start(books: List<Book> = Sample.books, settings: AppSettings = AppSettings()): AppViewModel {
    AppViewModel.clock = { Sample.now }
    application.app.library.update { books }
    application.app.settings.update { settings }
    application.app.settings.moved = true
    val vm = AppViewModel(application)
    setContent {
        val s by vm.settings.collectAsState()
        BibliotekaTheme(s) { BibliotekaApp(vm) }
    }
    waitForIdle()
    return vm
}

fun Rule.waitText(text: String) = waitUntil(10_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
fun Rule.gone(text: String) = waitUntil(10_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty() }
fun Rule.systemBack() = runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
