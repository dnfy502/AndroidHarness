package com.androidharness.app.workspace

import com.androidharness.app.tools.ToolFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

/**
 * The default workspace under All files access: shared storage is the root,
 * relative paths anchor there, absolute paths are allowed under it (plus the
 * private folder), and everything else stays blocked.
 */
class PhoneStorageFsTest {

    private fun tempRoot(): File = createTempDirectory("harness-phone").toFile()

    @Test
    fun `relative path anchors at shared storage`() {
        val root = tempRoot()
        try {
            File(root, "Download/a.txt").apply { parentFile.mkdirs(); writeText("shared") }
            val fs = PhoneStorageFs(root)
            assertEquals("shared", fs.resolve("Download/a.txt").readText())
            assertEquals(root.absolutePath, fs.displayPath)
            assertEquals(root.canonicalPath, fs.shellRoot.canonicalPath)
            assertFalse(fs.isSaf)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `absolute path under shared storage is accepted`() {
        val root = tempRoot()
        try {
            val file = File(root, "Documents/b.txt")
            file.parentFile.mkdirs()
            file.writeText("absolute")
            val fs = PhoneStorageFs(root)
            assertEquals("absolute", fs.resolve(file.absolutePath).readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `absolute path under the private folder stays reachable`() {
        val root = tempRoot()
        val private = createTempDirectory("harness-phone-private").toFile()
        try {
            val file = File(private, "workspace/notes.md").apply { parentFile.mkdirs(); writeText("private") }
            val fs = PhoneStorageFs(root, extraRoots = listOf(private))
            assertEquals("private", fs.resolve(file.absolutePath).readText())
        } finally {
            root.deleteRecursively()
            private.deleteRecursively()
        }
    }

    @Test
    fun `paths outside shared storage are blocked`() {
        val root = tempRoot()
        val outside = createTempDirectory("harness-phone-outside").toFile()
        try {
            File(outside, "secret.txt").writeText("nope")
            val fs = PhoneStorageFs(root)
            assertThrows(ToolFailure::class.java) { fs.resolve(outside.absolutePath + "/secret.txt") }
            assertThrows(ToolFailure::class.java) { fs.resolve("../${outside.name}/secret.txt") }
        } finally {
            root.deleteRecursively()
            outside.deleteRecursively()
        }
    }
}
