// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.app.Application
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
        container.iconStyleSync.start(container.applicationScope)
        container.weatherRepository.start(container.applicationScope)
    }
}
