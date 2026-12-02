// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

/**
 * The colors one variant (light or dark) of a color theme is made of. Every Material color role
 * Tessera draws with is derived from these ([deriveScheme]), so a theme is only seven colors: few
 * enough that a user can make one by hand. Opaque ARGB ints.
 *
 * @property background behind everything: screens, the solid start background, the app list.
 * @property text main text and icons on [background].
 * @property mutedText secondary text, such as summaries under a title.
 * @property primary the main accent: switches, buttons, highlights, and one of the three tile colors.
 * @property secondary the second tile color.
 * @property tertiary the third tile color.
 * @property error warnings and destructive actions.
 */
data class PaletteColors(
    val background: Int,
    val text: Int,
    val mutedText: Int,
    val primary: Int,
    val secondary: Int,
    val tertiary: Int,
    val error: Int,
) {
    /** The color in [slot]. */
    operator fun get(slot: PaletteSlot): Int = when (slot) {
        PaletteSlot.Background -> background
        PaletteSlot.Text -> text
        PaletteSlot.MutedText -> mutedText
        PaletteSlot.Primary -> primary
        PaletteSlot.Secondary -> secondary
        PaletteSlot.Tertiary -> tertiary
        PaletteSlot.Error -> error
    }

    /** A copy with [color] (made opaque) in [slot]. */
    fun with(slot: PaletteSlot, color: Int): PaletteColors {
        val c = ColorMath.opaque(color)
        return when (slot) {
            PaletteSlot.Background -> copy(background = c)
            PaletteSlot.Text -> copy(text = c)
            PaletteSlot.MutedText -> copy(mutedText = c)
            PaletteSlot.Primary -> copy(primary = c)
            PaletteSlot.Secondary -> copy(secondary = c)
            PaletteSlot.Tertiary -> copy(tertiary = c)
            PaletteSlot.Error -> copy(error = c)
        }
    }

    /** Whether text and background are too close to read comfortably (below WCAG AA, 4.5:1). */
    val hasLowTextContrast: Boolean get() = ColorMath.contrast(text, background) < MIN_TEXT_CONTRAST

    private companion object {
        /** WCAG AA contrast for body text. */
        const val MIN_TEXT_CONTRAST = 4.5
    }
}

/**
 * One color of a [PaletteColors], in the order the theme editor lists them.
 *
 * @property key the name it is stored under in a custom theme; persisted, so never change it.
 */
enum class PaletteSlot(val key: String) {
    Background("background"),
    Text("text"),
    MutedText("muted_text"),
    Primary("primary"),
    Secondary("secondary"),
    Tertiary("tertiary"),
    Error("error"),
}

/**
 * A color theme for Tessera: a light and a dark [PaletteColors]; the light/dark theme setting picks
 * which one is drawn. Either one of the [BuiltInColorTheme]s or a [CustomColorTheme] the user made.
 */
sealed interface ColorTheme {
    /** Stable id the selection is stored under. */
    val id: String

    /** Colors while Tessera is light. */
    val light: PaletteColors

    /** Colors while Tessera is dark. */
    val dark: PaletteColors

    /** The variant for a dark or light Tessera. */
    fun variant(dark: Boolean): PaletteColors = if (dark) this.dark else light
}

/**
 * The color theme Tessera draws with, or null for the wallpaper (Material You) colors; with wallpaper
 * colors off, the [chosenColorTheme].
 */
fun resolveColorTheme(
    useWallpaperColors: Boolean,
    selectedId: String?,
    customThemes: List<CustomColorTheme>,
): ColorTheme? = if (useWallpaperColors) null else chosenColorTheme(selectedId, customThemes)

/**
 * The built-in or custom theme stored as [selectedId]. A theme that no longer exists (a deleted
 * custom one) falls back to [BuiltInColorTheme.Default], so turning wallpaper colors off always
 * shows a theme.
 */
fun chosenColorTheme(selectedId: String?, customThemes: List<CustomColorTheme>): ColorTheme =
    customThemes.firstOrNull { it.id == selectedId }
        ?: BuiltInColorTheme.byId(selectedId)
        ?: BuiltInColorTheme.Default
