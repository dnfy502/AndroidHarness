package com.androidharness.app.workspace

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceDisplayNameTest {
    @Test fun `built-in workspace follows the storage grant`() {
        assertEquals("App storage", WorkspaceManager.displayName("App workspace", WorkspaceManager.KIND_APP, storageGranted = false))
        assertEquals("Phone storage", WorkspaceManager.displayName("App workspace", WorkspaceManager.KIND_APP, storageGranted = true))
    }

    @Test fun `renamed built-in workspace keeps its custom name`() {
        assertEquals("Notes", WorkspaceManager.displayName("Notes", WorkspaceManager.KIND_APP, storageGranted = true))
    }

    @Test fun `other workspaces keep their stored name`() {
        assertEquals("Documents", WorkspaceManager.displayName("Documents", WorkspaceManager.KIND_SHELL, storageGranted = true))
    }
}
