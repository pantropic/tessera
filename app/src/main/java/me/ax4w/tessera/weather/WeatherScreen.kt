// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.util.Date
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.tesseraViewModel

/**
 * The weather screen with its view model: what [WeatherScreen] shows, and pull to refresh.
 *
 * @param onBack called by the back arrow.
 * @param onOpenSettings opens the weather settings (location and units).
 */
@Composable
fun WeatherRoute(onBack: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = tesseraViewModel { WeatherViewModel(it.weatherRepository, it.settingsRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    WeatherScreen(
        state = state,
        refreshing = refreshing,
        onRefresh = viewModel::refresh,
        onBack = onBack,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

/**
 * The weather screen: two overlapping Material shapes with the current weather and today's high and low,
 * a forecast card (next hours, next days) and the place below it. Colors come from the launcher's
 * theme, so it follows the wallpaper or the chosen color theme.
 *
 * @param state what to show; null (nothing yet) while it is being read.
 * @param refreshing whether a pull to refresh is running.
 * @param onRefresh fetches the weather now.
 * @param onBack called by the back arrow.
 * @param onOpenSettings opens the weather settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: WeatherScreenState?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.weather_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_settings_arrow_back), stringResource(R.string.weather_screen_back))
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_tile_settings), stringResource(R.string.weather_settings_button))
                    }
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // Wide windows (an unfolded foldable, a tablet, landscape) put the forecast beside the shapes.
                val wide = maxWidth >= TWO_COLUMN_MIN_WIDTH
                // The shapes never outgrow the screen's height, so the forecast stays in reach.
                val heroMaxWidth = minOf(HERO_MAX_WIDTH, maxHeight * HERO_ASPECT_RATIO)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = SCREEN_PADDING)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
                ) {
                    if (state != null) {
                        WeatherBody(state, wide, heroMaxWidth, onRetry = onRefresh, onOpenSettings = onOpenSettings)
                    }
                    Spacer(Modifier.size(SECTION_GAP))
                }
            }
        }
    }
}

/**
 * The screen's content for [state]: the weather, or what is missing instead of it. The weather is one
 * column, or two side by side when [wide]: the shapes, and the forecast with the place.
 *
 * @param heroMaxWidth the widest the shapes may get.
 */
@Composable
private fun ColumnScope.WeatherBody(
    state: WeatherScreenState,
    wide: Boolean,
    heroMaxWidth: Dp,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    when (val weather = state.weather) {
        is WeatherState.Loaded -> {
            val data = weather.weather
            val footer = @Composable {
                PlaceFooter(state.place, state.isCurrentLocation, data.fetchedAt, stale = weather.stale)
            }
            if (wide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SECTION_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        WeatherHero(data, Modifier.widthIn(max = heroMaxWidth))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SECTION_GAP)) {
                        ForecastCard(data)
                        footer()
                    }
                }
            } else {
                WeatherHero(data, Modifier.widthIn(max = heroMaxWidth))
                ForecastCard(data)
                footer()
            }
        }
        WeatherState.Loading -> Loading()
        WeatherState.Error -> StatusMessage(R.string.weather_screen_error, R.string.weather_screen_try_again, onRetry)
        WeatherState.NoLocation ->
            StatusMessage(R.string.weather_screen_no_location, R.string.weather_prompt_set_location, onOpenSettings)
        WeatherState.NeedsPermission ->
            StatusMessage(R.string.weather_screen_needs_permission, R.string.weather_settings_button, onOpenSettings)
    }
}

/**
 * The current weather in a large Material shape that suits the sky ([heroShape]), and today's high and
 * low in a smaller cookie that overlaps its lower end, both in the theme's container colors.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WeatherHero(weather: Weather, modifier: Modifier = Modifier) {
    val bigShape = heroShape(weather.condition).toShape()
    val smallShape = MaterialShapes.Cookie4Sided.toShape()
    val condition = stringResource(weather.condition.label)
    val temperature = formatTemperature(weather.temperature)
    val high = formatTemperature(weather.high)
    val low = formatTemperature(weather.low)
    val summary = stringResource(R.string.weather_summary, temperature, condition.lowercase())
    val highLow = stringResource(R.string.weather_screen_high_low_summary, high, low)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(HERO_ASPECT_RATIO)
            .clearAndSetSemantics { contentDescription = "$summary. $highLow" },
    ) {
        val bigSize = maxWidth * BIG_SHAPE_FRACTION
        val smallSize = maxWidth * SMALL_SHAPE_FRACTION
        ShapeBadge(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = bigShape,
            modifier = Modifier
                .size(bigSize)
                .align(Alignment.TopStart),
        ) {
            Icon(
                painterResource(weather.condition.icon(weather.isDay)),
                contentDescription = null,
                modifier = Modifier.weight(ICON_WEIGHT).aspectRatio(1f),
            )
            FittedText(
                temperature,
                maxSize = TEMPERATURE_MAX_SIZE,
                weight = FontWeight.Medium,
                modifier = Modifier.weight(TEMPERATURE_WEIGHT),
            )
            FittedText(condition, maxSize = LABEL_MAX_SIZE, modifier = Modifier.weight(LABEL_WEIGHT))
        }
        ShapeBadge(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = smallShape,
            modifier = Modifier
                .size(smallSize)
                .align(Alignment.BottomEnd)
                .offset(x = -maxWidth * SMALL_SHAPE_INSET),
        ) {
            ArrowTemperature(R.drawable.ic_weather_arrow_upward, high, Modifier.weight(1f))
            ArrowTemperature(R.drawable.ic_weather_arrow_downward, low, Modifier.weight(1f))
        }
    }
}

/**
 * The Material shape the current weather sits in, picked to echo the sky: a sun for clear skies, a
 * puffy cloud for clouds, a flower for snow, a burst for thunder.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun heroShape(condition: WeatherCondition): RoundedPolygon = when (condition) {
    WeatherCondition.Clear -> MaterialShapes.Sunny
    WeatherCondition.MostlyClear -> MaterialShapes.Cookie12Sided
    WeatherCondition.PartlyCloudy -> MaterialShapes.Cookie9Sided
    WeatherCondition.Cloudy -> MaterialShapes.Puffy
    WeatherCondition.Fog -> MaterialShapes.Cookie6Sided
    WeatherCondition.Drizzle, WeatherCondition.Rain -> MaterialShapes.Clover8Leaf
    WeatherCondition.Showers, WeatherCondition.FreezingRain -> MaterialShapes.Clover4Leaf
    WeatherCondition.Snow -> MaterialShapes.Flower
    WeatherCondition.Thunderstorm -> MaterialShapes.SoftBurst
}

/**
 * A Material shape of [color] with [content] stacked in the middle, where the shape is wide enough
 * for it whatever the tilt.
 */
@Composable
private fun ShapeBadge(color: Color, shape: Shape, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = color, shape = shape, modifier = modifier) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxSize(SHAPE_CONTENT_FRACTION),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/** One of today's temperatures led by an arrow, shrunk to fit its slot. */
@Composable
private fun ArrowTemperature(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ARROW_SIZE))
        FittedText(text, maxSize = HIGH_LOW_MAX_SIZE, weight = FontWeight.Medium)
    }
}

/**
 * One line of [text] at up to [maxSize], shrinking to fit the space it is given: the shapes don't
 * grow with the font scale, so large text must give way inside them.
 */
@Composable
private fun FittedText(text: String, maxSize: Float, modifier: Modifier = Modifier, weight: FontWeight? = null) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            text,
            maxLines = 1,
            fontWeight = weight,
            textAlign = TextAlign.Center,
            autoSize = TextAutoSize.StepBased(minFontSize = MIN_FITTED_SIZE.sp, maxFontSize = maxSize.sp),
        )
    }
}

/** The forecast: the next hours side by side (scrolling sideways), then one row per coming day. */
@Composable
private fun ForecastCard(weather: Weather, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val today = LocalDate.now()
    val days = upcomingDays(weather.days, today)
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            if (weather.nextHours.isNotEmpty()) {
                CardHeading(R.string.weather_screen_hourly)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(HOUR_GAP),
                ) {
                    weather.nextHours.forEach { HourColumn(it, is24Hour) }
                }
            }
            if (days.isNotEmpty()) {
                CardHeading(R.string.weather_screen_daily)
                Column(verticalArrangement = Arrangement.spacedBy(DAY_GAP)) {
                    days.forEach { DayRow(it, today) }
                }
            }
        }
    }
}

/** A heading inside the forecast card. */
@Composable
private fun CardHeading(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier.semantics { heading() },
    )
}

/** One hour of the forecast: its time, the sky's icon and the temperature, read as one item. */
@Composable
private fun HourColumn(hour: HourForecast, is24Hour: Boolean, modifier: Modifier = Modifier) {
    val time = formatHour(hour.hour, is24Hour)
    val temperature = formatTemperature(hour.temperature)
    val summary = stringResource(R.string.weather_screen_hour_summary, time, temperature, stringResource(hour.condition.label))
    Column(
        modifier
            .widthIn(min = HOUR_MIN_WIDTH)
            .clearAndSetSemantics { contentDescription = summary },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HOUR_ITEM_GAP),
    ) {
        Text(time, style = MaterialTheme.typography.labelMedium)
        Icon(painterResource(hour.condition.icon(hour.isDay)), contentDescription = null, modifier = Modifier.size(FORECAST_ICON))
        Text(temperature, style = MaterialTheme.typography.titleMedium)
    }
}

/** One day of the forecast: its name, the sky's icon, the high and (softer) the low, read as one item. */
@Composable
private fun DayRow(day: DayForecast, today: LocalDate, modifier: Modifier = Modifier) {
    val name = formatDay(day.date, today) ?: stringResource(R.string.weather_screen_today)
    val high = formatTemperature(day.high)
    val low = formatTemperature(day.low)
    val summary = stringResource(R.string.weather_screen_day_summary, name, stringResource(day.condition.label), high, low)
    Row(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DAY_ITEM_GAP),
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(painterResource(day.condition.icon(isDay = true)), contentDescription = null, modifier = Modifier.size(FORECAST_ICON))
        Text(
            high,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = TEMPERATURE_MIN_WIDTH),
        )
        Text(
            low,
            style = MaterialTheme.typography.titleMedium,
            color = LocalContentColor.current.copy(alpha = LOW_ALPHA),
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = TEMPERATURE_MIN_WIDTH),
        )
    }
}

/**
 * The place the weather is for, when it was fetched (or that the last update failed) and the
 * data's credit (Open-Meteo, CC BY 4.0).
 */
@Composable
private fun PlaceFooter(place: String?, isCurrentLocation: Boolean, fetchedAt: Long, stale: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val time = remember(fetchedAt) { DateFormat.getTimeFormat(context).format(Date(fetchedAt)) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PLACE_ICON_GAP)) {
            Icon(
                painterResource(if (isCurrentLocation) R.drawable.ic_weather_my_location else R.drawable.ic_weather_location_city),
                contentDescription = null,
                modifier = Modifier.size(PLACE_ICON),
            )
            Text(
                place ?: stringResource(R.string.weather_screen_current_location),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            stringResource(if (stale) R.string.weather_screen_update_failed else R.string.weather_screen_updated, time),
            style = MaterialTheme.typography.bodyMedium,
            color = if (stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.settings_open_meteo),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The expressive loading indicator with its text, while the first weather is fetched. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Loading(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = STATUS_TOP_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        LoadingIndicator()
        Text(stringResource(R.string.weather_screen_loading), textAlign = TextAlign.Center)
    }
}

/** Why there is no weather to show, with the button that fixes it. */
@Composable
private fun StatusMessage(@StringRes message: Int, @StringRes action: Int, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = STATUS_TOP_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Button(onClick = onAction) { Text(stringResource(action)) }
    }
}

/** Width divided by height of the area holding the two shapes. */
private const val HERO_ASPECT_RATIO = 1.1f

/** The widest the two shapes get, so they don't fill a tablet or an unfolded screen. */
private val HERO_MAX_WIDTH = 440.dp

/** From this window width on, the forecast goes beside the shapes (Material's medium window class). */
private val TWO_COLUMN_MIN_WIDTH = 600.dp

/** Size of the large shape, as a fraction of the screen's content width. */
private const val BIG_SHAPE_FRACTION = 0.68f

/** Size of the small shape, as a fraction of the content width. */
private const val SMALL_SHAPE_FRACTION = 0.5f

/** How far the small shape sits in from the end edge, as a fraction of the content width. */
private const val SMALL_SHAPE_INSET = 0.02f

/**
 * Side of the square inside a shape that holds its content, as a fraction of the shape's size: clear
 * of the rays and leaves of the spikier shapes (Sunny, Flower, the cookies' scallops).
 */
private const val SHAPE_CONTENT_FRACTION = 0.6f

// Shares of the large shape's content height.
private const val ICON_WEIGHT = 0.34f
private const val TEMPERATURE_WEIGHT = 0.44f
private const val LABEL_WEIGHT = 0.22f

// Largest text sizes inside the shapes, in sp; FittedText shrinks from there.
private const val TEMPERATURE_MAX_SIZE = 72f
private const val LABEL_MAX_SIZE = 18f
private const val HIGH_LOW_MAX_SIZE = 36f

/** Smallest text size FittedText shrinks to, in sp. */
private const val MIN_FITTED_SIZE = 10f

/** How strongly a day's low shows next to its high. */
private const val LOW_ALPHA = 0.7f

/** Space between the screen's edges and its content. */
private val SCREEN_PADDING = 24.dp

/** Space between the shapes, the forecast card and the place. */
private val SECTION_GAP = 24.dp

/** Space inside the forecast card. */
private val CARD_PADDING = 20.dp

/** Space between the forecast card's headings and rows, and in the status messages. */
private val CARD_GAP = 16.dp

/** Space between two hours of the forecast. */
private val HOUR_GAP = 12.dp

/** Space between an hour's time, icon and temperature. */
private val HOUR_ITEM_GAP = 4.dp

/** Narrowest an hour's column gets, so short labels don't crowd. */
private val HOUR_MIN_WIDTH = 48.dp

/** Space between two days of the forecast. */
private val DAY_GAP = 12.dp

/** Space between a day's name, icon and temperatures. */
private val DAY_ITEM_GAP = 12.dp

/** Narrowest a day's temperature gets, so the columns line up; wider text still fits. */
private val TEMPERATURE_MIN_WIDTH = 40.dp

/** Size of the condition icons in the forecast card. */
private val FORECAST_ICON = 28.dp

/** Size of the arrows before today's high and low. */
private val ARROW_SIZE = 24.dp

/** Size of the icon before the place's name. */
private val PLACE_ICON = 24.dp

/** Space between that icon and the name. */
private val PLACE_ICON_GAP = 8.dp

/** Space above the loading indicator and the status messages. */
private val STATUS_TOP_PADDING = 64.dp
