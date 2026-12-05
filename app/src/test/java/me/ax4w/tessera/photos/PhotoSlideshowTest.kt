// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import kotlin.random.Random
import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for which tiles show photos, which photos a source yields and how folders are listed. */
class PhotoSlideshowTest {

    private val gallery = tile("gallery")
    private val viewer = tile("viewer")
    private val other = tile("other")
    private val info = HandlerInfo(
        defaultPackage = appKey("gallery").packageName,
        packages = setOf(appKey("gallery").packageName, appKey("viewer").packageName),
    )

    @Test
    fun theDefaultGalleryShowsPhotosAutomatically() {
        assertEquals(true, info.tileSlideshowChoice(gallery))
        assertTrue(info.showsPhotos(gallery, livePhotos = true))
    }

    @Test
    fun otherImageViewersAreOffUntilSwitchedOn() {
        assertEquals(false, info.tileSlideshowChoice(viewer))
        assertFalse(info.showsPhotos(viewer, livePhotos = true))
        assertTrue(info.showsPhotos(viewer.copy(photoSlideshow = true), livePhotos = true))
    }

    @Test
    fun theTilesOwnChoiceOverridesTheAutomaticOne() {
        assertFalse(info.showsPhotos(gallery.copy(photoSlideshow = false), livePhotos = true))
    }

    @Test
    fun theGlobalSettingOverridesEveryTile() {
        assertFalse(info.showsPhotos(gallery, livePhotos = false))
        assertFalse(info.showsPhotos(viewer.copy(photoSlideshow = true), livePhotos = false))
    }

    @Test
    fun appsThatCannotViewImagesHaveNoSwitchAndNoPhotos() {
        assertNull(info.tileSlideshowChoice(other))
        assertFalse(info.showsPhotos(other.copy(photoSlideshow = true), livePhotos = true))
        assertNull(info.tileSlideshowChoice(Tile("weather", TileKind.Weather)))
    }

    @Test
    fun withoutADefaultGalleryNothingIsAutomatic() {
        val noDefault = info.copy(defaultPackage = null)
        assertEquals(false, noDefault.tileSlideshowChoice(gallery))
    }

    /** A fake index with fixed answers that records the limits it was asked for. */
    private class FakeIndex(
        val recent: List<String>,
        val folders: Map<Long, List<String>> = emptyMap(),
    ) : PhotoIndex {
        var limits = mutableListOf<Int>()
        override fun recent(limit: Int): List<String> = recent.take(limit).also { limits += limit }
        override fun inFolder(bucketId: Long, limit: Int): List<String> =
            folders[bucketId].orEmpty().take(limit).also { limits += limit }
    }

    private fun uris(count: Int, prefix: String = "p") = List(count) { "$prefix$it" }

    @Test
    fun recentPhotosAreShuffledAndKeepAllOfThem() {
        val index = FakeIndex(recent = uris(20))
        val photos = selectPhotos(index, PhotoSource.Recent, Random(1))
        assertEquals(uris(20).toSet(), photos.toSet())
        assertNotEquals(uris(20), photos)
    }

    @Test
    fun aChosenFolderWinsOverRecent() {
        val index = FakeIndex(recent = uris(5), folders = mapOf(7L to uris(3, "f")))
        val photos = selectPhotos(index, PhotoSource.Folder(7, "Trips"), Random(1))
        assertEquals(setOf("f0", "f1", "f2"), photos.toSet())
    }

    @Test
    fun aMissingOrEmptyFolderFallsBackToRecent() {
        val index = FakeIndex(recent = uris(4), folders = mapOf(8L to emptyList()))
        assertEquals(uris(4).toSet(), selectPhotos(index, PhotoSource.Folder(7, "Gone")).toSet())
        assertEquals(uris(4).toSet(), selectPhotos(index, PhotoSource.Folder(8, "Empty")).toSet())
    }

    @Test
    fun onlyAMissingOrEmptyFolderCountsAsGone() {
        val index = FakeIndex(recent = uris(4), folders = mapOf(7L to uris(2, "f"), 8L to emptyList()))
        assertFalse(chosenFolderIsGone(index, PhotoSource.Recent))
        assertFalse(chosenFolderIsGone(index, PhotoSource.Folder(7, "Trips")))
        assertTrue(chosenFolderIsGone(index, PhotoSource.Folder(8, "Empty")))
        assertTrue(chosenFolderIsGone(index, PhotoSource.Folder(9, "Gone")))
    }

    @Test
    fun atMostOneHundredPhotosAreKept() {
        val index = FakeIndex(recent = uris(250))
        assertEquals(PHOTO_LIMIT, selectPhotos(index, PhotoSource.Recent).size)
        assertEquals(listOf(PHOTO_LIMIT), index.limits)
    }

    @Test
    fun foldersAreGroupedNewestFirstWithCoverAndCount() {
        val rows = listOf(
            PhotoRow(1, "Camera", "c3"),
            PhotoRow(2, "Screenshots", "s2"),
            PhotoRow(1, "Camera", "c2"),
            PhotoRow(1, "Camera", "c1"),
            PhotoRow(2, "Screenshots", "s1"),
        )
        assertEquals(
            listOf(PhotoFolder(1, "Camera", "c3", 3), PhotoFolder(2, "Screenshots", "s2", 2)),
            groupFolders(rows),
        )
        assertEquals(emptyList<PhotoFolder>(), groupFolders(emptyList()))
    }

    @Test
    fun aFolderBecomesAFolderSource() {
        assertEquals(PhotoSource.Folder(1, "Camera"), PhotoFolder(1, "Camera", "c", 1).toSource())
    }

    @Test
    fun tilesAskForAccessOnlyWhenTheyWouldShowPhotosAndHaveNone() {
        val state = PhotoTileState(info, PhotoAccess.None)
        assertTrue(state.needsAccessPrompt(gallery, livePhotos = true))
        assertFalse(state.needsAccessPrompt(viewer, livePhotos = true))
        assertFalse(state.needsAccessPrompt(gallery, livePhotos = false))
        assertFalse(state.copy(access = PhotoAccess.Partial).needsAccessPrompt(gallery, livePhotos = true))
        assertFalse(state.copy(promptSuppressed = true).needsAccessPrompt(gallery, livePhotos = true))
    }
}
