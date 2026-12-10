// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.util.function.Consumer
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How long to wait for a fresh position before settling for the last known one. */
private const val FIX_TIMEOUT_MS = 10_000L

/** A position the system already has that is at most this old is used as is: weather needs no fresher one. */
internal const val RECENT_FIX_MS = 30 * 60 * 1000L

/**
 * The same for a refresh the user asked for: they may have moved since the last fix, so only a
 * position from the last moments is taken as is.
 */
internal const val ON_DEMAND_FIX_MS = 2 * 60 * 1000L

/** A position at most this old still beats switching on GPS, the costliest way to get a new one. */
private const val USABLE_FIX_MS = 24 * 60 * 60 * 1000L

/** How long to wait for the name of a place before giving up on it. */
private const val GEOCODE_TIMEOUT_MS = 10_000L

/**
 * Reads the device's approximate position with `ACCESS_COARSE_LOCATION`, the only location
 * permission Tessera asks for. Call it only while the launcher is in the foreground: without
 * background location access, the system gives nothing to an app that is not visible.
 *
 * @param context the application context.
 */
class DeviceLocationProvider(private val context: Context) {

    private val manager: LocationManager? = context.getSystemService(LocationManager::class.java)

    /** Whether the user has granted the approximate location permission. */
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * The device's position rounded to two decimals, or null if the permission is missing, no
     * provider is enabled or no position could be had. Cheapest first, since a town-level position is
     * all weather needs: a position the system got in the last half hour (from any app), else a fresh
     * low-power one from the network, else one from the last day, else GPS, else any old one.
     *
     * @param recentFixMs how old a position the system has may be to be used without asking for a
     *   fresh one; [ON_DEMAND_FIX_MS] when the user asked for a refresh.
     */
    suspend fun currentCoordinates(recentFixMs: Long = RECENT_FIX_MS): Coordinates? {
        if (!hasPermission() || manager == null) return null
        val known = LAST_KNOWN_PROVIDERS.filter(::isEnabled).mapNotNull(::lastKnown)
        val now = SystemClock.elapsedRealtimeNanos()
        val age = { location: Location -> (now - location.elapsedRealtimeNanos) / 1_000_000 }
        val location = freshestWithin(known, age, recentFixMs)
            ?: NETWORK_PROVIDERS.filter(::isEnabled).firstNotNullOfOrNull { freshFix(it) }
            ?: freshestWithin(known, age, USABLE_FIX_MS)
            ?: LocationManager.GPS_PROVIDER.takeIf(::isEnabled)?.let { freshFix(it) }
            ?: freshestWithin(known, age, Long.MAX_VALUE)
        return location?.let { Coordinates(it.latitude, it.longitude).rounded() }
    }

    /**
     * A short name for the place at [coordinates]: the town, else the district or region. Null if
     * the device has no geocoder (common without Google services), the lookup fails or times out.
     */
    suspend fun placeName(coordinates: Coordinates): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context)
        val address = withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocation(
                        coordinates.latitude,
                        coordinates.longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (continuation.isActive) continuation.resume(null)
                            }
                        },
                    )
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION") // The listener variant only exists from API 33.
                    runCatching { geocoder.getFromLocation(coordinates.latitude, coordinates.longitude, 1)?.firstOrNull() }
                        .getOrNull()
                }
            }
        }
        return address?.run { locality ?: subAdminArea ?: adminArea }
    }

    /** Whether the system has [provider] switched on. */
    private fun isEnabled(provider: String): Boolean =
        runCatching { manager?.isProviderEnabled(provider) }.getOrNull() == true

    /** A new low-power position from [provider], or null after [FIX_TIMEOUT_MS] or if it has none. */
    private suspend fun freshFix(provider: String): Location? = withTimeoutOrNull(FIX_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            val request = LocationRequest.Builder(0)
                .setQuality(LocationRequest.QUALITY_LOW_POWER)
                .setDurationMillis(FIX_TIMEOUT_MS)
                .build()
            try {
                manager?.getCurrentLocation(provider, request, signal, context.mainExecutor, Consumer { continuation.resume(it) })
            } catch (_: SecurityException) {
                continuation.resume(null)
            }
        }
    }

    /** The system's cached position from [provider], or null if there is none. */
    private fun lastKnown(provider: String): Location? = try {
        manager?.getLastKnownLocation(provider)
    } catch (_: SecurityException) {
        null
    }

    private companion object {
        /**
         * Providers asked for a fresh low-power fix before GPS. Since Android 12 all providers work with
         * the coarse permission (the system blurs the result); GPS stays the last resort for devices
         * without network location, such as phones without Google services.
         */
        val NETWORK_PROVIDERS = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)

        /** Providers whose cached position is used; the passive one has every app's fixes. */
        val LAST_KNOWN_PROVIDERS = NETWORK_PROVIDERS + LocationManager.GPS_PROVIDER + LocationManager.PASSIVE_PROVIDER
    }
}
