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

/** What the phone just did, as far as the lock goes. */
enum class LockEvent {
    /** The screen turned off: the lock screen is what comes next. */
    ScreenOff,

    /** The screen turned on, on the lock screen or not (a lock with a delay may not have locked yet). */
    ScreenOn,

    /** The user unlocked the phone. */
    Unlocked,
}

/**
 * Whether the phone counts as locked after [event], given what the system says ([keyguardLocked]). The system's
 * answer is asked only when the screen turns on: while the phone unlocks it may still say locked, which kept the
 * cover on the home screen, and right after the screen turns off it may not say locked yet. An unlock is an
 * unlock, and a screen that turns off gets the lock screen ready, so it never flashes the home screen's look.
 */
fun lockedAfter(event: LockEvent, keyguardLocked: Boolean): Boolean = when (event) {
    LockEvent.ScreenOff -> true
    LockEvent.ScreenOn -> keyguardLocked
    LockEvent.Unlocked -> false
}
