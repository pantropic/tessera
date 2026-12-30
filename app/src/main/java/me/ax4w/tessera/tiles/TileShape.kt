// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The outline a tile is drawn with: Tessera's own geometry or one of the Material 3 Expressive
 * shapes. Declaration order is the order of the shape picker.
 *
 * The [SerialName]s are written to disk, so never rename them. Unknown names (from a newer build)
 * decode as "no shape stored", which falls back to the tile's default.
 */
@Serializable
enum class TileShape {
    /** A rounded square (a rounded rectangle on wide tiles); the classic tile look. */
    @SerialName("squircle")
    Squircle,

    /** A right-leaning parallelogram with the same corner radii as the rounded square. */
    @SerialName("slanted")
    Slanted,

    /** A circle. */
    @SerialName("circle")
    Circle,

    /** Eight soft petals. */
    @SerialName("flower")
    Flower,

    /** Four round leaves. */
    @SerialName("clover_4_leaf")
    Clover4Leaf,

    /** Eight round leaves. */
    @SerialName("clover_8_leaf")
    Clover8Leaf,

    /** A cookie with four scalloped sides. */
    @SerialName("cookie_4")
    Cookie4,

    /** A cookie with six scalloped sides. */
    @SerialName("cookie_6")
    Cookie6,

    /** A cookie with seven scalloped sides. */
    @SerialName("cookie_7")
    Cookie7,

    /** A cookie with nine scalloped sides. */
    @SerialName("cookie_9")
    Cookie9,

    /** A cookie with twelve scalloped sides. */
    @SerialName("cookie_12")
    Cookie12,

    /** A star with eight gentle rays. */
    @SerialName("sunny")
    Sunny,

    /** A star with eight pronounced rays. */
    @SerialName("very_sunny")
    VerySunny,

    /** A cloud-like puffy outline. */
    @SerialName("puffy")
    Puffy,

    /** A puffy diamond. */
    @SerialName("puffy_diamond")
    PuffyDiamond,

    /** A soft many-pointed burst. */
    @SerialName("soft_burst")
    SoftBurst,

    /** A rounded gem. */
    @SerialName("gem")
    Gem,

    /** A rounded pentagon. */
    @SerialName("pentagon")
    Pentagon,

    /** A round-topped arch. */
    @SerialName("arch")
    Arch,

    /** A rounded ghost silhouette with a wavy base. */
    @SerialName("ghostish")
    Ghostish,

    /** A capsule with fully rounded ends; only for wide tiles. */
    @SerialName("pill")
    Pill,

    /** A wide hexagon with rounded shoulders and softly pointed ends. */
    @SerialName("clam_shell")
    ClamShell,

    /** Two rounded lobes with a notch halfway down each side. */
    @SerialName("bun")
    Bun,
}

/** Shapes constructed at the tile's own aspect ratio for wide tiles. */
private val WIDE_SHAPES: List<TileShape> = listOf(TileShape.Squircle, TileShape.Slanted, TileShape.Pill, TileShape.ClamShell, TileShape.Bun)

/** Square tiles exclude the two shapes designed exclusively for wide layouts. */
private val SQUARE_SHAPES: List<TileShape> = TileShape.entries - TileShape.Pill - TileShape.ClamShell

/** Whether a tile of this size has a 1:1 footprint. */
val TileSize.isSquare: Boolean get() = columns == rows

/** The shapes a tile of [size] may use, in picker order. */
fun allowedShapes(size: TileSize): List<TileShape> = if (size.isSquare) SQUARE_SHAPES else WIDE_SHAPES

/**
 * The shape a tile gets when none is stored (or the stored one does not fit its size).
 *
 * App tiles are rounded squares. Tessera's live tiles get a shape that hints at their content
 * (a sunny weather tile). On wide tiles, app tiles stay rounded rectangles while live tiles become
 * pills, which keeps their friendlier character.
 */
fun defaultShape(kind: TileKind, size: TileSize): TileShape {
    val squareDefault = when (kind) {
        is TileKind.App, is TileKind.Shortcut, is TileKind.Widget, is TileKind.Folder -> TileShape.Squircle
        TileKind.Weather -> TileShape.Sunny
    }
    return when {
        size.isSquare -> squareDefault
        squareDefault == TileShape.Squircle -> TileShape.Squircle
        else -> TileShape.Pill
    }
}

/**
 * A shape for a tile being added at [size], picked at random among [allowedShapes] so a fresh start
 * screen gets the mix of Material shapes without the user picking each one. Stored like a picked
 * shape, so it stays and can be changed in edit mode.
 */
fun randomShape(size: TileSize, random: Random = Random.Default): TileShape = allowedShapes(size).random(random)

/**
 * The shape [tile] is drawn with: its stored shape if that is allowed for its current size,
 * otherwise the default for its kind and size.
 *
 * Resizing never rewrites the stored shape, so a flower tile that is made wide (and drawn as a
 * rounded rectangle meanwhile) becomes a flower again when it is resized back to a square.
 */
fun effectiveShape(tile: Tile): TileShape {
    val allowed = allowedShapes(tile)
    // The default of a standard size with the same squareness, for freely sized tiles.
    val size = if (tile.span == null) {
        tile.size
    } else if (tile.isSquare) {
        TileSize.Medium
    } else {
        TileSize.Wide
    }
    return tile.shape?.takeIf { it in allowed }
        ?: defaultShape(tile.kind, size).takeIf { it in allowed }
        ?: TileShape.Squircle
}

/** The shapes [tile] may use: those of its size, or those that survive any aspect ratio for tall free sizes. */
fun allowedShapes(tile: Tile): List<TileShape> = when {
    tile.span == null -> allowedShapes(tile.size)
    tile.isSquare -> SQUARE_SHAPES
    tile.aspectRatio > 1f -> WIDE_SHAPES
    else -> listOf(TileShape.Squircle, TileShape.Slanted, TileShape.Pill)
}
