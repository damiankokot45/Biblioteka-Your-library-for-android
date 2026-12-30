package com.myownlauncher.szyna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecTest {
    private fun roundTrip(card: DayCard): DayCard? {
        val row = Codec.row(card)
        return Codec.card { name -> row[Codec.COLUMNS.indexOf(name)] }
    }

    @Test fun aCardSurvivesTheWire() {
        val card = DayCard(
            id = "zdrowie:supl:2026-12-01", kind = Kind.SUPPLEMENT, title = "Suplementy", detail = "witamina D, magnez", at = 1_000L, until = 2_000L, effortMin = 2,
            state = State.TODO, weight = Weight.MUST, privacy = Privacy.DAY,
            actions = listOf(CardAction("tick", "Wziąłem"), CardAction("snooze", "Za 30 min")), open = "supplements", updatedAt = 99, first = "Szklanka wody.", least = Size("sama D", 1), more = Size("z odżywką", 5),
        )
        assertEquals(card, roundTrip(card))
    }

    @Test fun unknownWordsFallBackToTheSafeSide() {
        val card = Codec.card { name -> mapOf(Codec.ID to "a", Codec.TITLE to "t", Codec.KIND to "???", Codec.STATE to "x", Codec.WEIGHT to "x", Codec.PRIVACY to "x")[name] }!!
        assertEquals(Kind.OTHER, card.kind)
        assertEquals(State.TODO, card.state)
        assertEquals(Weight.NORMAL, card.weight)
        assertEquals("an unknown privacy means PRIVATE", Privacy.PRIVATE, card.privacy)
    }

    @Test fun aRowWithoutIdOrTitleIsDropped() {
        assertNull(Codec.card { name -> mapOf(Codec.TITLE to "t")[name] })
        assertNull(Codec.card { name -> mapOf(Codec.ID to "a")[name] })
        assertNull(Codec.card { name -> mapOf(Codec.ID to " ", Codec.TITLE to "t")[name] })
    }

    @Test fun badNumbersAreClamped() {
        val card = Codec.card { name -> mapOf(Codec.ID to "a", Codec.TITLE to "t", Codec.AT to -5L, Codec.EFFORT to 99_999L)[name] }!!
        assertEquals(0L, card.at)
        assertEquals(24 * 60, card.effortMin)
    }

    @Test fun longTextIsClipped() {
        val card = roundTrip(DayCard("a", Kind.TASK, "x".repeat(500), detail = "y".repeat(500)))!!
        assertEquals(Codec.MAX_TEXT, card.title.length)
        assertTrue(card.title.endsWith("…"))
        assertEquals(Codec.MAX_TEXT, card.detail.length)
    }

    @Test fun actionsAreLimitedAndCleaned() {
        val text = Codec.encodeActions(listOf(CardAction("a:b", "Jeden|dwa"), CardAction("c", "C"), CardAction("d", "D"), CardAction("e", "E")))
        val back = Codec.decodeActions(text)
        assertEquals(3, back.size)
        assertEquals(CardAction("ab", "Jeden dwa"), back[0])
        assertTrue(Codec.decodeActions("broken||:no id|id:").isEmpty())
        assertTrue(Codec.decodeActions(null).isEmpty())
    }

    /** Biblioteka is a Java project and mirrors the wire format by hand: its BookCardsTest pins the SAME list, so a change here must change there. */
    @Test fun theColumnsAreThePublishedWireFormat() {
        assertEquals(
            listOf("id", "kind", "title", "detail", "at", "until", "effort", "state", "weight", "privacy", "actions", "open", "updated", "first", "least", "least_min", "more", "more_min"),
            Codec.COLUMNS.toList(),
        )
    }

    @Test fun aGainSurvivesTheWire() {
        val gain = Gain(20_817, "niemiecki", 18, "min")
        val row = Codec.GAIN_COLUMNS.zip(Codec.row(gain)).toMap()
        assertEquals(listOf("day", "what", "amount", "unit"), Codec.GAIN_COLUMNS.toList())
        assertEquals(gain, Codec.gain { row[it] })
    }

    @Test fun aCardIsNotAGain() {
        // An app from before 30 Dec 2026 answers the question about past days with its cards.
        val row = Codec.COLUMNS.zip(Codec.row(DayCard("a", Kind.LEARN, "Niemiecki"))).toMap()
        assertNull(Codec.gain { row[it] })
        assertNull("nothing done is not a gain", Codec.gain { name -> mapOf(Codec.DAY to 5L, Codec.WHAT to "x", Codec.AMOUNT to 0L)[name] })
    }

    @Test fun phasesFollowTheOwnersDay() {
        assertEquals(Phase.EVENING, Phase.of(4))
        assertEquals(Phase.MORNING, Phase.of(5))
        assertEquals(Phase.MORNING, Phase.of(10))
        assertEquals(Phase.DAY, Phase.of(11))
        assertEquals(Phase.DAY, Phase.of(19))
        assertEquals(Phase.EVENING, Phase.of(20))
        assertEquals(Phase.EVENING, Phase.of(0))
    }

    @Test fun doneMeansDoneOrSkipped() {
        assertTrue(DayCard("a", Kind.TASK, "t", state = State.DONE).done)
        assertTrue(DayCard("a", Kind.TASK, "t", state = State.SKIPPED).done)
        assertFalse(DayCard("a", Kind.TASK, "t", state = State.DOING).done)
    }
}
