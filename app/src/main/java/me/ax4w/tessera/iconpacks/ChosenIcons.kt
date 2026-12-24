// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import kotlinx.serialization.Serializable
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.settings.StoredList

/**
 * One icon of an icon pack.
 *
 * @property packPackage the pack's package.
 * @property drawable the name of the icon's drawable in the pack; names stay the same when the pack is
 *   updated, resource ids don't.
 */
data class PackIcon(val packPackage: String, val drawable: String)

/**
 * Storage of the icons the user picked for single apps ("App icons").
 *
 * One icon per [AppKey], so a work-profile copy has its own, kept like the names users give apps
 * ([me.ax4w.tessera.apps.AppNames]). Icons of uninstalled apps or packs stay stored: until the pack is
 * back, the app shows the icon it would have without a choice.
 */
object ChosenIcons {

    /** One stored entry. Field names are persisted; never rename them. */
    @Serializable
    private data class StoredIcon(val app: AppKey, val pack: String, val drawable: String)

    /** [icons] as a JSON array, ordered by app so the stored text does not change without a reason. */
    fun encode(icons: Map<AppKey, PackIcon>): String = StoredList.encode(
        icons.entries
            .sortedWith(compareBy({ it.key.packageName }, { it.key.className }, { it.key.userSerial }))
            .map { StoredIcon(it.key, it.value.packPackage, it.value.drawable) },
        StoredIcon.serializer(),
    )

    /** The icons stored in [encoded]; empty if it is null or not a JSON array. Entries without an icon are dropped. */
    fun decode(encoded: String?): Map<AppKey, PackIcon> = StoredList.decode(encoded, StoredIcon.serializer())
        .filter { it.pack.isNotBlank() && it.drawable.isNotBlank() }
        .associate { it.app to PackIcon(it.pack, it.drawable) }
}
