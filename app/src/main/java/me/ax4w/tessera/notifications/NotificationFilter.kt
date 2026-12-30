// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.app.NotificationManager
import android.graphics.drawable.Icon

/*
 * Which notifications a tile may show, and what it shows of them. These are pure functions over
 * [RawNotification], a small model the listener extracts from the system's StatusBarNotification and
 * ranking, so the rules can be tested without Android.
 */

/** Count shown on a badge from which on it reads "99+". */
private const val BADGE_OVERFLOW = 100

/**
 * The parts of a system notification that decide whether and how a tile shows it. Built by
 * [toRawNotification]; held only in memory, never stored.
 *
 * @property packageName the app that posted it.
 * @property postTime when it was posted, in epoch milliseconds.
 * @property isGroupSummary the "N new messages" parent of a group of notifications.
 * @property isOngoing an ongoing or foreground-service notification (a playing song, a running timer).
 * @property isSecret the app marked it as private on the lock screen.
 * @property importance the ranking's `NotificationManager.IMPORTANCE_*` level.
 * @property isSensitive the system flagged its content as sensitive (one-time codes and the like).
 * @property conversationTitle the title of a conversation (a group chat), if it has one.
 * @property lastSender the sender of the newest message of a messaging notification.
 * @property lastMessage the text of the newest message of a messaging notification.
 * @property title the notification's title.
 * @property text the notification's text, the expanded one if it has both.
 * @property messages the newest messages of a messaging notification, oldest first.
 * @property photo the sender's or caller's picture.
 * @property picture the big picture the notification shows.
 * @property shortcutId the app shortcut of the chat it belongs to.
 * @property progress set for something ongoing worth following.
 */
data class RawNotification(
    val packageName: String,
    val postTime: Long,
    val isGroupSummary: Boolean = false,
    val isOngoing: Boolean = false,
    val isSecret: Boolean = false,
    val importance: Int = NotificationManager.IMPORTANCE_DEFAULT,
    val isSensitive: Boolean = false,
    val conversationTitle: String? = null,
    val lastSender: String? = null,
    val lastMessage: String? = null,
    val title: String? = null,
    val text: String? = null,
    val messages: List<ChatLine> = emptyList(),
    val photo: Icon? = null,
    val picture: Icon? = null,
    val shortcutId: String? = null,
    val progress: LiveProgress? = null,
)

/** One message of a chat; [sender] is null for the user's own. */
data class ChatLine(val sender: String?, val text: String)

/**
 * How far something ongoing is, such as a download, a ride or a timer.
 *
 * @property fraction from 0 to 1, or null if the app doesn't say.
 * @property timeBase the moment a running timer counts from, or to if [countsDown]; null without one.
 */
data class LiveProgress(val fraction: Float?, val timeBase: Long? = null, val countsDown: Boolean = false)

/** What to read of notifications beyond their titles and texts, as each costs memory or updates. */
data class NotificationExtras(val photos: Boolean = false, val pictures: Boolean = false, val progress: Boolean = false)

/**
 * A notification as a tile shows it.
 *
 * @property title the conversation or sender, or the notification's title; null if it has none.
 * @property text the message or text; null if it has none or the system flagged it as sensitive.
 * @property postTime when it was posted, in epoch milliseconds.
 */
data class AppNotification(
    val title: String?,
    val text: String?,
    val postTime: Long,
    val messages: List<ChatLine> = emptyList(),
    val photo: Icon? = null,
    val picture: Icon? = null,
    val shortcutId: String? = null,
)

/** Something ongoing in an app, as its tile shows it. */
data class OngoingNotification(val title: String?, val text: String?, val progress: LiveProgress)

/**
 * The notifications of one app that a tile may show.
 *
 * @property items newest first.
 * @property ongoing the newest ongoing notification with progress, which doesn't count; null without one.
 */
data class AppNotifications(val items: List<AppNotification>, val ongoing: OngoingNotification? = null) {

    /** How many notifications the app has; each chat of a messaging app counts once. */
    val count: Int get() = items.size
}

/**
 * This notification as a tile shows it, or null if a tile must not show it: group summaries,
 * ongoing and foreground-service notifications, secret ones, silent ones (importance below
 * default) and ones without any title or text. Sensitive notifications keep only the title.
 *
 * The title is the conversation title, else the sender of the newest message, else the notification's
 * title. The text is the newest message, else the expanded text, else the text.
 */
fun RawNotification.toAppNotification(): AppNotification? {
    if (isGroupSummary || isOngoing || isSecret || importance < NotificationManager.IMPORTANCE_DEFAULT) return null
    val shownTitle = firstNotBlank(conversationTitle, lastSender, title)
    val shownText = firstNotBlank(lastMessage, text).takeUnless { isSensitive }
    if (shownTitle == null && shownText == null) return null
    return AppNotification(
        title = shownTitle,
        text = shownText,
        postTime = postTime,
        messages = if (isSensitive) emptyList() else messages,
        photo = photo,
        picture = picture.takeUnless { isSensitive },
        shortcutId = shortcutId,
    )
}

/** This notification as progress on a tile, or null if it isn't an ongoing one with something to follow. */
fun RawNotification.toOngoing(): OngoingNotification? {
    val shown = progress ?: return null
    if (!isOngoing || isGroupSummary || isSecret || isSensitive || importance < NotificationManager.IMPORTANCE_LOW) return null
    val shownTitle = firstNotBlank(title)
    val shownText = firstNotBlank(text)
    if (shownTitle == null && shownText == null) return null
    return OngoingNotification(shownTitle, shownText, shown)
}

/** Groups [notifications] by package after filtering them with [toAppNotification], newest first. */
fun groupNotifications(notifications: List<RawNotification>): Map<String, AppNotifications> =
    notifications
        .groupBy { it.packageName }
        .mapValues { (_, raws) ->
            AppNotifications(
                items = raws.mapNotNull { it.toAppNotification() }.sortedByDescending { it.postTime },
                ongoing = raws.sortedByDescending { it.postTime }.firstNotNullOfOrNull { it.toOngoing() },
            )
        }
        .filterValues { it.items.isNotEmpty() || it.ongoing != null }

/** The text of a count badge: the number, or "99+" from 100 on. */
fun formatBadgeCount(count: Int): String = if (count >= BADGE_OVERFLOW) "99+" else count.toString()

/** The first of [candidates] that has visible characters, trimmed; null if none has. */
private fun firstNotBlank(vararg candidates: String?): String? =
    candidates.firstOrNull { !it.isNullOrBlank() }?.trim()
