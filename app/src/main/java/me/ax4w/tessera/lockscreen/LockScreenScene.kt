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
import android.graphics.RenderNode
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import kotlin.math.roundToInt
import me.ax4w.tessera.colorthemes.SeedColors
import me.ax4w.tessera.musiccolors.CoverBlur
import me.ax4w.tessera.musiccolors.PlayingLook

/** Side of the tiny copy that stands in for the blur when only the colors are counted. */
private const val TINY_SIDE = 8

/** How much of the cover, from its top and bottom, fades into the blurred copy behind it. */
private const val COVER_EDGE_FADE = 0.22f

/** Smooth scaling for pictures and covers. */
private val FILTER = Paint(Paint.FILTER_BITMAP_FLAG)

/** What the lock screen wallpaper shows. */
internal sealed interface LockScene {

    /** Plain calm grey, while the user hasn't chosen a picture (the wallpaper was set from the system's list). */
    data object Resting : LockScene

    /** The user's [picture], cropped to fill the screen. */
    data class Picture(val picture: Bitmap) : LockScene

    /**
     * The [playing] song: its cover, blurred, filling the screen, and the cover itself screen-wide at
     * [coverHeight] percent down the screen ([PictureFit.cover]), fading into it; the blur alone if
     * [coverHeight] is null.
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

/** Draws [scene] filling [frame]; [blur] only on a hardware canvas, else a rough stand-in for counting colors. */
private fun drawScene(canvas: Canvas, scene: LockScene, frame: PixelSize, dark: Boolean, blur: Boolean) {
    when (scene) {
        LockScene.Resting -> canvas.drawColor(SeedColors.palette(listOf(Color.GRAY), dark).background)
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
            val cover = scene.playing.cover
            drawBlurredCover(canvas, cover, frame, blur)
            drawShade(canvas, frame)
            val height = scene.coverHeight ?: return
            drawCover(canvas, cover, PictureFit.cover(frame, height).toRect())
        }
    }
}

/**
 * [cover] filling all of [frame], blurred until only its colors and their places are left, and a little more
 * colorful; with [blur] false (a software canvas) a tiny copy scaled up stands in for it.
 */
private fun drawBlurredCover(canvas: Canvas, cover: Bitmap, frame: PixelSize, blur: Boolean) {
    val whole = Rect(0, 0, frame.width, frame.height)
    if (!blur) {
        canvas.drawBitmap(cover.scale(TINY_SIDE, TINY_SIDE), null, whole, FILTER)
        return
    }
    val node = RenderNode("blurred cover").apply {
        setPosition(whole)
        val recording = beginRecording()
        try {
            recording.drawBitmap(cover, PictureFit.crop(cover.size(), frame).toRect(), whole, FILTER)
        } finally {
            endRecording()
        }
        setRenderEffect(CoverBlur.effect(minOf(frame.width, frame.height).toFloat()))
    }
    canvas.drawRenderNode(node)
}

/** Darkens the top of [frame] behind the clock and its bottom behind the shortcuts, so they stay readable. */
private fun drawShade(canvas: Canvas, frame: PixelSize) {
    val shade = Paint().apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            frame.height.toFloat(),
            CoverBlur.SHADE_COLORS,
            CoverBlur.SHADE_STOPS,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, frame.width.toFloat(), frame.height.toFloat(), shade)
}

/**
 * [cover] in [place] (cropped to a square if it isn't one, like a video's picture), sharp, fading out at its
 * top and bottom into the blurred copy behind it; its sides are the screen's.
 */
private fun drawCover(canvas: Canvas, cover: Bitmap, place: Rect) {
    val layer = canvas.saveLayer(RectF(place), null)
    canvas.drawBitmap(cover, PictureFit.crop(cover.size(), PixelSize(place.width(), place.height())).toRect(), place, FILTER)
    val mask = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        shader = edgeFade(0f, place.top.toFloat(), 0f, place.bottom.toFloat())
    }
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

/** This bitmap's size. */
private fun Bitmap.size() = PixelSize(width, height)

/** This rectangle as Android's own. */
private fun PixelRect.toRect() = Rect(left, top, right, bottom)
