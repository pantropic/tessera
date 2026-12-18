// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

/**
 * Where the music wallpaper shows the cover itself in front of its blur. Stored by [name]; the names are
 * persisted, so never rename them.
 */
enum class CoverScreens {
    /** Nowhere: the blur alone. The default, as the lock screen's media player shows the cover already. */
    Off,

    /** On the lock screen only. */
    Lock,

    /** On the home screen only. */
    Home,

    /** On both screens. */
    Both,
    ;

    /** Whether the cover shows on the lock screen if [lockScreen], else on the home screen. */
    fun showsOn(lockScreen: Boolean): Boolean = when (this) {
        Off -> false
        Lock -> lockScreen
        Home -> !lockScreen
        Both -> true
    }

    companion object {
        /** The choice stored as [name], or [Off] if [name] is null or unknown. */
        fun fromName(name: String?): CoverScreens = entries.firstOrNull { it.name == name } ?: Off

        /**
         * Whether a wallpaper set [onLock] and/or [onHome] is showing the lock screen right now: set on one screen
         * it always shows that one; set on both (one wallpaper for both screens) it goes by whether the phone is
         * [locked].
         */
        fun isLockScreen(onLock: Boolean, onHome: Boolean, locked: Boolean): Boolean = when {
            onLock && !onHome -> true
            onHome && !onLock -> false
            else -> locked
        }
    }
}
