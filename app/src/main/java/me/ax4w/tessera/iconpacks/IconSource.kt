// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

/** Where an app's icon comes from, and so how it is drawn. */
enum class IconSource {
    /** The pack's icon turned into a tintable mask (duotone), so line packs become clean glyphs. */
    PackGlyph,

    /** The pack's icon in its own colors. */
    PackColored,

    /** The app's own monochrome (themed icon) glyph, tinted. */
    OwnGlyph,

    /** A tintable mask Tessera derives from the app's full-color icon. */
    Duotone,

    /** The app's full-color icon. */
    Colored,
    ;

    companion object {
        /**
         * Decides the icon's source: the pack's icon first, then the app's own glyph, then the
         * duotone mask (theme on) or the colored icon (theme off). With the theme off no tinted
         * glyph is used at all, so every icon keeps its colors.
         */
        fun resolve(hasPackIcon: Boolean, hasMonochrome: Boolean, themed: Boolean): IconSource = when {
            hasPackIcon -> if (themed) PackGlyph else PackColored
            !themed -> Colored
            hasMonochrome -> OwnGlyph
            else -> Duotone
        }
    }
}
