package com.androidharness.app.tools

import com.androidharness.app.workspace.FileFs
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** READ-tier file tools reach absolute paths anywhere; writes keep the workspace boundary. */
class ReadAnywhereRoutingTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun args(vararg pairs: Pair<String, String>) = buildJsonObject { pairs.forEach { (k, v) -> put(k, v) } }

    private val readCommand = object : Tool {
        override val name = "shell"
        override val description = "Read-only shell fixture"
        override val parametersSchema = Schema.obj(emptyMap())
        override val isReadOnly = false
        override fun riskTier(args: JsonObject) = RiskTier.READ
        override suspend fun execute(args: JsonObject, ctx: ToolContext) = ToolResult(true, "")
    }

    @Test
    fun `reads accept absolute paths outside the workspace while writes stay contained`() {
        val root = tmp.newFolder("workspace")
        val outside = tmp.newFolder("outside")
        val target = File(outside, "notes.txt").apply { writeText("outside") }
        File(root, "inside.txt").writeText("inside")
        val fs = FileFs(root)

        val read = WorkspaceToolRouting.route(ReadFileTool(), args("path" to target.absolutePath), fs)
        assertTrue(read.readOutsideWorkspace)
        assertEquals("outside", read.workspace.resolve(target.absolutePath).readText())

        // Relative paths keep anchoring at the workspace root and stay bounded.
        val relative = WorkspaceToolRouting.route(ReadFileTool(), args("path" to "inside.txt"), fs)
        assertFalse(relative.readOutsideWorkspace)
        assertEquals("inside", relative.workspace.resolve("inside.txt").readText())

        // A write to the same absolute path never gets the unbounded resolver.
        val write = WorkspaceToolRouting.route(WriteFileTool(), args("path" to target.absolutePath), fs)
        assertFalse(write.readOutsideWorkspace)
        assertThrows(ToolFailure::class.java) { write.workspace.resolve(target.absolutePath) }

        // READ-tier shell commands may start in an absolute folder outside the root.
        val shell = WorkspaceToolRouting.route(readCommand, args("cwd" to outside.absolutePath), fs)
        assertTrue(shell.readOutsideWorkspace)
    }
}
