// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.ax4w.tessera.tiles.ShortcutFacts
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.launchableShortcuts

/**
 * An app shortcut ready to show, such as "New message" or "Navigate home".
 *
 * @property id the shortcut's id, unique within its app's package.
 * @property label short label, or the long one when the app set no short label.
 * @property icon the shortcut's icon, or null if it has none or it could not be rendered.
 */
data class AppShortcut(
    val id: String,
    val label: String,
    val icon: ImageBitmap?,
)

/** A chat an app offers as a shortcut. */
data class ChatShortcut(val key: ShortcutKey, val label: String)

/**
 * Reads and launches the launcher shortcuts that apps publish (manifest and dynamic ones).
 *
 * Only the default home app may access other apps' shortcuts, so while Tessera isn't the default
 * home, or when the app's profile is locked or paused, [load] returns nothing and [launch] fails.
 */
class AppShortcuts internal constructor(
    context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
) {
    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val iconPx = (ICON_SIZE_DP * context.resources.displayMetrics.density).roundToInt()

    /**
     * Returns the shortcuts to show for [key]'s activity, chosen by [selectShortcuts] (at most [limit]),
     * with their icons rendered unless [withIcons] is off (for callers that draw them through the icon
     * loader). Runs on an IO thread; empty when shortcuts are unavailable.
     */
    suspend fun load(key: AppKey, limit: Int = MAX_SHORTCUTS, withIcons: Boolean = true): List<AppShortcut> =
        withContext(Dispatchers.IO) {
            val user = userManager.getUserForSerialNumber(key.userSerial) ?: return@withContext emptyList()
            val infos = query(key, user)
            val byId = infos.associateBy { it.id }
            selectShortcuts(infos.map { it.toCandidate() }, limit).mapNotNull { candidate ->
                val info = byId[candidate.id] ?: return@mapNotNull null
                val label = candidate.label ?: return@mapNotNull null
                AppShortcut(candidate.id, label, if (withIcons) renderIcon(info) else null)
            }
        }

    /**
     * The chats apps offer as shortcuts: those of messaging apps, told by their app category or by
     * [chatPackages], which are known to have chats. Runs on an IO thread.
     */
    suspend fun chats(chatPackages: Set<String>): List<ChatShortcut> = withContext(Dispatchers.IO) {
        userManager.userProfiles.flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            val dynamic = ShortcutQuery.FLAG_MATCH_DYNAMIC
            val found = queryShortcuts(ShortcutQuery().setQueryFlags(dynamic or ShortcutQuery.FLAG_MATCH_CACHED), user)
                ?: queryShortcuts(ShortcutQuery().setQueryFlags(dynamic), user)
            found.orEmpty()
                .filter { it.isEnabled && (it.`package` in chatPackages || isSocial(it.`package`, user)) }
                .mapNotNull { info ->
                    val label = (info.shortLabel ?: info.longLabel)?.toString() ?: return@mapNotNull null
                    ChatShortcut(ShortcutKey(info.`package`, info.id, serial), label)
                }
        }.sortedBy { it.label.lowercase() }
    }

    private fun isSocial(packageName: String, user: UserHandle): Boolean =
        runCatching { launcherApps.getApplicationInfo(packageName, 0, user).category == ApplicationInfo.CATEGORY_SOCIAL }
            .getOrDefault(false)

    /** Pins [shortcut], so its app can't take it away; the ones pinned before stay. False if refused. */
    fun pin(shortcut: ShortcutKey): Boolean {
        val user = userManager.getUserForSerialNumber(shortcut.userSerial) ?: return false
        val pinned = queryShortcuts(
            ShortcutQuery().setPackage(shortcut.packageName).setQueryFlags(ShortcutQuery.FLAG_MATCH_PINNED),
            user,
        ) ?: return false
        val ids = (pinned.map { it.id } + shortcut.shortcutId).distinct()
        return runCatching { launcherApps.pinShortcuts(shortcut.packageName, ids, user) }
            .onFailure { Log.w(TAG, "Could not pin shortcut ${shortcut.shortcutId}", it) }
            .isSuccess
    }

    /**
     * Starts the shortcut [shortcutId] of [key]'s app.
     *
     * @param sourceBounds on-screen bounds of the tapped element, for the open animation.
     * @param options activity options, e.g. a launch animation.
     * @return false if it could not be started (removed, disabled, no permission, profile locked).
     */
    fun launch(key: AppKey, shortcutId: String, sourceBounds: Rect? = null, options: Bundle? = null): Boolean =
        launch(ShortcutKey(key.packageName, shortcutId, key.userSerial), sourceBounds, options)

    /** Starts the (pinned) shortcut [shortcut]; see the other overload for the parameters and result. */
    fun launch(shortcut: ShortcutKey, sourceBounds: Rect? = null, options: Bundle? = null): Boolean {
        val user = userManager.getUserForSerialNumber(shortcut.userSerial) ?: return false
        return runCatching {
            launcherApps.startShortcut(shortcut.packageName, shortcut.shortcutId, sourceBounds, options, user)
        }
            .onFailure { Log.w(TAG, "Could not start shortcut ${shortcut.shortcutId} of ${shortcut.packageName}", it) }
            .isSuccess
    }

    /**
     * Answers which of the pinned shortcut [tiles] can be launched and what they are called now
     * (see [launchableShortcuts]). Where the platform cannot be asked (not the default home, locked
     * or paused profile) the tiles count as launchable under their stored label, so they do not
     * vanish for a reason that may pass. Runs on an IO thread.
     */
    suspend fun resolve(tiles: Collection<TileKind.Shortcut>): Map<ShortcutKey, String> = withContext(Dispatchers.IO) {
        val answered = mutableListOf<ShortcutFacts>()
        val unknown = mutableListOf<TileKind.Shortcut>()
        tiles.groupBy { it.shortcut.packageName to it.shortcut.userSerial }.forEach { (owner, group) ->
            val (packageName, userSerial) = owner
            val infos = userManager.getUserForSerialNumber(userSerial)
                ?.let { user -> queryPinned(packageName, group.map { it.shortcut.shortcutId }, user) }
            if (infos == null) {
                unknown += group
            } else {
                answered += infos.map { it.toFacts(userSerial) }
            }
        }
        launchableShortcuts(tiles.filter { it !in unknown }, answered) + unknown.associate { it.shortcut to it.label }
    }

    /** The icon drawable of the pinned shortcut [key] at [densityDpi], or null if it is gone or has none. */
    fun iconDrawable(key: ShortcutKey, densityDpi: Int): Drawable? {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return null
        val info = queryPinned(key.packageName, listOf(key.shortcutId), user)?.firstOrNull() ?: return null
        return runCatching { launcherApps.getShortcutIconDrawable(info, densityDpi) }
            .onFailure { Log.w(TAG, "Could not load the icon of shortcut ${key.shortcutId}", it) }
            .getOrNull()
    }

    /** Queries the pinned shortcuts [ids] of [packageName]; null if the platform cannot be asked. */
    private fun queryPinned(packageName: String, ids: List<String>, user: UserHandle): List<ShortcutInfo>? =
        queryShortcuts(
            ShortcutQuery()
                .setPackage(packageName)
                .setShortcutIds(ids)
                .setQueryFlags(
                    ShortcutQuery.FLAG_MATCH_PINNED or ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_DYNAMIC,
                ),
            user,
        )

    /** Queries the manifest and dynamic shortcuts of [key]'s activity; empty if not permitted. */
    private fun query(key: AppKey, user: UserHandle): List<ShortcutInfo> {
        val query = ShortcutQuery()
            .setPackage(key.packageName)
            .setActivity(key.component)
            .setQueryFlags(ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_DYNAMIC)
        return queryShortcuts(query, user).orEmpty()
    }

    /** Runs [query]; null (not empty) if the platform cannot be asked: not the default home, or the profile is locked. */
    private fun queryShortcuts(query: ShortcutQuery, user: UserHandle): List<ShortcutInfo>? =
        try {
            if (!launcherApps.hasShortcutHostPermission()) null else launcherApps.getShortcuts(query, user).orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "No access to shortcuts", e)
            null
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Shortcuts unavailable (profile locked?)", e)
            null
        }

    /** Renders [info]'s icon to a small bitmap, or null if it has none or rendering fails. */
    private fun renderIcon(info: ShortcutInfo): ImageBitmap? =
        runCatching { launcherApps.getShortcutIconDrawable(info, densityDpi) }
            .onFailure { Log.w(TAG, "Could not load the icon of shortcut ${info.id}", it) }
            .getOrNull()
            ?.toBitmap(iconPx, iconPx)
            ?.asImageBitmap()

    private companion object {
        const val TAG = "AppShortcuts"

        /** Render size of shortcut icons; they are shown at app-icon size (40dp). */
        const val ICON_SIZE_DP = 40
    }
}

/** Maps the platform shortcut to the Android-free form [selectShortcuts] works on. */
private fun ShortcutInfo.toCandidate() = ShortcutCandidate(
    id = id,
    shortLabel = shortLabel?.toString(),
    longLabel = longLabel?.toString(),
    isManifest = isDeclaredInManifest,
    rank = rank,
    isEnabled = isEnabled,
)

/** Maps the platform shortcut of the profile [userSerial] to the Android-free form [launchableShortcuts] works on. */
private fun ShortcutInfo.toFacts(userSerial: Long) = ShortcutFacts(
    key = ShortcutKey(getPackage(), id, userSerial),
    label = shortLabel?.toString() ?: longLabel?.toString(),
    enabled = isEnabled,
)
