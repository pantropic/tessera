// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.app.Notification
import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.scale
import androidx.core.os.BundleCompat
import me.ax4w.tessera.pinning.fitWithin

/**
 * Reads the parts of this system notification that tiles use. [ranking] is the notification's entry
 * in the current ranking, or null if the system has none for it, in which case it counts as
 * default importance and not sensitive. Photos, pictures and progress are read only if [wanted].
 */
fun StatusBarNotification.toRawNotification(
    ranking: NotificationListenerService.Ranking?,
    wanted: NotificationExtras = NotificationExtras(),
): RawNotification {
    val extras = notification.extras
    val messages = extras.messages()
    val lastMessage = messages.lastOrNull()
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
        messages = messages.takeLast(MAX_CHAT_LINES).mapNotNull { message ->
            message.text?.toString()?.takeIf { it.isNotBlank() }?.let { ChatLine(message.senderPerson?.name?.toString(), it) }
        },
        photo = if (wanted.photos) lastMessage?.senderPerson?.icon ?: notification.getLargeIcon() else null,
        picture = if (wanted.pictures) extras.picture() else null,
        shortcutId = notification.shortcutId,
        progress = if (wanted.progress) notification.liveProgress() else null,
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

/** Most messages of one chat kept for tiles. */
private const val MAX_CHAT_LINES = 4

/** Longest side of a notification's picture kept in memory, in pixels. */
private const val MAX_PICTURE_SIDE = 640

/** Kinds of ongoing notifications that are worth following without a progress bar. */
private val FOLLOWED_CATEGORIES =
    setOf(Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_PROGRESS, Notification.CATEGORY_STOPWATCH)

/** The big picture of a picture-style notification, scaled down, or null. */
private fun Bundle.picture(): Icon? {
    val bitmap = BundleCompat.getParcelable(this, Notification.EXTRA_PICTURE, Bitmap::class.java)
        ?: return BundleCompat.getParcelable(this, Notification.EXTRA_PICTURE_ICON, Icon::class.java)
    val (width, height) = fitWithin(bitmap.width, bitmap.height, MAX_PICTURE_SIDE)
    return runCatching { Icon.createWithBitmap(bitmap.scale(width, height)) }.getOrNull()
}

/** The progress or timer this notification shows, or null if it has neither. */
private fun Notification.liveProgress(): LiveProgress? {
    val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX)
    val value = extras.getInt(Notification.EXTRA_PROGRESS)
    val unknown = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
    val timer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
    if (max <= 0 && !unknown && !timer && category !in FOLLOWED_CATEGORIES) return null
    return LiveProgress(
        fraction = if (max > 0 && !unknown) (value.toFloat() / max).coerceIn(0f, 1f) else null,
        timeBase = `when`.takeIf { timer && it > 0 },
        countsDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
    )
}

/** The messages of a messaging-style notification, oldest first; none for any other notification. */
private fun Bundle.messages(): List<Notification.MessagingStyle.Message> {
    val bundles = BundleCompat.getParcelableArray(this, Notification.EXTRA_MESSAGES, Parcelable::class.java)
        ?: return emptyList()
    return Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)
}
