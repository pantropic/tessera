// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import kotlinx.serialization.Serializable
import me.ax4w.tessera.settings.StoredList

/**
 * A color theme the user made in the theme editor. It starts as a copy of another theme and keeps
 * both a light and a dark variant, so it follows the light/dark setting like the built-in ones.
 *
 * @property id stable id, starting with [CustomColorThemes.ID_PREFIX].
 * @property name what the user called it; may be blank while being typed (shown as "Untitled").
 */
data class CustomColorTheme(
    override val id: String,
    val name: String,
    override val light: PaletteColors,
    override val dark: PaletteColors,
) : ColorTheme

/**
 * Storing custom themes as one JSON document, and the pure list operations the settings make on them.
 *
 * Colors are stored as `#RRGGBB` text under the [PaletteSlot.key]s, so a settings backup stays
 * readable. Decoding is tolerant per theme, like the tile layout: an entry without an id is dropped,
 * and a missing or unreadable color is taken from the same slot of [BuiltInColorTheme.Default], so one
 * bad value never costs the user their themes.
 */
object CustomColorThemes {

    /** Prefix of every custom theme's id, keeping them apart from the built-in ids. */
    const val ID_PREFIX = "custom-"

    /** [themes] as a JSON array. */
    fun encode(themes: List<CustomColorTheme>): String =
        StoredList.encode(themes.map { it.toStored() }, StoredTheme.serializer())

    /** The themes stored in [encoded]; empty if it is null or not a JSON array. */
    fun decode(encoded: String?): List<CustomColorTheme> = StoredList.decode(encoded, StoredTheme.serializer())
        .mapNotNull(::themeOrNull)
        .distinctBy { it.id }

    /** A new theme called [name] with [id], starting with [base]'s light and dark colors. */
    fun create(id: String, name: String, base: ColorTheme): CustomColorTheme =
        CustomColorTheme(id = id, name = name, light = base.light, dark = base.dark)

    /** A new theme called [name] with [id], made from [seeds] by [SeedColors.palette]. */
    fun fromSeeds(id: String, name: String, seeds: List<Int>): CustomColorTheme = CustomColorTheme(
        id = id,
        name = name,
        light = SeedColors.palette(seeds, dark = false),
        dark = SeedColors.palette(seeds, dark = true),
    )

    /** [themes] with [theme] replacing the one with its id, or added at the end if it is new. */
    fun upsert(themes: List<CustomColorTheme>, theme: CustomColorTheme): List<CustomColorTheme> =
        if (themes.any { it.id == theme.id }) themes.map { if (it.id == theme.id) theme else it } else themes + theme

    /** [base], or "[base] 2", "[base] 3" … whichever is not among [existing] yet (ignoring case). */
    fun uniqueName(base: String, existing: Collection<String>): String {
        val taken = existing.mapTo(HashSet()) { it.trim().lowercase() }
        return generateSequence(1) { it + 1 }
            .map { if (it == 1) base else "$base $it" }
            .first { it.lowercase() !in taken }
    }

    /** The theme [stored] holds, or null if it has no id. */
    private fun themeOrNull(stored: StoredTheme): CustomColorTheme? {
        if (stored.id.isBlank()) return null
        val fallback = BuiltInColorTheme.Default
        return CustomColorTheme(
            id = stored.id,
            name = stored.name,
            light = stored.light.toPalette(fallback.light),
            dark = stored.dark.toPalette(fallback.dark),
        )
    }

    /** A palette from stored hex colors by slot key; missing or unreadable ones come from [fallback]. */
    private fun Map<String, String>.toPalette(fallback: PaletteColors): PaletteColors =
        PaletteSlot.entries.fold(fallback) { palette, slot ->
            val color = get(slot.key)?.let(ColorMath::parseHex) ?: return@fold palette
            palette.with(slot, color)
        }

    private fun CustomColorTheme.toStored() = StoredTheme(id, name, light.toStored(), dark.toStored())

    private fun PaletteColors.toStored(): Map<String, String> =
        PaletteSlot.entries.associate { it.key to ColorMath.toHex(this[it]) }

    /** The stored form of a [CustomColorTheme]. Field names are persisted, so never rename them. */
    @Serializable
    private data class StoredTheme(
        val id: String = "",
        val name: String = "",
        val light: Map<String, String> = emptyMap(),
        val dark: Map<String, String> = emptyMap(),
    )
}
