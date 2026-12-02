package com.androidharness.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidharness.app.R
import com.androidharness.app.AppContainer
import com.androidharness.app.ui.common.SecureScreenEffect
import com.androidharness.app.ui.common.TextButton

private fun grantLabel(key: String): String = when {
    key.startsWith("tool:") -> "Tool: ${key.removePrefix("tool:")}"
    key.startsWith("folder:") -> "Folder: ${key.removePrefix("folder:")}"
    key.startsWith("mcp:") -> "MCP server: ${key.removePrefix("mcp:")}"
    else -> key.replaceFirst("#", ": ")
}

@Composable
internal fun RememberedPermissionsSection(container: AppContainer) {
    val grants by container.runManager.rememberedGrants.collectAsStateWithLifecycle()
    val workspace by container.workspace.current.collectAsStateWithLifecycle(initialValue = null)
    val selected = grants.filter { it.workspacePath == workspace?.displayPath || it.workspacePath == "*" }
    SecureScreenEffect(container, selected.isNotEmpty())
    SettingsPanel(Modifier.fillMaxWidth().settingsAnchor(R.string.settings_permissions_title)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.settings_permissions_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.settings_permissions_note),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (selected.isEmpty()) Text(stringResource(R.string.settings_permissions_empty), style = MaterialTheme.typography.bodyMedium)
            else if (selected.size > 1) TextButton(onClick = { selected.forEach(container.runManager::revokeGrant) }) {
                Text(stringResource(R.string.settings_permissions_revoke_all))
            }
            selected.forEach { grant ->
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(grantLabel(grant.key), style = MaterialTheme.typography.bodyMedium)
                        Text(if (grant.saved) stringResource(R.string.settings_permissions_saved)
                            else stringResource(R.string.settings_permissions_run, grant.sessionId.take(8)), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { container.runManager.revokeGrant(grant) }) { Text(stringResource(R.string.settings_action_revoke)) }
                }
            }
        }
    }
}
