// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import java.util.function.Consumer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** How long to wait for a fresh position before settling for the last known one. */
private const val FIX_TIMEOUT_MS = 10_000L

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
     * provider is enabled or no position could be had. Asks for a fresh fix and falls back to the
     * last known one.
     */
    suspend fun currentCoordinates(): Coordinates? {
        if (!hasPermission() || manager == null) return null
        val location = FIX_PROVIDERS.filter(::isEnabled).firstNotNullOfOrNull { freshFix(it) }
            ?: LAST_KNOWN_PROVIDERS.filter(::isEnabled).firstNotNullOfOrNull(::lastKnown)
        return location?.let { Coordinates(it.latitude, it.longitude).rounded() }
    }

    /** Whether the system has [provider] switched on. */
    private fun isEnabled(provider: String): Boolean =
        runCatching { manager?.isProviderEnabled(provider) }.getOrNull() == true

    /** A new position from [provider], or null after [FIX_TIMEOUT_MS] or if it has none. */
    private suspend fun freshFix(provider: String): Location? = withTimeoutOrNull(FIX_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                manager?.getCurrentLocation(provider, signal, context.mainExecutor, Consumer { continuation.resume(it) })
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
        /** Providers asked for a fresh fix, most useful first; both work with the coarse permission. */
        val FIX_PROVIDERS = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)

        /** Providers whose cached position is used as a fallback; the passive one only has cached fixes. */
        val LAST_KNOWN_PROVIDERS = FIX_PROVIDERS + LocationManager.PASSIVE_PROVIDER
    }
}
