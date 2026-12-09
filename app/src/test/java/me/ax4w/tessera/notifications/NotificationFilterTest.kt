// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the filtering, text extraction, grouping and badge formatting in `NotificationFilter.kt`. */
class NotificationFilterTest {

    private fun raw(
        pkg: String = "chat",
        time: Long = 1,
        title: String? = "Alex",
        text: String? = "Hello",
        isGroupSummary: Boolean = false,
        isOngoing: Boolean = false,
        isSecret: Boolean = false,
        importance: Int = NotificationManager.IMPORTANCE_DEFAULT,
        isSensitive: Boolean = false,
    ) = RawNotification(
        packageName = pkg,
        postTime = time,
        title = title,
        text = text,
        isGroupSummary = isGroupSummary,
        isOngoing = isOngoing,
        isSecret = isSecret,
        importance = importance,
        isSensitive = isSensitive,
    )

    @Test
    fun anOrdinaryNotificationShowsItsTitleAndText() {
        assertEquals(AppNotification("Alex", "Hello", 1), raw().toAppNotification())
    }

    @Test
    fun groupSummariesOngoingSecretAndSilentNotificationsAreSkipped() {
        assertNull(raw(isGroupSummary = true).toAppNotification())
        assertNull(raw(isOngoing = true).toAppNotification())
        assertNull(raw(isSecret = true).toAppNotification())
        assertNull(raw(importance = NotificationManager.IMPORTANCE_LOW).toAppNotification())
        assertNull(raw(importance = NotificationManager.IMPORTANCE_MIN).toAppNotification())
    }

    @Test
    fun defaultImportanceAndHigherPass() {
        assertEquals("Alex", raw(importance = NotificationManager.IMPORTANCE_DEFAULT).toAppNotification()?.title)
        assertEquals("Alex", raw(importance = NotificationManager.IMPORTANCE_HIGH).toAppNotification()?.title)
    }

    @Test
    fun notificationsWithoutTitleAndTextAreSkipped() {
        assertNull(raw(title = null, text = null).toAppNotification())
        assertNull(raw(title = " ", text = "").toAppNotification())
        assertEquals(AppNotification(null, "Only text", 1), raw(title = null, text = "Only text").toAppNotification())
        assertEquals(AppNotification("Only title", null, 1), raw(title = "Only title", text = null).toAppNotification())
    }

    @Test
    fun sensitiveNotificationsKeepOnlyTheTitle() {
        assertEquals(
            AppNotification("Bank", null, 1),
            raw(title = "Bank", text = "Your code is 123456", isSensitive = true).toAppNotification(),
        )
        assertNull(raw(title = null, text = "Your code is 123456", isSensitive = true).toAppNotification())
    }

    @Test
    fun messagingNotificationsUseTheConversationTitleElseTheSenderAndTheNewestMessage() {
        val group = raw().copy(conversationTitle = "Family", lastSender = "Mom", lastMessage = "Dinner at 7")
        assertEquals(AppNotification("Family", "Dinner at 7", 1), group.toAppNotification())

        val direct = raw().copy(lastSender = "Mom", lastMessage = "Dinner at 7", title = "2 messages", text = "Mom: Dinner at 7")
        assertEquals(AppNotification("Mom", "Dinner at 7", 1), direct.toAppNotification())
    }

    @Test
    fun groupingCountsPerPackageAndSortsNewestFirst() {
        val grouped = groupNotifications(
            listOf(
                raw(pkg = "chat", time = 1, title = "old"),
                raw(pkg = "mail", time = 5, title = "mail"),
                raw(pkg = "chat", time = 9, title = "new"),
                raw(pkg = "chat", time = 5, title = "middle"),
                raw(pkg = "chat", time = 7, isOngoing = true),
            ),
        )
        assertEquals(setOf("chat", "mail"), grouped.keys)
        assertEquals(3, grouped.getValue("chat").count)
        assertEquals(listOf("new", "middle", "old"), grouped.getValue("chat").items.map { it.title })
        assertEquals(1, grouped.getValue("mail").count)
    }

    @Test
    fun appsWithOnlyFilteredNotificationsAreAbsent() {
        assertEquals(emptyMap<String, AppNotifications>(), groupNotifications(listOf(raw(isGroupSummary = true))))
    }

    @Test
    fun badgeShowsTheCountUpTo99ThenPlus() {
        assertEquals("1", formatBadgeCount(1))
        assertEquals("99", formatBadgeCount(99))
        assertEquals("99+", formatBadgeCount(100))
        assertEquals("99+", formatBadgeCount(1234))
    }
}
