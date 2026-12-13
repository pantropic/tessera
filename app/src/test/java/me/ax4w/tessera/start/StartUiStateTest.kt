// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.photos.PhotoAccess
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.TileColorMode
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileColorRole
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.WidgetProvider
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.cell
import me.ax4w.tessera.tiles.tile
import me.ax4w.tessera.tiles.withStartTileMoved
import me.ax4w.tessera.weather.WeatherState
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WIDGET_SIZES
import me.ax4w.tessera.widgets.WidgetFacts
import me.ax4w.tessera.widgets.WidgetLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [visibleTiles] and [buildStartUiState]. */
class StartUiStateTest {

    private val weather = Tile("weather", TileKind.Weather)
    private val stored = listOf(weather, tile("a"), tile("gone"), tile("b"))
    private val labels = mapOf(appKey("a") to "App A", appKey("b") to "App B")

    /** The ids of the tiles in this state, in order. */
    private fun StartUiState.ids() = tiles.map { it.tile.id }

    @Test
    fun everythingIsVisibleWhileAppsAreLoading() {
        assertEquals(stored, visibleTiles(stored, emptyMap()))
    }

    @Test
    fun shortcutTilesAreHiddenOnceTheyAreNotLaunchableAndLabelledWithTheCurrentName() {
        val key = ShortcutKey("com.example.browser", "site", 0)
        val gone = ShortcutKey("com.example.browser", "gone", 0)
        val shortcuts = listOf(
            Tile("s", TileKind.Shortcut(key, "Old name")),
            Tile("g", TileKind.Shortcut(gone, "Gone")),
        )
        val all = shortcuts + tile("a")
        assertEquals(listOf("s", "g", "a"), visibleTiles(all, labels, shortcuts = null).map { it.id })
        val state = buildStartUiState(all, labels, EditState(), shortcuts = mapOf(key to "New name"))
        assertEquals(listOf("s", "a"), state.ids())
        assertEquals("New name", state.tiles.first().appLabel)
        assertEquals("Old name", buildStartUiState(shortcuts, labels, EditState()).tiles.first().appLabel)
    }

    @Test
    fun uninstalledAppTilesAreHiddenOnceAppsLoaded() {
        assertEquals(listOf("weather", "a", "b"), visibleTiles(stored, labels).map { it.id })
    }

    @Test
    fun appTilesCarryTheirLabels() {
        val state = buildStartUiState(stored, labels, EditState())
        assertEquals(listOf(null, "App A", "App B"), state.tiles.map { it.appLabel })
        assertEquals(2, state.rowCount)
    }

    @Test
    fun selectionOfAMissingTileMeansNoEditMode() {
        val state = buildStartUiState(stored, labels, EditState(selectedTileId = "gone"))
        assertNull(state.selectedTileId)
        assertFalse(state.inEditMode)
    }

    @Test
    fun draggingKeepsGridPlacementsAndColorsStableUntilDrop() {
        val resting = buildStartUiState(stored, labels, EditState(selectedTileId = "b"))
        val dragging = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragging = true))

        assertEquals(resting.tiles.map { it.placement }, dragging.tiles.map { it.placement })
        assertTrue(dragging.isDragging)
        assertFalse(resting.isDragging)
        assertEquals(
            resting.tiles.associate { it.tile.id to it.colorRole },
            dragging.tiles.associate { it.tile.id to it.colorRole },
        )
    }

    @Test
    fun shapePickerIsOpenOnlyForAVisibleSelectedTile() {
        val picking = buildStartUiState(stored, labels, EditState(selectedTileId = "a", pickingShape = true))
        assertTrue(picking.isPickingShape)
        assertEquals("a", picking.selectedTile?.tile?.id)

        val gone = buildStartUiState(stored, labels, EditState(selectedTileId = "gone", pickingShape = true))
        assertFalse(gone.isPickingShape)
        assertNull(gone.selectedTile)
    }

    @Test
    fun labelSettingIsPassedThrough() {
        assertTrue(buildStartUiState(stored, labels, EditState()).showTileLabels)
        assertFalse(buildStartUiState(stored, labels, EditState(), LauncherSettings(showTileLabels = false)).showTileLabels)
    }

    /** The buttons below the tiles show by default and hide one at a time. */
    @Test
    fun buttonSettingsArePassedThrough() {
        val shown = buildStartUiState(stored, labels, EditState())
        assertTrue(shown.showSettingsButton && shown.showAllAppsButton)
        val noSettings = buildStartUiState(stored, labels, EditState(), LauncherSettings(showSettingsButton = false))
        assertFalse(noSettings.showSettingsButton)
        assertTrue(noSettings.showAllAppsButton)
        val noAllApps = buildStartUiState(stored, labels, EditState(), LauncherSettings(showAllAppsButton = false))
        assertTrue(noAllApps.showSettingsButton)
        assertFalse(noAllApps.showAllAppsButton)
    }

    /** "Close apps into their tiles" is experimental: off unless switched on. */
    @Test
    fun closeAppsIntoTilesIsPassedThrough() {
        assertFalse(buildStartUiState(stored, labels, EditState()).closeAppsIntoTiles)
        val on = buildStartUiState(stored, labels, EditState(), LauncherSettings(closeAppsIntoTiles = true))
        assertTrue(on.closeAppsIntoTiles)
    }

    /** Shortcuts on large tiles are on by default and follow the setting. */
    @Test
    fun largeTileShortcutsArePassedThrough() {
        assertTrue(buildStartUiState(stored, labels, EditState()).largeTileShortcuts)
        val off = buildStartUiState(stored, labels, EditState(), LauncherSettings(largeTileShortcuts = false))
        assertFalse(off.largeTileShortcuts)
        assertTrue(buildStartUiState(stored, labels, EditState()).themeTileShortcuts)
        val colored = buildStartUiState(stored, labels, EditState(), LauncherSettings(themeTileShortcuts = false))
        assertFalse(colored.themeTileShortcuts)
    }

    @Test
    fun glassTilesNeedTheWallpaperButNotTheBlur() {
        fun glass(settings: LauncherSettings) = buildStartUiState(stored, labels, EditState(), settings).glassTiles
        assertFalse(glass(LauncherSettings()))
        assertTrue(glass(LauncherSettings(glassTiles = true)))
        assertTrue(glass(LauncherSettings(glassTiles = true, startBlur = true)))
        assertFalse(glass(LauncherSettings(glassTiles = true, backgroundMode = BackgroundMode.SolidColor)))
    }

    @Test
    fun appsInAnOpenFolderStaySolidOnGlass() {
        val folder = Tile("f", TileKind.Folder("f", "Games", listOf(FolderApp(appKey("a")))))
        val state = buildStartUiState(
            listOf(folder, tile("c")), labels, EditState(), LauncherSettings(glassTiles = true), openFolderId = "f",
        )
        assertTrue(state.tiles.all(state::isGlass))
        assertFalse(state.openFolder!!.children.any(state::isGlass))
    }

    @Test
    fun tilesCarryTheirEffectiveShape() {
        val gem = TileShape.Gem
        val shaped = listOf(weather, tile("a").copy(shape = gem), tile("b", TileSize.Wide).copy(shape = gem))
        val state = buildStartUiState(shaped, labels, EditState())
        assertEquals(listOf(TileShape.Sunny, TileShape.Gem, TileShape.Squircle), state.tiles.map { it.shape })
    }

    @Test
    fun committedDropUpdatesTheGrid() {
        val duringDrag = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragging = true))
        val committedStored = stored.withStartTileMoved("b", TileCell(1, 2), setOf("weather", "a", "b"))
        val committed = buildStartUiState(committedStored, labels, EditState(selectedTileId = "b"))
        assertEquals(TileCell(4, 0), duringDrag.tileOf("b")?.placement?.cell)
        assertEquals(TileCell(1, 2), committed.tileOf("b")?.placement?.cell)
        assertFalse(committed.isDragging)
    }

    @Test
    fun weatherTileAsksForALocationOrPermissionOnly() {
        fun promptOf(state: WeatherState) =
            buildStartUiState(stored, labels, EditState(), weather = state).tiles.map { it.prompt }

        assertEquals(listOf(TilePrompt.SetLocation, null, null), promptOf(WeatherState.NoLocation))
        assertEquals(listOf(TilePrompt.AllowLocation, null, null), promptOf(WeatherState.NeedsPermission))
        assertEquals(listOf(null, null, null), promptOf(WeatherState.Loading))
        assertEquals(listOf(null, null, null), promptOf(WeatherState.Error))
    }

    private val clock = WidgetProvider("com.example.clock", "com.example.clock.Widget", 0)
    private val emptySlot = Tile("slot", TileKind.Widget("slot"))
    private val clockSlot = Tile("clock", TileKind.Widget("clock", 7, clock), TileSize.Wide)

    /** Facts for widget id 7: a search-bar-like widget that can only be widened. */
    private val searchBar = WidgetFacts(
        label = "Search",
        limits = WidgetLimits(minWidth = 250f, minHeight = 40f, resizeHorizontal = true),
    )

    @Test
    fun emptyWidgetSlotsPromptAndAllowEverySize() {
        val state = buildStartUiState(listOf(emptySlot), emptyMap(), EditState())
        val ui = state.tiles.single()
        assertEquals(TilePrompt.ChooseWidget, ui.prompt)
        assertEquals(WIDGET_SIZES, ui.allowedSizes)
        assertTrue(ui.canResize)
        assertNull(ui.widgetLabel)
    }

    @Test
    fun filledWidgetSlotsOfferOnlyWhatTheirWidgetAllows() {
        val state = buildStartUiState(
            listOf(clockSlot), emptyMap(), EditState(), grid = GridDp.Typical,
            widgets = { widget -> searchBar.takeIf { widget.appWidgetId == 7 } },
        )
        val ui = state.tiles.single()
        assertNull(ui.prompt)
        assertEquals(listOf(TileSize.Wide, TileSize.FullWidth), ui.allowedSizes)
        assertEquals("Search", ui.widgetLabel)
    }

    @Test
    fun aWidgetWithoutAProviderKeepsItsSizeAndCannotBeResized() {
        val ui = buildStartUiState(listOf(clockSlot), emptyMap(), EditState()).tiles.single()
        assertEquals(listOf(TileSize.Wide), ui.allowedSizes)
        assertFalse(ui.canResize)
    }

    @Test
    fun ordinaryTilesUseTheNormalSizeCycle() {
        val ui = buildStartUiState(stored, labels, EditState()).tiles
        assertTrue(ui.all { it.allowedSizes == null && it.widgetSlot == null && it.canResize })
    }

    @Test
    fun widgetsAreNeverShapedAndSlotsKeepTheirTileColorWhileEmpty() {
        val ui = buildStartUiState(listOf(emptySlot, clockSlot), emptyMap(), EditState()).tiles
        assertTrue(ui.all { it.shape == TileShape.Squircle })
    }

    @Test
    fun theWidgetPickerOpensOnlyForTheSelectedTile() {
        val open = buildStartUiState(listOf(emptySlot), emptyMap(), EditState(selectedTileId = "slot", pickingWidget = true))
        assertTrue(open.isPickingWidget)
        val stray = buildStartUiState(listOf(emptySlot), emptyMap(), EditState(selectedTileId = "gone", pickingWidget = true))
        assertFalse(stray.isPickingWidget)
    }

    private val photoState = PhotoTileState(
        gallery = HandlerInfo(defaultPackage = appKey("a").packageName, packages = setOf(appKey("a").packageName, appKey("b").packageName)),
        access = PhotoAccess.None,
    )

    @Test
    fun foldersLoseUninstalledAppsAndVanishWhenNoneIsLeft() {
        val mixed = Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(appKey("a")), FolderApp(appKey("gone")))))
        val allGone = Tile("g", TileKind.Folder("g", "G", listOf(FolderApp(appKey("gone")))))
        val visible = visibleTiles(listOf(mixed, allGone, tile("b")), labels)
        assertEquals(listOf("f", "b"), visible.map { it.id })
        assertEquals(listOf(appKey("a")), (visible.first().kind as TileKind.Folder).apps.map { it.app })
        // While apps load, nothing is filtered.
        assertEquals(listOf(mixed, allGone), visibleTiles(listOf(mixed, allGone), emptyMap()))
    }

    @Test
    fun theOpenFolderListsItsAppsAsPackedTilesAndOthersStayClosed() {
        val folder = Tile("f", TileKind.Folder("f", "Games", listOf(FolderApp(appKey("a")), FolderApp(appKey("b"), TileSize.Small))))
        val tiles = listOf(folder, tile("c"))
        val closed = buildStartUiState(tiles, emptyMap(), EditState())
        assertNull(closed.openFolder)
        assertNull(buildStartUiState(tiles, emptyMap(), EditState(), openFolderId = "c").openFolder)

        val openState = buildStartUiState(tiles, labels, EditState(), openFolderId = "f")
        assertEquals(listOf(true), openState.tiles.map { it.isOpen })
        val open = openState.openFolder!!
        assertEquals("Games", open.name)
        assertEquals(
            listOf("f/com.example.a/com.example.a.Main/0", "f/com.example.b/com.example.b.Main/0"),
            open.children.map { it.tile.id },
        )
        assertEquals(listOf("App A", "App B"), open.children.map { it.appLabel })
        assertEquals(listOf("f", "f"), open.children.map { it.parentFolderId })
        // A medium and a small tile share the first band.
        assertEquals(2, open.rowCount)
        assertEquals(listOf(0, 2), open.children.map { it.placement.column })
    }

    @Test
    fun fixedColorAppliesToGridFolderTilesAndButtonsBelowTheGrid() {
        val folder = Tile("f", TileKind.Folder("f", "Games", listOf(FolderApp(appKey("a")), FolderApp(appKey("b")))))
        val tiles = listOf(folder, weather)
        val defaults = buildStartUiState(tiles, labels, EditState(), openFolderId = "f")
        assertTrue(defaults.tiles.map { it.colorRole }.toSet().size > 1)
        assertTrue(defaults.openFolder!!.children.map { it.colorRole }.toSet().size > 1)

        assertEquals(TileColorRole.Secondary, defaults.bottomButtonColorRole)

        for (mode in TileColorMode.entries.filter { it != TileColorMode.Mixed }) {
            val role = mode.sharedRole!!
            val settings = LauncherSettings(tileColorMode = mode)
            val uniform = buildStartUiState(tiles, labels, EditState(), settings, openFolderId = "f")
            assertEquals(listOf(role, role), uniform.tiles.map { it.colorRole })
            assertEquals(listOf(role, role), uniform.openFolder!!.children.map { it.colorRole })
            assertEquals(role, uniform.bottomButtonColorRole)
        }
    }

    @Test
    fun draggingInAnOpenPanelKeepsItsOrderUntilDrop() {
        val folder = Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(appKey("a")), FolderApp(appKey("b")))))
        val childId = "f/com.example.a/com.example.a.Main/0"
        val state = buildStartUiState(listOf(folder), labels, EditState(selectedTileId = childId, dragging = true), openFolderId = "f")
        assertEquals(childId, state.selectedTileId)
        assertEquals(childId, state.selectedTile?.tile?.id)
        assertTrue(state.isDragging)
        assertEquals(
            listOf("com.example.a", "com.example.b"),
            state.openFolder!!.children.map { (it.tile.kind as TileKind.App).app.packageName },
        )
        assertEquals(listOf("f"), state.ids())
        // Without the panel open the child cannot be selected.
        assertNull(buildStartUiState(listOf(folder), labels, EditState(selectedTileId = childId)).selectedTileId)
    }

    @Test
    fun galleryTilesPromptForPhotoAccessAndImageViewersGetTheSwitch() {
        val state = buildStartUiState(stored, labels, EditState(), photos = photoState)
        val byId = state.tiles.associateBy { it.tile.id }
        assertEquals(TilePrompt.ShowPhotos, byId.getValue("a").prompt)
        assertNull(byId.getValue("b").prompt)
        assertEquals(true, byId.getValue("a").slideshowChoice)
        assertEquals(false, byId.getValue("b").slideshowChoice)
        assertNull(byId.getValue("weather").slideshowChoice)
    }

    @Test
    fun withAccessOrTheGlobalSettingOffThereIsNoPhotoPrompt() {
        val granted = buildStartUiState(stored, labels, EditState(), photos = photoState.copy(access = PhotoAccess.Full))
        assertNull(granted.tiles.single { it.tile.id == "a" }.prompt)
        val off = buildStartUiState(stored, labels, EditState(), LauncherSettings(livePhotos = false), photos = photoState)
        assertNull(off.tiles.single { it.tile.id == "a" }.prompt)
        assertNull(off.tiles.single { it.tile.id == "a" }.slideshowChoice)
    }
}
