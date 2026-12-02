package com.androidharness.app.ui

import androidx.compose.runtime.Composable
import com.androidharness.app.ui.chat.ChatScreen
import com.androidharness.app.ui.chat.ChatViewModel

@Composable
fun ChatWorkspaceScreen(
    viewModel: ChatViewModel,
    onOpenDrawer: () -> Unit,
    onOpenFile: (String, Int?) -> Unit,
    onNewChat: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenFiles: () -> Unit = {},
    onOpenSubagent: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onNavigateToSession: (String) -> Unit = {},
    searchMessageId: String? = null,
    onNavigateToMessage: (String, String?) -> Unit = { sid, _ -> onNavigateToSession(sid) },
) {
    ChatScreen(
        viewModel = viewModel,
        onOpenDrawer = onOpenDrawer,
        onOpenFile = onOpenFile,
        onNewChat = onNewChat,
        onOpenTerminal = onOpenTerminal,
        onOpenFiles = onOpenFiles,
        onOpenSubagent = onOpenSubagent,
        onOpenSettings = onOpenSettings,
        onNavigateToSession = onNavigateToSession,
        searchMessageId = searchMessageId,
        onNavigateToMessage = onNavigateToMessage,
    )
}
