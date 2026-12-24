// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.settings.SettingsRepository

/**
 * Keeps the icon loader in step with the user's icon settings ("Theme app icons", "Icon pack" and "App icons").
 *
 * It also notices when the selected pack is gone, which the app catalog's package signal reports,
 * and then stores "no pack" so the choice does not come back if the pack is reinstalled later.
 */
class IconStyleSync(
    private val apps: AppRepository,
    private val settings: SettingsRepository,
) {

    /** Starts following the settings and package changes in [scope]. */
    fun start(scope: CoroutineScope): Job = scope.launch {
        combine(settings.settings, apps.apps) { current, _ -> current }.collect { current ->
            val selected = current.iconPack
            val pack = if (selected == null) {
                null
            } else {
                val installed = withContext(Dispatchers.IO) { apps.iconPacks.installed() }
                IconPackInfo.effective(selected, installed.map { it.packageName })
            }
            if (selected != null && pack == null) settings.setIconPack(null)
            apps.icons.setPack(pack)
            apps.icons.setThemed(current.themeAllAppIcons)
            apps.icons.setChosenIcons(current.appIcons)
        }
    }
}
