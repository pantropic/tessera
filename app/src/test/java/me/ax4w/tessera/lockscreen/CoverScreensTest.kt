// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests on which screen the music wallpaper shows the cover. */
class CoverScreensTest {

    @Test
    fun eachChoiceShowsTheCoverWhereItSays() {
        assertFalse(CoverScreens.Off.showsOn(lockScreen = true) || CoverScreens.Off.showsOn(lockScreen = false))
        assertTrue(CoverScreens.Lock.showsOn(lockScreen = true) && !CoverScreens.Lock.showsOn(lockScreen = false))
        assertTrue(!CoverScreens.Home.showsOn(lockScreen = true) && CoverScreens.Home.showsOn(lockScreen = false))
        assertTrue(CoverScreens.Both.showsOn(lockScreen = true) && CoverScreens.Both.showsOn(lockScreen = false))
    }

    @Test
    fun unknownChoicesAreOff() {
        assertEquals(CoverScreens.Off, CoverScreens.fromName(null))
        assertEquals(CoverScreens.Off, CoverScreens.fromName("Sideways"))
        assertEquals(CoverScreens.Home, CoverScreens.fromName("Home"))
    }

    /** Set on one screen it is always that screen, whatever the lock says. */
    @Test
    fun aWallpaperOnOneScreenIsThatScreen() {
        assertTrue(CoverScreens.isLockScreen(onLock = true, onHome = false, locked = false))
        assertFalse(CoverScreens.isLockScreen(onLock = false, onHome = true, locked = true))
    }

    /** Set on both, it is the lock screen while the phone is locked. */
    @Test
    fun aWallpaperOnBothFollowsTheLock() {
        assertTrue(CoverScreens.isLockScreen(onLock = true, onHome = true, locked = true))
        assertFalse(CoverScreens.isLockScreen(onLock = true, onHome = true, locked = false))
    }

    /** An unlock always counts, even while the system still says locked during the unlock animation. */
    @Test
    fun anUnlockIsAnUnlock() {
        assertFalse(lockedAfter(LockEvent.Unlocked, keyguardLocked = true))
    }

    /** A screen that turns off gets the lock screen ready, before the system says it locked. */
    @Test
    fun screenOffMeansLocked() {
        assertTrue(lockedAfter(LockEvent.ScreenOff, keyguardLocked = false))
    }

    /** When the screen turns on, the system knows: a lock with a delay may not have locked yet. */
    @Test
    fun screenOnAsksTheSystem() {
        assertTrue(lockedAfter(LockEvent.ScreenOn, keyguardLocked = true))
        assertFalse(lockedAfter(LockEvent.ScreenOn, keyguardLocked = false))
    }
}
