package com.biblioteka.app.device

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.biblioteka.app.MainActivity
import com.biblioteka.app.Sample
import com.biblioteka.app.app
import com.biblioteka.app.data.AppLanguage
import com.biblioteka.app.data.OldApp
import com.biblioteka.app.data.Running
import com.biblioteka.app.data.Shelf
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.Texts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Aplikacja widziana przez system: uprawnienia, prawdziwa aktywność, widżet „Czytaj”, język. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "pl-w411dp-h900dp")
class AppTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val info get() = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES or PackageManager.GET_ACTIVITIES)

    /** AndroidX trzyma jedną fabrykę na proces: bez tego kolejny test dostałby aplikację z poprzedniego. */
    @Before fun freshFactory() {
        val type = androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java
        type.declaredFields.single { it.type == type }.apply { isAccessible = true }.set(null, null)
    }

    @Test fun theAppHasNoInternetPermission() {
        val asked = info.requestedPermissions.orEmpty().toList()
        assertFalse(Manifest.permission.INTERNET in asked)
        assertFalse(Manifest.permission.ACCESS_NETWORK_STATE in asked)
        // Jedyne, co dokłada biblioteka AndroidX, to jej własne wewnętrzne uprawnienie.
        assertEquals(emptyList<String>(), asked.filterNot { it.endsWith("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") })
    }

    @Test fun onlyKnownPartsAreOpenToOtherApps() {
        val open = (info.activities.orEmpty().toList() + info.providers.orEmpty() + info.receivers.orEmpty() + info.services.orEmpty()).filter { it.exported }.map { it.name.substringAfterLast('.') }.toSet()
        // PreviewActivity i ComponentActivity dokłada wyłącznie wersja do testów; ProfileInstallReceiver chroni uprawnienie systemowe.
        assertEquals(emptySet<String>(), open - setOf("MainActivity", "GlanceProvider", "BookFeed", "NowWidget", "GoalWidget", "ReadWidget", "WeekWidget", "ProfileInstallReceiver", "ComponentActivity", "PreviewActivity"))
    }

    @Test fun theReadWidgetStartsTheTimerOfTheCurrentBook() {
        AppViewModel.clock = { Sample.now }
        context.app.library.update { Sample.books }
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_READ)).use {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals("lalka", context.app.settings.running.value?.bookId)
        }
    }

    @Test fun theReadWidgetReturnsToARunningTimer() {
        AppViewModel.clock = { Sample.now }
        context.app.library.update { Sample.books }
        context.app.settings.run(Running("solaris", Sample.now - 600_000))
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_READ)).use {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(Running("solaris", Sample.now - 600_000), context.app.settings.running.value)
        }
    }

    @Test fun comingBackFromRecentsDoesNotStartTheTimerAgain() {
        AppViewModel.clock = { Sample.now }
        context.app.library.update { Sample.books }
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_READ).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).use {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(null, context.app.settings.running.value)
        }
    }

    @Test fun theReadWidgetWithoutABookJustOpensTheApp() {
        context.app.library.update { Sample.books.filter { it.shelf != Shelf.READING } }
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_READ)).use {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(null, context.app.settings.running.value)
        }
    }

    @Test fun theLanguageFromTheOldVersionIsKept() {
        java.io.File(context.dataDir, "app_webview").mkdirs()
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            s.onActivity { a ->
                val vm = androidx.lifecycle.ViewModelProvider(a)[AppViewModel::class.java]
                vm.moving.value = com.biblioteka.app.ui.Moving.NO
                vm.moveOldBooks { OldApp.Saved("[]", """{"language":"fr"}""") }
            }
            val end = System.currentTimeMillis() + 10_000
            while (AppLanguage.current(context) != "fr" && System.currentTimeMillis() < end) {
                shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20))
                Thread.sleep(5)
            }
            assertEquals("fr", AppLanguage.current(context))
        }
    }

    @Test fun polishNumbersAndDates() {
        val t = Texts(context.resources)
        assertEquals("1 książka", t.books(1))
        assertEquals("22 książki", t.books(22))
        assertEquals("12 książek", t.books(12))
        assertEquals("35\u00A0min", t.time(35))
        assertEquals("2\u00A0godz. 5\u00A0min", t.time(125))
        assertEquals("2\u00A0godz.", t.time(120))
        assertEquals("14 grudnia", t.day(LocalDate.of(2026, 12, 14)).replace('\u00A0', ' '))
        assertEquals("Grudzień", t.month(12))
        assertEquals("★★★★★, 14 grudnia 2026", t.line(Sample.books.first { it.id == "rozm" }).replace('\u00A0', ' '))
        assertEquals("przeczytana", t.line(Sample.books.first { it.id == "pan" }))
    }

    @Test @Config(qualifiers = "de") fun germanDates() = assertEquals("14. Dezember", Texts(context.resources).day(LocalDate.of(2026, 12, 14)).replace('\u00A0', ' '))

    @Test fun everyLanguageHasEveryText() {
        val res = java.io.File("src/main/res")
        fun names(dir: String) = Regex("<(?:string|plurals|string-array) name=\"(\\w+)\"(?! translatable)").findAll(res.resolve("$dir/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        val all = names("values")
        assertTrue(all.size > 150)
        listOf("pl", "de", "es", "fr").forEach { assertEquals(it, all, names("values-$it")) }
    }
}
