package com.androidharness.app.core

import com.androidharness.app.data.AppSettings
import com.androidharness.app.data.ConversationConfig
import com.androidharness.app.data.ChatHistoryPolicy
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ChatHistoryTest {
    private val hit = ChatHistoryMatch("saved", "message", "Earlier work", "A useful answer", updatedAt = 123)

    @Test fun everyConversationSharesOneHistoryPool() {
        val old = Json.decodeFromString<AppSettings>("{}")
        assertTrue(ChatHistoryPolicy.canRead(ConversationConfig(), ConversationConfig(), old))
        assertTrue(ChatHistoryPolicy.canRead(ConversationConfig(instructions = "x"), ConversationConfig(), old))
    }

    @Test fun personalizationStillRestrictsSearch() {
        assertFalse(ChatHistoryPolicy.canRead(ConversationConfig(personalizationEnabled = false), ConversationConfig(), AppSettings()))
    }

    @Test fun cardsSurvivePersistenceAndRequireSuccessfulHistoryToolResults() {
        val receipt = GenerationMetadata(chatHistory = ChatHistoryReceipt(listOf(hit)))
        val saved = GenerationMetadata.decode(GenerationMetadata.encode(receipt))
        assertEquals(receipt, saved)
        val call = ChatMessage(Role.ASSISTANT, toolCalls = listOf(ToolCallData("find", "search_chats", "{}")))
        val result = ChatMessage(Role.TOOL, toolCallId = "find", generation = saved)
        assertEquals(listOf(hit), ChatHistoryPresentation.matches(listOf(call, result)))
        assertTrue(ChatHistoryPresentation.matches(listOf(result)).isEmpty())
        assertTrue(ChatHistoryPresentation.matches(listOf(call, result.copy(isError = true))).isEmpty())
        assertTrue(ChatHistoryPresentation.matches(listOf(call, result.copy(role = Role.ASSISTANT))).isEmpty())
        val wrong = call.copy(toolCalls = listOf(ToolCallData("find", "web_search", "{}")))
        assertTrue(ChatHistoryPresentation.matches(listOf(wrong, result)).isEmpty())
    }

    @Test fun repeatedMatchesKeepAnExactMessageInsteadOfARecentChatLink() {
        val calls = ChatMessage(Role.ASSISTANT, toolCalls = listOf(ToolCallData("find", "search_chats", "{}"), ToolCallData("recent", "recent_chats", "{}")))
        val found = ChatMessage(Role.TOOL, toolCallId = "find", generation = GenerationMetadata(chatHistory = ChatHistoryReceipt(listOf(hit))))
        val recent = ChatMessage(Role.TOOL, toolCallId = "recent", generation = GenerationMetadata(chatHistory = ChatHistoryReceipt(listOf(hit.copy(messageId = null)))))
        assertEquals(listOf(hit), ChatHistoryPresentation.matches(listOf(calls, found, recent)))
    }

    @Test fun onlyTheChatsTheAgentSettledOnAreShown() {
        fun result(id: String, vararg hits: ChatHistoryMatch) =
            ChatMessage(Role.TOOL, toolCallId = id, generation = GenerationMetadata(chatHistory = ChatHistoryReceipt(hits.toList())))
        val browsed = (1..12).map { hit.copy(sessionId = "recent-$it", messageId = null) }
        val searched = (1..8).map { hit.copy(sessionId = "found-$it") }
        val calls = ChatMessage(Role.ASSISTANT, toolCalls = listOf(
            ToolCallData("recent", "recent_chats", "{}"), ToolCallData("find", "search_chats", "{}"), ToolCallData("read", "read_chat_snippet", "{}")))
        val recent = result("recent", *browsed.toTypedArray())
        val found = result("find", *searched.toTypedArray())
        val opened = result("read", hit.copy(sessionId = "found-3", messageId = null))

        assertEquals(listOf(searched[2]), ChatHistoryPresentation.matches(listOf(calls, recent, found, opened)))
        assertEquals(searched, ChatHistoryPresentation.matches(listOf(calls, recent, found)))
        assertEquals(browsed, ChatHistoryPresentation.matches(listOf(calls, recent)))
    }

    @Test fun theAnswerPlacesChatCardsAndOnlyFoundChatsResolve() {
        val calls = ChatMessage(Role.ASSISTANT, toolCalls = listOf(ToolCallData("find", "search_chats", "{}")))
        val found = ChatMessage(Role.TOOL, toolCallId = "find", generation = GenerationMetadata(chatHistory = ChatHistoryReceipt(listOf(
            hit.copy(sessionId = "a"), hit.copy(sessionId = "b")))))
        val turn = listOf(calls, found)
        val placed = "Here it is.\n\n```harness-ui\n{\"type\":\"chats\",\"title\":\"Earlier\",\"ids\":[\"b\",\"made-up\",\"b\"]}\n```\n\nMore text."
        val node = com.androidharness.app.core.response.RichResponse.parse(placed)
            .filterIsInstance<com.androidharness.app.core.response.RichResponse.Part.Content>().single().node
        assertEquals(com.androidharness.app.core.response.RichResponse.Node.Chats("Earlier", listOf("b", "made-up")), node)
        assertTrue(ChatHistoryPresentation.fallback(turn, placed).isEmpty())
        assertEquals(listOf("a", "b"), ChatHistoryPresentation.fallback(turn, "No block here.").map { it.sessionId })
        val known = ChatHistoryPresentation.found(turn).associateBy { it.sessionId }
        assertEquals(listOf("b"), listOf("b", "made-up").mapNotNull { known[it]?.sessionId })
    }
}
