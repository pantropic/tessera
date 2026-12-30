// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import android.app.NotificationManager
import me.ax4w.tessera.notifications.AppNotification
import me.ax4w.tessera.notifications.AppNotifications
import me.ax4w.tessera.notifications.ChatLine
import me.ax4w.tessera.notifications.LiveProgress
import me.ax4w.tessera.notifications.RawNotification
import me.ax4w.tessera.notifications.groupNotifications
import me.ax4w.tessera.notifications.toAppNotification
import me.ax4w.tessera.notifications.toOngoing
import me.ax4w.tessera.settings.NotificationDisplay
import me.ax4w.tessera.tiles.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RicherNotificationsTest {

    private val chat = AppNotification(
        "Ana", "third", 3,
        messages = listOf(ChatLine("Ana", "first"), ChatLine(null, "second"), ChatLine("Ana", "third")),
        shortcutId = "ana",
    )
    private val other = AppNotification("Ben", "hi", 2, shortcutId = "ben")
    private val all = AppNotifications(listOf(chat, other))

    private val download = RawNotification(
        packageName = "app",
        postTime = 1,
        isOngoing = true,
        importance = NotificationManager.IMPORTANCE_LOW,
        title = "Download",
        progress = LiveProgress(0.5f),
    )

    private fun faces(size: TileSize) = notificationFaces(all, NotificationDisplay.Previews, size, lists = true)

    @Test
    fun wideTilesListMessagesNewestFirst() {
        val list = faces(TileSize.Wide).filterIsInstance<NotificationListFace>().single()
        assertEquals(listOf("third", "second", "first"), list.lines.map { it.text })
        assertEquals(4, faces(TileSize.Large).filterIsInstance<NotificationListFace>().single().lines.size)
    }

    @Test
    fun narrowTilesKeepSinglePreviews() {
        assertTrue(faces(TileSize.Medium).none { it is NotificationListFace })
    }

    @Test
    fun aChatTileSeesOnlyItsOwnMessages() {
        assertEquals(listOf(other), all.ofChat("ben").items)
    }

    @Test
    fun sensitiveNotificationsKeepNoMessages() {
        val raw = download.copy(
            isOngoing = false,
            isSensitive = true,
            importance = NotificationManager.IMPORTANCE_DEFAULT,
            messages = listOf(ChatLine("Ana", "secret")),
        )
        assertEquals(emptyList<ChatLine>(), raw.toAppNotification()?.messages)
    }

    @Test
    fun onlyOngoingNotificationsWithProgressAreFollowed() {
        assertNotNull(download.toOngoing())
        assertNull(download.copy(isOngoing = false).toOngoing())
        assertNull(download.copy(progress = null).toOngoing())
        assertNull(download.copy(isSensitive = true).toOngoing())
    }

    @Test
    fun ongoingNotificationsDoNotCount() {
        val grouped = groupNotifications(listOf(download)).values.single()
        assertTrue(grouped.items.isEmpty())
        assertEquals(0.5f, grouped.ongoing?.progress?.fraction)
        assertTrue(notificationFaces(grouped, NotificationDisplay.Previews, TileSize.Medium).isEmpty())
    }
}
