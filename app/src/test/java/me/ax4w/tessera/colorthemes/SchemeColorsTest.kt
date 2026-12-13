// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests that every palette, built-in or made by hand, derives a legible Material scheme. */
class SchemeColorsTest {

    private val builtInPalettes: List<Pair<String, PaletteColors>> =
        BuiltInColorTheme.entries.flatMap { listOf("$it light" to it.light, "$it dark" to it.dark) }

    /** A palette nobody should make: everything the same grey. Derivation must still give readable text. */
    private val allGrey = PaletteColors(
        background = 0xFF808080.toInt(),
        text = 0xFF808080.toInt(),
        mutedText = 0xFF808080.toInt(),
        primary = 0xFF808080.toInt(),
        secondary = 0xFF808080.toInt(),
        tertiary = 0xFF808080.toInt(),
        error = 0xFF808080.toInt(),
    )

    /** Every built-in theme is light in its light variant and dark in its dark one. */
    @Test
    fun `built-in variants match their names`() {
        for (theme in BuiltInColorTheme.entries) {
            assertTrue("$theme dark", theme.dark.deriveScheme().isDark)
            assertTrue("$theme light", !theme.light.deriveScheme().isDark)
        }
    }

    /** Text on every background, container and accent reaches WCAG AA, for every built-in palette and a pathological one. */
    @Test
    fun `every on color is readable`() {
        for ((name, palette) in builtInPalettes + ("all grey" to allGrey)) {
            val scheme = palette.deriveScheme()
            assertReadable("$name text", scheme.onBackground, scheme.background)
            assertReadable("$name muted text", scheme.onSurfaceVariant, scheme.surfaceContainerHigh)
            val accents = listOf(
                "primary" to scheme.primary,
                "secondary" to scheme.secondary,
                "tertiary" to scheme.tertiary,
                "error" to scheme.error,
            )
            for ((role, accent) in accents) {
                assertReadable("$name on $role", accent.onColor, accent.color)
                assertReadable("$name on $role container", accent.onContainer, accent.container)
            }
        }
    }

    /** The palette's own background and accents are drawn exactly as chosen, and tiles get distinct tinted containers. */
    @Test
    fun `palette colors are kept and containers are tinted`() {
        for ((name, palette) in builtInPalettes) {
            val scheme = palette.deriveScheme()
            assertEquals(name, palette.background, scheme.background)
            assertEquals(name, palette.primary, scheme.primary.color)
            val containers = listOf(scheme.primary.container, scheme.secondary.container, scheme.tertiary.container)
            for (container in containers) assertNotEquals(name, palette.background, container)
            assertEquals("$name: tile colors must differ", 3, containers.toSet().size)
        }
    }

    /** Surface containers step steadily away from the background, so raised cards stand out a little more each step. */
    @Test
    fun `surface containers step away from the background`() {
        for ((name, palette) in builtInPalettes) {
            val scheme = palette.deriveScheme()
            val steps = listOf(
                scheme.surfaceContainerLow,
                scheme.surfaceContainer,
                scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest,
            )
                .map { ColorMath.contrast(it, scheme.background) }
            assertEquals(name, steps.sorted(), steps)
        }
    }

    /**
     * Monochrome promises black, greys and white only, everywhere (errors and badges too). Its three
     * tile greys must still be far enough apart to tell neighboring tiles apart, and stand out from an
     * open folder's panel (`surfaceContainerHigh`), where a grey hasn't got a hue to tell it apart.
     */
    @Test
    fun `monochrome is grey throughout and its tile greys differ`() {
        for (palette in listOf(BuiltInColorTheme.Monochrome.light, BuiltInColorTheme.Monochrome.dark)) {
            val scheme = palette.deriveScheme()
            val accents = listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.error)
                .flatMap { listOf(it.color, it.onColor, it.container, it.onContainer) }
            val surfaces = listOf(
                scheme.background, scheme.onBackground, scheme.onSurfaceVariant,
                scheme.surfaceContainerLowest, scheme.surfaceContainerLow, scheme.surfaceContainer,
                scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, scheme.surfaceDim, scheme.surfaceBright,
                scheme.outline, scheme.outlineVariant, scheme.inverseSurface, scheme.inverseOnSurface, scheme.inversePrimary,
            )
            for (color in accents + surfaces) {
                val channels = setOf(ColorMath.red(color), ColorMath.green(color), ColorMath.blue(color))
                assertEquals("${ColorMath.toHex(color)} is grey", 1, channels.size)
            }
            val tiles = listOf(scheme.primary.container, scheme.secondary.container, scheme.tertiary.container)
            for ((a, b) in tiles.zipWithNext()) {
                val contrast = ColorMath.contrast(a, b)
                assertTrue("tile greys ${ColorMath.toHex(a)} and ${ColorMath.toHex(b)}: $contrast", contrast >= MONOCHROME_TILE_CONTRAST)
            }
            for (tile in tiles) {
                val contrast = ColorMath.contrast(tile, scheme.surfaceContainerHigh)
                assertTrue("tile grey ${ColorMath.toHex(tile)} on the folder panel: $contrast", contrast >= MONOCHROME_PANEL_CONTRAST)
            }
        }
    }

    private fun assertReadable(what: String, foreground: Int, background: Int) {
        val contrast = ColorMath.contrast(foreground, background)
        assertTrue("$what: contrast $contrast", contrast >= 4.5)
    }
}

/** How far apart Monochrome's neighboring tile greys must be at least, as a contrast ratio. */
private const val MONOCHROME_TILE_CONTRAST = 1.2

/** How far Monochrome's tile greys must be at least from an open folder's panel, as a contrast ratio. */
private const val MONOCHROME_PANEL_CONTRAST = 1.1
