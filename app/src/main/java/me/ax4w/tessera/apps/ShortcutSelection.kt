// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

/** How many shortcuts an expanded app row shows at most, like other launchers' long-press menus. */
const val MAX_SHORTCUTS = 4

/**
 * The parts of a platform `ShortcutInfo` that decide whether and where a shortcut is shown.
 * Kept free of Android types so the selection rules can be unit tested.
 *
 * @property id the shortcut's id, unique within its package.
 * @property shortLabel the preferred, concise label; may be missing or blank.
 * @property longLabel the fallback label; may be missing or blank.
 * @property isManifest true for shortcuts declared in the app's manifest, false for dynamic ones.
 * @property rank the app's ordering hint; lower comes first. Ranks are per type, not global.
 * @property isEnabled false for shortcuts the app disabled (they can't be launched).
 */
data class ShortcutCandidate(
    val id: String,
    val shortLabel: String?,
    val longLabel: String?,
    val isManifest: Boolean,
    val rank: Int,
    val isEnabled: Boolean,
) {
    /** The label to show: the short label, else the long one, trimmed; null if both are blank. */
    val label: String?
        get() = shortLabel?.trim()?.takeIf(String::isNotEmpty) ?: longLabel?.trim()?.takeIf(String::isNotEmpty)
}

/**
 * Picks the shortcuts to show: enabled ones with a label, manifest shortcuts before dynamic ones,
 * each group by rank, at most [limit]. Equal ranks keep the platform's order.
 */
fun selectShortcuts(candidates: List<ShortcutCandidate>, limit: Int = MAX_SHORTCUTS): List<ShortcutCandidate> =
    candidates
        .filter { it.isEnabled && it.label != null }
        .sortedWith(compareBy<ShortcutCandidate> { !it.isManifest }.thenBy { it.rank })
        .take(limit)
