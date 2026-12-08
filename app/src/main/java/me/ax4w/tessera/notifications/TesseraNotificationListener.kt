// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import me.ax4w.tessera.TesseraApp

/**
 * Feeds the [NotificationRepository] with the notifications on the device. The system binds it
 * once the user grants notification access, and calls it whether the launcher is visible or not.
 *
 * It keeps the notifications it was told about, as small [RawNotification]s by key, and updates them
 * from what each event hands over: the system's full list is read only once, on connecting. Chatty
 * notifications (a download's progress, navigation, a player) post an update every second or so, and
 * re-reading every notification with its pictures each time cost battery for nothing. Filtering stays in
 * one place ([groupNotifications]); an update that changes nothing a tile shows emits nothing.
 */
class TesseraNotificationListener : NotificationListenerService() {

    private val container get() = (application as TesseraApp).container

    /** The device's notifications by key, as of the last event. Touched on the main thread only. */
    private val held = LinkedHashMap<String, RawNotification>()

    override fun onListenerConnected() {
        container.notificationAccess.refresh()
        val active = try {
            activeNotifications
        } catch (_: SecurityException) {
            return
        }
        val ranking = currentRanking
        held.clear()
        active.orEmpty().forEach { sbn -> held[sbn.key] = sbn.toRawNotification(ranking.of(sbn.key)) }
        publish()
    }

    override fun onListenerDisconnected() {
        held.clear()
        container.notificationRepository.clear()
        container.notificationAccess.refresh()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        held[sbn.key] = sbn.toRawNotification(rankingMap.of(sbn.key))
        publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (held.remove(sbn.key) != null) publish()
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) {
        held.replaceAll { key, raw -> raw.ranked(rankingMap.of(key)) }
        publish()
    }

    /** Hands the held notifications to the repository, which keeps only what tiles may show. */
    private fun publish() {
        container.notificationRepository.update(held.values.toList())
    }

    /** This ranking's entry for the notification [key], or null if it has none. */
    private fun RankingMap?.of(key: String): Ranking? = this?.let { map -> Ranking().takeIf { map.getRanking(key, it) } }
}
