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
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import me.ax4w.tessera.colorthemes.SeedColors
import me.ax4w.tessera.iconpacks.IconPackRepository
import me.ax4w.tessera.iconpacks.IconSource
import me.ax4w.tessera.iconpacks.IconStyleConfig
import me.ax4w.tessera.iconpacks.PackIcon

/**
 * An app icon rendered for the current [IconStyleConfig].
 *
 * @property image the icon, centered and sized like Tessera's own tile icons when it is a glyph.
 * @property tintable true when [image] is an alpha mask (a monochrome glyph or a duotone mask)
 *   that must be drawn with a tint color; false for a full-color icon, drawn as it is.
 */
data class AppIcons(val image: ImageBitmap, val tintable: Boolean)

/** What an icon is drawn for: an installed app, a pinned shortcut or an icon of a pack. */
sealed interface IconSubject {

    /** The package the icon comes from; changes to it evict the icon. */
    val packageName: String

    /** The icon of an installed app. */
    data class App(val key: AppKey, val glyph: Boolean = false) : IconSubject {
        override val packageName: String get() = key.packageName
    }

    /**
     * The icon of an app shortcut. [followTheme] off keeps it in its own colors even while icons are
     * themed (shortcut buttons on large tiles, where contacts would otherwise all look alike).
     */
    data class Shortcut(val key: ShortcutKey, val followTheme: Boolean = true) : IconSubject {
        override val packageName: String get() = key.packageName
    }

    /** One [icon] of an icon pack, for choosing it. */
    data class FromPack(val icon: PackIcon) : IconSubject {
        override val packageName: String get() = icon.packPackage
    }

    companion object {
        /** The icon of the app or shortcut [key]. */
        fun of(key: LaunchKey): IconSubject = when (key) {
            is AppKey -> App(key)
            is ShortcutKey -> Shortcut(key)
        }
    }
}

/**
 * Cache identity of a rendering: the subject, the [IconSizeBucket] (in dp), how icons are styled and the
 * icon the user picked for the app or shortcut ([chosen]), if any.
 */
private data class IconCacheKey(
    val subject: IconSubject,
    val bucketDp: Int,
    val style: IconStyleConfig,
    val chosen: PackIcon?,
)

/**
 * Renders app icons to bitmaps and keeps them in a memory cache bounded by bytes.
 *
 * Icons are rendered at the [IconSizeBucket] that fits the size the caller draws them at, in
 * physical pixels, so a large tile on a high-density screen gets a large, sharp bitmap and a list
 * row a small one. Drawing then never upscales. A few buckets per app can coexist; the LRU is
 * measured in bytes, so large renderings simply push out older entries.
 *
 * What an icon looks like follows [style] (see [IconSource] for the order: pack icon, the app's own
 * glyph, duotone or colored icon); changing it empties the cache and makes watching composables
 * reload. An icon the user picked for an app or shortcut ([chosenIcons]) comes before the selected pack's.
 *
 * Pinned shortcuts go through the same rules: the selected pack never covers them and they have no own
 * glyph, so without a picked icon they are a duotone mask while themed and in full color otherwise.
 */
class AppIconLoader internal constructor(
    context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
    private val iconPacks: IconPackRepository,
    private val shortcuts: AppShortcuts,
) {
    private val density = context.resources.displayMetrics.densityDpi
    private val scale = context.resources.displayMetrics.density

    private val _style = MutableStateFlow(IconStyleConfig())

    /** How icons are currently rendered; observe it to reload icons when it changes. */
    val style: StateFlow<IconStyleConfig> = _style

    private val _chosenIcons = MutableStateFlow<Map<LaunchKey, PackIcon>>(emptyMap())

    /** The icons the user picked for single apps and shortcuts; observe it to reload an icon when its choice ([chosenFor]) changes. */
    val chosenIcons: StateFlow<Map<LaunchKey, PackIcon>> = _chosenIcons

    private val cache = object : LruCache<IconCacheKey, AppIcons>(CACHE_BYTES) {
        override fun sizeOf(key: IconCacheKey, value: AppIcons): Int = value.image.byteCount()
    }

    /** Sets whether icons are themed glyphs; a change empties the cache. */
    fun setThemed(themed: Boolean) = updateStyle { it.copy(themed = themed) }

    /** Selects the icon pack to take icons from (its package name), or none; a change empties the cache. */
    fun setPack(packPackage: String?) = updateStyle { it.copy(packPackage = packPackage) }

    /** Sets the icons picked for single apps and shortcuts. Only their icons load again. */
    fun setChosenIcons(icons: Map<LaunchKey, PackIcon>) {
        _chosenIcons.value = icons
    }

    /** The icon the user picked for [subject], by default as set now; null for none and for a pack's icon. */
    fun chosenFor(subject: IconSubject, icons: Map<LaunchKey, PackIcon> = _chosenIcons.value): PackIcon? =
        when (subject) {
            is IconSubject.App -> icons[subject.key]
            is IconSubject.Shortcut -> icons[subject.key]
            is IconSubject.FromPack -> null
        }

    private fun updateStyle(change: (IconStyleConfig) -> IconStyleConfig) {
        val updated = change(_style.value)
        if (updated == _style.value) return
        _style.value = updated
        cache.evictAll()
    }

    /**
     * Returns the cached icons for [key] for an icon drawn [sizeDp] wide without loading, or null
     * on a cache miss.
     */
    fun cached(subject: IconSubject, sizeDp: Float): AppIcons? = cache.get(cacheKey(subject, sizeDp))

    /** Returns icons for [subject] drawn [sizeDp] wide, rendering them off the main thread on a miss. */
    suspend fun load(subject: IconSubject, sizeDp: Float): AppIcons? {
        val cacheKey = cacheKey(subject, sizeDp)
        return cache.get(cacheKey) ?: withContext(Dispatchers.IO) {
            val sizePx = (cacheKey.bucketDp * scale).toInt()
            when (subject) {
                is IconSubject.App -> {
                    // A glyph is wanted on app-colored tiles even while icons are not themed.
                    val style = if (subject.glyph) cacheKey.style.copy(themed = true) else cacheKey.style
                    renderApp(subject.key, sizePx, style, cacheKey.chosen)
                }
                is IconSubject.Shortcut -> {
                    renderShortcut(subject.key, sizePx, themed = cacheKey.style.themed && subject.followTheme, cacheKey.chosen)
                }
                is IconSubject.FromPack -> renderPackIcon(subject.icon, sizePx, cacheKey.style.themed)
            }?.also { cache.put(cacheKey, it) }
        }
    }

    /** The brand colors read so far; [NO_BRAND_COLOR] for icons without one, so they aren't read again. */
    private val brandColors = ConcurrentHashMap<AppKey, Int>()

    /** The [brandColor] of [key] if it was read before, else null. */
    fun cachedBrandColor(key: AppKey): Int? = brandColors[key]?.takeIf { it != NO_BRAND_COLOR }

    /** The main color of the app [key]'s own icon, or null if it has none. */
    suspend fun brandColor(key: AppKey): Int? {
        if (!brandColors.containsKey(key)) {
            withContext(Dispatchers.IO) { brandColors[key] = readBrandColor(key) ?: NO_BRAND_COLOR }
        }
        return cachedBrandColor(key)
    }

    private fun readBrandColor(key: AppKey): Int? {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).setComponent(key.component)
        val icon = runCatching { launcherApps.resolveActivity(intent, user)?.getIcon(density) }.getOrNull() ?: return null
        val bitmap = icon.toBitmap(BRAND_SAMPLE_PX, BRAND_SAMPLE_PX, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(BRAND_SAMPLE_PX * BRAND_SAMPLE_PX).also { bitmap.readPixels(it) }
        return SeedColors.fromPixels(pixels).firstOrNull()
    }

    /** Drops every cached icon belonging to [packageName] (called on install/update/removal). */
    fun evict(packageName: String) {
        iconPacks.invalidate(packageName)
        brandColors.keys.removeAll { it.packageName == packageName }
        // An updated or removed icon pack changes other apps' icons, not just its own package's.
        val inUse = packageName == _style.value.packPackage || _chosenIcons.value.values.any { it.packPackage == packageName }
        if (inUse) updateStyle { it.copy(revision = it.revision + 1) }
        cache.snapshot().keys.filter { it.subject.packageName == packageName }.forEach(cache::remove)
    }

    private fun cacheKey(subject: IconSubject, sizeDp: Float) =
        IconCacheKey(subject, IconSizeBucket.forDp(sizeDp), _style.value, chosenFor(subject))

    /** Renders the app [key]'s icon: the [chosen] one while its pack has it, else as [style] says. */
    private fun renderApp(key: AppKey, sizePx: Int, style: IconStyleConfig, chosen: PackIcon?): AppIcons? {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).setComponent(key.component)
        val info = runCatching { launcherApps.resolveActivity(intent, user) }.getOrNull() ?: return null

        val icon = info.getIcon(density)
        val monochrome = if (style.themed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (icon as? AdaptiveIconDrawable)?.monochrome // Themed icon layers were introduced in Android 13.
        } else {
            null
        }
        val packIcon = chosen?.let(iconPacks::drawable) ?: style.packPackage?.let { iconPacks.drawable(it, key.component) }
        val source = IconSource.resolve(packIcon != null, hasMonochrome = monochrome != null, themed = style.themed)
        return styled(source, icon, monochrome, packIcon, sizePx) {
            // Tessera draws its own mark over every icon style; profiles it has none for keep the system's.
            if (launcherApps.profileMark(user) != null) icon else info.getBadgedIcon(density)
        }
    }

    /**
     * Renders the shortcut [key]'s icon: the [chosen] one while its pack has it, else the one the app
     * published; as a duotone mask while [themed], in its own colors otherwise.
     */
    private fun renderShortcut(key: ShortcutKey, sizePx: Int, themed: Boolean, chosen: PackIcon?): AppIcons? {
        val packIcon = chosen?.let(iconPacks::drawable)
        val icon = packIcon ?: shortcuts.iconDrawable(key, density) ?: return null
        val source = IconSource.resolve(hasPackIcon = packIcon != null, hasMonochrome = false, themed = themed)
        return styled(source, icon, monochrome = null, packIcon, sizePx) { icon }
    }

    /** Renders [icon] the way an app it is picked for would show it; null if the pack doesn't have it. */
    private fun renderPackIcon(icon: PackIcon, sizePx: Int, themed: Boolean): AppIcons? {
        val drawable = iconPacks.drawable(icon) ?: return null
        val source = IconSource.resolve(hasPackIcon = true, hasMonochrome = false, themed = themed)
        return styled(source, drawable, monochrome = null, packIcon = drawable, sizePx) { drawable }
    }

    /**
     * Turns the drawables of an icon into the bitmap [source] asks for: a tintable mask from the
     * pack's icon, the app's [monochrome] glyph or a duotone of [icon], or the [packIcon] or
     * [colored] full-color icon, which is only requested when needed. A duotone that comes out
     * empty falls back to the full-color icon.
     */
    private fun styled(
        source: IconSource,
        icon: Drawable,
        monochrome: Drawable?,
        packIcon: Drawable?,
        sizePx: Int,
        colored: () -> Drawable,
    ): AppIcons {
        val mask = when (source) {
            IconSource.PackGlyph -> packIcon?.let { renderDuotone(it, sizePx) }
            IconSource.OwnGlyph -> monochrome?.let { renderGlyph(it, sizePx) }
            IconSource.Duotone -> renderDuotone(icon, sizePx)
            IconSource.PackColored, IconSource.Colored -> null
        }
        if (mask != null) return AppIcons(mask.asImageBitmap(), tintable = true)
        val full = (packIcon.takeIf { source == IconSource.PackColored } ?: colored())
            .toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        return AppIcons(full.asImageBitmap(), tintable = false)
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
        // Classify once: after the refit the artwork fills the canvas and could look like a plate.
        val style = IconDuotone.analyze(pixels, sizePx)
        IconDuotone.apply(pixels, style)
        val bounds = GlyphBounds.of(pixels, sizePx) ?: return null
        // Redraw fitted and mask again, so the glyph stays sharp instead of being stretched.
        bitmap.eraseColor(Color.TRANSPARENT)
        renderLayer(artwork, sizePx, bitmap, GlyphFit.of(bounds, sizePx), cropped).readPixels(pixels)
        IconDuotone.apply(pixels, style)
        bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        return bitmap
    }

    /** Copies this square icon bitmap's ARGB pixels into [into]. */
    private fun Bitmap.readPixels(into: IntArray) = getPixels(into, 0, width, 0, 0, width, height)

    private fun ImageBitmap.byteCount(): Int = width * height * 4

    private companion object {
        /** Memory budget of the cache: a few large tile renderings plus a screenful of list rows. */
        const val CACHE_BYTES = 32 * 1024 * 1024

        /** Side of the small rendering the brand color is read from. */
        const val BRAND_SAMPLE_PX = 48

        /** Transparent, which no brand color is. */
        const val NO_BRAND_COLOR = 0
    }
}
