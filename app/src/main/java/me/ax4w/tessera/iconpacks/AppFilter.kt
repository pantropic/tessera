// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

/**
 * One `<item component="…" drawable="…"/>` of an `appfilter.xml`, attributes as written (or null). The items of a
 * `drawable.xml`, the pack's list of icons for pickers, have no component.
 */
data class AppFilterItem(val component: String?, val drawable: String?)

/**
 * An icon pack's mapping from app activities to the names of its drawables.
 *
 * Built from the raw items by [of], which skips what cannot be used instead of failing: packs are
 * written by hand and often contain broken lines.
 */
class AppFilter private constructor(private val byComponent: Map<PackComponent, String>) {

    /** Number of apps the pack has an icon for. */
    val size: Int get() = byComponent.size

    /** The mapped components in file order, e.g. to pick preview icons. */
    val components: Collection<PackComponent> get() = byComponent.keys

    /** The names of the mapped drawables in file order; apps can share one. */
    val drawables: Collection<String> get() = byComponent.values

    /** The name of the pack drawable for [component], or null if the pack has none. */
    fun drawableFor(component: PackComponent): String? = byComponent[component]

    companion object {
        /** A filter without any icons. */
        val Empty = AppFilter(emptyMap())

        /**
         * Builds the filter from [items]. Items with an unparsable component or a blank drawable
         * are dropped; for duplicated components the first entry wins, as in other launchers.
         */
        fun of(items: List<AppFilterItem>): AppFilter {
            val map = LinkedHashMap<PackComponent, String>()
            for (item in items) {
                val component = PackComponent.parse(item.component) ?: continue
                val drawable = item.drawable?.trim().orEmpty()
                if (drawable.isNotEmpty()) map.putIfAbsent(component, drawable)
            }
            return if (map.isEmpty()) Empty else AppFilter(map)
        }
    }
}
