// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.ax4w.tessera.R

/**
 * Lists every library in [openSourceLibraries] with its license.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
fun LibrariesScreen(onBack: () -> Unit) {
    SettingsScaffold(title = stringResource(R.string.settings_libraries), onBack = onBack) {
        SettingsSection(stringResource(R.string.settings_libraries)) {
            openSourceLibraries.forEach { SettingsItem(title = it.name, supportingText = it.license) }
        }
    }
}
