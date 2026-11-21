// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.app.UiModeManager

/**
 * Whether Tessera is light, dark, or follows the device's dark theme setting.
 *
 * Stored by [name]; the names are persisted, so never rename them.
 *
 * @property nightMode the matching `UiModeManager` night mode, applied to the whole app with
 *   `UiModeManager.setApplicationNightMode` so system bars, window backgrounds and Compose's
 *   `isSystemInDarkTheme()` all agree.
 */
enum class ThemeMode(val nightMode: Int) {
    /** Light or dark as the device is set. */
    System(UiModeManager.MODE_NIGHT_AUTO),

    /** Always light. */
    Light(UiModeManager.MODE_NIGHT_NO),

    /** Always dark. */
    Dark(UiModeManager.MODE_NIGHT_YES),
    ;

    companion object {
        /** The mode stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: ThemeMode = System): ThemeMode =
            entries.firstOrNull { it.name == name } ?: default
    }
}
