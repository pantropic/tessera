// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind

/**
 * The apps that handle one kind of intent, as found on the device: image viewers for the photo
 * slideshow, clock apps for the clock face.
 *
 * @property defaultPackage the package of the default handler (the gallery, the clock), or null if the
 *   user has none.
 * @property packages every package with an activity that handles the intent.
 */
data class HandlerInfo(
    val defaultPackage: String? = null,
    val packages: Set<String> = emptySet(),
) {
    /** Whether [app] handles the intent. */
    fun handles(app: AppKey): Boolean = app.packageName == defaultPackage || app.packageName in packages

    /**
     * What a per-tile switch for this intent's live content shows on [tile]: on or off, or null if the
     * tile has no such switch (it is not an app that handles the intent). The user's [choice] wins; an
     * unset one follows the default: on for the default handler, off for the rest.
     */
    fun tileChoice(tile: Tile, choice: Boolean?): Boolean? {
        val app = (tile.kind as? TileKind.App)?.app?.takeIf(::handles) ?: return null
        return choice ?: (app.packageName == defaultPackage)
    }
}

/**
 * Knows which apps handle [intent]: the default and every other. Empty until the first [refresh]; the
 * start screen refreshes whenever the launcher becomes visible, so a newly chosen default app is
 * picked up without polling.
 *
 * @param handlers resolves the apps that handle the intent.
 * @param intent the intent, such as [DefaultHandlers.imageViewIntent].
 * @param alternatives further intents whose handlers count too.
 */
class HandlerApps(private val handlers: DefaultHandlers, private val intent: Intent, private vararg val alternatives: Intent) {

    private val _info = MutableStateFlow(HandlerInfo())

    /** The handling apps found by the latest [refresh]. */
    val info: StateFlow<HandlerInfo> = _info

    /** Looks the handling apps up again, off the main thread. */
    suspend fun refresh() {
        _info.value = withContext(Dispatchers.IO) {
            HandlerInfo(handlers.defaultPackage(intent), (alternatives.toList() + intent).flatMapTo(HashSet(), handlers::handlerPackages))
        }
    }
}
