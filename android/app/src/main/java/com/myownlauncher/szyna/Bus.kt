package com.myownlauncher.szyna

import android.content.Context
import android.content.Intent

/** What reading one app gave. */
data class AppCards(val app: SzynaApp, val status: Status, val pkg: String?, val cards: List<DayCard>) {
    enum class Status { OK, NOT_INSTALLED, NO_FEED, DENIED, ERROR }
}

/**
 * The reader (used by Minimalizm, the launcher and Wyspa): ONE implementation instead of a contract copy per app.
 * The reading app must declare `<queries><provider android:authorities="<package>.dayfeed"/></queries>` for every package of [KnownApps].
 * The provider found must belong to the package we expect (a lookalike authority from another app is ignored).
 */
object DayBus {
    /** Reads every app for which [enabled] is true (the "Połączenia" switches); a missing or refusing app gives a status, never an exception. */
    fun read(context: Context, enabled: (SzynaApp) -> Boolean = { true }): List<AppCards> = KnownApps.ALL.filter(enabled).map { readOne(context, it) }

    fun readOne(context: Context, app: SzynaApp): AppCards {
        val pm = context.packageManager
        var sawPackage = false
        for (pkg in app.packages) {
            val info = runCatching { pm.resolveContentProvider(app.authority(pkg), 0) }.getOrNull() ?: continue
            if (info.packageName != pkg) continue
            sawPackage = true
            return try {
                val cards = context.contentResolver.query(DayFeedProvider.uriOf(pkg), null, null, null, null)?.use { c ->
                    val out = mutableListOf<DayCard>()
                    while (c.moveToNext() && out.size < Codec.MAX_CARDS) {
                        Codec.card { name -> c.getColumnIndex(name).takeIf { it >= 0 && !c.isNull(it) }?.let { i -> if (name in NUMBERS) c.getLong(i) else c.getString(i) } }
                            ?.let { out += it.copy(app = app.id) }
                    }
                    out
                }
                if (cards == null) AppCards(app, AppCards.Status.NO_FEED, pkg, emptyList()) else AppCards(app, AppCards.Status.OK, pkg, cards)
            } catch (_: SecurityException) {
                AppCards(app, AppCards.Status.DENIED, pkg, emptyList())
            } catch (_: Exception) {
                AppCards(app, AppCards.Status.ERROR, pkg, emptyList())
            }
        }
        // The package may be installed without the provider (an old version of the app) — we cannot tell here without package visibility, so: not installed / no feed.
        return AppCards(app, if (sawPackage) AppCards.Status.NO_FEED else AppCards.Status.NOT_INSTALLED, null, emptyList())
    }

    /** What was done in [app] on each day since [from] (epoch day). Empty when the app is missing, refuses or does not know the question yet. */
    fun gains(context: Context, app: SzynaApp, from: Long): List<Gain> {
        val pm = context.packageManager
        val pkg = app.packages.firstOrNull { p -> runCatching { pm.resolveContentProvider(app.authority(p), 0) }.getOrNull()?.packageName == p } ?: return emptyList()
        return try {
            context.contentResolver.query(DayFeedProvider.gainsUriOf(pkg, from), null, null, null, null)?.use { c ->
                val out = mutableListOf<Gain>()
                while (c.moveToNext() && out.size < Codec.MAX_GAINS) {
                    Codec.gain { name -> c.getColumnIndex(name).takeIf { it >= 0 && !c.isNull(it) }?.let { i -> if (name in NUMBERS) c.getLong(i) else c.getString(i) } }?.let { out += it }
                }
                out.filter { it.day >= from }
            }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Presses [actionId] of a card in its OWN app. True = the app did it. */
    fun act(context: Context, appCards: AppCards, cardId: String, actionId: String): Boolean {
        val pkg = appCards.pkg ?: return false
        if (actionId == CardAction.OPEN) return open(context, appCards, appCards.cards.firstOrNull { it.id == cardId })
        return try {
            val extras = android.os.Bundle().apply { putString(DayFeedProvider.EXTRA_ACTION, actionId) }
            context.contentResolver.call(DayFeedProvider.uriOf(pkg), DayFeedProvider.METHOD_ACT, cardId, extras)?.getBoolean(DayFeedProvider.RESULT_OK) == true
        } catch (_: Exception) {
            false
        }
    }

    /** Opens the card's app (on the screen it names, when it understands the `szyna.open` extra). */
    fun open(context: Context, appCards: AppCards, card: DayCard? = null): Boolean {
        val pkg = appCards.pkg ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        card?.open?.takeIf { it.isNotBlank() }?.let { intent.putExtra(EXTRA_OPEN, it) }
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    const val EXTRA_OPEN = "szyna.open"
    private val NUMBERS = setOf(Codec.AT, Codec.UNTIL, Codec.EFFORT, Codec.UPDATED, Codec.DAY, Codec.AMOUNT, Codec.LEAST_MIN, Codec.MORE_MIN)
}

/** What the reader may show: a locked phone hides DAY and PRIVATE cards; a PRIVATE card's detail stays "•••" until the owner taps it. */
object Visibility {
    fun filter(cards: List<DayCard>, locked: Boolean): List<DayCard> = if (locked) cards.filter { it.privacy == Privacy.OPEN } else cards

    fun detail(card: DayCard, revealed: Boolean): String = if (card.privacy == Privacy.PRIVATE && !revealed && card.detail.isNotBlank()) "•••" else card.detail
}
