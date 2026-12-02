package com.androidharness.app.data

import kotlinx.serialization.Serializable

/**
 * Legacy start-screen preference, kept readable so old backups and DataStore
 * values load. The app now always resumes the last conversation when there is one.
 */
@Serializable
enum class StartScreen {
    CODE, CHAT, LAST_SELECTED;

    companion object { fun fromStored(value: String?): StartScreen = entries.firstOrNull { it.name == value } ?: LAST_SELECTED }
}

/** Legacy Chat start preference, readable only. */
@Serializable
enum class ChatStartMode {
    NEW_CHAT, LAST_CHAT;

    companion object { fun fromStored(value: String?): ChatStartMode = entries.firstOrNull { it.name == value } ?: NEW_CHAT }
}

/** Legacy Code start preference, readable only. */
@Serializable
enum class CodeStartMode {
    NEW_CODE, LAST_CODE;

    companion object { fun fromStored(value: String?): CodeStartMode = entries.firstOrNull { it.name == value } ?: LAST_CODE }
}

/** One startup rule: resume the last conversation unless it was archived. */
internal data class ConversationStartup(val sessionId: String?) {
    companion object {
        fun resolve(settings: AppSettings): ConversationStartup = ConversationStartup(
            settings.lastActiveSessionId?.takeIf { it.isNotBlank() && it !in settings.archivedSessions },
        )
    }
}
