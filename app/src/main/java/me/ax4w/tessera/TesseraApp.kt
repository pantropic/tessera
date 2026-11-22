// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.app.Application
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Application entry point.
 *
 * Owns the [AppContainer], the single place where long-lived objects (repositories, data
 * stores) are created. Screens reach it through [Application] context rather than through a
 * dependency-injection framework.
 */
class TesseraApp : Application() {

    /** Shared dependencies for the whole process. Created once in [onCreate]. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.applicationScope.launch { container.settingsRepository.applyStoredThemeMode() }
        container.applicationScope.launch {
            container.settingsRepository.settings
                .map { it.themeAllAppIcons }
                .distinctUntilChanged()
                .collect(container.appRepository.icons::setThemed)
        }
        container.weatherRepository.start(container.applicationScope)
    }
}
