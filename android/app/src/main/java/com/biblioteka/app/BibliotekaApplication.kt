package com.biblioteka.app

import android.app.Application
import android.content.Context
import com.biblioteka.app.data.Library
import com.biblioteka.app.data.SettingsStore
import com.biblioteka.app.widget.Widgets

/** Jedna biblioteka i jedne ustawienia na proces: korzystają z nich ekrany i widżety. */
class BibliotekaApplication : Application() {
    val library: Library by lazy { Library(this).also { it.onSaved = { Widgets.updateAll(this) } } }
    val settings: SettingsStore by lazy { SettingsStore(this) }
}

val Context.app: BibliotekaApplication get() = applicationContext as BibliotekaApplication
