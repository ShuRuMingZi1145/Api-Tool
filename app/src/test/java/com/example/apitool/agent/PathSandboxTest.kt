package com.example.apitool.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PathSandboxTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `relative path resolves inside project root`() {
        val root = tmp.newFolder("project")
        val resolved = PathSandbox.resolve(root.path, "src/main.kt")
        assertTrue(resolved.canonicalPath.startsWith(root.canonicalPath + File.separator))
        assertEquals(File(root, "src/main.kt").canonicalPath, resolved.canonicalPath)
    }

    @Test
    fun `relative path escaping root throws SandboxViolation`() {
        val root = tmp.newFolder("project2")
        try {
            PathSandbox.resolve(root.path, "../secret.txt")
            fail("expected SandboxViolation")
        } catch (e: PathSandbox.SandboxViolation) {
            assertNotNull(e.message)
        }
    }

    @Test
    fun `absolute path outside project is rejected`() {
        val root = tmp.newFolder("project3")
        val outside = tmp.newFolder("outside")
        val abs = File(outside, "secret.txt").absolutePath
        try {
            PathSandbox.resolve(root.path, abs)
            fail("expected SandboxViolation")
        } catch (e: PathSandbox.SandboxViolation) {
            assertNotNull(e.message)
        }
    }

    @Test
    fun `absolute path inside project is allowed`() {
        val root = tmp.newFolder("project4")
        val abs = File(root, "src/main.kt").absolutePath
        val resolved = PathSandbox.resolve(root.path, abs)
        assertEquals(File(root, "src/main.kt").canonicalPath, resolved.canonicalPath)
    }

    @Test
    fun `resolveOrNull returns null for escaping path`() {
        val root = tmp.newFolder("project5")
        val outside = tmp.newFolder("outside2")
        assertNull(PathSandbox.resolveOrNull(root.path, "../secret.txt"))
        assertNull(PathSandbox.resolveOrNull(root.path, File(outside, "x.txt").absolutePath))
    }

    @Test
    fun `resolveOrNull returns file for valid path`() {
        val root = tmp.newFolder("project6")
        val f = PathSandbox.resolveOrNull(root.path, "src/main.kt")
        assertNotNull(f)
        assertEquals(File(root, "src/main.kt").canonicalPath, f!!.canonicalPath)
    }

    @Test
    fun `isInside accepts root itself and children but rejects siblings`() {
        val root = tmp.newFolder("project7").canonicalFile
        val child = File(root, "a/b.txt").canonicalFile
        val sibling = tmp.newFolder("project7-copy").canonicalFile
        assertTrue(PathSandbox.isInside(root, root))
        assertTrue(PathSandbox.isInside(root, child))
        assertTrue(!PathSandbox.isInside(root, sibling))
    }
}
