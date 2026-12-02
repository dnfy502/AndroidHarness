package com.androidharness.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * Legacy conversation type. Kept readable so old conversations and backups
 * decode unchanged, but no code branches on it: every conversation now has the
 * same tools and permissions.
 */
@Serializable
enum class ConversationKind { CODE, CHAT }

@Serializable
enum class ChatTool { WEB_SEARCH, WEB_PAGES, ARTIFACTS }

/** How readily the assistant adds pictures to answers. */
@Serializable
enum class ImageFrequency { NONE, LESS, DEFAULT, MORE, ALWAYS }

/** Per-conversation settings. Approvals and tool access come from the risk tiers, not from this type. */
@Serializable
data class ConversationConfig(
    /** Legacy type field: readable, ignored. */
    val kind: ConversationKind = ConversationKind.CODE,
    val toolsEnabled: Boolean = false,
    val selectedTools: Set<ChatTool> = setOf(ChatTool.WEB_SEARCH, ChatTool.WEB_PAGES),
    val sourceChatId: String? = null,
    val draftText: String = "",
    /** Per-conversation replacement for the global instructions. */
    val instructions: String = "",
    /** Off means no saved memory, no memory tools, and no custom instructions. */
    val personalizationEnabled: Boolean = true,
    /** Per-conversation image appetite; the assistant decides the exact count. */
    val imageFrequency: ImageFrequency = ImageFrequency.DEFAULT,
    /** Old nonempty per-conversation instructions remain overrides; other conversations inherit the app setting. */
    val useGlobalInstructions: Boolean = instructions.isBlank(),
    /** Legacy saved agent profile: decodable, never applied. */
    val agent: ChatAgentProfile? = null,
    /** Approval mode for this conversation; null inherits the project, then the app default. */
    val permissionMode: com.androidharness.app.agent.PermissionMode? = null,
) {
    fun effectiveInstructions(global: String): String =
        if (!personalizationEnabled) "" else
            (if (useGlobalInstructions) global else instructions).trim().take(MAX_INSTRUCTIONS_CHARS)

    companion object {
        const val MAX_INSTRUCTIONS_CHARS = 4_000
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decode(value: String?): ConversationConfig = if (value == null) ConversationConfig() else
            runCatching {
                val fields = json.parseToJsonElement(value).jsonObject
                require("kind" in fields)
                json.decodeFromJsonElement<ConversationConfig>(fields)
            }
                // A damaged configuration must never unlock anything. Confirm every action until the user changes it.
                .getOrElse { ConversationConfig(permissionMode = com.androidharness.app.agent.PermissionMode.CONFIRM_ALL) }
        fun encode(value: ConversationConfig): String = json.encodeToString(value)
    }
}
