// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

/**
 * Manual dependency container.
 *
 * Every repository is created lazily here and lives as long as the process. Add new
 * dependencies as `val ... by lazy { ... }` so nothing is built before it is first needed.
 *
 * @param context the application context; never an Activity, to avoid leaks.
 */
class AppContainer(private val context: Context) {

    /** Scope for work that outlives any single screen, such as repository observers. */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
