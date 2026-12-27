package com.example.apitool.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileOpsTest {

    @Test
    fun `empty or blank name is rejected`() {
        assertNull(FileOps.sanitizeName(""))
        assertNull(FileOps.sanitizeName("   "))
        assertNull(FileOps.sanitizeName("\t\n "))
    }

    @Test
    fun `name with path separators is rejected`() {
        assertNull(FileOps.sanitizeName("a/b"))
        assertNull(FileOps.sanitizeName("a\\b"))
        assertNull(FileOps.sanitizeName("/abs"))
    }

    @Test
    fun `dot and dotdot are rejected`() {
        assertNull(FileOps.sanitizeName("."))
        assertNull(FileOps.sanitizeName(".."))
        assertNull(FileOps.sanitizeName("  ..  "))
    }

    @Test
    fun `name longer than 60 characters is rejected`() {
        assertNull(FileOps.sanitizeName("a".repeat(61)))
    }

    @Test
    fun `name of exactly 60 characters is accepted`() {
        val name = "a".repeat(60)
        assertEquals(name, FileOps.sanitizeName(name))
    }

    @Test
    fun `normal name is returned trimmed`() {
        assertEquals("myProject", FileOps.sanitizeName("  myProject  "))
    }

    @Test
    fun `control characters are rejected`() {
        assertNull(FileOps.sanitizeName("bad\u0000name"))
    }
}
