// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import kotlinx.serialization.Serializable
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.apps.ShortcutKey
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
 * Storage of the icons the user picked for single apps and pinned shortcuts, such as web apps ("App icons").
 *
 * One icon per [LaunchKey], so a work-profile copy has its own, kept like the names users give apps
 * ([me.ax4w.tessera.apps.AppNames]). Icons of uninstalled apps, unpinned shortcuts or packs stay stored: until the pack is
 * back, the app shows the icon it would have without a choice.
 */
object ChosenIcons {

    /** One stored entry, for either an [app] or a [shortcut]. Field names are persisted; never rename them. */
    @Serializable
    private data class StoredIcon(
        val app: AppKey? = null,
        val shortcut: ShortcutKey? = null,
        val pack: String,
        val drawable: String,
    ) {
        /** What the icon is for; null if the entry names neither. */
        val key: LaunchKey? get() = app ?: shortcut
    }

    /** [icons] as a JSON array, apps before shortcuts and each in order, so the stored text does not change without a reason. */
    fun encode(icons: Map<LaunchKey, PackIcon>): String = StoredList.encode(
        icons.entries
            .map { (key, icon) -> StoredIcon(key as? AppKey, key as? ShortcutKey, icon.packPackage, icon.drawable) }
            .sortedWith(
                compareBy(
                    { it.app == null },
                    { it.key?.packageName },
                    { it.app?.className ?: it.shortcut?.shortcutId },
                    { it.key?.userSerial },
                ),
            ),
        StoredIcon.serializer(),
    )

    /** The icons stored in [encoded]; empty if it is null or not a JSON array. Entries without an app or an icon are dropped. */
    fun decode(encoded: String?): Map<LaunchKey, PackIcon> = StoredList.decode(encoded, StoredIcon.serializer())
        .filter { it.pack.isNotBlank() && it.drawable.isNotBlank() }
        .mapNotNull { stored -> stored.key?.let { it to PackIcon(stored.pack, stored.drawable) } }
        .toMap()
}
