// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.notifications.AppNotification
import me.ax4w.tessera.notifications.AppNotifications
import me.ax4w.tessera.notifications.ChatLine
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.NotificationDisplay
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/** Most notifications an app tile cycles through. */
const val MAX_NOTIFICATION_FACES = 3

/**
 * The live faces of an app tile of [size] with [notifications], shown as [display] says:
 *
 * - [NotificationDisplay.Previews]: up to [MAX_NOTIFICATION_FACES] newest notifications as faces
 *   (none on small tiles, which are too small to read them), then the count badge.
 * - [NotificationDisplay.CountOnly]: the count badge alone.
 * - [NotificationDisplay.Off], or no notifications: nothing.
 *
 * With [lists], tiles with the room show several messages at once instead of one after another.
 */
fun notificationFaces(
    notifications: AppNotifications?,
    display: NotificationDisplay,
    size: TileSize,
    lists: Boolean = false,
): List<TileFace> {
    if (notifications == null || notifications.count == 0 || display == NotificationDisplay.Off) return emptyList()
    val previews = if (display == NotificationDisplay.Previews && size != TileSize.Small) {
        val lines = if (lists) messageLines(notifications.items, linesFor(size)) else emptyList()
        if (lines.size > 1) {
            listOf(NotificationListFace(lines, notifications.items.first().postTime))
        } else {
            notifications.items.take(MAX_NOTIFICATION_FACES).map { NotificationFace(it.title, it.text, it.photo, it.picture, it.postTime) }
        }
    } else {
        emptyList()
    }
    return previews + NotificationBadge(notifications.count)
}

/** How many messages a tile of [size] can list; 0 if it is too narrow for a list. */
private fun linesFor(size: TileSize): Int = when (size) {
    TileSize.Small, TileSize.Medium -> 0
    TileSize.Wide, TileSize.FullWidth -> 3
    TileSize.Large, TileSize.FullWidthTall -> 4
}

/** The newest [count] messages of [items], every message of a chat on its own line. */
internal fun messageLines(items: List<AppNotification>, count: Int): List<ChatLine> =
    items.flatMap { item ->
        if (item.messages.size > 1) {
            item.messages.asReversed().map { ChatLine(it.sender ?: item.title, it.text) }
        } else {
            listOfNotNull(item.text?.let { ChatLine(item.title, it) })
        }
    }.take(count)

/** The notifications among these that belong to the chat [shortcutId]. */
internal fun AppNotifications.ofChat(shortcutId: String): AppNotifications =
    AppNotifications(items.filter { it.shortcutId == shortcutId })

/**
 * Gives app tiles their notification faces and count badge, matched by package (ignoring which
 * user profile the app is in).
 *
 * @param notifications the showable notifications by package.
 * @param settings the launcher settings, for [LauncherSettings.notificationDisplay].
 */
class NotificationLiveSource(
    private val notifications: Flow<Map<String, AppNotifications>>,
    private val settings: Flow<LauncherSettings>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        val kind = tile.kind
        return when (kind) {
            is TileKind.App -> combine(notifications, settings) { all, settings ->
                val own = all[kind.app.packageName]
                val progress = own?.ongoing?.takeIf { settings.liveProgress && tile.size != TileSize.Small }
                listOfNotNull(progress?.let(::ProgressFace)) +
                    notificationFaces(own, settings.notificationDisplay, tile.size, settings.messageLists)
            }
            // A pinned chat shows that chat's messages.
            is TileKind.Shortcut -> combine(notifications, settings) { all, settings ->
                val chat = all[kind.shortcut.packageName]?.takeIf { settings.peopleTiles }?.ofChat(kind.shortcut.shortcutId)
                notificationFaces(chat, settings.notificationDisplay, tile.size, settings.messageLists)
            }
            else -> flowOf(emptyList())
        }
    }
}
