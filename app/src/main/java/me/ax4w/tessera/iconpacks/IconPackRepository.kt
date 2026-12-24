// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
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
    fun drawable(packageName: String, component: ComponentName): Drawable? =
        filter(packageName).drawableFor(PackComponent(component.packageName, component.className))
            ?.let { drawable(PackIcon(packageName, it)) }

    /** The picture of [icon], or null when its pack is gone or no longer has it. A fresh drawable on every call. */
    fun drawable(icon: PackIcon): Drawable? {
        val resources = resourcesOf(icon.packPackage) ?: return null
        val id = resources.drawableId(icon)
        if (id == 0) return null
        // Any failure means the pack's file is unusable: the app then gets its icon from elsewhere.
        return runCatching { resources.getDrawable(id, null) }.getOrNull()
    }

    /**
     * The names of all icons in the pack [packageName] ([PackIconNames.all]). A few may not exist, as packs are
     * written by hand. They aren't checked: looking up one name searches the whole pack, which took over 8 s for
     * the 15,000 icons of Arcticons.
     */
    fun iconNames(packageName: String): List<String> {
        val resources = resourcesOf(packageName) ?: return emptyList()
        val listed = readItems(resources, packageName, "drawable").map { it.drawable }
        return PackIconNames.all(listed, filter(packageName).drawables)
    }

    /** The resources of the app [packageName], or null if it isn't installed. */
    private fun resourcesOf(packageName: String): Resources? =
        runCatching { packageManager.getResourcesForApplication(packageName) }.getOrNull()

    /** The resource id of [icon] in these resources of its pack, or 0. */
    @SuppressLint("DiscouragedApi") // Pack icons are only known by the names the pack's files give.
    private fun Resources.drawableId(icon: PackIcon): Int = getIdentifier(icon.drawable, "drawable", icon.packPackage)

    /** The parsed `appfilter.xml` of [packageName], cached. */
    private fun filter(packageName: String): AppFilter = filters.getOrPut(packageName) { load(packageName) }

    /** Reads the pack's mapping from its `appfilter.xml`; empty when it has none. */
    private fun load(packageName: String): AppFilter {
        val resources = resourcesOf(packageName) ?: return AppFilter.Empty
        return AppFilter.of(readItems(resources, packageName, "appfilter"))
    }

    /** The items of the pack's `res/xml/[file].xml`, else `assets/[file].xml`; empty when neither parses. */
    @SuppressLint("DiscouragedApi") // The xml resource is looked up by name in another package.
    private fun readItems(resources: Resources, packageName: String, file: String): List<AppFilterItem> {
        val xmlId = resources.getIdentifier(file, "xml", packageName)
        // A missing or broken file means the same: the pack says nothing here.
        return runCatching {
            if (xmlId != 0) {
                resources.getXml(xmlId).use(::readItems)
            } else {
                resources.assets.open("$file.xml").use { stream ->
                    readItems(Xml.newPullParser().apply { setInput(stream, null) })
                }
            }
        }.getOrDefault(emptyList())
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
