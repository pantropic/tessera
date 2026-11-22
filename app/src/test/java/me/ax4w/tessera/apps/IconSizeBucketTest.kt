// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [IconSizeBucket], which keeps icon renderings sharp but few. */
class IconSizeBucketTest {

    /** A request gets the smallest bucket that holds it, so drawing never upscales. */
    @Test
    fun roundsUpToTheNextBucket() {
        assertEquals(48, IconSizeBucket.forDp(40f))
        assertEquals(48, IconSizeBucket.forDp(48f))
        assertEquals(96, IconSizeBucket.forDp(48.5f))
        assertEquals(96, IconSizeBucket.forDp(76f))
        assertEquals(160, IconSizeBucket.forDp(152f))
    }

    /** Requests beyond the largest bucket are capped to bound memory. */
    @Test
    fun capsHugeRequests() {
        assertEquals(256, IconSizeBucket.forDp(400f))
    }
}
