// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.weather.TemperatureUnit
import me.ax4w.tessera.weather.WeatherLocation

/**
 * The weather part of the settings: where the weather is for, the unit, and the Open-Meteo credit.
 *
 * Choosing "current location" asks for the approximate location permission first and only saves the
 * choice once it is granted; if the system will not ask again, a dialog leads to the app's system
 * settings instead.
 *
 * @param location the saved choice; null if none yet.
 * @param unit the saved unit choice.
 * @param onSetLocation saves a location.
 * @param onSetUnit saves a unit.
 * @param onChooseCity opens the city search page.
 * @param onOpenCredit opens the Open-Meteo website.
 */
@Composable
fun WeatherSettingsSection(
    location: WeatherLocation?,
    unit: TemperatureUnit,
    onSetLocation: (WeatherLocation) -> Unit,
    onSetUnit: (TemperatureUnit) -> Unit,
    onChooseCity: () -> Unit,
    onOpenCredit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var permissionBlocked by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onSetLocation(WeatherLocation.Automatic)
        } else if (activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, COARSE_LOCATION)) {
            // Denied without a rationale after asking: the system will not show the prompt again.
            permissionBlocked = true
        }
    }

    SettingsSection(stringResource(R.string.weather_settings_section), modifier) {
        SettingsItem(
            title = stringResource(R.string.weather_location),
            supportingText = location.summary(),
            onClick = { choosing = true },
        )
        SingleChoiceSettingItem(
            title = stringResource(R.string.weather_units),
            options = TemperatureUnit.entries,
            selected = unit,
            onSelect = onSetUnit,
            label = { stringResource(it.labelRes()) },
        )
        OpenMeteoCreditItem(onClick = onOpenCredit)
    }

    if (choosing) {
        LocationChoiceDialog(
            onUseCurrent = {
                choosing = false
                if (context.hasCoarseLocationPermission()) {
                    onSetLocation(WeatherLocation.Automatic)
                } else {
                    permissionLauncher.launch(COARSE_LOCATION)
                }
            },
            onChooseCity = {
                choosing = false
                onChooseCity()
            },
            onDismiss = { choosing = false },
        )
    }
    if (permissionBlocked) {
        PermissionBlockedDialog(
            onOpenSettings = {
                permissionBlocked = false
                context.startActivitySafely(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
                )
            },
            onDismiss = { permissionBlocked = false },
        )
    }
}

/**
 * The "Weather data by Open-Meteo.com" link row. Open-Meteo's data is CC BY 4.0, so the credit
 * appears both in the weather section and under About.
 *
 * @param onClick opens the Open-Meteo website.
 */
@Composable
fun OpenMeteoCreditItem(onClick: () -> Unit, modifier: Modifier = Modifier) {
    NavigationSettingItem(
        title = stringResource(R.string.settings_open_meteo),
        supportingText = stringResource(R.string.settings_open_meteo_summary),
        trailingIcon = R.drawable.ic_settings_open_in_new,
        onClick = onClick,
        modifier = modifier,
    )
}

/** The permission behind "current location". */
private const val COARSE_LOCATION = Manifest.permission.ACCESS_COARSE_LOCATION

/** Whether the approximate location permission is granted. */
private fun Context.hasCoarseLocationPermission(): Boolean =
    checkSelfPermission(COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED

/** The text of the location row for this choice. */
@Composable
private fun WeatherLocation?.summary(): String = when (this) {
    null -> stringResource(R.string.weather_location_not_set)
    WeatherLocation.Automatic -> stringResource(R.string.weather_location_current)
    is WeatherLocation.City -> name
}

/** Short name of this unit in the "Temperature units" choice. */
@StringRes
private fun TemperatureUnit.labelRes(): Int = when (this) {
    TemperatureUnit.System -> R.string.weather_units_system
    TemperatureUnit.Celsius -> R.string.weather_units_celsius
    TemperatureUnit.Fahrenheit -> R.string.weather_units_fahrenheit
}

/**
 * The dialog that asks how to find the weather's place.
 *
 * @param onUseCurrent the user picked the device's location.
 * @param onChooseCity the user wants to search for a city.
 * @param onDismiss the dialog was cancelled.
 */
@Composable
private fun LocationChoiceDialog(onUseCurrent: () -> Unit, onChooseCity: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weather_location_dialog_title)) },
        text = {
            Column {
                LocationChoiceRow(
                    icon = R.drawable.ic_weather_my_location,
                    title = R.string.weather_location_use_current,
                    summary = R.string.weather_location_use_current_summary,
                    onClick = onUseCurrent,
                )
                LocationChoiceRow(
                    icon = R.drawable.ic_weather_location_city,
                    title = R.string.weather_location_choose_city,
                    summary = R.string.weather_location_choose_city_summary,
                    onClick = onChooseCity,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.weather_dialog_cancel)) }
        },
    )
}

/** One option of [LocationChoiceDialog]: an icon, a title and a line of explanation. */
@Composable
private fun LocationChoiceRow(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes summary: Int,
    onClick: () -> Unit,
) {
    ListItem(
        supportingContent = { Text(stringResource(summary)) },
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) {
        Text(stringResource(title))
    }
}

/**
 * Explains that the location permission was refused for good and offers the system settings.
 *
 * @param onOpenSettings opens the app's page in the system settings.
 * @param onDismiss the dialog was cancelled.
 */
@Composable
private fun PermissionBlockedDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weather_permission_denied_title)) },
        text = { Text(stringResource(R.string.weather_permission_denied_text)) },
        confirmButton = {
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.weather_permission_open_settings)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.weather_dialog_cancel)) }
        },
    )
}
