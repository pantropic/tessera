// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.Xml
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/**
 * Finds installed icon packs and reads their icons.
 *
 * Packs follow the conventions of other launchers (ADW, Nova, Go, Apex): they declare an activity
 * for one of several actions, and map apps to drawables in an `appfilter.xml`. The parsed mapping
 * is cached per pack until [invalidate] is called for it (the app catalog does so on any package
 * change). All reading is blocking; call from a background thread.
 */
class IconPackRepository(context: Context) {

    private val packageManager = context.packageManager
    private val filters = ConcurrentHashMap<String, AppFilter>()

    /** Installed icon packs, one per package, sorted by name. */
    @Suppress("DEPRECATION") // The flags overload needs API 33; the int overload works from API 31.
    fun installed(): List<IconPackInfo> {
        val found = LAUNCHER_ACTIONS.flatMap { action ->
            packageManager.queryIntentActivities(Intent(action), 0)
        }.map { info ->
            val app = info.activityInfo.applicationInfo
            IconPackInfo(app.packageName, app.loadLabel(packageManager).toString())
        }
        return IconPackInfo.distinctSorted(found)
    }

    /** The pack app's own launcher icon, or null if it can't be loaded. */
    fun appIcon(packageName: String): Drawable? =
        runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()

    /** Drops what was cached for [packageName] so its icons are read again (updated or removed). */
    fun invalidate(packageName: String) {
        filters.remove(packageName)
    }

    /**
     * The pack's icon for [component], or null when the pack doesn't cover the app or the
     * drawable can't be loaded. A fresh drawable on every call, as drawables are stateful.
     */
    @SuppressLint("DiscouragedApi") // Drawables are looked up by the names the pack's appfilter gives.
    fun drawable(packageName: String, component: ComponentName): Drawable? {
        val name = filter(packageName).drawableFor(PackComponent(component.packageName, component.className))
            ?: return null
        val resources = runCatching { packageManager.getResourcesForApplication(packageName) }.getOrNull()
            ?: return null
        val id = resources.getIdentifier(name, "drawable", packageName)
        if (id == 0) return null
        return runCatching { resources.getDrawable(id, null) }.getOrNull()
    }

    /** The parsed `appfilter.xml` of [packageName], cached. */
    private fun filter(packageName: String): AppFilter = filters.getOrPut(packageName) { load(packageName) }

    /** Reads the pack's `res/xml/appfilter.xml`, else `assets/appfilter.xml`; empty when neither parses. */
    @SuppressLint("DiscouragedApi") // The xml resource is looked up by name in another package.
    private fun load(packageName: String): AppFilter {
        val resources = runCatching { packageManager.getResourcesForApplication(packageName) }.getOrNull()
            ?: return AppFilter.Empty
        val xmlId = resources.getIdentifier("appfilter", "xml", packageName)
        val items = runCatching {
            if (xmlId != 0) {
                resources.getXml(xmlId).use(::readItems)
            } else {
                resources.assets.open("appfilter.xml").use { stream ->
                    readItems(Xml.newPullParser().apply { setInput(stream, null) })
                }
            }
        }.getOrDefault(emptyList())
        return AppFilter.of(items)
    }

    /** Collects every `item` element; on a parse error keeps what was read before it. */
    private fun readItems(parser: XmlPullParser): List<AppFilterItem> {
        val items = mutableListOf<AppFilterItem>()
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    items += AppFilterItem(
                        component = parser.getAttributeValue(null, "component"),
                        drawable = parser.getAttributeValue(null, "drawable"),
                    )
                }
                event = parser.next()
            }
        } catch (_: XmlPullParserException) {
            // A broken tail of the file; the entries before it are still good.
        } catch (_: IOException) {
        }
        return items
    }

    private companion object {
        /** The actions packs of the common launchers declare; a pack usually answers several. */
        val LAUNCHER_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "org.adw.ActivityStarter.THEMES",
            "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME",
            "com.anddoes.launcher.THEME",
        )
    }
}
