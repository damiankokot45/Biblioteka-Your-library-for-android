package com.myownlauncher.szyna

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The copy of the library in this repository must equal the original (szyna/ in the main repository): same hash. */
class SzynaCopyTest {
    @Test fun theCopyIsTheOriginal() {
        val dir = listOf("src/main/java", "app/src/main/java", "src/main/kotlin", "app/src/main/kotlin")
            .map { File(it, "com/myownlauncher/szyna") }.first { it.isDirectory }
        val h = MessageDigest.getInstance("SHA-256")
        dir.listFiles { f -> f.name.endsWith(".kt") }!!.sortedBy { it.name }.forEach { h.update(it.name.toByteArray()); h.update(it.readBytes()) }
        val expected = File(dir, "SZYNA.sha256").readText().trim()
        assertEquals("szyna was edited here: change the original and run szyna/tools/sync.py", expected, h.digest().joinToString("") { "%02x".format(it) })
    }
}
