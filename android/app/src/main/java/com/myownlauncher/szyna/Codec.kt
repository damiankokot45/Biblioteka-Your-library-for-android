package com.myownlauncher.szyna

/** The wire format of a card: one row, plain columns (the provider's cursor). Kept pure so the format is tested without Android. */
object Codec {
    const val ID = "id"
    const val KIND = "kind"
    const val TITLE = "title"
    const val DETAIL = "detail"
    const val AT = "at"
    const val UNTIL = "until"
    const val EFFORT = "effort"
    const val STATE = "state"
    const val WEIGHT = "weight"
    const val PRIVACY = "privacy"
    const val ACTIONS = "actions"
    const val OPEN = "open"
    const val UPDATED = "updated"

    /** Since 30 Dec 2026, at the end: a reader from before does not ask for them, an app from before does not send them. */
    const val FIRST = "first"
    const val LEAST = "least"
    const val LEAST_MIN = "least_min"
    const val MORE = "more"
    const val MORE_MIN = "more_min"

    val COLUMNS = arrayOf(ID, KIND, TITLE, DETAIL, AT, UNTIL, EFFORT, STATE, WEIGHT, PRIVACY, ACTIONS, OPEN, UPDATED, FIRST, LEAST, LEAST_MIN, MORE, MORE_MIN)

    /** Limits that keep a misbehaving app from flooding the day. */
    const val MAX_CARDS = 60
    const val MAX_TEXT = 200

    fun row(card: DayCard): Array<Any?> = arrayOf(
        card.id, card.kind.name, card.title.clip(), card.detail.clip(), card.at, card.until, card.effortMin,
        card.state.name, card.weight.name, card.privacy.name, encodeActions(card.actions), card.open.clip(60), card.updatedAt,
        card.first.clip(), card.least.text.clip(), card.least.minutes, card.more.text.clip(), card.more.minutes,
    )

    /** [value] returns the column's value or null (missing column / SQL null). A row without id or title is dropped (null). */
    fun card(value: (String) -> Any?): DayCard? {
        val id = (value(ID) as? String)?.takeIf { it.isNotBlank() } ?: return null
        val title = (value(TITLE) as? String)?.takeIf { it.isNotBlank() } ?: return null
        fun long(name: String) = (value(name) as? Number)?.toLong() ?: 0L
        fun size(text: String, minutes: String) = Size((value(text) as? String).orEmpty().clip(), long(minutes).coerceIn(0, 24 * 60).toInt())
        return DayCard(
            id = id.clip(80),
            kind = Kind.parse(value(KIND) as? String),
            title = title.clip(),
            detail = (value(DETAIL) as? String).orEmpty().clip(),
            at = long(AT).coerceAtLeast(0),
            until = long(UNTIL).coerceAtLeast(0),
            effortMin = long(EFFORT).coerceIn(0, 24 * 60).toInt(),
            state = State.parse(value(STATE) as? String),
            weight = Weight.parse(value(WEIGHT) as? String),
            privacy = Privacy.parse(value(PRIVACY) as? String),
            actions = decodeActions(value(ACTIONS) as? String),
            open = (value(OPEN) as? String).orEmpty().clip(60),
            updatedAt = long(UPDATED),
            first = (value(FIRST) as? String).orEmpty().clip(),
            least = size(LEAST, LEAST_MIN),
            more = size(MORE, MORE_MIN),
        )
    }

    /** "id:Label|id2:Label two" — ids may not contain ':' or '|', labels may not contain '|'. At most 3 actions. */
    fun encodeActions(actions: List<CardAction>): String = actions.take(3).joinToString("|") { "${it.id.filterNot { c -> c == ':' || c == '|' }}:${it.label.replace('|', ' ')}" }

    fun decodeActions(text: String?): List<CardAction> = text.orEmpty().split('|').mapNotNull { part ->
        val i = part.indexOf(':')
        if (i <= 0) return@mapNotNull null
        val label = part.substring(i + 1).trim().clip(30)
        if (label.isEmpty()) null else CardAction(part.substring(0, i).trim().clip(30), label)
    }.take(3)

    // ---- gains (content://<package>.dayfeed/gains) ----

    const val DAY = "day"
    const val WHAT = "what"
    const val AMOUNT = "amount"
    const val UNIT = "unit"

    val GAIN_COLUMNS = arrayOf(DAY, WHAT, AMOUNT, UNIT)
    const val MAX_GAINS = 500

    fun row(gain: Gain): Array<Any?> = arrayOf(gain.day, gain.what.clip(40), gain.amount, gain.unit.clip(20))

    /** null for a row that is not a gain: an app from before 30 Dec 2026 answers every question with its cards. */
    fun gain(value: (String) -> Any?): Gain? {
        val day = (value(DAY) as? Number)?.toLong()?.takeIf { it > 0 } ?: return null
        val what = (value(WHAT) as? String)?.takeIf { it.isNotBlank() } ?: return null
        val amount = (value(AMOUNT) as? Number)?.toInt()?.takeIf { it > 0 } ?: return null
        return Gain(day, what.clip(40), amount, (value(UNIT) as? String).orEmpty().clip(20))
    }

    private fun String.clip(max: Int = MAX_TEXT) = if (length <= max) this else take(max - 1) + "…"
}
