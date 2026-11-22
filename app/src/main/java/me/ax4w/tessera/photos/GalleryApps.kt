// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import me.ax4w.tessera.apps.DefaultHandlers

/**
 * Knows which apps view images: the default gallery and every other viewer. Empty until the first
 * [refresh]; the start screen refreshes whenever the launcher becomes visible, so a newly chosen
 * default gallery is picked up without polling.
 *
 * @param handlers resolves the apps that handle the image-viewing intent.
 */
class GalleryApps(private val handlers: DefaultHandlers) {

    private val _info = MutableStateFlow(GalleryInfo())

    /** The image-viewing apps found by the latest [refresh]. */
    val info: StateFlow<GalleryInfo> = _info

    /** Looks the image-viewing apps up again, off the main thread. */
    suspend fun refresh() {
        _info.value = withContext(Dispatchers.IO) {
            val intent = DefaultHandlers.imageViewIntent()
            GalleryInfo(handlers.defaultPackage(intent), handlers.handlerPackages(intent))
        }
    }
}
