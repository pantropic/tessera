// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Tests the pointer position passed to the tile's settle animation. */
class TileDragStateTest {

    @Test
    fun closingAFolderKeepsTheTileUnderTheFingerWithoutChangingItsCell() {
        val drag = TileDragState()
        val origin = Offset(0f, 50f)
        drag.startOnGrid("tile", origin, 5f, 125f, GridMetrics(46f, 4f))
        assertEquals(Offset(0f, 175f), drag.position)
        drag.moveBy(Offset(1f, 2f))
        assertEquals(origin, drag.dropPosition)
        drag.stop()
        assertEquals(Offset(1f, 177f), drag.lastDrop?.position)
        drag.startOnGrid("other", Offset.Zero, 0f, 0f, GridMetrics(46f, 4f))
        assertEquals(Offset.Zero, drag.dropPosition)
    }

    @Test
    fun movingAfterPanelCloseTargetsTheCollapsedGridEvenWhenReturningToTheGrabPoint() {
        val drag = TileDragState()
        drag.startOnGrid("tile", Offset.Zero, 0f, 100f, GridMetrics(46f, 4f))
        drag.moveBy(Offset(50f, 0f))
        assertEquals(Offset(50f, 100f), drag.dropPosition)
        drag.moveBy(Offset(-50f, 0f))
        assertEquals(Offset(0f, 100f), drag.dropPosition)
    }

    @Test
    fun releaseKeepsTheFinalBoundedPositionAfterTheNextDragStarts() {
        val drag = TileDragState()
        drag.start("folder-child", Offset(4.5f, 3f), 0f, Rect(0f, 0f, 13.5f, 15f))
        drag.moveBy(Offset(20f, 8.25f))
        drag.stop()
        val drop = drag.lastDrop!!
        assertNull(drag.tileId)
        assertEquals("folder-child", drop.tileId)
        assertEquals(Offset(13.5f, 11.25f), drop.position)

        drag.start("other", Offset(1f, 2f), 0f)
        assertSame(drop, drag.lastDrop)
    }

    @Test
    fun releasesFromTheSamePointAreDistinct() {
        val drag = TileDragState()
        drag.start("tile", Offset.Zero, 0f)
        drag.stop()
        val first = drag.lastDrop
        drag.start("tile", Offset.Zero, 0f)
        drag.stop()
        assertNotSame(first, drag.lastDrop)
    }
}
