package com.myownlauncher.szyna

/**
 * "Szyna dnia" (koncepty/2026-12-01-razem): every app of the owner answers ONE question — "what from my side matters today?" — with a list of [DayCard]s.
 * Launcher, Minimalizm and Wyspa read only this shape. Pure Kotlin (no Android types) so every app and every JVM test can use it.
 */
enum class Kind {
    TASK, EVENT, MEAL, SUPPLEMENT, WORKOUT, ROUTINE, LEARN, READ, LISTEN, THOUGHT, BILL, MONEY, WEATHER, REFLECT, OTHER;

    companion object {
        fun parse(value: String?): Kind = entries.firstOrNull { it.name == value } ?: OTHER
    }
}

enum class State {
    TODO, DOING, DONE, SKIPPED;

    companion object {
        fun parse(value: String?): State = entries.firstOrNull { it.name == value } ?: TODO
    }
}

/** MUST = something with a deadline now / overdue; the rest is NORMAL. Only MUST passes quiet hours and a focus session. */
enum class Weight {
    NORMAL, MUST;

    companion object {
        fun parse(value: String?): Weight = entries.firstOrNull { it.name == value } ?: NORMAL
    }
}

/**
 * OPEN = shown everywhere; DAY = only on an unlocked phone; PRIVATE = never on a locked phone, and its [DayCard.detail] (it may hold a number, e.g. an amount in
 * Finanse) is shown as "•••" until the owner taps it. The owning app still puts only what the owner agreed to share into a card (never a diary text).
 * An unknown value means PRIVATE (the safe side).
 */
enum class Privacy {
    OPEN, DAY, PRIVATE;

    companion object {
        fun parse(value: String?): Privacy = entries.firstOrNull { it.name == value } ?: PRIVATE
    }
}

/**
 * A button on a card. The OWNING app executes it ([DayBus.act]); [id] is private to that app (tick, snooze, tomorrow, …).
 * The one reserved id is [OPEN]: the READER opens the card's app on [DayCard.open] and nothing is sent to the provider.
 */
data class CardAction(val id: String, val label: String) {
    companion object {
        const val OPEN = "open"

        /** Takes back what a button did today; not on a card, because a done card has no buttons. An app that does not know it answers false. */
        const val UNDO = "undo"
    }
}

/**
 * One card of the day. [at] = epoch millis of the start (0 = no time of day), [until] = the end or the deadline window (0 = none), [effortMin] = 0 when unknown.
 * [open] is a short screen name that the app understands as the `szyna.open` extra of its launch intent (blank = just open the app).
 */
data class DayCard(
    val id: String,
    val kind: Kind,
    val title: String,
    val detail: String = "",
    val at: Long = 0,
    val until: Long = 0,
    val effortMin: Int = 0,
    val state: State = State.TODO,
    val weight: Weight = Weight.NORMAL,
    val privacy: Privacy = Privacy.OPEN,
    val actions: List<CardAction> = emptyList(),
    val open: String = "",
    val updatedAt: Long = 0,
    /** The very first move ("Otwórz na stronie 84."), for the focus screen of Plan dnia. */
    val first: String = "",
    /** The same thing on a weak day ("5 słówek", 3 min) and on a strong one; blank = there is no such version. */
    val least: Size = Size.NONE,
    val more: Size = Size.NONE,
    /** Filled by the reader ([DayBus]), never by the provider: which app the card came from. */
    val app: String = "",
) {
    val done get() = state == State.DONE || state == State.SKIPPED
    val hasTime get() = at > 0

    /** Not for today, only something Plan dnia may offer under "Dodaj do planu" (a task without a date, the next episode). Sent only to [KnownApps.PLANNERS]. */
    val offer get() = id.startsWith(OFFER)

    companion object {
        const val OFFER = "oferta:"
    }
}

/** A smaller or bigger version of a card: what exactly, and how many minutes. */
data class Size(val text: String, val minutes: Int) {
    val given get() = text.isNotBlank()

    companion object {
        val NONE = Size("", 0)
    }
}

/**
 * What was done on one day, for the owner's goals: [amount] of [unit] ("min", "notatki", "razy", …) towards [what] ("niemiecki", "czytanie", …).
 * [day] = epoch day as the owning app counts days. Unlike a card it also exists for past days, so a goal is counted right even when Plan dnia was not opened.
 */
data class Gain(val day: Long, val what: String, val amount: Int, val unit: String)

/** The part of the day, as everywhere in the owner's apps: morning 5–11, day 11–20, evening 20–5. */
enum class Phase {
    MORNING, DAY, EVENING;

    companion object {
        fun of(hour: Int): Phase = when (hour) {
            in 5..10 -> MORNING
            in 11..19 -> DAY
            else -> EVENING
        }
    }
}
