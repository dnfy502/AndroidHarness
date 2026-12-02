package com.androidharness.app.data

import com.androidharness.app.agent.ThinkingLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
enum class AgentMemory { PRIVATE, SHARED, OFF }

@Serializable
enum class AgentCapability { WEB, IMAGES, GITHUB }

@Serializable
data class AgentKnowledge(val id: String = UUID.randomUUID().toString(), val name: String, val text: String)

/** Instruction-only skill snapshots: scripts and workspace files never become available in Chat. */
@Serializable
data class AgentSkill(val name: String, val content: String)

/** Saved as a value inside the conversation so editing/deleting a preset cannot rewrite old chats. */
@Serializable
data class ChatAgentProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val avatar: String = "spark",
    val description: String = "",
    val instructions: String = "",
    val persona: String = "",
    val model: ChatModelChoice? = null,
    val thinking: ThinkingLevel = ThinkingLevel.OFF,
    val customThinkingLevels: Map<String, String> = emptyMap(),
    val capabilities: Set<AgentCapability> = setOf(AgentCapability.WEB, AgentCapability.IMAGES),
    val memory: AgentMemory = AgentMemory.PRIVATE,
    val sharedHistory: Boolean = false,
    /** Kept so saved agents still load; conversation starters are no longer edited or shown. */
    val starters: List<String> = emptyList(),
    val knowledge: List<AgentKnowledge> = emptyList(),
    val skills: List<AgentSkill> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun validated(): ChatAgentProfile = apply {
        require(id.isNotBlank() && id.length <= 100) { "Invalid agent ID." }
        require(name.isNotBlank() && name.length <= 60) { "Use an agent name of 1–60 characters." }
        require(avatar in AVATARS) { "Choose an agent icon." }
        require(description.length <= 240 && persona.length <= 2_000 && instructions.length <= 8_000) { "Agent instructions are too long." }
        require(model == null || model.providerId.length in 1..500 && model.model.length in 1..500) { "Choose a valid model." }
        require(customThinkingLevels.size <= 64 && customThinkingLevels.all { (key, value) -> key.length in 1..200 && value.length in 1..100 }) { "Invalid saved thinking selection." }
        require(starters.size <= 4 && starters.all { it.isNotBlank() && it.length <= 200 }) { "Use up to four short conversation starters." }
        require(knowledge.size <= MAX_FILES && knowledge.map { it.id }.distinct().size == knowledge.size) { "Use up to eight knowledge files." }
        require(knowledge.all { it.id.length in 1..100 && it.name.length in 1..180 && it.text.isNotBlank() && it.text.length <= MAX_FILE_CHARS }) { "A knowledge file is empty or too large." }
        require(knowledge.sumOf { it.text.length } <= MAX_KNOWLEDGE_CHARS) { "Knowledge is limited to 96,000 characters per agent." }
        require(skills.size <= 6 && skills.map { it.name }.distinct().size == skills.size &&
            skills.all { it.name.length in 1..100 && it.content.length in 1..8_000 } && skills.sumOf { it.content.length } <= 24_000) { "Choose up to six skills with at most 24,000 characters in total." }
    }

    companion object {
        const val MAX_AGENTS = 24
        const val MAX_FILES = 8
        const val MAX_FILE_CHARS = 32_000
        const val MAX_KNOWLEDGE_CHARS = 96_000
        val AVATARS = listOf("spark", "study", "write", "research", "idea", "travel")
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decodeList(raw: String?): List<ChatAgentProfile> = raw?.let { json.decodeFromString<List<ChatAgentProfile>>(it) }.orEmpty()
        fun encodeList(profiles: List<ChatAgentProfile>): String {
            require(profiles.size <= MAX_AGENTS && profiles.map { it.id }.distinct().size == profiles.size) { "Agent library is full." }
            profiles.forEach { it.validated() }
            return json.encodeToString(profiles)
        }
    }
}

object AgentKnowledgeSearch {
    data class Hit(val file: AgentKnowledge, val passage: Int, val text: String, val score: Double)
    fun passages(file: AgentKnowledge): List<Hit> = file.text.windowed(1_400, 1_200, partialWindows = true).mapIndexed { index, text ->
        Hit(file, index + 1, text, 0.0)
    }
    fun search(files: List<AgentKnowledge>, query: String, fileId: String? = null): List<Hit> = files
        .filter { fileId == null || it.id == fileId }
        .flatMap { file -> passages(file).map { it.copy(score = MemoryMatch.relevance(it.text + " " + file.name, query)) } }
        .filter { query.isBlank() || it.score > 0 }
        .sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.file.name }.thenBy { it.passage })
        .take(6)
}
