// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.ShortcutInfo
import android.graphics.Rect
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
     * Returns the shortcuts to show for [key]'s activity, chosen by [selectShortcuts], with their
     * icons rendered. Runs on an IO thread; empty when shortcuts are unavailable.
     */
    suspend fun load(key: AppKey): List<AppShortcut> = withContext(Dispatchers.IO) {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return@withContext emptyList()
        val infos = query(key, user)
        val byId = infos.associateBy { it.id }
        selectShortcuts(infos.map { it.toCandidate() }).mapNotNull { candidate ->
            val info = byId[candidate.id] ?: return@mapNotNull null
            val label = candidate.label ?: return@mapNotNull null
            AppShortcut(candidate.id, label, renderIcon(info))
        }
    }

    /**
     * Starts the shortcut [shortcutId] of [key]'s app.
     *
     * @param sourceBounds on-screen bounds of the tapped element, for the open animation.
     * @param options activity options, e.g. a launch animation.
     * @return false if it could not be started (removed, disabled, no permission, profile locked).
     */
    fun launch(key: AppKey, shortcutId: String, sourceBounds: Rect? = null, options: Bundle? = null): Boolean {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return false
        return runCatching { launcherApps.startShortcut(key.packageName, shortcutId, sourceBounds, options, user) }
            .onFailure { Log.w(TAG, "Could not start shortcut $shortcutId of ${key.packageName}", it) }
            .isSuccess
    }

    /** Queries the manifest and dynamic shortcuts of [key]'s activity; empty if not permitted. */
    private fun query(key: AppKey, user: UserHandle): List<ShortcutInfo> {
        val query = ShortcutQuery()
            .setPackage(key.packageName)
            .setActivity(key.component)
            .setQueryFlags(ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_DYNAMIC)
        return try {
            if (!launcherApps.hasShortcutHostPermission()) return emptyList()
            launcherApps.getShortcuts(query, user).orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "No access to shortcuts of ${key.packageName}", e)
            emptyList()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Shortcuts of ${key.packageName} unavailable (profile locked?)", e)
            emptyList()
        }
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
