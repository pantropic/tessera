// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.tile
import me.ax4w.tessera.weather.weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [weatherFaces], [CompositeLiveSource] and the cycle timing in `FaceCycle.kt`. */
class TileFaceTest {

    private val forecast = weather()

    /** The face types of [weatherFaces] for a tile of [size]. */
    private fun kinds(size: TileSize, weather: me.ax4w.tessera.weather.Weather = forecast) =
        weatherFaces(weather, size).map { it::class }

    @Test
    fun smallTilesOnlyShowTheCurrentConditions() {
        assertEquals(listOf(WeatherFace.Current::class), kinds(TileSize.Small))
    }

    @Test
    fun largerTilesAddHighLowAndHours() {
        for (size in listOf(TileSize.Medium, TileSize.Wide, TileSize.Large)) {
            assertEquals(
                listOf(WeatherFace.Current::class, WeatherFace.HighLow::class, WeatherFace.Hourly::class),
                kinds(size),
            )
        }
    }

    @Test
    fun hourlyFaceFitsTheTile() {
        fun hours(size: TileSize) = (weatherFaces(forecast, size).last() as WeatherFace.Hourly).hours.size
        assertEquals(3, hours(TileSize.Medium))
        assertEquals(4, hours(TileSize.Wide))
        assertEquals(4, hours(TileSize.Large))
    }

    @Test
    fun hourlyFaceListsTheSoonestHoursFirst() {
        val hourly = weatherFaces(forecast, TileSize.Medium).last() as WeatherFace.Hourly
        assertEquals(forecast.nextHours.take(3), hourly.hours)
    }

    @Test
    fun noHoursMeansNoHourlyFace() {
        assertEquals(
            listOf(WeatherFace.Current::class, WeatherFace.HighLow::class),
            kinds(TileSize.Wide, weather(hours = 0)),
        )
    }

    @Test
    fun facesHaveDistinctKeys() {
        val keys = weatherFaces(forecast, TileSize.Wide).map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun dwellTimeIsBetweenSixAndTenSecondsAndStable() {
        for (id in listOf("a", "b", "tile-1", "3f2b8c1e-aaaa-bbbb-cccc-0123456789ab", "")) {
            val dwell = faceDwellMillis(id)
            assertTrue("$id: $dwell", dwell in 6_000..10_000)
            assertEquals(dwell, faceDwellMillis(id))
        }
    }

    @Test
    fun startDelayIsUnderTenSecondsAndStable() {
        for (id in listOf("a", "b", "tile-1", "3f2b8c1e-aaaa-bbbb-cccc-0123456789ab", "")) {
            val delay = faceStartDelayMillis(id)
            assertTrue("$id: $delay", delay in 0..10_000)
            assertEquals(delay, faceStartDelayMillis(id))
        }
    }

    @Test
    fun tilesDoNotFlipInSync() {
        val ids = (0 until 8).map { "tile-$it" }
        assertTrue(ids.map { faceStartDelayMillis(it) }.toSet().size >= 6)
        assertTrue(ids.map { faceDwellMillis(it) }.toSet().size >= 4)
        assertNotEquals(faceStartDelayMillis("a"), faceStartDelayMillis("b"))
    }

    @Test
    fun cycleVisitsTheFrontFaceThenEveryLiveFaceThenWrapsAround() {
        val slots = generateSequence(0) { nextFaceSlot(it, 3) }.drop(1).take(5).toList()
        assertEquals(listOf(1, 2, 3, 0, 1), slots)
        assertEquals(0, nextFaceSlot(1, 1))
    }

    @Test
    fun withoutAnimationsTheFirstLiveFaceStaysUp() {
        assertEquals(1, staticFaceSlot(3))
        assertEquals(0, staticFaceSlot(0))
    }

    @Test
    fun compositeJoinsFacesInSourceOrderAndSkipsEmptySources() = runTest {
        val current = WeatherFace.Current(forecast)
        val highLow = WeatherFace.HighLow(forecast)
        val composite = CompositeLiveSource(
            listOf(source(listOf(current)), source(emptyList()), source(listOf(highLow))),
        )
        assertEquals(listOf(current, highLow), composite.faces(tile("x")).first())
    }

    @Test
    fun compositeWithoutSourcesHasNoFaces() = runTest {
        assertEquals(emptyList<TileFace>(), CompositeLiveSource(emptyList()).faces(Tile("w", TileKind.Weather)).first())
    }

    /** A source that gives every tile [faces]. */
    private fun source(faces: List<TileFace>) = object : LiveSource {
        override fun faces(tile: Tile) = flowOf(faces)
    }
}
