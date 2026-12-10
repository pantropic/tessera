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

    private fun assertReadable(what: String, foreground: Int, background: Int) {
        val contrast = ColorMath.contrast(foreground, background)
        assertTrue("$what: contrast $contrast", contrast >= 4.5)
    }
}
