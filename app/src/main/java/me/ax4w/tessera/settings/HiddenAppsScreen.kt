// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.HiddenApps
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.components.AppIcon

/**
 * The page listing the apps hidden from the app list, each with an "Unhide" button, or a friendly
 * message when none is hidden.
 *
 * Only hidden apps that are installed are listed. The key of an uninstalled app stays stored
 * ([HiddenApps]), so if the app comes back it is still hidden; it just has nothing to show here.
 *
 * @param onBack returns to the App list page.
 */
@Composable
internal fun HiddenAppsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val installed by appContainer().appRepository.apps.collectAsStateWithLifecycle()
    val hidden = remember(installed, settings.hiddenApps) {
        HiddenApps.installedHidden(installed, HiddenApps.decodeAll(settings.hiddenApps)) { it.key }
    }
    SettingsScaffold(title = stringResource(R.string.settings_hidden_apps), onBack = onBack) {
        if (hidden.isEmpty()) {
            CenteredMessage { MessageText(R.string.settings_hidden_apps_empty) }
        } else {
            SettingsSection(null) {
                for (app in hidden) {
                    val unhideLabel = stringResource(R.string.settings_hidden_apps_unhide_app, app.label)
                    SettingsItem(
                        title = app.label,
                        leading = { AppIcon(app.key, tint = MaterialTheme.colorScheme.onSurface) },
                        trailing = {
                            TextButton(onClick = { viewModel.unhideApp(app.key) }) {
                                // The visible word is short; screen readers hear which app it unhides.
                                Text(
                                    text = stringResource(R.string.settings_hidden_apps_unhide),
                                    modifier = Modifier.semantics { contentDescription = unhideLabel },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}
