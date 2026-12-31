// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.pinning

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.LauncherApps.PinItemRequest
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.WidgetProvider
import me.ax4w.tessera.tiles.pinnedShortcutKind
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetHost
import me.ax4w.tessera.widgets.allowedWidgetSizes
import me.ax4w.tessera.widgets.closestAllowedSize

/**
 * A pinned widget that has been put into its slot and may still wait for its configuration screen.
 *
 * @property tileId the slot tile.
 * @property appWidgetId the bound widget id.
 * @property provider the widget's provider.
 */
class PinnedWidget(val tileId: String, val appWidgetId: Int, val provider: WidgetProvider)

/**
 * Carries out an accepted "add to home screen" request ([PinItemRequest]) on the start screen: it
 * turns a shortcut into a tile and a widget into a filled widget slot. The confirmation dialog and
 * the configuration screen are the activity's business; this class only talks to the platform
 * request and the repositories.
 *
 * @param context the application context.
 * @param tileRepository the start screen layout the tiles are appended to.
 * @param widgetHost allocates and binds the ids of pinned widgets.
 */
class PinRequestHandler(
    private val context: Context,
    private val tileRepository: TileRepository,
    private val widgetHost: WidgetHost,
) {
    private val userManager = context.getSystemService(UserManager::class.java)

    /**
     * Accepts the shortcut [request] and appends its tile to the start screen at the size of a
     * newly pinned app.
     *
     * @return false if the request was unusable or the platform refused it; nothing is added then.
     */
    suspend fun addShortcut(request: PinItemRequest): Boolean {
        val info = request.shortcutInfo ?: return false
        val key = ShortcutKey(info.getPackage(), info.id, serialOf(info.userHandle))
        val kind = pinnedShortcutKind(key, info.shortLabel, info.longLabel, fallbackLabel = appLabel(key.packageName))
            ?: return false
        if (!request.accept()) return false
        tileRepository.pin(kind)
        return true
    }

    /**
     * Accepts the widget [request]: appends a widget slot, binds the requested provider to a new
     * widget id, hands the id to the platform and fills the slot with the widget.
     *
     * @return the widget in its slot, or null if binding failed or the platform refused; the slot
     *   stays empty then (waiting for "Choose widget") and no widget id is left behind.
     */
    suspend fun addWidget(request: PinItemRequest): PinnedWidget? {
        val info = request.getAppWidgetProviderInfo(context) ?: return null
        val provider = WidgetProvider(info.provider.packageName, info.provider.className, serialOf(info.profile))
        val slotId = tileRepository.pinWidgetSlot()
        val appWidgetId = widgetHost.allocateId()
        if (!widgetHost.bindIfAllowed(appWidgetId, provider)) {
            Log.w(TAG, "The system did not let Tessera bind the pinned widget ${info.provider}")
            widgetHost.deleteId(appWidgetId)
            return null
        }
        if (!request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId) })) {
            widgetHost.deleteId(appWidgetId)
            return null
        }
        val facts = widgetHost.factsOf(appWidgetId)
        if (facts == null) {
            widgetHost.deleteId(appWidgetId)
            return null
        }
        val size = closestAllowedSize(TileSize.Medium, allowedWidgetSizes(facts.limits, GridDp.Typical))
        tileRepository.fillWidgetSlot(slotId, TileKind.Widget(slotId, appWidgetId, provider), size)
        return PinnedWidget(slotId, appWidgetId, provider)
    }

    /** Whether [widget] has a configuration screen that should run before it is shown. */
    fun needsConfiguration(widget: PinnedWidget): Boolean = widgetHost.needsConfiguration(widget.appWidgetId)

    /**
     * Opens the configuration screen of [widget]; the result arrives in [activity]'s `onActivityResult`. Returns
     * false if it can't be opened.
     */
    fun configure(activity: Activity, widget: PinnedWidget): Boolean = widgetHost.startConfiguration(activity, widget.appWidgetId)

    /**
     * The configuration screen of [widget] ended with [resultCode]. A cancelled screen discards the
     * widget (like the "Choose widget" flow does) unless it works unconfigured: the slot goes back to
     * empty and the id is freed.
     */
    suspend fun onConfigured(widget: PinnedWidget, resultCode: Int) {
        if (resultCode == Activity.RESULT_OK || widgetHost.configurationIsOptional(widget.appWidgetId)) return
        tileRepository.fillWidgetSlot(widget.tileId, TileKind.Widget(widget.tileId), TileSize.Medium)
        widgetHost.deleteId(widget.appWidgetId)
    }

    private fun serialOf(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    /** The app's name, or its package name where the name cannot be read. */
    private fun appLabel(packageName: String): String = runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    private companion object {
        const val TAG = "PinRequestHandler"
    }
}
