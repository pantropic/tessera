// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

/** Pure rules for listing and searching a pack's icons, which are only known by their drawable names. */
object PackIconNames {

    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /**
     * Every icon of a pack, each once: those its `drawable.xml` [listed] for pickers, in the pack's order,
     * then those only its app mapping uses ([mapped]). Many packs have just one of the two.
     */
    fun all(listed: List<String?>, mapped: Collection<String>): List<String> =
        (listed.mapNotNull { it?.trim() } + mapped).filter { it.isNotEmpty() }.distinct()

    /** The [names] containing every word of [query], in their order; all of them for a blank query. */
    fun search(names: List<String>, query: String): List<String> {
        val words = query.split(separators).filter { it.isNotEmpty() }
        return if (words.isEmpty()) names else names.filter { name -> words.all { name.contains(it, ignoreCase = true) } }
    }

    /** [name] as words ("google_maps" is "google maps"), for screen readers. */
    fun spoken(name: String): String = name.replace(separators, " ").trim()
}
