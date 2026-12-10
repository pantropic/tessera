// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat

/**
 * Reads the parts of this system notification that tiles use. [ranking] is the notification's entry
 * in the current ranking, or null if the system has none for it, in which case it counts as
 * default importance and not sensitive.
 */
fun StatusBarNotification.toRawNotification(ranking: NotificationListenerService.Ranking?): RawNotification {
    val extras = notification.extras
    val lastMessage = extras.lastMessage()
    return RawNotification(
        packageName = packageName,
        postTime = postTime,
        isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
        isOngoing = isOngoing || notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
        isSecret = notification.visibility == Notification.VISIBILITY_SECRET,
        conversationTitle = extras.text(Notification.EXTRA_CONVERSATION_TITLE),
        lastSender = lastMessage?.senderPerson?.name?.toString(),
        lastMessage = lastMessage?.text?.toString(),
        title = extras.text(Notification.EXTRA_TITLE),
        text = extras.text(Notification.EXTRA_BIG_TEXT) ?: extras.text(Notification.EXTRA_TEXT),
    ).ranked(ranking)
}

/**
 * This notification with what [ranking] (its entry in the current ranking, or null if the system has none
 * for it) says about it: importance and sensitivity. A ranking update changes only these, so the listener
 * re-applies them without reading the notification again.
 */
fun RawNotification.ranked(ranking: NotificationListenerService.Ranking?): RawNotification = copy(
    importance = ranking?.importance ?: NotificationManager.IMPORTANCE_DEFAULT,
    isSensitive = ranking?.isSensitive() ?: false,
)

/**
 * Whether the system flags this notification's content as sensitive (`Ranking.hasSensitiveContent()`,
 * Android 15 and later). The method is not in the public SDK, so it is called by reflection and,
 * where the platform lacks or hides it, the notification counts as not sensitive.
 */
private fun NotificationListenerService.Ranking.isSensitive(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
        runCatching { javaClass.getMethod("hasSensitiveContent").invoke(this) as? Boolean }.getOrNull() == true

/** The char sequence stored under [key] as a string, or null. */
private fun Bundle.text(key: String): String? = getCharSequence(key)?.toString()

/** The newest message of a messaging-style notification, or null for any other notification. */
private fun Bundle.lastMessage(): Notification.MessagingStyle.Message? {
    val bundles = BundleCompat.getParcelableArray(this, Notification.EXTRA_MESSAGES, Parcelable::class.java)
        ?: return null
    return Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles).lastOrNull()
}
