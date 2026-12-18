// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests fitting the lock screen picture and placing the cover. */
class PictureFitTest {

    private val phone = PixelSize(1080, 2400)

    @Test
    fun aLargePhotoIsKeptJustLargeEnoughToFillTheScreen() {
        val kept = PictureFit.keptSize(PixelSize(3000, 4000), phone)
        // A 3:4 photo is wider than the screen, so its height has to cover the screen's.
        assertEquals(2400, kept.height)
        assertEquals(1800, kept.width)
    }

    @Test
    fun aLandscapePhotoStillCoversTheUprightScreen() {
        val kept = PictureFit.keptSize(PixelSize(4000, 3000), phone)
        assertEquals(PixelSize(3200, 2400), kept)
    }

    @Test
    fun aScreenGivenSidewaysCountsUpright() {
        assertEquals(PictureFit.keptSize(PixelSize(3000, 4000), phone), PictureFit.keptSize(PixelSize(3000, 4000), PixelSize(2400, 1080)))
    }

    @Test
    fun aSmallPictureIsNeverEnlarged() {
        assertEquals(PixelSize(800, 600), PictureFit.keptSize(PixelSize(800, 600), phone))
    }

    @Test
    fun aWidePictureIsCroppedToItsMiddle() {
        val crop = PictureFit.crop(PixelSize(2000, 1000), PixelSize(1000, 1000))
        assertEquals(PixelRect(500, 0, 1500, 1000), crop)
    }

    @Test
    fun aTallPictureIsCroppedToItsMiddle() {
        val crop = PictureFit.crop(PixelSize(1000, 3000), PixelSize(1000, 2000))
        assertEquals(PixelRect(0, 500, 1000, 2500), crop)
    }

    @Test
    fun aPictureOfTheScreensShapeIsNotCropped() {
        assertEquals(PixelRect(0, 0, 1080, 2400), PictureFit.crop(phone, phone))
    }

    /** The cover is a centered square, and its blurred copy surrounds it. */
    @Test
    fun theCoverIsACenteredSquareInsideItsHalo() {
        val cover = PictureFit.cover(phone, PictureFit.DEFAULT_COVER_HEIGHT)
        val halo = PictureFit.halo(phone, PictureFit.DEFAULT_COVER_HEIGHT)
        assertEquals(cover.width, cover.height)
        assertEquals(phone.width - cover.right, cover.left)
        assertTrue(cover.left > 0 && cover.top > 0 && cover.bottom < phone.height)
        assertTrue(halo.left < cover.left && halo.top < cover.top && halo.right > cover.right && halo.bottom > cover.bottom)
        assertEquals((cover.top + cover.bottom) / 2f, (halo.top + halo.bottom) / 2f, 1f)
    }

    /** The cover goes all the way from the top to the bottom of the screen, and never past it. */
    @Test
    fun theCoversHeightSpansTheScreen() {
        assertEquals(0, PictureFit.cover(phone, 0).top)
        assertEquals(phone.height, PictureFit.cover(phone, 100).bottom)
        assertEquals(PictureFit.cover(phone, 100), PictureFit.cover(phone, 150))
        assertEquals(PictureFit.cover(phone, 0), PictureFit.cover(phone, -5))
        assertTrue(PictureFit.cover(phone, 30).top < PictureFit.cover(phone, 70).top)
    }

    /** By default the cover sits in the lower half, below the notifications. */
    @Test
    fun theCoverSitsLowByDefault() {
        val cover = PictureFit.cover(phone, PictureFit.DEFAULT_COVER_HEIGHT)
        assertTrue((cover.top + cover.bottom) / 2 > phone.height / 2)
    }
}
