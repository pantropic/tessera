// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import java.text.Collator

/** An installed icon pack as shown in the picker. */
data class IconPackInfo(val packageName: String, val label: String) {

    companion object {
        /**
         * Removes repeated packs (a pack answers several launcher actions, and may declare an
         * action on several activities) keeping the first of each package, sorted by label.
         */
        fun distinctSorted(packs: List<IconPackInfo>): List<IconPackInfo> {
            val collator = Collator.getInstance()
            return packs.distinctBy { it.packageName }.sortedWith { a, b -> collator.compare(a.label, b.label) }
        }

        /**
         * Decodes the stored pack package: blank or missing means no pack. The stored value is
         * the package name itself, so it needs no versioning.
         */
        fun decodeSelection(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

        /**
         * The pack to actually use: [selected] while it is [installed], else null, so a removed
         * pack silently falls back to no pack.
         */
        fun effective(selected: String?, installed: Collection<String>): String? =
            selected?.takeIf { it in installed }
    }
}

/**
 * How icons are rendered right now; part of the cache identity so a change repaints.
 *
 * @property packPackage the selected icon pack, or null for none.
 * @property themed whether icons are tinted glyphs ("Theme app icons").
 * @property revision bumped when the selected pack was updated, so its new icons replace cached ones.
 */
data class IconStyleConfig(
    val packPackage: String? = null,
    val themed: Boolean = true,
    val revision: Int = 0,
)
