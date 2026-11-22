// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
 *   color filter. Centered and sized like Tessera's own tile icons (see [GlyphFit]).
 * @property generatedMonochrome a duotone mask Tessera derived from the icon's artwork (the
 *   foreground layer of an adaptive icon, the whole bitmap of a legacy one; see [IconDuotone]), for
 *   apps without [monochrome]; null when the app has its own glyph or the artwork is empty. Drawn
 *   the same way as [monochrome].
 */
data class AppIcons(
    val full: ImageBitmap,
    val monochrome: ImageBitmap?,
    val generatedMonochrome: ImageBitmap? = null,
)

/** Cache identity of a rendering: the app and the [IconSizeBucket] (in dp) it was rendered at. */
private data class IconCacheKey(val app: AppKey, val bucketDp: Int)

/**
 * Renders app icons to bitmaps and keeps them in a memory cache bounded by bytes.
 *
 * Icons are rendered at the [IconSizeBucket] that fits the size the caller draws them at, in
 * physical pixels, so a large tile on a high-density screen gets a large, sharp bitmap and a list
 * row a small one. Drawing then never upscales. A few buckets per app can coexist; the LRU is
 * measured in bytes, so large renderings simply push out older entries.
 */
class AppIconLoader internal constructor(
    context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
) {
    private val density = context.resources.displayMetrics.densityDpi
    private val scale = context.resources.displayMetrics.density

    private val cache = object : LruCache<IconCacheKey, AppIcons>(CACHE_BYTES) {
        override fun sizeOf(key: IconCacheKey, value: AppIcons): Int =
            value.full.byteCount() +
                (value.monochrome?.byteCount() ?: 0) +
                (value.generatedMonochrome?.byteCount() ?: 0)
    }

    /**
     * Returns the cached icons for [key] for an icon drawn [sizeDp] wide without loading, or null
     * on a cache miss.
     */
    fun cached(key: AppKey, sizeDp: Float): AppIcons? = cache.get(cacheKey(key, sizeDp))

    /** Returns icons for [key] drawn [sizeDp] wide, rendering them off the main thread on a miss. */
    suspend fun load(key: AppKey, sizeDp: Float): AppIcons? {
        val cacheKey = cacheKey(key, sizeDp)
        return cache.get(cacheKey) ?: withContext(Dispatchers.IO) {
            render(key, sizePx = (cacheKey.bucketDp * scale).toInt())?.also { cache.put(cacheKey, it) }
        }
    }

    /** Drops every cached icon belonging to [packageName] (called on install/update/removal). */
    fun evict(packageName: String) {
        cache.snapshot().keys.filter { it.app.packageName == packageName }.forEach(cache::remove)
    }

    private fun cacheKey(key: AppKey, sizeDp: Float) = IconCacheKey(key, IconSizeBucket.forDp(sizeDp))

    private fun render(key: AppKey, sizePx: Int): AppIcons? {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).setComponent(key.component)
        val info = runCatching { launcherApps.resolveActivity(intent, user) }.getOrNull() ?: return null

        val full = info.getBadgedIcon(density).toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val adaptive = info.getIcon(density) as? AdaptiveIconDrawable
        val monochrome = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            adaptive?.monochrome?.let { renderGlyph(it, sizePx) }
        } else {
            null // Themed icon layers were introduced in Android 13.
        }
        val generated = if (monochrome == null) renderDuotone(info.getIcon(density), sizePx) else null
        return AppIcons(full.asImageBitmap(), monochrome?.asImageBitmap(), generated?.asImageBitmap())
    }

    /**
     * Draws an adaptive icon [layer] into [bitmap] (a new one by default). Adaptive layers are
     * 108dp with the visible icon in the middle 72dp, so the layer is drawn 1.5× larger and
     * centered to crop the invisible margin, matching how the system renders themed icons. A
     * non-adaptive [layer] has no margin: pass `cropped = false` to fill the bitmap.
     *
     * With a [fit], the layer is additionally scaled and moved through the canvas, so vector
     * glyphs are redrawn sharply at the new size rather than stretched.
     */
    private fun renderLayer(
        layer: Drawable,
        sizePx: Int,
        bitmap: Bitmap = createBitmap(sizePx, sizePx),
        fit: GlyphFit? = null,
        cropped: Boolean = true,
    ): Bitmap {
        val inset = if (cropped) sizePx / 4 else 0
        layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        Canvas(bitmap).apply {
            if (fit != null) {
                translate(sizePx / 2f, sizePx / 2f)
                scale(fit.scale, fit.scale)
                translate(-fit.centerX, -fit.centerY)
            }
            layer.draw(this)
        }
        return bitmap
    }

    /**
     * Renders an app's own themed-icon [layer], centered and sized like Tessera's own tile icons
     * (see [GlyphFit]). An empty layer is returned as drawn.
     */
    private fun renderGlyph(layer: Drawable, sizePx: Int): Bitmap {
        val bitmap = renderLayer(layer, sizePx)
        val pixels = IntArray(sizePx * sizePx).also { bitmap.readPixels(it) }
        val bounds = GlyphBounds.of(pixels, sizePx) ?: return bitmap
        bitmap.eraseColor(Color.TRANSPARENT)
        return renderLayer(layer, sizePx, bitmap, GlyphFit.of(bounds, sizePx))
    }

    /**
     * Generates a duotone mask (see [IconDuotone]) from [icon]'s artwork: the foreground layer of
     * an adaptive icon (the background plate is dropped), or the whole bitmap of a legacy icon.
     * The artwork is then redrawn centered and sized like the other glyphs (see [GlyphFit]), using
     * the mask's own bounds, so a plate with a logo is fitted to the logo. Returns null when the
     * artwork is empty, so the tile keeps the colored icon.
     */
    private fun renderDuotone(icon: Drawable, sizePx: Int): Bitmap? {
        val adaptive = icon as? AdaptiveIconDrawable
        val artwork = if (adaptive != null) adaptive.foreground ?: return null else icon
        val cropped = adaptive != null
        val bitmap = renderLayer(artwork, sizePx, cropped = cropped)
        val pixels = IntArray(sizePx * sizePx)
        bitmap.readPixels(pixels)
        IconDuotone.toMask(pixels, sizePx)
        val bounds = GlyphBounds.of(pixels, sizePx) ?: return null
        // Redraw fitted and mask again, so the glyph stays sharp instead of being stretched.
        bitmap.eraseColor(Color.TRANSPARENT)
        renderLayer(artwork, sizePx, bitmap, GlyphFit.of(bounds, sizePx), cropped).readPixels(pixels)
        IconDuotone.toMask(pixels, sizePx)
        bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        return bitmap
    }

    /** Copies this square icon bitmap's ARGB pixels into [into]. */
    private fun Bitmap.readPixels(into: IntArray) = getPixels(into, 0, width, 0, 0, width, height)

    private fun ImageBitmap.byteCount(): Int = width * height * 4

    private companion object {
        /** Memory budget of the cache: a few large tile renderings plus a screenful of list rows. */
        const val CACHE_BYTES = 32 * 1024 * 1024
    }
}
