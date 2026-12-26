// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.photos.PhotoAccess
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.TileColorMode
import me.ax4w.tessera.settings.TileDensity
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileColorRole
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.WidgetProvider
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.cell
import me.ax4w.tessera.tiles.folderChildTiles
import me.ax4w.tessera.tiles.packTiles
import me.ax4w.tessera.tiles.shortcut
import me.ax4w.tessera.tiles.tile
import me.ax4w.tessera.tiles.withStartTileMoved
import me.ax4w.tessera.tiles.withVisibleOrder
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
    fun densityDefaultsToThreeMediumTilesAcross() {
        assertEquals(LauncherSettings().tileDensity.columns, START_GRID_COLUMNS)
        assertEquals(TileDensity.Medium, LauncherSettings().tileDensity)
        assertEquals(TileDensity.Medium, TileDensity.fromName(null))
        assertEquals(TileDensity.Medium, TileDensity.fromName("unknown"))
        val apps = List(8) { tile(it.toString()) }
        for ((density, count) in listOf(TileDensity.Large to 2, TileDensity.Medium to 3, TileDensity.Dense to 4)) {
            val settings = LauncherSettings(tileDensity = TileDensity.fromName(density.name))
            val state = buildStartUiState(apps, emptyMap(), EditState(), settings)
            assertEquals(count, state.tiles.count { it.placement.row == 0 })
            assertEquals(count * 2, state.grid.columns)
            assertEquals(state.grid.extent(count * 2), state.grid.widthOf(TileSize.FullWidth))
        }
    }

    @Test
    fun sideButtonsNeedLargeDensityAndAtLeastOneVisibleButton() {
        val large = LauncherSettings(tileDensity = TileDensity.Large)
        fun beside(settings: LauncherSettings) = buildStartUiState(stored, labels, EditState(), settings).buttonsBesideTiles
        assertFalse(beside(large))
        val enabled = large.copy(buttonsBesideTiles = true)
        assertTrue(beside(enabled))
        assertTrue(beside(enabled.copy(showSettingsButton = false)))
        assertTrue(beside(enabled.copy(showAllAppsButton = false)))
        assertFalse(beside(enabled.copy(showSettingsButton = false, showAllAppsButton = false)))
        assertFalse(beside(enabled.copy(tileDensity = TileDensity.Medium)))
        assertFalse(beside(enabled.copy(tileDensity = TileDensity.Dense)))
    }

    @Test
    fun searchCanBeTheOnlyButtonAtAnyDensity() {
        for (density in TileDensity.entries) {
            val settings = LauncherSettings(
                tileDensity = density,
                buttonsBesideTiles = true,
                showSettingsButton = false,
                showSearchButton = true,
                showAllAppsButton = false,
            )
            val state = buildStartUiState(stored, labels, EditState(), settings)
            assertTrue(state.showSearchButton)
            assertEquals(density == TileDensity.Large, state.buttonsBesideTiles)
        }
    }

    @Test
    fun onlyWideRoundedClocksAtLargeDensityUseSmallerContent() {
        val tiles = listOf(
            tile("wide", TileSize.Wide),
            tile("pill", TileSize.Wide).copy(shape = TileShape.Pill),
            tile("medium", TileSize.Medium),
            tile("large", TileSize.Large),
            tile("small", TileSize.Small),
        )
        for (density in TileDensity.entries) {
            for (beside in listOf(false, true)) {
                val settings = LauncherSettings(tileDensity = density, buttonsBesideTiles = beside)
                val state = buildStartUiState(tiles, emptyMap(), EditState(), settings)
                for (tile in state.tiles) {
                    val reduced = density == TileDensity.Large && tile.tile.id == "wide"
                    assertEquals(if (reduced) 0.95f else 1f, tile.clockContentScale)
                }
            }
        }
    }

    @Test
    fun sideButtonsKeepTwoMediumTilesAcrossAndScaleBadgesAgainstTheFullScreen() {
        val settings = LauncherSettings(tileDensity = TileDensity.Large, buttonsBesideTiles = true, scaleLargeBadges = true)
        val width = 360f - SIDE_BUTTON_SPACE_DP
        val large = GridMetrics.forWidth(width, 8f, 4)
        val grid = GridDp(large.cellSize, large.gap, large.columns)
        val state = buildStartUiState(List(3) { tile(it.toString()) }, emptyMap(), EditState(), settings, grid = grid)
        assertEquals(2, state.tiles.count { it.placement.row == 0 })
        assertEquals(width, state.grid.widthOf(TileSize.FullWidth), 0.001f)
        val reference = GridMetrics.forWidth(360f, 8f, 6).spanExtent(2)
        assertEquals(large.spanExtent(2), reference * state.tiles.first().badgeScale, 0.001f)
    }

    @Test
    fun badgeScalingIsOptInAndOnlyAppliesToLargeDensity() {
        val apps = listOf(tile("a"))
        for (density in TileDensity.entries) {
            val settings = LauncherSettings(tileDensity = density, scaleLargeBadges = density != TileDensity.Large)
            val state = buildStartUiState(apps, emptyMap(), EditState(), settings)
            assertEquals(1f, state.tiles.single().badgeScale)
        }
        assertFalse(LauncherSettings().scaleLargeBadges)
    }

    @Test
    fun largeBadgesKeepTheMediumRatioIncludingTileSpacing() {
        val settings = LauncherSettings(tileDensity = TileDensity.Large, scaleLargeBadges = true)
        for (gap in listOf(4f, 8f, 14f)) {
            val large = GridMetrics.forWidth(360f, gap, 4)
            val medium = GridMetrics.forWidth(360f, gap, 6)
            val grid = GridDp(large.cellSize, gap, 4)
            for (size in listOf(TileSize.Small, TileSize.Medium, TileSize.Wide, TileSize.Large)) {
                val state = buildStartUiState(listOf(tile("a", size)), emptyMap(), EditState(), settings, grid = grid)
                val scale = state.tiles.single().badgeScale
                assertEquals(large.spanExtent(size.rows), medium.spanExtent(size.rows) * scale, 0.001f)
            }
        }
    }

    @Test
    fun largeDensityOffersEachWidgetFootprintOnce() {
        val settings = LauncherSettings(tileDensity = TileDensity.Large)
        for (size in listOf(TileSize.Wide, TileSize.FullWidth)) {
            val widget = Tile("widget", TileKind.Widget("widget"), size)
            val state = buildStartUiState(listOf(widget), emptyMap(), EditState(), settings)
            val sizes = state.tiles.single().allowedSizes.orEmpty()
            assertTrue(size in sizes)
            assertEquals(sizes.size, sizes.distinctBy { it.columnsFor(4) to it.rows }.size)
        }
    }

    @Test
    fun savedTilesAndFullWidthWidgetsFitAfterChangingDensity() {
        val apps = listOf(tile("a"), tile("b"))
        val moved = apps.withStartTileMoved("b", TileCell(6, 0), setOf("a", "b"), columns = 8)
        val tiles = moved + Tile("widget", TileKind.Widget("widget"), TileSize.FullWidthTall)
        for (density in TileDensity.entries) {
            val settings = LauncherSettings(tileDensity = density, tileGaps = true)
            val state = buildStartUiState(tiles, emptyMap(), EditState(), settings)
            val slots = state.tiles.map { it.placement }
            assertEquals(density.columns - 2, slots.single { it.tile.id == "b" }.column)
            assertEquals(density.columns, slots.single { it.tile.id == "widget" }.columnSpan)
            assertEquals(2, slots.single { it.tile.id == "widget" }.row)
        }
    }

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
    fun dragPreviewReordersButKeepsColors() {
        val resting = buildStartUiState(stored, labels, EditState(selectedTileId = "b"))
        // Dropped on the weather tile, the two swap.
        val dragging = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTarget = DragTarget.Cell(TileCell(0, 0))))

        assertEquals(listOf("b", "a", "weather"), dragging.ids())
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

    /** Settings and All apps show by default and can be hidden independently. */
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
    fun committedMoveMatchesThePreview() {
        val preview = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTarget = DragTarget.Cell(TileCell(0, 0))))
        val committedStored = stored.withVisibleOrder(listOf("b", "a", "weather"))
        val committed =
            buildStartUiState(committedStored, labels, EditState(selectedTileId = "b", dragTarget = DragTarget.Cell(TileCell(0, 0))))
        assertEquals(preview.ids(), committed.ids())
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
    fun foldersLoseShortcutsThatAreGoneAndLabelTheRest() {
        val children =
            listOf(FolderApp(shortcut("site", "Old name")), FolderApp(shortcut("gone")), FolderApp(appKey("a")))
        val folder = Tile("f", TileKind.Folder("f", "F", children))
        val launchable = mapOf(shortcut("site").shortcut to "New name")
        val state = buildStartUiState(listOf(folder), labels, EditState(), openFolderId = "f", shortcuts = launchable)
        assertEquals(listOf("New name", labels[appKey("a")]), state.openFolder!!.children.map { it.appLabel })
        // Until the shortcuts are known, none is hidden.
        assertEquals(3, visibleTiles(listOf(folder), labels).single().folderChildTiles().size)
    }

    /** Folders hold apps and shortcuts and don't nest; what is in one already doesn't offer it. */
    @Test
    fun onlyAppsAndShortcutsOnTheGridOfferAddToFolder() {
        val folder = Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(shortcut("inside")), FolderApp(appKey("b")))))
        val tiles = listOf(tile("a"), Tile("s", shortcut("grid")), weather, folder)
        val state = buildStartUiState(tiles, labels, EditState(), openFolderId = "f")
        assertEquals(listOf("a", "s"), state.tiles.filter { it.canAddToFolder }.map { it.tile.id })
        assertTrue(state.openFolder!!.children.none { it.canAddToFolder })
    }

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
        val folder =
            Tile("f", TileKind.Folder("f", "Games", listOf(FolderApp(appKey("a")), FolderApp(TileKind.App(appKey("b")), TileSize.Small))))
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
    fun fixedColorAppliesToGridFolderTilesAndStartButtons() {
        val folder = Tile("f", TileKind.Folder("f", "Games", listOf(FolderApp(appKey("a")), FolderApp(appKey("b")))))
        val tiles = listOf(folder, weather)
        val defaults = buildStartUiState(tiles, labels, EditState(), openFolderId = "f")
        assertTrue(defaults.tiles.map { it.colorRole }.toSet().size > 1)
        assertTrue(defaults.openFolder!!.children.map { it.colorRole }.toSet().size > 1)

        assertEquals(TileColorRole.Secondary, defaults.buttonColorRole)

        for (mode in TileColorMode.entries.filter { it != TileColorMode.Mixed }) {
            val role = mode.sharedRole!!
            val settings = LauncherSettings(tileColorMode = mode)
            val uniform = buildStartUiState(tiles, labels, EditState(), settings, openFolderId = "f")
            assertEquals(listOf(role, role), uniform.tiles.map { it.colorRole })
            assertEquals(listOf(role, role), uniform.openFolder!!.children.map { it.colorRole })
            assertEquals(role, uniform.buttonColorRole)
        }
    }

    @Test
    fun anAppInTheOpenPanelCanBeSelectedAndReordersWithinThePanelOnly() {
        val folder = Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(appKey("a")), FolderApp(appKey("b")))))
        val childId = "f/com.example.a/com.example.a.Main/0"
        val dragging = EditState(selectedTileId = childId, dragTarget = DragTarget.Index(1))
        val state = buildStartUiState(listOf(folder), labels, dragging, openFolderId = "f")
        assertEquals(childId, state.selectedTileId)
        assertEquals(childId, state.selectedTile?.tile?.id)
        // The preview moves the app to the end of the panel; the grid itself does not change.
        assertEquals(
            listOf("com.example.b", "com.example.a"),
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

    private val gaps = LauncherSettings(tileGaps = true)
    private val shownIds = setOf("weather", "a", "b")

    /** With gaps, the drag preview is exactly what the drop saves, and colors stay put meanwhile. */
    @Test
    fun gapsPreviewMatchesTheCommittedDrop() {
        val resting = buildStartUiState(stored, labels, EditState(selectedTileId = "b"), gaps)
        val dragging = EditState(selectedTileId = "b", dragTarget = DragTarget.Cell(TileCell(4, 2)))
        val preview = buildStartUiState(stored, labels, dragging, gaps)
        val committedStored = stored.withStartTileMoved("b", TileCell(4, 2), shownIds)
        val committed = buildStartUiState(committedStored, labels, EditState(selectedTileId = "b"), gaps)
        assertEquals(
            committed.tiles.associate { it.tile.id to it.placement.cell },
            preview.tiles.associate {
                it.tile.id to
                    it.placement.cell
            },
        )
        assertEquals(TileCell(4, 2), committed.tileOf("b")?.placement?.cell)
        assertEquals(resting.tiles.associate { it.tile.id to it.colorRole }, preview.tiles.associate { it.tile.id to it.colorRole })
    }

    /** Without gaps, saved cells are ignored: the grid is the packing of the stored order. */
    @Test
    fun withoutGapsSavedCellsAreIgnored() {
        val arranged = stored.withStartTileMoved("b", TileCell(4, 2), shownIds)
        val state = buildStartUiState(arranged, labels, EditState())
        assertEquals(packTiles(arranged.filter { it.id in shownIds }), state.tiles.map { it.placement })
    }

    /** A position in an order only moves apps inside the open folder; the grid ignores it. */
    @Test
    fun theGridIgnoresAnIndexTarget() {
        val resting = buildStartUiState(stored, labels, EditState(selectedTileId = "b"))
        val index = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTarget = DragTarget.Index(0)))
        assertEquals(resting.tiles, index.tiles)
        val restingGaps = buildStartUiState(stored, labels, EditState(selectedTileId = "b"), gaps)
        val indexWithGaps = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTarget = DragTarget.Index(0)), gaps)
        assertEquals(restingGaps.tiles, indexWithGaps.tiles)
    }
}
