// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.start.GridMetrics
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the start screen background and tile spacing settings. */
class BackgroundAndSpacingTest {

    /** A fresh install shows the undimmed wallpaper with the normal spacing. */
    @Test
    fun `defaults keep the current look`() {
        val defaults = LauncherSettings()
        assertEquals(BackgroundMode.Wallpaper, defaults.backgroundMode)
        assertEquals(0, defaults.wallpaperDimPercent)
        assertEquals(TileSpacing.Normal, defaults.tileSpacing)
        assertEquals(8, TileSpacing.Normal.gapDp)
    }

    /** Background modes round-trip through their names; unknown ones fall back to the wallpaper. */
    @Test
    fun `background mode is stored by name`() {
        for (mode in BackgroundMode.entries) assertEquals(mode, BackgroundMode.fromName(mode.name))
        assertEquals(BackgroundMode.Wallpaper, BackgroundMode.fromName(null))
        assertEquals(BackgroundMode.Wallpaper, BackgroundMode.fromName("Gradient"))
    }

    /** The dim is kept within 0 to 60 percent and defaults to none. */
    @Test
    fun `dim percent is clamped`() {
        assertEquals(0, decodeWallpaperDimPercent(null))
        assertEquals(35, decodeWallpaperDimPercent(35))
        assertEquals(0, decodeWallpaperDimPercent(-10))
        assertEquals(MAX_WALLPAPER_DIM_PERCENT, decodeWallpaperDimPercent(95))
        assertEquals(0.6f, wallpaperDimAlpha(60), 0.0001f)
        assertEquals(0f, wallpaperDimAlpha(0), 0.0001f)
    }

    /** Spacings round-trip through their names; unknown ones fall back to normal. */
    @Test
    fun `tile spacing is stored by name`() {
        for (spacing in TileSpacing.entries) assertEquals(spacing, TileSpacing.fromName(spacing.name))
        assertEquals(TileSpacing.Normal, TileSpacing.fromName(null))
        assertEquals(TileSpacing.Normal, TileSpacing.fromName("Huge"))
    }

    /** Compact is tighter and roomy looser than normal. */
    @Test
    fun `spacing maps to growing gaps`() {
        assertTrue(TileSpacing.Compact.gapDp < TileSpacing.Normal.gapDp)
        assertTrue(TileSpacing.Normal.gapDp < TileSpacing.Roomy.gapDp)
    }

    /** A wider gap leaves smaller cells in the same width, which is what widgets are sized from. */
    @Test
    fun `wider gap shrinks the cells`() {
        val compact = GridMetrics.forWidth(width = 400f, gap = TileSpacing.Compact.gapDp.toFloat())
        val roomy = GridMetrics.forWidth(width = 400f, gap = TileSpacing.Roomy.gapDp.toFloat())
        assertTrue(compact.cellSize > roomy.cellSize)
        assertEquals(400f, compact.spanExtent(START_GRID_COLUMNS), 0.001f)
        assertEquals(400f, roomy.spanExtent(START_GRID_COLUMNS), 0.001f)
    }

    /** Over a solid background the status bar icons follow the theme, whatever the wallpaper says. */
    @Test
    fun `solid background icons follow the theme`() {
        assertTrue(
            startScreenUsesDarkIcons(BackgroundMode.SolidColor, wallpaperSupportsDarkText = false, dimPercent = 0, darkTheme = false),
        )
        assertFalse(startScreenUsesDarkIcons(BackgroundMode.SolidColor, wallpaperSupportsDarkText = true, dimPercent = 0, darkTheme = true))
    }

    /** Over the wallpaper the icons follow its hint, until dimming makes a light wallpaper dark. */
    @Test
    fun `wallpaper icons follow the hint and the dim`() {
        assertTrue(startScreenUsesDarkIcons(BackgroundMode.Wallpaper, wallpaperSupportsDarkText = true, dimPercent = 0, darkTheme = true))
        assertTrue(startScreenUsesDarkIcons(BackgroundMode.Wallpaper, wallpaperSupportsDarkText = true, dimPercent = 25, darkTheme = false))
        assertFalse(
            startScreenUsesDarkIcons(BackgroundMode.Wallpaper, wallpaperSupportsDarkText = true, dimPercent = 40, darkTheme = false),
        )
        assertFalse(
            startScreenUsesDarkIcons(BackgroundMode.Wallpaper, wallpaperSupportsDarkText = false, dimPercent = 0, darkTheme = false),
        )
    }
}
