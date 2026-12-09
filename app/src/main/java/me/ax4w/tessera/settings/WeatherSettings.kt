// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.weather.TemperatureScale
import me.ax4w.tessera.weather.WeatherLocation
import me.ax4w.tessera.weather.rememberLocationAccessRequest

/**
 * The Weather page: the [WeatherSettingsSection] with the user's current choices.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onChooseCity opens the city search.
 */
@Composable
internal fun WeatherSettingsScreen(onBack: () -> Unit, onChooseCity: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val detectedPlace by viewModel.detectedPlace.collectAsStateWithLifecycle()
    SettingsScaffold(title = stringResource(SettingsPage.Weather.titleRes()), onBack = onBack) {
        WeatherSettingsSection(
            location = settings.weatherLocation,
            detectedPlace = detectedPlace,
            unit = settings.temperatureUnit,
            onSetLocation = viewModel::setWeatherLocation,
            onSetUnit = viewModel::setTemperatureUnit,
            onChooseCity = onChooseCity,
        )
    }
}

/**
 * The weather settings: where the weather is for, and the unit. The Open-Meteo credit is on the
 * About page.
 *
 * Choosing "current location" asks for the approximate location permission first and only saves the
 * choice once it is granted (see [rememberLocationAccessRequest], which also covers a permission the
 * system will not ask for again).
 *
 * @param location the saved choice; null if none yet.
 * @param detectedPlace where "current location" was last found, for feedback; null until known.
 * @param unit the saved unit choice.
 * @param onSetLocation saves a location.
 * @param onSetUnit saves a unit.
 * @param onChooseCity opens the city search page.
 */
@Composable
fun WeatherSettingsSection(
    location: WeatherLocation?,
    detectedPlace: String?,
    unit: TemperatureScale,
    onSetLocation: (WeatherLocation) -> Unit,
    onSetUnit: (TemperatureScale) -> Unit,
    onChooseCity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val useCurrentLocation = rememberLocationAccessRequest { onSetLocation(WeatherLocation.Automatic) }

    SettingsSection(title = null, modifier = modifier) {
        SettingsItem(
            title = stringResource(R.string.weather_location),
            supportingText = location.summary(detectedPlace),
            onClick = { choosing = true },
        )
        SingleChoiceSettingItem(
            title = stringResource(R.string.weather_units),
            options = TemperatureScale.entries,
            selected = unit,
            onSelect = onSetUnit,
            label = { stringResource(it.labelRes()) },
        )
    }

    if (choosing) {
        LocationChoiceDialog(
            onUseCurrent = {
                choosing = false
                useCurrentLocation()
            },
            onChooseCity = {
                choosing = false
                onChooseCity()
            },
            onDismiss = { choosing = false },
        )
    }
}

/**
 * The "Weather data by Open-Meteo.com" link row under About; Open-Meteo's data is CC BY 4.0.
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

/** The text of the location row for this choice. */
@Composable
private fun WeatherLocation?.summary(detectedPlace: String?): String = when (this) {
    null -> stringResource(R.string.weather_location_not_set)
    WeatherLocation.Automatic -> stringResource(
        R.string.weather_location_current_place,
        detectedPlace ?: stringResource(R.string.weather_location_current_pending),
    )
    is WeatherLocation.City -> name
}

/** Short name of this unit in the "Temperature units" choice. */
@StringRes
private fun TemperatureScale.labelRes(): Int = when (this) {
    TemperatureScale.Celsius -> R.string.weather_units_celsius
    TemperatureScale.Fahrenheit -> R.string.weather_units_fahrenheit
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
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) {
        Text(stringResource(title))
    }
}
