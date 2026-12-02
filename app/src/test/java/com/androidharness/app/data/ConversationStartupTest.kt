package com.androidharness.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ConversationStartupTest {
    @Test fun legacyPreferencesStillDecode() {
        assertEquals(StartScreen.LAST_SELECTED, AppSettings().startScreen)
        assertEquals(StartScreen.LAST_SELECTED, StartScreen.fromStored(null))
        assertEquals(StartScreen.LAST_SELECTED, StartScreen.fromStored("future"))
        assertEquals(StartScreen.LAST_SELECTED, Json.decodeFromString<AppSettings>("{}").startScreen)
        assertEquals(ChatStartMode.NEW_CHAT, ChatStartMode.fromStored(null))
        assertEquals(ChatStartMode.NEW_CHAT, ChatStartMode.fromStored("future"))
        assertEquals(CodeStartMode.LAST_CODE, CodeStartMode.fromStored(null))
        assertEquals(CodeStartMode.LAST_CODE, CodeStartMode.fromStored("future"))
    }

    @Test fun lastConversationResumesUnlessArchived() {
        val settings = AppSettings(lastActiveSessionId = "previous")
        assertEquals("previous", ConversationStartup.resolve(settings).sessionId)
        assertNull(ConversationStartup.resolve(settings.copy(lastActiveSessionId = null)).sessionId)
        assertNull(ConversationStartup.resolve(settings.copy(lastActiveSessionId = "")).sessionId)
        assertNull(ConversationStartup.resolve(settings.copy(archivedSessions = setOf("previous"))).sessionId)
    }

    @Test fun startPreferencesDoNotChangeResumeBehaviour() {
        val settings = AppSettings(lastActiveSessionId = "previous", startScreen = StartScreen.CHAT,
            chatStart = ChatStartMode.NEW_CHAT, codeStart = CodeStartMode.NEW_CODE)
        assertEquals("previous", ConversationStartup.resolve(settings).sessionId)
        assertEquals("previous", ConversationStartup.resolve(settings.copy(
            startScreen = StartScreen.CODE, chatStart = ChatStartMode.LAST_CHAT, codeStart = CodeStartMode.LAST_CODE)).sessionId)
    }
}
