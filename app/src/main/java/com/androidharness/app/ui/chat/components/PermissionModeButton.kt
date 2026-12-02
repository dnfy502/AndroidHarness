package com.androidharness.app.ui.chat.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidharness.app.R
import com.androidharness.app.agent.PermissionMode
import com.androidharness.app.ui.common.BiometricAuth
import com.androidharness.app.ui.common.ExpressiveDropdownMenu as DropdownMenu
import com.androidharness.app.ui.common.ExpressiveDropdownMenuItem as DropdownMenuItem
import com.androidharness.app.ui.common.ExpressiveIconButton
import com.androidharness.app.ui.common.localizedOption
import com.androidharness.app.ui.theme.expressiveEffectsSpec
import com.androidharness.app.ui.theme.expressiveSpatialSpec

/** One glyph per mode, from most careful to least: a raised hand, a shield, a bolt, an open lock. */
internal val PermissionMode.icon: ImageVector
    get() = when (this) {
        PermissionMode.CONFIRM_ALL -> Icons.Outlined.PanTool
        PermissionMode.CONFIRM_RISKY -> Icons.Outlined.Shield
        PermissionMode.FULL_AUTO -> Icons.Outlined.Bolt
        PermissionMode.FULL_ACCESS -> Icons.Outlined.LockOpen
    }

@Composable
internal fun PermissionMode.tint(): Color = when (this) {
    PermissionMode.CONFIRM_ALL -> MaterialTheme.colorScheme.onSurfaceVariant
    PermissionMode.CONFIRM_RISKY -> MaterialTheme.colorScheme.primary
    PermissionMode.FULL_AUTO -> MaterialTheme.colorScheme.error
    PermissionMode.FULL_ACCESS -> FullAccessOrange
}

@Composable
internal fun PermissionMode.description(): String = when (this) {
    PermissionMode.CONFIRM_ALL -> stringResource(R.string.settings_agent_perm_confirm_all)
    PermissionMode.CONFIRM_RISKY -> stringResource(R.string.settings_agent_perm_confirm_risky)
    PermissionMode.FULL_AUTO -> stringResource(R.string.settings_agent_perm_full_auto)
    PermissionMode.FULL_ACCESS -> stringResource(R.string.settings_agent_perm_full_access)
}

/**
 * Icon-only permission switch beside the composer. Tap lists every mode with
 * what it allows; Full access still needs the device credential.
 */
@Composable
internal fun PermissionModeButton(
    mode: PermissionMode,
    onSetMode: (PermissionMode) -> Unit,
    size: Dp = 40.dp,
) {
    val uiContext = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val tint by animateColorAsState(mode.tint(), expressiveEffectsSpec(), label = "permissionTint")
    val container by animateColorAsState(
        if (expanded) MaterialTheme.colorScheme.secondaryContainer else tint.copy(alpha = .12f),
        expressiveEffectsSpec(), label = "permissionContainer")
    val label = uiContext.getString(R.string.ui_permission, localizedOption(mode.label))

    Box {
        ExpressiveIconButton(
            onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); expanded = true },
            glassDecoration = false,
            modifier = Modifier.size(size).testTag("composer-permission")
                .semantics { contentDescription = label },
            shape = CircleShape,
            colors = IconButtonDefaults.iconButtonColors(containerColor = container, contentColor = tint),
        ) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    (scaleIn(expressiveSpatialSpec(), initialScale = .6f) + fadeIn(expressiveEffectsSpec()))
                        .togetherWith(scaleOut(expressiveSpatialSpec(), targetScale = .6f) + fadeOut(expressiveEffectsSpec()))
                },
                label = "permissionIcon",
            ) { shown ->
                Icon(shown.icon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(max = 320.dp).testTag("permission-menu")) {
            Text(stringResource(R.string.settings_agent_group_permissions),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            PermissionMode.entries.forEach { entry ->
                val selected = entry == mode
                val entryTint = entry.tint()
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(localizedOption(entry.label),
                                color = if (entry == PermissionMode.FULL_ACCESS) FullAccessOrange
                                    else MaterialTheme.colorScheme.onSurface)
                            Text(entry.description(), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    leadingIcon = { Icon(entry.icon, contentDescription = null, tint = entryTint) },
                    trailingIcon = {
                        if (selected) Icon(Icons.Filled.Check, stringResource(R.string.settings_selected), tint = entryTint)
                    },
                    modifier = Modifier.semantics { this.selected = selected },
                    onClick = {
                        expanded = false
                        if (selected) return@DropdownMenuItem
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        if (entry == PermissionMode.FULL_ACCESS) {
                            BiometricAuth.requireFullAccessApproval(
                                uiContext,
                                uiContext.getString(R.string.settings_full_access_auth_title),
                                uiContext.getString(R.string.settings_full_access_auth_subtitle),
                                onApproved = { onSetMode(entry) },
                            )
                        } else {
                            onSetMode(entry)
                        }
                    },
                )
            }
        }
    }
}

/** Two or three words for the header, next to the conversation title. */
@Composable
internal fun PermissionMode.shortLabel(): String = when (this) {
    PermissionMode.CONFIRM_ALL -> stringResource(R.string.permission_short_confirm_all)
    PermissionMode.CONFIRM_RISKY -> stringResource(R.string.permission_short_confirm_risky)
    PermissionMode.FULL_AUTO -> stringResource(R.string.permission_short_full_auto)
    PermissionMode.FULL_ACCESS -> stringResource(R.string.permission_short_full_access)
}

/** Small shield + mode label in the header; opens the mode sheet. */
@Composable
internal fun PermissionModeBadge(
    mode: PermissionMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = mode.tint()
    val label = mode.shortLabel()
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = .12f),
        contentColor = tint,
        modifier = modifier.heightIn(min = 32.dp).semantics {
            contentDescription = androidx.compose.ui.platform.LocalContext.current.getString(R.string.ui_permission, label)
        },
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(mode.icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** The full choice, with descriptions, a Full access warning and the app-default link. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PermissionModeSheet(
    mode: PermissionMode,
    globalMode: PermissionMode,
    onSetMode: (PermissionMode) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val uiContext = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.settings_agent_group_permissions), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.permission_sheet_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            PermissionMode.entries.forEach { entry ->
                val selected = entry == mode
                val entryTint = entry.tint()
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                        if (selected) { onDismiss(); return@clickable }
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        if (entry == PermissionMode.FULL_ACCESS) {
                            BiometricAuth.requireFullAccessApproval(
                                uiContext,
                                uiContext.getString(R.string.settings_full_access_auth_title),
                                uiContext.getString(R.string.settings_full_access_auth_subtitle),
                                onApproved = { onSetMode(entry); onDismiss() },
                            )
                        } else {
                            onSetMode(entry)
                            onDismiss()
                        }
                    }.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(entry.icon, contentDescription = null, tint = entryTint)
                    Column(Modifier.weight(1f)) {
                        Text(
                            localizedOption(entry.label),
                            color = if (entry == PermissionMode.FULL_ACCESS) FullAccessOrange else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(entry.description(), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected) Icon(Icons.Filled.Check, stringResource(R.string.settings_selected), tint = entryTint)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                    onDismiss()
                    onOpenSettings()
                }.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.permission_default_for_new, localizedOption(globalMode.label)),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
