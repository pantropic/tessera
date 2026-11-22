// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for the stored form of [PhotoSource] and the permission rules of [photoAccess]. */
class PhotoSourceAndAccessTest {

    @Test
    fun sourcesRoundTripThroughTheirStoredForm() {
        for (source in listOf(PhotoSource.Recent, PhotoSource.Folder(-42, "Camera"))) {
            assertEquals(source, PhotoSource.decode(PhotoSource.encode(source)))
        }
    }

    @Test
    fun missingUnknownOrDamagedSourcesMeanRecent() {
        assertEquals(PhotoSource.Recent, PhotoSource.decode(null))
        assertEquals(PhotoSource.Recent, PhotoSource.decode("""{"type":"album","id":3}"""))
        assertEquals(PhotoSource.Recent, PhotoSource.decode("not json"))
    }

    @Test
    fun theRightPermissionsAreAskedForEachApiLevel() {
        assertArrayEquals(
            arrayOf("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            photoPermissions(34),
        )
        assertArrayEquals(arrayOf("android.permission.READ_MEDIA_IMAGES"), photoPermissions(33))
        assertArrayEquals(arrayOf("android.permission.READ_EXTERNAL_STORAGE"), photoPermissions(31))
    }

    @Test
    fun partialAccessNeedsOnlyTheSelectedPhotosPermissionOnAndroid14() {
        val selected = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
        assertEquals(PhotoAccess.Partial, photoAccess(34) { it == selected })
        assertEquals(PhotoAccess.Full, photoAccess(34) { true })
        assertEquals(PhotoAccess.None, photoAccess(34) { false })
    }

    @Test
    fun olderDevicesHaveFullOrNoAccess() {
        assertEquals(PhotoAccess.Full, photoAccess(33) { it == "android.permission.READ_MEDIA_IMAGES" })
        assertEquals(PhotoAccess.None, photoAccess(33) { false })
        assertEquals(PhotoAccess.Full, photoAccess(31) { it == "android.permission.READ_EXTERNAL_STORAGE" })
    }
}
