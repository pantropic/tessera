// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import me.ax4w.tessera.media.Artwork
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.media.Player
import me.ax4w.tessera.notifications.AppNotification
import me.ax4w.tessera.notifications.AppNotifications
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.NotificationDisplay
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.tile
import me.ax4w.tessera.weather.weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the notification and media faces of app tiles and how [FaceStack] arranges them. */
class AppTileFacesTest {

    private val notifications = AppNotifications(
        listOf(
            AppNotification("D", "four", 4),
            AppNotification("C", "three", 3),
            AppNotification("B", "two", 2),
            AppNotification("A", "one", 1),
        ),
    )
    private val cover = Artwork.Link("content://cover")
    private val chat = tile("chat", TileSize.Wide)
    private val chatPackage = (chat.kind as TileKind.App).app.packageName

    private fun settings(display: NotificationDisplay = NotificationDisplay.Previews, media: Boolean = true) =
        flowOf(LauncherSettings(notificationDisplay = display, liveMedia = media))

    @Test
    fun previewsGiveTheThreeNewestNotificationsAndTheCount() {
        val faces = notificationFaces(notifications, NotificationDisplay.Previews, TileSize.Wide)
        assertEquals(
            listOf(
                NotificationFace("D", "four", postTime = 4),
                NotificationFace("C", "three", postTime = 3),
                NotificationFace("B", "two", postTime = 2),
                NotificationBadge(4),
            ),
            faces,
        )
    }

    @Test
    fun smallTilesGetNoPreviewsButTheBadge() {
        assertEquals(listOf(NotificationBadge(4)), notificationFaces(notifications, NotificationDisplay.Previews, TileSize.Small))
    }

    @Test
    fun countOnlyGivesJustTheBadgeOnEverySize() {
        for (size in TileSize.entries) {
            assertEquals(listOf(NotificationBadge(4)), notificationFaces(notifications, NotificationDisplay.CountOnly, size))
        }
    }

    @Test
    fun offOrNoNotificationsGiveNothing() {
        for (size in TileSize.entries) {
            assertEquals(emptyList<TileFace>(), notificationFaces(notifications, NotificationDisplay.Off, size))
            assertEquals(emptyList<TileFace>(), notificationFaces(null, NotificationDisplay.Previews, size))
            assertEquals(emptyList<TileFace>(), notificationFaces(AppNotifications(emptyList()), NotificationDisplay.Previews, size))
        }
    }

    @Test
    fun theNotificationSourceMatchesTilesByPackageAndIgnoresOwnTiles() = runTest {
        val source = NotificationLiveSource(flowOf(mapOf(chatPackage to notifications)), settings(NotificationDisplay.CountOnly))
        assertEquals(listOf<TileFace>(NotificationBadge(4)), source.faces(chat).first())
        assertEquals(emptyList<TileFace>(), source.faces(tile("other")).first())
        assertEquals(emptyList<TileFace>(), source.faces(Tile("w", TileKind.Weather)).first())
    }

    private fun player() = Player(playing = true, artwork = cover, controls = MediaControls(chatPackage, playing = true))

    private fun face() = MediaFace(cover, MediaControls(chatPackage, playing = true))

    @Test
    fun aPlayerWithoutACoverStillGetsAFace() = runTest {
        val bare = player().copy(artwork = null, title = "Episode")
        val faces = MediaLiveSource(flowOf(mapOf(chatPackage to bare)), settings()).faces(chat).first()
        assertEquals(listOf<TileFace>(MediaFace(null, bare.controls, "Episode")), faces)
    }

    @Test
    fun aSessionWithoutCoverOrTitleLeavesTheTileAlone() = runTest {
        val nameless = player().copy(artwork = null, title = " ")
        val source = MediaLiveSource(flowOf(mapOf(chatPackage to nameless)), settings())
        assertEquals(emptyList<TileFace>(), source.faces(chat).first())
    }

    @Test
    fun theMediaSourceGivesTheCoverOnlyWhilePlayingAndEnabled() = runTest {
        val playing = flowOf(mapOf(chatPackage to player()))
        assertEquals(listOf<TileFace>(face()), MediaLiveSource(playing, settings()).faces(chat).first())
        assertEquals(emptyList<TileFace>(), MediaLiveSource(playing, settings(media = false)).faces(chat).first())
        assertEquals(emptyList<TileFace>(), MediaLiveSource(playing, settings()).faces(tile("other")).first())
        assertEquals(emptyList<TileFace>(), MediaLiveSource(flowOf(emptyMap()), settings()).faces(chat).first())
    }

    @Test
    fun aCoverOverridesNotificationFacesAndTheBadge() = runTest {
        val source = CompositeLiveSource(
            listOf(
                NotificationLiveSource(flowOf(mapOf(chatPackage to notifications)), settings()),
                MediaLiveSource(flowOf(mapOf(chatPackage to player())), settings()),
            ),
        )
        val stack = FaceStack.of(source.faces(chat).first())
        assertEquals(face(), stack.resting)
        assertEquals(emptyList<TileFace>(), stack.cycling)
        assertEquals(0, stack.badgeCount)
    }

    @Test
    fun withoutACoverNotificationsCycleAfterTheIconAndBadgeIt() = runTest {
        val source = CompositeLiveSource(
            listOf(
                NotificationLiveSource(flowOf(mapOf(chatPackage to notifications)), settings()),
                MediaLiveSource(flowOf(mapOf(chatPackage to player())), settings(media = false)),
            ),
        )
        val stack = FaceStack.of(source.faces(chat).first())
        assertNull(stack.resting)
        assertEquals(3, stack.cycling.size)
        assertEquals(4, stack.badgeCount)
    }

    @Test
    fun theWeatherTileRestsOnItsFirstFaceAndCyclesTheRest() {
        val current = WeatherFace.Current(weather())
        val highLow = WeatherFace.HighLow(weather())
        val stack = FaceStack.of(listOf(current, highLow))
        assertEquals(current, stack.resting)
        assertEquals(listOf<TileFace>(highLow), stack.cycling)
    }

    @Test
    fun noFacesLeaveTheIcon() {
        assertEquals(FaceStack.Empty, FaceStack.of(emptyList()))
    }

    @Test
    fun notificationFacesKeepTheirKeyAndDoNotRest() {
        assertEquals(false, NotificationFace("a", "b").restsOnTile)
        assertEquals("notification", NotificationFace("a", "b").key)
    }
}
