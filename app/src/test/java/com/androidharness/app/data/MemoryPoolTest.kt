package com.androidharness.app.data

import com.androidharness.app.data.db.MemoryEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryPoolTest {
    private fun memory(id: String, section: String) = MemoryEntity(id, "A saved fact", createdAt = 1, updatedAt = 1, section = section)

    @Test fun oneSharedPoolSeesLegacyChatAndCodeEntries() {
        for (legacy in listOf("CHAT", "CODE", "SHARED")) {
            assertTrue(MemoryAccess.belongsTo(memory(legacy, legacy), MemorySection.SHARED))
        }
    }
}
