// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The notifications tiles can show, by package. Filled by [TesseraNotificationListener] while the
 * user has granted notification access, empty otherwise. Lives in memory only: notification
 * content is never written to disk.
 */
class NotificationRepository {

    private val state = MutableStateFlow<Map<String, AppNotifications>>(emptyMap())

    /** The showable notifications of every app that has any; emits again after every change. */
    val notifications: StateFlow<Map<String, AppNotifications>> = state.asStateFlow()

    /** Replaces everything with the showable notifications among [active]. */
    fun update(active: List<RawNotification>) {
        state.value = groupNotifications(active)
    }

    /** Forgets every notification, e.g. when the listener is disconnected. */
    fun clear() {
        state.value = emptyMap()
    }
}
