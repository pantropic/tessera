// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import kotlin.random.Random
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind

/*
 * The rules of the photo slideshow, free of Android so they can be unit-tested: which tiles show
 * photos, which photos a source yields, and how photo folders are listed.
 */

/** Most photos the slideshow keeps from its source. */
const val PHOTO_LIMIT = 100

/**
 * The apps that can show images, as found on the device.
 *
 * @property defaultPackage the package of the default image viewer (the gallery), or null if the
 *   user has none.
 * @property viewerPackages every package with an activity that views images.
 */
data class GalleryInfo(
    val defaultPackage: String? = null,
    val viewerPackages: Set<String> = emptySet(),
)

/** Whether [app] can show images and so may get a photo slideshow. */
fun GalleryInfo.canShowPhotos(app: AppKey): Boolean =
    app.packageName == defaultPackage || app.packageName in viewerPackages

/**
 * What the "Photo slideshow" switch of [tile] shows: whether the slideshow is on, or null if the
 * tile cannot have one (not an image-viewing app). Ignores the global setting. An unset choice
 * follows the default: on for the default gallery app, off for the rest.
 */
fun GalleryInfo.tileSlideshowChoice(tile: Tile): Boolean? {
    val app = (tile.kind as? TileKind.App)?.app?.takeIf { canShowPhotos(it) } ?: return null
    return tile.photoSlideshow ?: (app.packageName == defaultPackage)
}

/** Whether [tile] shows photos: the global [livePhotos] setting is on and the tile's own choice is on. */
fun GalleryInfo.showsPhotos(tile: Tile, livePhotos: Boolean): Boolean =
    livePhotos && tileSlideshowChoice(tile) == true

/** A place to read photo addresses from; the MediaStore in the app, a fake in tests. */
interface PhotoIndex {

    /** Addresses of the newest camera photos, at most [limit]. */
    fun recent(limit: Int): List<String>

    /** Addresses of the newest photos in the folder [bucketId], at most [limit]. */
    fun inFolder(bucketId: Long, limit: Int): List<String>
}

/**
 * The slideshow's photos for [source], shuffled by [random], at most [PHOTO_LIMIT]. A folder that
 * is gone or empty falls back to the recent photos.
 */
fun selectPhotos(index: PhotoIndex, source: PhotoSource, random: Random = Random): List<String> {
    val chosen = (source as? PhotoSource.Folder)?.let { index.inFolder(it.bucketId, PHOTO_LIMIT) }.orEmpty()
    return chosen.ifEmpty { index.recent(PHOTO_LIMIT) }.take(PHOTO_LIMIT).shuffled(random)
}

/**
 * Whether [source] is a folder that is gone or has no photos left, so the setting should go back
 * to the recent photos, which [selectPhotos] already shows in its place.
 */
fun chosenFolderIsGone(index: PhotoIndex, source: PhotoSource): Boolean =
    source is PhotoSource.Folder && index.inFolder(source.bucketId, 1).isEmpty()

/**
 * One photo folder as the picker lists it.
 *
 * @property bucketId the MediaStore bucket id.
 * @property name display name.
 * @property cover address of the newest photo in it.
 * @property count number of photos in it.
 */
data class PhotoFolder(val bucketId: Long, val name: String, val cover: String, val count: Int) {

    /** This folder as a [PhotoSource]. */
    fun toSource(): PhotoSource = PhotoSource.Folder(bucketId, name)
}

/** One image of the device, as read from the MediaStore. */
data class PhotoRow(val bucketId: Long, val bucketName: String, val uri: String)

/**
 * Groups [rows], newest first, into folders. The first row of a folder is its cover, so folders
 * come out ordered by their newest photo.
 */
fun groupFolders(rows: List<PhotoRow>): List<PhotoFolder> {
    val folders = LinkedHashMap<Long, PhotoFolder>()
    for (row in rows) {
        val known = folders[row.bucketId]
        folders[row.bucketId] = known?.copy(count = known.count + 1)
            ?: PhotoFolder(row.bucketId, row.bucketName, cover = row.uri, count = 1)
    }
    return folders.values.toList()
}

/**
 * Everything the start screen needs to know about photos to present a tile.
 *
 * @property gallery the image-viewing apps.
 * @property access how much of the photos may be read.
 * @property promptSuppressed whether the user already refused the permission this session.
 */
data class PhotoTileState(
    val gallery: GalleryInfo = GalleryInfo(),
    val access: PhotoAccess = PhotoAccess.None,
    val promptSuppressed: Boolean = false,
) {
    /**
     * Whether [tile] should ask for photo access: it would show photos but may not read any, and
     * the user has not just refused.
     */
    fun needsAccessPrompt(tile: Tile, livePhotos: Boolean): Boolean =
        access == PhotoAccess.None && !promptSuppressed && gallery.showsPhotos(tile, livePhotos)
}
