package com.myownlauncher.szyna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessTest {
    @Test fun theAppItselfAlwaysMayRead() {
        assertTrue(Access.allowed(null, "com.x", providerSharedKey = true, sameKey = false))
        assertTrue(Access.allowed("com.x", "com.x", providerSharedKey = true, sameKey = false))
    }

    @Test fun onlyTheCentresMayRead() {
        for (reader in KnownApps.READERS) assertTrue(reader, Access.allowed(reader, "com.myownlauncher.zadania", true, sameKey = true))
        assertFalse(Access.allowed("com.evil.app", "com.myownlauncher.zadania", true, sameKey = true))
        assertFalse("another owner's app is not a reader even with a shared key", Access.allowed("io.github.damiankokot45.pogoda", "com.myownlauncher.zadania", true, sameKey = true))
    }

    @Test fun planDniaAndNawykiAreReadersAndTheOnlyOnesWhoCountGoals() {
        assertEquals(setOf("com.myownlauncher.plandnia", "com.myownlauncher.nawyki"), KnownApps.PLANNERS.filterNot { it.endsWith(".debug") }.toSet())
        assertTrue(KnownApps.READERS.containsAll(KnownApps.PLANNERS))
        assertFalse("com.myownlauncher" in KnownApps.PLANNERS)
        assertEquals("release + debug of the four centres and the two planners", 12, KnownApps.READERS.size)
    }

    @Test fun aSharedKeyAppAlsoNeedsTheSameKey() {
        assertFalse(Access.allowed("com.myownlauncher.minimalizm", "com.myownlauncher.zadania", providerSharedKey = true, sameKey = false))
    }

    @Test fun anAppWithAnotherKeyIsReadByPackageName() {
        assertTrue(Access.allowed("com.myownlauncher.minimalizm", "io.github.damiankokot45.finanse", providerSharedKey = false, sameKey = false))
        assertFalse(Access.allowed("com.evil.app", "io.github.damiankokot45.finanse", providerSharedKey = false, sameKey = false))
    }

    @Test fun anAppMayBeStricterThanTheThreeCentres() {
        val only = setOf("com.myownlauncher.minimalizm", "com.myownlauncher.minimalizm.debug")
        assertTrue(Access.allowed("com.myownlauncher.minimalizm", "io.github.damiankokot45.finanse", false, sameKey = false, readers = only))
        assertFalse("the dark launcher and Wyspa are not on Finanse's list", Access.allowed("com.myownlauncher", "io.github.damiankokot45.finanse", false, sameKey = false, readers = only))
        assertFalse(Access.allowed("com.myownlauncher.island", "io.github.damiankokot45.finanse", false, sameKey = false, readers = only))
    }

    @Test fun theListOfAppsIsConsistent() {
        val ids = KnownApps.ALL.map { it.id }
        assertEquals("unique ids", ids.size, ids.toSet().size)
        val pkgs = KnownApps.ALL.flatMap { it.packages }
        assertEquals("a package belongs to one app", pkgs.size, pkgs.toSet().size)
        assertEquals("unique short labels", KnownApps.ALL.size, KnownApps.ALL.map { it.short }.toSet().size)
        assertEquals(14, KnownApps.ALL.size)
        assertEquals("io.github.damiankokot45.finanse.dayfeed", KnownApps.byId("finanse")!!.authority("io.github.damiankokot45.finanse"))
        assertEquals("zadania", KnownApps.byPackage("com.myownlauncher.zadania.debug")!!.id)
        // The three apps with their own key are exactly the ones the audit found.
        assertEquals(setOf("finanse", "toothcare", "notatki"), KnownApps.ALL.filterNot { it.sharedKey }.map { it.id }.toSet())
    }

    @Test fun privacyHidesWhatItShould() {
        val open = DayCard("1", Kind.TASK, "a")
        val day = DayCard("2", Kind.SUPPLEMENT, "b", privacy = Privacy.DAY)
        val priv = DayCard("3", Kind.BILL, "c", detail = "120,00 zł", privacy = Privacy.PRIVATE)
        assertEquals(listOf(open, day, priv), Visibility.filter(listOf(open, day, priv), locked = false))
        assertEquals("locked phone shows only OPEN cards", listOf(open), Visibility.filter(listOf(open, day, priv), locked = true))
        assertEquals("•••", Visibility.detail(priv, revealed = false))
        assertEquals("120,00 zł", Visibility.detail(priv, revealed = true))
        assertEquals("", Visibility.detail(priv.copy(detail = ""), revealed = false))
        assertEquals("x", Visibility.detail(open.copy(detail = "x"), revealed = false))
    }
}
