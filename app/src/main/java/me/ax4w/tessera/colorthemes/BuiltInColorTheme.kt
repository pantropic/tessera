// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

/**
 * The color themes Tessera ships, in the order they are listed: popular editor and terminal palettes,
 * each with the flavor its authors made for light and for dark, plus Tessera's own [Monochrome]. The
 * editor palettes are MIT licensed; their colors are taken from the published palettes. Accents are
 * chosen so the three tile colors ([PaletteColors.primary], secondary, tertiary) are clearly
 * different: different hues, or for [Monochrome] different greys.
 *
 * Ids are persisted (the selected theme is stored by [id]), so never change them.
 */
enum class BuiltInColorTheme(
    override val id: String,
    override val light: PaletteColors,
    override val dark: PaletteColors,
) : ColorTheme {
    /** Catppuccin: Latte when light, Mocha when dark. Mauve, teal and peach. */
    Catppuccin(
        id = "catppuccin",
        light = palette(0xEFF1F5, 0x4C4F69, 0x6C6F85, 0x8839EF, 0x179299, 0xFE640B, 0xD20F39),
        dark = palette(0x1E1E2E, 0xCDD6F4, 0xA6ADC8, 0xCBA6F7, 0x94E2D5, 0xFAB387, 0xF38BA8),
    ),

    /** Everforest (medium contrast): green, blue and orange on warm, soft backgrounds. */
    Everforest(
        id = "everforest",
        light = palette(0xFDF6E3, 0x5C6A72, 0x829181, 0x8DA101, 0x3A94C5, 0xF57D26, 0xF85552),
        dark = palette(0x2D353B, 0xD3C6AA, 0x9DA9A0, 0xA7C080, 0x7FBBB3, 0xE69875, 0xE67E80),
    ),

    /** Gruvbox (medium contrast): the dusty retro palette. Yellow, aqua and purple. */
    Gruvbox(
        id = "gruvbox",
        light = palette(0xFBF1C7, 0x3C3836, 0x7C6F64, 0xB57614, 0x427B58, 0x8F3F71, 0x9D0006),
        dark = palette(0x282828, 0xEBDBB2, 0xA89984, 0xFABD2F, 0x8EC07C, 0xD3869B, 0xFB4934),
    ),

    /**
     * Monochrome, Tessera's own: black, greys and white only, also for errors and badges. Pure white
     * or pure black behind; the accent is the text color, and the other two tile colors are greys
     * far enough apart to tell tiles apart. In light, all three tile greys stay darker than an open
     * folder's panel, or the lightest would vanish on it.
     */
    Monochrome(
        id = "monochrome",
        light = palette(0xFFFFFF, 0x000000, 0x5E5E5E, 0x000000, 0x444444, 0x848484, 0x000000),
        dark = palette(0x000000, 0xFFFFFF, 0xA3A3A3, 0xFFFFFF, 0xAAAAAA, 0x666666, 0xFFFFFF),
    ),

    /** Nord: Snow Storm when light, Polar Night when dark. Frost blue, Aurora green and purple. */
    Nord(
        id = "nord",
        light = palette(0xECEFF4, 0x2E3440, 0x4C566A, 0x5E81AC, 0xA3BE8C, 0xB48EAD, 0xBF616A),
        dark = palette(0x2E3440, 0xECEFF4, 0xD8DEE9, 0x88C0D0, 0xA3BE8C, 0xB48EAD, 0xBF616A),
    ),

    /** Rosé Pine: Dawn when light, the main flavor when dark. Rose, foam and iris. */
    RosePine(
        id = "rose_pine",
        light = palette(0xFAF4ED, 0x575279, 0x797593, 0xD7827E, 0x56949F, 0x907AA9, 0xB4637A),
        dark = palette(0x191724, 0xE0DEF4, 0x908CAA, 0xEBBCBA, 0x9CCFD8, 0xC4A7E7, 0xEB6F92),
    ),

    /** Solarized: the same accents on base3 when light and base03 when dark. Blue, green and magenta. */
    Solarized(
        id = "solarized",
        light = palette(0xFDF6E3, 0x586E75, 0x657B83, 0x268BD2, 0x859900, 0xD33682, 0xDC322F),
        dark = palette(0x002B36, 0x93A1A1, 0x839496, 0x268BD2, 0x859900, 0xD33682, 0xDC322F),
    ),

    /** Tokyo Night: Day when light, Night when dark. Blue, magenta and orange. */
    TokyoNight(
        id = "tokyo_night",
        light = palette(0xE1E2E7, 0x3760BF, 0x6172B0, 0x2E7DE9, 0x9854F1, 0xB15C00, 0xF52A65),
        dark = palette(0x1A1B26, 0xC0CAF5, 0xA9B1D6, 0x7AA2F7, 0xBB9AF7, 0xFF9E64, 0xF7768E),
    ),
    ;

    companion object {
        /** The theme shown when wallpaper colors are turned off before any theme was chosen. */
        val Default: BuiltInColorTheme = Gruvbox

        /** The built-in theme stored as [id], or null if [id] is null or not a built-in one. */
        fun byId(id: String?): BuiltInColorTheme? = entries.firstOrNull { it.id == id }
    }
}

/** A palette from `0xRRGGBB` literals, in [PaletteColors]' parameter order. */
private fun palette(
    background: Int,
    text: Int,
    mutedText: Int,
    primary: Int,
    secondary: Int,
    tertiary: Int,
    error: Int,
) = PaletteColors(
    background = ColorMath.opaque(background),
    text = ColorMath.opaque(text),
    mutedText = ColorMath.opaque(mutedText),
    primary = ColorMath.opaque(primary),
    secondary = ColorMath.opaque(secondary),
    tertiary = ColorMath.opaque(tertiary),
    error = ColorMath.opaque(error),
)
