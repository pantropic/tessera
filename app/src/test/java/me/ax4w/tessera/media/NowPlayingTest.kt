// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the pure parts of media session handling in `NowPlaying.kt`. */
class NowPlayingTest {

    private fun pick(
        art: String? = null,
        albumArt: String? = null,
        displayIcon: String? = null,
        artUri: String? = null,
        albumArtUri: String? = null,
        displayIconUri: String? = null,
    ) = pickArtwork(art, albumArt, displayIcon, artUri, albumArtUri, displayIconUri)

    @Test
    fun bitmapsAreTriedInOrderArtAlbumArtDisplayIcon() {
        assertEquals(Artwork.Image("art"), pick(art = "art", albumArt = "album", displayIcon = "icon"))
        assertEquals(Artwork.Image("album"), pick(albumArt = "album", displayIcon = "icon"))
        assertEquals(Artwork.Image("icon"), pick(displayIcon = "icon"))
    }

    @Test
    fun aBitmapBeatsEveryUri() {
        assertEquals(Artwork.Image("icon"), pick(displayIcon = "icon", artUri = "content://art"))
    }

    @Test
    fun urisAreTriedInOrderArtAlbumArtDisplayIconAndBlankOnesSkipped() {
        assertEquals(Artwork.Link("a"), pick(artUri = "a", albumArtUri = "b", displayIconUri = "c"))
        assertEquals(Artwork.Link("b"), pick(artUri = " ", albumArtUri = "b", displayIconUri = "c"))
        assertEquals(Artwork.Link("c"), pick(artUri = "", displayIconUri = "c"))
    }

    @Test
    fun withoutArtworkThereIsNone() {
        assertNull(pick())
        assertNull(pick(artUri = "", albumArtUri = " "))
    }

    /** Playing and everything on the way to the next sound counts; skipping between songs must not drop the cover. */
    @Test
    fun playingAndTheWayToTheNextSoundCount() {
        assertTrue(isNowPlayingState(PlaybackState.STATE_PLAYING))
        assertTrue(isNowPlayingState(PlaybackState.STATE_BUFFERING))
        assertTrue(isNowPlayingState(PlaybackState.STATE_CONNECTING))
        assertTrue(isNowPlayingState(PlaybackState.STATE_SKIPPING_TO_NEXT))
        assertTrue(isNowPlayingState(PlaybackState.STATE_SKIPPING_TO_PREVIOUS))
        assertTrue(isNowPlayingState(PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM))
        assertFalse(isNowPlayingState(PlaybackState.STATE_ERROR))
        assertFalse(isNowPlayingState(PlaybackState.STATE_PAUSED))
        assertFalse(isNowPlayingState(PlaybackState.STATE_STOPPED))
        assertFalse(isNowPlayingState(PlaybackState.STATE_NONE))
        assertFalse(isNowPlayingState(null))
    }

    /** Spotify's empty picture for the lock screen is blank; a cover with any visible pixel, even black, is not. */
    @Test
    fun onlyFullyTransparentCoversAreBlank() {
        assertTrue(isBlankCover(IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID)))
        assertFalse(isBlankCover(IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID) { 0xFF000000.toInt() }))
        assertFalse(isBlankCover(IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID) { if (it == 12) 0x80FFFFFF.toInt() else 0 }))
        assertFalse(isBlankCover(IntArray(0)))
    }

    /** Album covers are opaque; a picture with a see-through hole (Spotify's placeholder record) is not. */
    @Test
    fun onlyFullyOpaqueCoversAreOpaque() {
        assertTrue(isOpaqueCover(IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID) { 0xFF102030.toInt() }))
        assertFalse(isOpaqueCover(IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID) { if (it == 12) 0 else 0xFF808080.toInt() }))
        assertFalse(isOpaqueCover(IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID) { 0x80FFFFFF.toInt() }))
    }
}
