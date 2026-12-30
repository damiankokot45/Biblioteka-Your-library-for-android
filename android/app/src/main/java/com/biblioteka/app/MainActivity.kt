package com.biblioteka.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.data.AppLanguage
import com.biblioteka.app.domain.current
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.BibliotekaApp
import com.biblioteka.app.ui.theme.BibliotekaTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        // Język wybrany w ustawieniach (Android < 13; nowsze wersje robią to same).
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        vm.moveOldBooks()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val old by vm.oldLanguage.collectAsStateWithLifecycle()
            LaunchedEffect(old) { keepLanguage(old) }
            BibliotekaTheme(settings) { BibliotekaApp(vm, ::bars) }
        }
    }

    private var bars: Pair<Boolean, Boolean>? = null

    /** Ikony pasków systemu: [top] i [bottom] mówią, czy tło pod nimi jest jasne. */
    private fun bars(top: Boolean, bottom: Boolean) {
        if (bars == top to bottom) return
        bars = top to bottom
        fun style(light: Boolean) = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { !light }
        enableEdgeToEdge(style(top), style(bottom))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.refreshToday()
    }

    private fun handle(intent: Intent) {
        // Wznowienie z listy ostatnich aplikacji oddaje stary intent widżetu: zegar nie rusza drugi raz.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (intent.action == ACTION_READ) vm.openSession.value = vm.running.value?.bookId ?: vm.books.value.current()?.id
    }

    /** Język wybrany w wersji 1.x. Angielski był tam domyślny, więc nie znaczy, że ktoś go wybrał. */
    private fun keepLanguage(old: String) {
        vm.oldLanguage.value = ""
        if (old in setOf("pl", "de", "es", "fr") && AppLanguage.current(this).isEmpty() && AppLanguage.locale(this).language != old) AppLanguage.set(this, old)
    }

    companion object {
        /** Z widżetów: włącz zegar czytanej książki. */
        const val ACTION_READ = "com.biblioteka.app.READ"
    }
}
