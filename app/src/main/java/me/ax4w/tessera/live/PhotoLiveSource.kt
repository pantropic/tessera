// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.photos.GalleryApps
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.showsPhotos
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile

/**
 * Gives gallery app tiles a [PhotoFace] with the slideshow's photos. Which tiles qualify is decided
 * by [me.ax4w.tessera.photos.showsPhotos]; other tiles, and tiles without photos or without
 * permission (they show a prompt instead), get nothing. The photos are only watched while a
 * qualifying tile is collected.
 *
 * @param photos where the photos come from.
 * @param galleryApps which apps view images.
 * @param settings the launcher settings, for [LauncherSettings.livePhotos].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoLiveSource(
    private val photos: PhotoRepository,
    private val galleryApps: GalleryApps,
    private val settings: Flow<LauncherSettings>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> =
        combine(galleryApps.info, settings) { gallery, settings -> gallery.showsPhotos(tile, settings.livePhotos) }
            .distinctUntilChanged()
            .flatMapLatest { shows ->
                if (shows) {
                    photos.photos.map { list -> listOfNotNull(PhotoFace(list).takeIf { list.isNotEmpty() }) }
                } else {
                    flowOf(emptyList())
                }
            }
}
