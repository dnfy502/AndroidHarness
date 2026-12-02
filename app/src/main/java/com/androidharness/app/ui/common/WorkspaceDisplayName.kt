package com.androidharness.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidharness.app.AppContainer
import com.androidharness.app.data.db.ProjectEntity

/**
 * Reactive [com.androidharness.app.workspace.WorkspaceManager.displayName]. The storage
 * grant is part of the key, so a workspace label switches to "Phone storage" as soon as
 * the user returns from the system permission screen.
 */
@Composable
fun rememberWorkspaceDisplayName(container: AppContainer): (ProjectEntity) -> String {
    val granted by container.workspace.storageGranted.collectAsStateWithLifecycle()
    return remember(container, granted) {
        { project: ProjectEntity -> container.workspace.displayName(project, granted) }
    }
}
