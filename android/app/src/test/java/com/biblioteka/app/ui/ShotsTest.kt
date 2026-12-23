package com.biblioteka.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.biblioteka.app.Sample
import com.biblioteka.app.data.AppSettings
import com.biblioteka.app.data.ThemeMode
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Zrzuty każdego ekranu jak na telefonie, w czterech wyglądach; do obejrzenia obok dema (build/shots). */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-w411dp-h914dp-xhdpi")
class ShotsTest(private val look: String) {
    @get:org.junit.Rule val rule = createAndroidComposeRule<ComponentActivity>()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun data(): List<Array<Any>> = listOf("light", "dark", "mono", "monodark").map { arrayOf(it) }
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        java.io.File("build/shots").mkdirs()
        captureScreenRoboImage("build/shots/${name}_$look.png")
    }

    @Test fun everyScreen() {
        val vm = rule.start(settings = AppSettings(mono = look.startsWith("mono"), theme = if (look.endsWith("dark")) ThemeMode.DARK else ThemeMode.LIGHT))
        shot("1_czytam")
        rule.onNodeWithTag("tab1").performClick()
        shot("2_polki")
        rule.onNodeWithTag("tab2").performClick()
        shot("3_rok")
        rule.onNodeWithTag("tab0").performClick()
        rule.runOnUiThread { vm.sheet.value = Sheet.Page("lalka", 35) }
        shot("4_strona")
        rule.runOnUiThread { vm.setPage("lalka", 680, 35, true) }
        shot("5_skonczona")
        rule.runOnUiThread { vm.sheet.value = null }
        rule.waitForIdle()
        AppViewModel.clock = { Sample.now - 48 * 60_000 }
        rule.runOnUiThread { vm.openSession.value = "solaris" }
        rule.waitForIdle()
        AppViewModel.clock = { Sample.now }
        rule.runOnUiThread { vm.pause() }
        shot("6_czytanie")
    }
}
