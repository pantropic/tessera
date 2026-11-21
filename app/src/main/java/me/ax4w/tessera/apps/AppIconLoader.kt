// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The two renderings of an app icon that Tessera uses.
 *
 * @property full the regular, colored icon (with the work-profile badge where relevant).
 * @property monochrome the app's own themed-icon glyph as an alpha mask, or null if the app does
 *   not ship one (or the device runs Android 12, which has no themed icons). Draw it with a tint
 *   color filter.
 * @property generatedMonochrome a silhouette Tessera derived from the adaptive icon's foreground
 *   layer, for apps without [monochrome]; null when the app has its own glyph, has a legacy
 *   (non-adaptive) icon, or no usable silhouette could be made. Drawn the same way as [monochrome].
 */
data class AppIcons(
    val full: ImageBitmap,
    val monochrome: ImageBitmap?,
    val generatedMonochrome: ImageBitmap? = null,
)

/**
 * Renders app icons to bitmaps and keeps them in a size-bounded memory cache.
 *
 * Icons are rendered once at [ICON_SIZE_DP] and scaled down by Compose, so every caller shares
 * the same cache entry regardless of the size it displays.
 */
class AppIconLoader internal constructor(
    context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
) {
    private val density = context.resources.displayMetrics.densityDpi
    private val sizePx = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt()

    private val cache = object : LruCache<AppKey, AppIcons>(CACHE_BYTES) {
        override fun sizeOf(key: AppKey, value: AppIcons): Int =
            value.full.byteCount() +
                (value.monochrome?.byteCount() ?: 0) +
                (value.generatedMonochrome?.byteCount() ?: 0)
    }

    /** Returns the cached icons for [key] without loading, or null on a cache miss. */
    fun cached(key: AppKey): AppIcons? = cache.get(key)

    /** Returns icons for [key], rendering them off the main thread on a cache miss. */
    suspend fun load(key: AppKey): AppIcons? = cache.get(key) ?: withContext(Dispatchers.IO) {
        render(key)?.also { cache.put(key, it) }
    }

    /** Drops every cached icon belonging to [packageName] (called on install/update/removal). */
    fun evict(packageName: String) {
        cache.snapshot().keys.filter { it.packageName == packageName }.forEach(cache::remove)
    }

    private fun render(key: AppKey): AppIcons? {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).setComponent(key.component)
        val info = runCatching { launcherApps.resolveActivity(intent, user) }.getOrNull() ?: return null

        val full = info.getBadgedIcon(density).toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val adaptive = info.getIcon(density) as? AdaptiveIconDrawable
        val monochrome = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            adaptive?.monochrome?.let { renderLayer(it) }
        } else {
            null // Themed icon layers were introduced in Android 13.
        }
        // Legacy icons get no silhouette: their alpha is usually the whole artwork's outline
        // (a plate, a disc), and there is no foreground layer to separate a glyph from.
        val generated = if (monochrome == null) adaptive?.let(::renderSilhouette) else null
        return AppIcons(full.asImageBitmap(), monochrome?.asImageBitmap(), generated?.asImageBitmap())
    }

    /**
     * Draws an adaptive icon [layer] into [bitmap] (a new one by default). Adaptive layers are
     * 108dp with the visible icon in the middle 72dp, so the layer is drawn 1.5× larger and
     * centered to crop the invisible margin, matching how the system renders themed icons.
     */
    private fun renderLayer(layer: Drawable, bitmap: Bitmap = createBitmap(sizePx, sizePx)): Bitmap {
        val inset = sizePx / 4
        layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        layer.draw(Canvas(bitmap))
        return bitmap
    }

    /**
     * Generates a monochrome silhouette (an alpha mask) from [icon]'s foreground layer, cropped
     * like a themed glyph and scaled to typical glyph proportions; see [IconSilhouette]. Returns
     * null when the foreground is empty or a blob, so the tile keeps the colored icon.
     */
    private fun renderSilhouette(icon: AdaptiveIconDrawable): Bitmap? {
        val foreground = icon.foreground ?: return null
        val bitmap = createBitmap(sizePx, sizePx)
        val pixels = IntArray(sizePx * sizePx)
        val backgroundColor = icon.background?.let { background ->
            renderLayer(background, bitmap).readPixels(pixels)
            bitmap.eraseColor(Color.TRANSPARENT)
            IconSilhouette.uniformColor(pixels)
        }
        renderLayer(foreground, bitmap).readPixels(pixels)
        IconSilhouette.toMask(pixels, knockout = backgroundColor)
        val glyphScale = IconSilhouette.silhouetteScale(pixels, sizePx) ?: return null
        bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        if (glyphScale == 1f) return bitmap
        val scaled = createBitmap(sizePx, sizePx)
        Canvas(scaled).apply {
            scale(glyphScale, glyphScale, sizePx / 2f, sizePx / 2f)
            drawBitmap(bitmap, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return scaled
    }

    /** Copies this square icon bitmap's ARGB pixels into [into]. */
    private fun Bitmap.readPixels(into: IntArray) = getPixels(into, 0, sizePx, 0, 0, sizePx, sizePx)

    private fun ImageBitmap.byteCount(): Int = width * height * 4

    private companion object {
        /** Render size; large enough for the biggest tile icon. */
        const val ICON_SIZE_DP = 64
        const val CACHE_BYTES = 24 * 1024 * 1024
    }
}
