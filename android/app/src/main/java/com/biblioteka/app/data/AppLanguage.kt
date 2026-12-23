package com.biblioteka.app.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Język aplikacji. Pusty tag oznacza "automatycznie" – aplikacja używa języka systemu
 * (a jeśli nie ma tłumaczenia, angielskiego).
 *
 * Android 13+: korzystamy z systemowych ustawień języka per aplikacja ([LocaleManager]).
 * Starsze wersje: tag zapisujemy w SharedPreferences i nakładamy na kontekst w [wrap].
 */
object AppLanguage {

    /** Kod języka → nazwa własna (nietłumaczona, jak w ustawieniach systemu). */
    val supported: List<Pair<String, String>> = listOf(
        "en" to "English",
        "pl" to "Polski",
        "de" to "Deutsch",
        "es" to "Español",
        "fr" to "Français",
    )

    private const val PREFS = "language"
    private const val KEY_TAG = "tag"

    fun current(context: Context): String {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales?.toLanguageTags().orEmpty()
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TAG, "").orEmpty()
        }
        val language = tag.substringBefore(',').substringBefore('-')
        return if (supported.any { it.first == language }) language else ""
    }

    fun set(activity: Activity, tag: String) {
        val normalized = if (supported.any { it.first == tag }) tag else ""
        if (normalized == current(activity)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // System sam odtworzy aktywność z nową konfiguracją.
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (normalized.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(normalized)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TAG, normalized).apply()
            activity.recreate()
        }
    }

    /** Kontekst z wybranym językiem – dla aktywności (attachBaseContext) i widżetów. */
    fun wrap(context: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
        val tag = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TAG, "").orEmpty()
        if (tag.isEmpty()) return context
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(configuration)
    }

    fun locale(context: Context): Locale = context.resources.configuration.locales[0]
}
