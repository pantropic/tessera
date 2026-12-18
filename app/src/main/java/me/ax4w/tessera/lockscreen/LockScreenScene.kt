// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import android.app.WallpaperColors
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import kotlin.math.roundToInt
import me.ax4w.tessera.musiccolors.BackdropColors
import me.ax4w.tessera.musiccolors.BackdropPlan
import me.ax4w.tessera.musiccolors.MusicLook
import me.ax4w.tessera.musiccolors.PlayingLook
import me.ax4w.tessera.musiccolors.SeededRandom
import me.ax4w.tessera.musiccolors.drawBackdrop

/** Seed of the glow shown when there is no picture yet; any fixed number will do. */
private const val RESTING_SEED = 8L

/** How far the blur of the cover's copy reaches, as a share of the copy's side. */
private const val HALO_BLUR = 0.12f

/** How strongly the blurred copy shows over the glow. */
private const val HALO_ALPHA = 0.85f

/** How much of the cover, from each edge, fades into what is behind it. */
private const val COVER_EDGE_FADE = 0.16f

/** Smooth scaling for pictures and covers. */
private val FILTER = Paint(Paint.FILTER_BITMAP_FLAG)

/** What the lock screen wallpaper shows. */
internal sealed interface LockScene {

    /** A calm grey glow, while the user hasn't chosen a picture (the wallpaper was set from the system's list). */
    data object Resting : LockScene

    /** The user's [picture], cropped to fill the screen. */
    data class Picture(val picture: Bitmap) : LockScene

    /**
     * The [playing] song: its glow, and its cover blurring into it at [coverHeight] percent down the screen
     * ([PictureFit.cover]), or the glow alone if [coverHeight] is null.
     */
    data class Music(val playing: PlayingLook, val coverHeight: Int?) : LockScene
}

/**
 * Records [scene] for a [frame]-sized wallpaper in light or [dark] colors, to be drawn on the hardware canvas
 * any number of times (a fade draws it every frame) without drawing it again.
 */
internal fun recordScene(scene: LockScene, frame: PixelSize, dark: Boolean): RenderNode =
    RenderNode("lock screen").apply {
        setPosition(0, 0, frame.width, frame.height)
        val canvas = beginRecording(frame.width, frame.height)
        try {
            drawScene(canvas, scene, frame, dark, blur = true)
        } finally {
            endRecording()
        }
    }

/**
 * The colors the system learns from [scene] (for the lock screen's clock and text, light or dark), counted on
 * a small copy drawn without the blur. A [LockScene.Picture] needs [picture] to be a small software copy.
 */
internal fun colorsOf(scene: LockScene, frame: PixelSize, dark: Boolean): WallpaperColors {
    if (scene is LockScene.Picture) return WallpaperColors.fromBitmap(scene.picture)
    val small = PixelSize(COLOR_COPY_WIDTH, (COLOR_COPY_WIDTH.toFloat() * frame.height / frame.width).roundToInt().coerceAtLeast(1))
    val bitmap = createBitmap(small.width, small.height)
    val software = if (scene is LockScene.Music && scene.playing.cover.config == Bitmap.Config.HARDWARE) {
        scene.copy(playing = scene.playing.copy(cover = scene.playing.cover.copy(Bitmap.Config.ARGB_8888, false)))
    } else {
        scene
    }
    drawScene(Canvas(bitmap), software, small, dark, blur = false)
    return WallpaperColors.fromBitmap(bitmap)
}

/** Draws [scene] filling [frame]; [blur] only on a hardware canvas (the cover's blurred copy needs it). */
private fun drawScene(canvas: Canvas, scene: LockScene, frame: PixelSize, dark: Boolean, blur: Boolean) {
    when (scene) {
        LockScene.Resting -> drawGlow(canvas, BackdropPlan.of(SeededRandom(RESTING_SEED)), listOf(Color.GRAY), frame, dark)
        is LockScene.Picture -> {
            val picture = scene.picture
            canvas.drawBitmap(
                picture,
                PictureFit.crop(PixelSize(picture.width, picture.height), frame).toRect(),
                Rect(0, 0, frame.width, frame.height),
                FILTER,
            )
        }
        is LockScene.Music -> {
            val look: MusicLook = scene.playing.look
            drawGlow(canvas, look.backdrop, look.coverColors, frame, dark)
            val height = scene.coverHeight ?: return
            if (blur) drawHalo(canvas, scene.playing.cover, PictureFit.halo(frame, height))
            drawCover(canvas, scene.playing.cover, PictureFit.cover(frame, height).toRect())
        }
    }
}

/** The glow of [plan] in the colors made from [coverColors], over all of [frame]. */
private fun drawGlow(canvas: Canvas, plan: BackdropPlan, coverColors: List<Int>, frame: PixelSize, dark: Boolean) {
    val colors = BackdropColors.of(coverColors, dark)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(canvas),
        size = Size(frame.width.toFloat(), frame.height.toFloat()),
    ) { drawBackdrop(plan, colors) }
}

/** A large, blurred copy of [cover] in [halo], behind where the cover goes, so the cover's colors spread out from it. */
private fun drawHalo(canvas: Canvas, cover: Bitmap, halo: PixelRect) {
    val blur = halo.width * HALO_BLUR
    // Room around the copy for the blur to fade out in, so it never ends at a hard edge.
    val margin = (blur * 3).roundToInt()
    val node = RenderNode("cover halo").apply {
        setPosition(halo.left - margin, halo.top - margin, halo.right + margin, halo.bottom + margin)
        val recording = beginRecording()
        try {
            recording.drawBitmap(cover, null, Rect(margin, margin, margin + halo.width, margin + halo.height), FILTER)
        } finally {
            endRecording()
        }
        setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.DECAL))
        setAlpha(HALO_ALPHA)
    }
    canvas.drawRenderNode(node)
}

/** [cover] in [place], sharp in the middle and fading out toward each edge into what is behind it. */
private fun drawCover(canvas: Canvas, cover: Bitmap, place: Rect) {
    val layer = canvas.saveLayer(RectF(place), null)
    canvas.drawBitmap(cover, null, place, FILTER)
    val mask = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    mask.shader = edgeFade(place.left.toFloat(), 0f, place.right.toFloat(), 0f)
    canvas.drawRect(place, mask)
    mask.shader = edgeFade(0f, place.top.toFloat(), 0f, place.bottom.toFloat())
    canvas.drawRect(place, mask)
    canvas.restoreToCount(layer)
}

/** A mask along the line from (x0, y0) to (x1, y1): clear at both ends, opaque between the fades. */
private fun edgeFade(x0: Float, y0: Float, x1: Float, y1: Float) = LinearGradient(
    x0,
    y0,
    x1,
    y1,
    intArrayOf(Color.TRANSPARENT, Color.BLACK, Color.BLACK, Color.TRANSPARENT),
    floatArrayOf(0f, COVER_EDGE_FADE, 1f - COVER_EDGE_FADE, 1f),
    Shader.TileMode.CLAMP,
)

/** This rectangle as Android's own. */
private fun PixelRect.toRect() = Rect(left, top, right, bottom)
