// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.TileRepository

/**
 * Manual dependency container.
 *
 * Every repository is created lazily here and lives as long as the process. Add new
 * dependencies as `val ... by lazy { ... }` so nothing is built before it is first needed.
 * Screens get their dependencies through [me.ax4w.tessera.ui.tesseraViewModel].
 *
 * @param context the application context; never an Activity, to avoid leaks.
 */
class AppContainer(private val context: Context) {

    /** Scope for work that outlives any single screen, such as repository observers. */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Installed apps, launching, and icons. */
    val appRepository: AppRepository by lazy { AppRepository(context, applicationScope) }

    /** The start screen layout. */
    val tileRepository: TileRepository by lazy { TileRepository(context) }

    /** User preferences. */
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }
}
