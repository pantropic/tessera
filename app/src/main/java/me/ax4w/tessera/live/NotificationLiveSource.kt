// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.notifications.AppNotifications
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
 */
fun notificationFaces(notifications: AppNotifications?, display: NotificationDisplay, size: TileSize): List<TileFace> {
    if (notifications == null || notifications.count == 0 || display == NotificationDisplay.Off) return emptyList()
    val previews = if (display == NotificationDisplay.Previews && size != TileSize.Small) {
        notifications.items.take(MAX_NOTIFICATION_FACES).map { NotificationFace(it.title, it.text) }
    } else {
        emptyList()
    }
    return previews + NotificationBadge(notifications.count)
}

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
        val kind = tile.kind as? TileKind.App ?: return flowOf(emptyList())
        return combine(notifications, settings) { all, settings ->
            notificationFaces(all[kind.app.packageName], settings.notificationDisplay, tile.size)
        }
    }
}
