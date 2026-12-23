package com.biblioteka.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** [mono] = czarno-białe zamiast kolorów z tapety; [goal] = ile książek na rok, liczy się tylko przy [goalOn]. */
data class AppSettings(
    val mono: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val goalOn: Boolean = true,
    val goal: Int = 12,
)

/**
 * Trwające czytanie. Czas liczy się z zegara telefonu, więc nic nie musi działać w tle i nic nie ginie, gdy system
 * zamknie aplikację. [doneMs] = to, co uzbierało się przed ostatnią pauzą.
 */
data class Running(val bookId: String, val startedAt: Long, val doneMs: Long = 0, val paused: Boolean = false) {
    fun elapsed(now: Long): Long = doneMs + if (paused) 0 else (now - startedAt).coerceAtLeast(0)
    fun minutes(now: Long): Int = (elapsed(now) / 60_000).toInt()
    fun pause(now: Long) = if (paused) this else copy(doneMs = elapsed(now), paused = true)
    fun resume(now: Long) = if (paused) copy(startedAt = now, paused = false) else this
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("biblioteka", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    private val _running = MutableStateFlow(readRunning())
    val settings: StateFlow<AppSettings> = _settings
    val running: StateFlow<Running?> = _running

    /** Książki z wersji 1.x są już u nas (albo nie było czego przenosić). */
    var moved: Boolean
        get() = prefs.getBoolean("moved", false)
        set(value) = prefs.edit(commit = true) { putBoolean("moved", value) }

    fun update(change: (AppSettings) -> AppSettings) {
        val s = change(_settings.value).let { it.copy(goal = it.goal.coerceIn(1, 200)) }
        _settings.value = s
        prefs.edit {
            putBoolean("mono", s.mono)
            putString("theme", s.theme.name)
            putBoolean("goalOn", s.goalOn)
            putInt("goal", s.goal)
        }
    }

    fun run(running: Running?) {
        _running.value = running
        prefs.edit {
            if (running == null) {
                remove("runBook")
            } else {
                putString("runBook", running.bookId)
                putLong("runStart", running.startedAt)
                putLong("runDone", running.doneMs)
                putBoolean("runPaused", running.paused)
            }
        }
    }

    private fun read() = AppSettings(
        mono = prefs.getBoolean("mono", false),
        theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
        goalOn = prefs.getBoolean("goalOn", true),
        goal = prefs.getInt("goal", 12),
    )

    private fun readRunning(): Running? = prefs.getString("runBook", null)?.let {
        Running(it, prefs.getLong("runStart", 0), prefs.getLong("runDone", 0), prefs.getBoolean("runPaused", false))
    }
}
