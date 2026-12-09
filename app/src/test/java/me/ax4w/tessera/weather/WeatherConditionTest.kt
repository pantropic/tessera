// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [WeatherCondition.fromWmoCode] and its icons. */
class WeatherConditionTest {

    @Test
    fun mapsEveryDocumentedWmoCode() {
        val expected = mapOf(
            0 to WeatherCondition.Clear,
            1 to WeatherCondition.MostlyClear,
            2 to WeatherCondition.PartlyCloudy,
            3 to WeatherCondition.Cloudy,
            45 to WeatherCondition.Fog,
            48 to WeatherCondition.Fog,
            51 to WeatherCondition.Drizzle,
            53 to WeatherCondition.Drizzle,
            55 to WeatherCondition.Drizzle,
            56 to WeatherCondition.FreezingRain,
            57 to WeatherCondition.FreezingRain,
            61 to WeatherCondition.Rain,
            63 to WeatherCondition.Rain,
            65 to WeatherCondition.Rain,
            66 to WeatherCondition.FreezingRain,
            67 to WeatherCondition.FreezingRain,
            71 to WeatherCondition.Snow,
            73 to WeatherCondition.Snow,
            75 to WeatherCondition.Snow,
            77 to WeatherCondition.Snow,
            80 to WeatherCondition.Showers,
            81 to WeatherCondition.Showers,
            82 to WeatherCondition.Showers,
            85 to WeatherCondition.Snow,
            86 to WeatherCondition.Snow,
            95 to WeatherCondition.Thunderstorm,
            96 to WeatherCondition.Thunderstorm,
            99 to WeatherCondition.Thunderstorm,
        )
        for ((code, condition) in expected) assertEquals("WMO $code", condition, WeatherCondition.fromWmoCode(code))
    }

    @Test
    fun unknownCodesFallBackToCloudy() {
        for (code in listOf(-1, 4, 44, 100, 1234)) assertEquals(WeatherCondition.Cloudy, WeatherCondition.fromWmoCode(code))
    }

    @Test
    fun everyConditionIsReachableFromSomeCode() {
        val reached = (0..99).map { WeatherCondition.fromWmoCode(it) }.toSet()
        assertEquals(WeatherCondition.entries.toSet(), reached)
    }

    @Test
    fun skyConditionsHaveDistinctDayAndNightIcons() {
        for (condition in listOf(WeatherCondition.Clear, WeatherCondition.MostlyClear, WeatherCondition.PartlyCloudy)) {
            assertNotEquals(condition.toString(), condition.icon(isDay = true), condition.icon(isDay = false))
        }
    }

    @Test
    fun otherConditionsUseTheSameIconAllDay() {
        val clouded = WeatherCondition.entries -
            setOf(WeatherCondition.Clear, WeatherCondition.MostlyClear, WeatherCondition.PartlyCloudy)
        for (condition in clouded) {
            assertEquals(condition.toString(), condition.icon(isDay = true), condition.icon(isDay = false))
        }
    }

    @Test
    fun everyConditionHasAnIconAndALabel() {
        assertTrue(WeatherCondition.entries.all { it.icon(true) != 0 && it.label != 0 })
    }
}
