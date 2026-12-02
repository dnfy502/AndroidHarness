package com.androidharness.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.rounded.Code
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.androidharness.app.R
import com.androidharness.app.data.AppSettings
import com.androidharness.app.data.ChatStartMode
import com.androidharness.app.data.CodeStartMode
import com.androidharness.app.data.ImageFrequency
import com.androidharness.app.data.ConversationConfig
import kotlinx.coroutines.launch
import com.androidharness.app.data.StartScreen
import com.androidharness.app.ui.common.imageFrequencyDescription
import com.androidharness.app.ui.common.imageFrequencyLabel
import com.androidharness.app.ui.common.RadioButton
import com.androidharness.app.ui.common.TextButton

@Composable
internal fun ChatOptionsSection(
    settings: AppSettings,
    onKeepThinkingCollapsed: (Boolean) -> Unit,
    onImageFrequency: (ImageFrequency) -> Unit,
    onInstructions: suspend (String) -> Unit,
    reminders: com.androidharness.app.reminders.ReminderManager? = null,
    onRemindersEnabled: (Boolean) -> Unit = {},
) {
    SettingsAnchor(R.string.chat_global_instructions) {
        val scope = rememberCoroutineScope()
        var editing by rememberSaveable { mutableStateOf(false) }
        var text by rememberSaveable(settings.chatInstructions) { mutableStateOf(settings.chatInstructions) }
        var saving by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        val saveFailed = stringResource(R.string.chat_settings_save_failed)
        SettingsPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clickable { text = settings.chatInstructions; error = null; editing = true }
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.chat_global_instructions), style = MaterialTheme.typography.titleSmall)
                    Text(settings.chatInstructions.ifBlank { stringResource(R.string.chat_global_instructions_summary) },
                        maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(androidx.compose.material.icons.Icons.Rounded.Edit, null, Modifier.padding(start = 12.dp).size(20.dp))
            }
        }
        if (editing) AlertDialog(
            onDismissRequest = { if (!saving) editing = false },
            title = { Text(stringResource(R.string.chat_global_instructions)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.chat_global_instructions_desc), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = text, onValueChange = { text = it.take(ConversationConfig.MAX_INSTRUCTIONS_CHARS) },
                    enabled = !saving, label = { Text(stringResource(R.string.chat_settings_instructions)) },
                    placeholder = { Text(stringResource(R.string.chat_settings_instructions_hint)) },
                    minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { TextButton(onClick = {
                saving = true; error = null
                scope.launch {
                    try { onInstructions(text); editing = false }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { error = e.message ?: saveFailed }
                    finally { saving = false }
                }
            }, enabled = !saving) { Text(stringResource(R.string.settings_action_save)) } },
            dismissButton = { TextButton(onClick = { editing = false }, enabled = !saving) {
                Text(stringResource(R.string.settings_action_cancel))
            } },
        )
    }
    SettingsPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().settingsAnchor(R.string.chat_keep_thinking_collapsed).toggleable(value = settings.chatKeepThinkingCollapsed, role = Role.Switch, onValueChange = onKeepThinkingCollapsed).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.chat_keep_thinking_collapsed), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.chat_keep_thinking_collapsed_desc), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = settings.chatKeepThinkingCollapsed, onCheckedChange = null)
        }
    }
    if (reminders != null) ChatRemindersSection(settings.chatRemindersEnabled, reminders, onRemindersEnabled)
    SettingsAnchor(R.string.settings_image_frequency) {
        ChoicePanel(
            title = R.string.settings_image_frequency,
            options = ImageFrequency.entries,
            selected = settings.chatImageFrequency,
            onSelect = onImageFrequency,
            label = { imageFrequencyLabel(it) },
            description = { imageFrequencyDescription(it) },
        )
    }
}

@Composable
private fun <T> ChoicePanel(
    @StringRes title: Int,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    description: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    SettingsPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.selectableGroup()) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
            options.forEachIndexed { index, option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).selectable(
                        selected = selected == option,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    ).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(label(option)), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(description(option)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RadioButton(selected = selected == option, onClick = null)
                }
                if (index < options.lastIndex) HorizontalDivider(
                    Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f),
                )
            }
        }
    }
}

/** Each side controls what its assistant can retrieve from the other mode. */
@Composable
internal fun ChatHistoryAccessOption(chat: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val title = if (chat) R.string.chat_search_code_chats else R.string.code_search_chat_chats
    val content: @Composable () -> Unit = {
        SettingsPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(if (chat) R.string.chat_search_code_chats_desc else R.string.code_search_chat_chats_desc),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = null)
            }
        }
    }
    if (chat) SettingsAnchor(R.string.chat_search_code_chats, content = content)
    else SettingsAnchor(R.string.code_search_chat_chats, content = content)
}
