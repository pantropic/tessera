// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.util.Date
import kotlin.math.roundToInt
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
            val today = LocalDate.now()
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
                        ForecastCard(data, today)
                        DetailsGrid(data, today)
                        footer()
                    }
                }
            } else {
                WeatherHero(data, Modifier.widthIn(max = heroMaxWidth))
                ForecastCard(data, today)
                DetailsGrid(data, today)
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
 * The current weather (and what it feels like) in a large Material shape that suits the sky ([heroShape]),
 * and today's high and low in a smaller cookie that overlaps its lower end, both in the theme's container
 * colors.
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
    val feelsLike = weather.feelsLike?.let { stringResource(R.string.weather_screen_feels_like, formatTemperature(it)) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(HERO_ASPECT_RATIO)
            .clearAndSetSemantics { contentDescription = listOfNotNull(summary, feelsLike, highLow).joinToString(". ") },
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
            if (feelsLike != null) {
                FittedText(feelsLike, maxSize = FEELS_LIKE_MAX_SIZE, modifier = Modifier.weight(FEELS_LIKE_WEIGHT))
            }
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
 *
 * The line is as tall as the fitted font needs. The theme's line height is a fixed 24 sp, which grows
 * with the font scale but not with the shrinking: at scale 2.0 a 48 dp line never fit the smaller rows,
 * however small the text got, and was cut off.
 */
@Composable
private fun FittedText(text: String, maxSize: Float, modifier: Modifier = Modifier, weight: FontWeight? = null) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            text,
            maxLines = 1,
            fontWeight = weight,
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified),
            autoSize = TextAutoSize.StepBased(minFontSize = MIN_FITTED_SIZE.sp, maxFontSize = maxSize.sp),
        )
    }
}

/**
 * The forecast: the next hours side by side (scrolling sideways), then one row per coming day. The chance
 * of rain shows where it is worth it ([shownPrecipitationChance]); the days get a column for it only if
 * one of them has one.
 */
@Composable
private fun ForecastCard(weather: Weather, today: LocalDate, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val days = upcomingDays(weather.days, today)
    val dayPrecipitation = days.any { shownPrecipitationChance(it.precipitationChance) != null }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            if (weather.nextHours.isNotEmpty()) {
                CardHeading(R.string.weather_screen_hourly)
                HourRow(weather.nextHours, is24Hour)
            }
            if (days.isNotEmpty()) {
                // Collapsed whenever the screen opens: the hours and the details matter more at a glance.
                var daysExpanded by rememberSaveable { mutableStateOf(false) }
                CollapsibleHeading(R.string.weather_screen_daily, daysExpanded, onToggle = { daysExpanded = !daysExpanded })
                AnimatedVisibility(daysExpanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(verticalArrangement = Arrangement.spacedBy(DAY_GAP)) {
                        days.forEach { DayRow(it, today, dayPrecipitation) }
                    }
                }
            }
        }
    }
}

/**
 * A heading inside the forecast card that shows or hides what follows it: the whole row is the button,
 * with a chevron pointing where the content will go.
 */
@Composable
private fun CollapsibleHeading(@StringRes text: Int, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(if (expanded) 0f else HALF_TURN, label = "chevron")
    val state = stringResource(if (expanded) R.string.weather_screen_expanded else R.string.weather_screen_collapsed)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = HEADING_MIN_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                onClickLabel = stringResource(if (expanded) R.string.weather_screen_collapse else R.string.weather_screen_expand),
                onClick = onToggle,
            )
            .semantics {
                heading()
                stateDescription = state
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(text), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_applist_expand_less),
            contentDescription = null,
            modifier = Modifier.rotate(rotation),
        )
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

/**
 * The next hours side by side, scrolling sideways. As many whole hours as fit share the row's width
 * ([fitColumns]) and a fling snaps to an hour, so neither edge ever shows half of one. An hour is as wide
 * as the widest time, temperature or chance of rain needs, so large font sizes still fit.
 */
@Composable
private fun HourRow(hours: List<HourForecast>, is24Hour: Boolean, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelMedium
    val temperatureStyle = MaterialTheme.typography.titleMedium
    val widestChance = stringResource(R.string.weather_screen_percent, WIDEST_PERCENT)
    val showsChance = hours.any { shownPrecipitationChance(it.precipitationChance) != null }
    val minWidth = remember(hours, is24Hour, density, labelStyle, temperatureStyle, widestChance, showsChance) {
        val texts = hours.maxOf { hour ->
            maxOf(
                measurer.measure(formatHour(hour.hour, is24Hour), labelStyle).size.width,
                measurer.measure(formatTemperature(hour.temperature), temperatureStyle).size.width,
            )
        }
        val chance = if (showsChance) {
            measurer.measure(widestChance, labelStyle).size.width + with(density) { (DROP_SIZE + DROP_GAP).roundToPx() }
        } else {
            0
        }
        with(density) { maxOf(texts, chance).toDp() }.coerceAtLeast(HOUR_MIN_WIDTH)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fit = fitColumns(available = maxWidth.value, minWidth = minWidth.value, gap = HOUR_GAP.value)
        val listState = rememberLazyListState()
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
            horizontalArrangement = Arrangement.spacedBy(HOUR_GAP),
        ) {
            items(hours) { HourColumn(it, is24Hour, Modifier.width(fit.width.dp)) }
        }
    }
}

/**
 * One hour of the forecast: its time, the sky's icon, the temperature and, last so the others stay in line
 * without it, the chance of rain; read as one item.
 */
@Composable
private fun HourColumn(hour: HourForecast, is24Hour: Boolean, modifier: Modifier = Modifier) {
    val time = formatHour(hour.hour, is24Hour)
    val temperature = formatTemperature(hour.temperature)
    val precipitation = shownPrecipitationChance(hour.precipitationChance)
    val summary = withPrecipitation(
        stringResource(R.string.weather_screen_hour_summary, time, temperature, stringResource(hour.condition.label)),
        precipitation,
    )
    Column(
        modifier.clearAndSetSemantics { contentDescription = summary },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HOUR_ITEM_GAP),
    ) {
        Text(time, style = MaterialTheme.typography.labelMedium)
        Icon(painterResource(hour.condition.icon(hour.isDay)), contentDescription = null, modifier = Modifier.size(FORECAST_ICON))
        Text(temperature, style = MaterialTheme.typography.titleMedium)
        if (precipitation != null) PrecipitationChance(precipitation)
    }
}

/**
 * One day of the forecast: its name, the chance of rain (in a column of its own when [precipitationColumn]),
 * the sky's icon, the high and (softer) the low, read as one item.
 */
@Composable
private fun DayRow(day: DayForecast, today: LocalDate, precipitationColumn: Boolean, modifier: Modifier = Modifier) {
    val name = formatDay(day.date, today) ?: stringResource(R.string.weather_screen_today)
    val high = formatTemperature(day.high)
    val low = formatTemperature(day.low)
    val precipitation = shownPrecipitationChance(day.precipitationChance)
    val summary = withPrecipitation(
        stringResource(R.string.weather_screen_day_summary, name, stringResource(day.condition.label), high, low),
        precipitation,
    )
    Row(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DAY_ITEM_GAP),
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (precipitationColumn) {
            Box(Modifier.widthIn(min = PRECIPITATION_MIN_WIDTH), contentAlignment = Alignment.CenterEnd) {
                if (precipitation != null) PrecipitationChance(precipitation)
            }
        }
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

/** [summary] followed by the chance of rain, if there is one worth reading. */
@Composable
private fun withPrecipitation(summary: String, chance: Int?): String = if (chance == null) {
    summary
} else {
    stringResource(R.string.weather_screen_precipitation_summary, summary, stringResource(R.string.weather_screen_percent, chance))
}

/** A chance of rain or snow: a small drop and the percentage. */
@Composable
private fun PrecipitationChance(chance: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DROP_GAP)) {
        Icon(painterResource(R.drawable.ic_weather_water_drop), contentDescription = null, modifier = Modifier.size(DROP_SIZE))
        Text(stringResource(R.string.weather_screen_percent, chance), style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * One fact in the details below the forecast.
 *
 * @property name what it is, e.g. "Wind".
 * @property value its value, e.g. "12 km/h".
 * @property note a word on the value, e.g. "From the northwest".
 */
private data class Detail(val name: String, val value: String, val note: String? = null)

/**
 * The details of the current weather and of [today] below the forecast, two to a row: wind, humidity, UV index,
 * chance of rain, sunrise and sunset. Facts the data lacks are left out (older caches have none of them).
 */
@Composable
private fun DetailsGrid(weather: Weather, today: LocalDate, modifier: Modifier = Modifier) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val day = todaysForecast(weather.days, today)
    val details = buildList {
        weather.windSpeed?.roundToInt()?.let { speed ->
            val from = CompassPoint.ofWind(speed, weather.windDirection)?.let { stringResource(it.windFrom) }
            add(Detail(stringResource(R.string.weather_screen_wind), stringResource(weather.scale.speedUnit.format, speed), from))
        }
        weather.humidity?.let {
            add(Detail(stringResource(R.string.weather_screen_humidity), stringResource(R.string.weather_screen_percent, it)))
        }
        day?.uvIndexMax?.let {
            add(Detail(stringResource(R.string.weather_screen_uv_index), it.roundToInt().toString(), stringResource(UvLevel.of(it).label)))
        }
        day?.precipitationChance?.let {
            add(Detail(stringResource(R.string.weather_screen_precipitation_today), stringResource(R.string.weather_screen_percent, it)))
        }
        day?.sunrise?.let { add(Detail(stringResource(R.string.weather_screen_sunrise), formatClockTime(it, is24Hour))) }
        day?.sunset?.let { add(Detail(stringResource(R.string.weather_screen_sunset), formatClockTime(it, is24Hour))) }
    }
    if (details.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DETAIL_GAP)) {
        details.chunked(DETAILS_PER_ROW).forEach { row ->
            // Tiles of a row share the tallest one's height, should a value wrap at a large font scale.
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(DETAIL_GAP),
            ) {
                row.forEach {
                    DetailTile(
                        it,
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                repeat(DETAILS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One fact of [DetailsGrid] in its own small card, read as one item. */
@Composable
private fun DetailTile(detail: Detail, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(DETAIL_PADDING)) {
            Text(detail.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(detail.value, style = MaterialTheme.typography.titleLarge)
            if (detail.note != null) {
                Text(detail.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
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

// Shares of the large shape's content height; without a feels-like line the others share its part.
private const val ICON_WEIGHT = 0.27f
private const val TEMPERATURE_WEIGHT = 0.37f
private const val LABEL_WEIGHT = 0.18f
private const val FEELS_LIKE_WEIGHT = 0.18f

// Largest text sizes inside the shapes, in sp; FittedText shrinks from there.
private const val TEMPERATURE_MAX_SIZE = 72f
private const val LABEL_MAX_SIZE = 18f
private const val FEELS_LIKE_MAX_SIZE = LABEL_MAX_SIZE
private const val HIGH_LOW_MAX_SIZE = 36f

/** Smallest text size FittedText shrinks to, in sp: 16 at font scale 2.0, still fitting the smallest rows. */
private const val MIN_FITTED_SIZE = 8f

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

/** The widest chance of rain an hour can show, for measuring the hours' width. */
private const val WIDEST_PERCENT = 100

/** Narrowest an hour's column gets, so short labels don't crowd. */
private val HOUR_MIN_WIDTH = 48.dp

/** A collapsible heading's height, enough for a touch target. */
private val HEADING_MIN_HEIGHT = 48.dp

/** The chevron's turn while the content is hidden: pointing down. */
private const val HALF_TURN = 180f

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

/** Size of the drop before a chance of rain. */
private val DROP_SIZE = 12.dp

/** Space between that drop and the percentage. */
private val DROP_GAP = 2.dp

/** Narrowest the days' rain column gets, so the icons after it line up. */
private val PRECIPITATION_MIN_WIDTH = 44.dp

/** How many details share a row. */
private const val DETAILS_PER_ROW = 2

/** Space between the detail cards. */
private val DETAIL_GAP = 12.dp

/** Space inside a detail card. */
private val DETAIL_PADDING = 16.dp

/** Size of the icon before the place's name. */
private val PLACE_ICON = 24.dp

/** Space between that icon and the name. */
private val PLACE_ICON_GAP = 8.dp

/** Space above the loading indicator and the status messages. */
private val STATUS_TOP_PADDING = 64.dp
