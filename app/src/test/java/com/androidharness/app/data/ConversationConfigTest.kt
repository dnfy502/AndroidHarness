package com.androidharness.app.data

import com.androidharness.app.agent.PermissionMode
import org.junit.Assert.*
import org.junit.Test

class ConversationConfigTest {
    @Test fun globalInstructionsAreInheritedUnlessReplacedAndAreExcludedWhenPersonalizationIsOff() {
        val conversation = ConversationConfig()
        assertEquals("global", conversation.effectiveInstructions("global"))
        val custom = conversation.copy(instructions = "local", useGlobalInstructions = false)
        assertEquals("local", custom.effectiveInstructions("global"))
        assertEquals("", custom.copy(instructions = "").effectiveInstructions("global"))
        assertEquals("global", custom.copy(useGlobalInstructions = true).effectiveInstructions("global"))
        assertEquals("", conversation.copy(personalizationEnabled = false).effectiveInstructions("global"))
        assertEquals(custom, ConversationConfig.decode(ConversationConfig.encode(custom)))
    }

    @Test fun legacyKindStaysReadableAndNoLongerChangesInstructions() {
        val legacyChat = ConversationConfig.decode("""{"kind":"CHAT","instructions":"legacy custom"}""")
        val legacyCode = ConversationConfig.decode("""{"kind":"CODE"}""")
        assertEquals(ConversationKind.CHAT, legacyChat.kind)
        assertEquals(ConversationKind.CODE, legacyCode.kind)
        // The unified conversation follows the same instruction rules whatever the old kind said.
        assertFalse(legacyChat.useGlobalInstructions)
        assertEquals("legacy custom", legacyChat.effectiveInstructions("global"))
        assertEquals("global", legacyCode.effectiveInstructions("global"))
    }

    @Test fun damagedConfigurationFallsBackToConfirmAll() {
        assertEquals(PermissionMode.CONFIRM_ALL, ConversationConfig.decode("broken").permissionMode)
        assertEquals(PermissionMode.CONFIRM_ALL, ConversationConfig.decode("{}").permissionMode)
        assertEquals(PermissionMode.CONFIRM_ALL, ConversationConfig.decode("""{"kind":"FUTURE"}""").permissionMode)
        assertNull(ConversationConfig.decode(null).permissionMode)
    }

    @Test fun legacyPreferencesSurvivePersistence() {
        val saved = ConversationConfig(ConversationKind.CHAT, toolsEnabled = true,
            selectedTools = setOf(ChatTool.WEB_SEARCH, ChatTool.ARTIFACTS), draftText = "An unsent idea")
        assertEquals(saved, ConversationConfig.decode(ConversationConfig.encode(saved)))
    }

    @Test fun chatInstructionsAndPersonalizationSurvivePersistence() {
        val saved = ConversationConfig(
            instructions = "Answer in German and stay brief.",
            personalizationEnabled = false,
        )
        assertEquals(saved, ConversationConfig.decode(ConversationConfig.encode(saved)))
        val legacy = ConversationConfig.decode("{\"kind\":\"CHAT\"}")
        assertEquals("", legacy.instructions)
        assertTrue(legacy.personalizationEnabled)
    }

    @Test fun chatImageFrequencyDefaultsAndSurvivesPersistence() {
        assertEquals(ImageFrequency.DEFAULT, ConversationConfig.decode("{\"kind\":\"CHAT\"}").imageFrequency)
        val saved = ConversationConfig(imageFrequency = ImageFrequency.ALWAYS)
        assertEquals(saved, ConversationConfig.decode(ConversationConfig.encode(saved)))
    }
}
