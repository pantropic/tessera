// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.pill
import androidx.graphics.shapes.rectangle
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize

/**
 * Everything needed to draw one [TileShape] on a tile of one [TileSize]. Instances are cached and
 * shared (see [of]), so they can be compared by identity and are never rebuilt per frame.
 *
 * Polygons live in the unit square and are stretched to the tile's bounds when drawn. Shapes for
 * wide tiles are built at the tile's aspect ratio and then squeezed into the unit square, so their
 * corners come out round again once stretched.
 *
 * Its [shape] is used for clipping, shadows and previews.
 *
 * @property polygon the outline, for morphing.
 * @property faceFrame where the tile face may draw on this shape.
 * @property badgeAnchors positions for all four badge corners on the outline.
 */
internal class TileShapeGeometry private constructor(
    val polygon: RoundedPolygon,
    val faceFrame: TileFaceFrame,
    val badgeAnchors: BadgeAnchors,
) {

    /** [polygon] as a Compose [Shape]. */
    val shape: Shape = PolygonShape(polygon)

    companion object {

        private val cache = ConcurrentHashMap<Triple<TileShape, TileSize, Float>, TileShapeGeometry>()

        /** The geometry of [shape] on a tile of [size]; built once, then cached. */
        fun of(
            shape: TileShape,
            size: TileSize,
            aspect: Float = size.aspectRatio,
        ): TileShapeGeometry = cache.getOrPut(Triple(shape, size, aspect)) {
            val polygon = shape.polygon(size, aspect)
            val points = tileOutlinePoints(polygon.cubics)
            val centered = if (shape == TileShape.Squircle) 0f else 1f
            TileShapeGeometry(
                polygon,
                TileFaceFrame(centered, centeredSafeScale(points)),
                BadgeAnchors(points),
            )
        }
    }
}

/** Width divided by height of a tile of this size. */
internal val TileSize.aspectRatio: Float get() = columns.toFloat() / rows

/** Wide-capable shapes are built at their native ratio. Square-only presets keep their original proportions. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun TileShape.polygon(size: TileSize, aspect: Float): RoundedPolygon = when (this) {
    TileShape.Squircle -> roundedRectangle(aspect, size.tileCornerFraction * minOf(1f, aspect))
    TileShape.Bun -> bun(aspect)
    TileShape.ClamShell -> clamShell(aspect)
    TileShape.Slanted -> slantedRectangle(aspect, size.tileCornerFraction * minOf(1f, aspect))
    TileShape.Pill -> squeezedToUnitSquare(aspect) { width ->
        RoundedPolygon.pill(width = width, height = 1f, centerX = width / 2, centerY = 0.5f)
    }
    TileShape.Circle -> MaterialShapes.Circle
    TileShape.Flower -> MaterialShapes.Flower
    TileShape.Clover4Leaf -> MaterialShapes.Clover4Leaf
    TileShape.Clover8Leaf -> MaterialShapes.Clover8Leaf
    TileShape.Cookie4 -> MaterialShapes.Cookie4Sided
    TileShape.Cookie6 -> MaterialShapes.Cookie6Sided
    TileShape.Cookie7 -> MaterialShapes.Cookie7Sided
    TileShape.Cookie9 -> MaterialShapes.Cookie9Sided
    TileShape.Cookie12 -> MaterialShapes.Cookie12Sided
    TileShape.Sunny -> MaterialShapes.Sunny
    TileShape.VerySunny -> MaterialShapes.VerySunny
    TileShape.Puffy -> MaterialShapes.Puffy
    TileShape.PuffyDiamond -> MaterialShapes.PuffyDiamond
    TileShape.SoftBurst -> MaterialShapes.SoftBurst
    TileShape.Gem -> MaterialShapes.Gem
    TileShape.Pentagon -> MaterialShapes.Pentagon
    TileShape.Arch -> MaterialShapes.Arch
    TileShape.Ghostish -> MaterialShapes.Ghostish
}

/** Corner radius of a rounded or slanted tile of this size, as a fraction of its shorter side. */
private val TileSize.tileCornerFraction: Float
    get() = when (this) {
        TileSize.Small -> StartDimens.SMALL_CORNER_FRACTION
        TileSize.Medium, TileSize.Wide, TileSize.FullWidth, TileSize.FullWidthTall -> StartDimens.CORNER_FRACTION
        TileSize.Large -> StartDimens.LARGE_CORNER_FRACTION
    }

/** A rectangle of [aspectRatio] with circular corners of [cornerFraction] of its height. */
private fun roundedRectangle(aspectRatio: Float, cornerFraction: Float): RoundedPolygon =
    squeezedToUnitSquare(aspectRatio) { width ->
        RoundedPolygon.rectangle(
            width = width,
            height = 1f,
            rounding = CornerRounding(cornerFraction),
            centerX = width / 2,
            centerY = 0.5f,
        )
    }

/** Horizontal shift per unit of height, close to the lean of Material Shapes' Slanted. */
private const val SLANT = 0.1f

/**
 * Rounds the parallelogram before scaling so the angle and radii stay consistent on wide tiles.
 * At the acute corners the circle center is a radius away from both the base and the sloped
 * edge. Extend the vertices by the resulting inset so the arcs reach both sides of the tile.
 */
private fun slantedRectangle(aspectRatio: Float, cornerFraction: Float): RoundedPolygon =
    squeezedToUnitSquare(aspectRatio) { width ->
        val inset = cornerFraction * (sqrt(1f + SLANT * SLANT) + SLANT - 1f)
        val left = -inset
        val right = width + inset
        RoundedPolygon(
            vertices = floatArrayOf(left + SLANT, 0f, right, 0f, right - SLANT, 1f, left, 1f),
            rounding = CornerRounding(cornerFraction),
            centerX = width / 2,
            centerY = 0.5f,
        )
    }

/**
 * A wide ClamShell with the proportions of the Material preset's ends, measured in tile heights.
 * Only the straight middle grows with width. Extend each tip by the distance rounding trims away
 * so the rounded ends meet the tile bounds.
 */
private fun clamShell(aspectRatio: Float): RoundedPolygon = squeezedToUnitSquare(aspectRatio) { width ->
    val taper = 0.28f
    val shoulder = CornerRounding(0.233f)
    val tip = CornerRounding(0.205f)
    val slope = taper / 0.5f
    val overhang = tip.radius * (sqrt(1f + slope * slope) - 1f)
    val x = taper - overhang
    RoundedPolygon(
        vertices = floatArrayOf(
            x, 0f, width - x, 0f, width + overhang, 0.5f,
            width - x, 1f, x, 1f, -overhang, 0.5f,
        ),
        perVertexRounding = listOf(shoulder, shoulder, tip, shoulder, shoulder, tip),
        centerX = width / 2,
        centerY = 0.5f,
    )
}

/**
 * Bun's top and bottom are straight across the center. Move the two ends apart in tile-height
 * units so only those straight sections grow, keeping the lobes and side notches unchanged.
 * The polygon center stays midway between the ends for morphing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun bun(aspectRatio: Float): RoundedPolygon {
    val square = MaterialShapes.Bun
    if (aspectRatio == 1f) return square
    return square.transformed { x, y ->
        val scaledX = when {
            x < 0.5f -> x / aspectRatio
            x > 0.5f -> 1f - (1f - x) / aspectRatio
            else -> 0.5f
        }
        TransformResult(scaledX, y)
    }
}

/**
 * Builds a polygon in a box [aspectRatio] wide and 1 high (passing the width to [build]) and
 * scales it horizontally into the unit square.
 */
private inline fun squeezedToUnitSquare(aspectRatio: Float, build: (width: Float) -> RoundedPolygon): RoundedPolygon {
    val polygon = build(aspectRatio)
    return if (aspectRatio == 1f) polygon else polygon.transformed { x, y -> TransformResult(x / aspectRatio, y) }
}

/** Name of this shape for the shape picker and screen readers. */
@get:StringRes
internal val TileShape.labelRes: Int
    get() = when (this) {
        TileShape.Squircle -> R.string.start_shape_squircle
        TileShape.Circle -> R.string.start_shape_circle
        TileShape.Flower -> R.string.start_shape_flower
        TileShape.Clover4Leaf -> R.string.start_shape_clover_4_leaf
        TileShape.Clover8Leaf -> R.string.start_shape_clover_8_leaf
        TileShape.Cookie4 -> R.string.start_shape_cookie_4
        TileShape.Cookie6 -> R.string.start_shape_cookie_6
        TileShape.Cookie7 -> R.string.start_shape_cookie_7
        TileShape.Cookie9 -> R.string.start_shape_cookie_9
        TileShape.Cookie12 -> R.string.start_shape_cookie_12
        TileShape.Sunny -> R.string.start_shape_sunny
        TileShape.VerySunny -> R.string.start_shape_very_sunny
        TileShape.Puffy -> R.string.start_shape_puffy
        TileShape.PuffyDiamond -> R.string.start_shape_puffy_diamond
        TileShape.SoftBurst -> R.string.start_shape_soft_burst
        TileShape.Gem -> R.string.start_shape_gem
        TileShape.Pentagon -> R.string.start_shape_pentagon
        TileShape.Arch -> R.string.start_shape_arch
        TileShape.Ghostish -> R.string.start_shape_ghostish
        TileShape.Pill -> R.string.start_shape_pill
        TileShape.Slanted -> R.string.start_shape_slanted
        TileShape.ClamShell -> R.string.start_shape_clam_shell
        TileShape.Bun -> R.string.start_shape_bun
    }

/** A unit-square [polygon] stretched to the bounds it outlines. */
private class PolygonShape(private val polygon: RoundedPolygon) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        cubicOutline(size) { emit -> polygon.cubics.forEach(emit) }
}

/**
 * The outline of [morph] at [progress], stretched to the bounds it outlines. Cheap to create; a
 * new instance is made for every animation frame.
 */
internal class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        cubicOutline(size) { emit -> morph.forEachCubic(progress) { emit(it) } }
}

/** A closed outline through the unit-square cubics that [forEachCubic] emits, scaled to [size]. */
private inline fun cubicOutline(size: Size, forEachCubic: (emit: (Cubic) -> Unit) -> Unit): Outline {
    val path = Path()
    var started = false
    forEachCubic { cubic ->
        if (!started) {
            path.moveTo(cubic.anchor0X * size.width, cubic.anchor0Y * size.height)
            started = true
        }
        path.cubicTo(
            cubic.control0X * size.width, cubic.control0Y * size.height,
            cubic.control1X * size.width, cubic.control1Y * size.height,
            cubic.anchor1X * size.width, cubic.anchor1Y * size.height,
        )
    }
    path.close()
    return Outline.Generic(path)
}
