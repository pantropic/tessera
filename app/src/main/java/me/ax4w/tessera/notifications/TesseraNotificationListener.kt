// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import me.ax4w.tessera.TesseraApp

/**
 * Feeds the [NotificationRepository] with the notifications on the device. The system binds it
 * once the user grants notification access.
 *
 * Every event rebuilds the whole picture from the active notifications and the ranking: there are
 * few of them, and it keeps filtering in one place ([groupNotifications]).
 */
class TesseraNotificationListener : NotificationListenerService() {

    private val container get() = (application as TesseraApp).container

    override fun onListenerConnected() {
        container.notificationAccess.refresh()
        publish()
    }

    override fun onListenerDisconnected() {
        container.notificationRepository.clear()
        container.notificationAccess.refresh()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap) = publish()

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = publish()

    /** Publishes the current notifications; keeps the old picture if the system refuses to list them. */
    private fun publish() {
        val active = try {
            activeNotifications
        } catch (_: SecurityException) {
            return
        }
        val ranking = currentRanking
        container.notificationRepository.update(
            active.orEmpty().map { sbn ->
                sbn.toRawNotification(Ranking().takeIf { ranking.getRanking(sbn.key, it) })
            },
        )
    }
}
