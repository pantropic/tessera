// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import me.ax4w.tessera.TesseraApp

/** Name of the unique periodic work, so there is never more than one refresh schedule. */
private const val WORK_NAME = "weather-refresh"

/** Time between background refreshes. */
private const val REFRESH_INTERVAL_MINUTES = 60L

/**
 * Background refresh of the weather: fetches for the saved place and updates the cache. It never
 * reads the device's location, which only the foreground may do; "current location" uses the
 * position saved when the launcher was last visible.
 */
class WeatherWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    /** Refreshes the cache if it needs it; asks to be retried later if the network failed. */
    override suspend fun doWork(): Result {
        val repository = (applicationContext as TesseraApp).container.weatherRepository
        return if (repository.backgroundRefresh()) Result.success() else Result.retry()
    }
}

/** Starts and stops the hourly [WeatherWorker]. */
class WeatherScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context)

    /**
     * Makes sure the hourly refresh is scheduled, on a connected network. Safe to call repeatedly:
     * an existing schedule is updated in place, keeping its next run time.
     */
    fun schedule() {
        val request = PeriodicWorkRequestBuilder<WeatherWorker>(REFRESH_INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Stops the hourly refresh, e.g. after the location was cleared. */
    fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }
}
