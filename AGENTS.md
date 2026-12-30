# Working on Tessera

Guide for AI coding agents (and humans) working in this repository. Read it before changing
anything. User-facing docs are in [README.md](README.md); releasing is in [RELEASING.md](RELEASING.md).

## What Tessera is

An open-source Android home screen: the Windows Phone 8.1 *structure* (a resizable tile grid,
live tiles, an A–Z app list one swipe to the right) with a pure **Material You / Material 3
Expressive** look (wallpaper colors, expressive shapes, Material motion; no Windows-style flips
or tilt).

- Package `me.ax4w.tessera`, Apache-2.0, minSdk 31 (dynamic color), target/compile SDK 37
  (Android 17). Main test device: Pixel 11 Pro.
- F-Droid friendly: **no Google Play services, Firebase, analytics or proprietary libraries.**
  Location uses `LocationManager`, weather uses Open-Meteo (no API key, CC BY 4.0 credit in About).
- Privacy: nothing leaves the device except weather requests (and, with "Use current location", the rounded position
  that Android's own geocoder turns into a town name; the store text and README say so). No tracking, ever.

## Code style and quality

The rules for writing code are in **[CODE_STYLE.md](CODE_STYLE.md)**: read it before changing
anything. In short: clean code with KDoc on everything, no duplication, pure logic free of Android types
and unit-tested, strings in topic resource files, accessible and font-scale-2.0-proof UI, and the
formatting that `./gradlew spotlessCheck` enforces. Change a rule there, with its reason, rather than
working around it.

## Design

How things look, move and read is in **[DESIGN.md](DESIGN.md)**: read it before adding or changing
anything the user sees. In short: Windows Phone structure with a Material 3 Expressive look, every color
from the theme, colors shown rather than named, motion through `ExpressiveEffect`, few settings built
from the shared settings rows, and no jargon in the UI. Check a design in light and dark, with a color
theme, with glass tiles, at font scale 2.0 and with TalkBack.

## Layout

```
app/src/main/java/me/ax4w/tessera/
  TesseraApp.kt, AppContainer.kt   manual DI: one AppContainer with lazy repositories (no Hilt)
  MainActivity.kt                  HOME activity; onboarding gate; pager Start | App list
  home/        pager, page-swipe relay
  start/       start screen: grid, tiles, edit mode, faces (weather/notification/media/photo), pickers,
               folder face and inline folder panel
  tiles/       Tile model (sealed TileKind with stable serial names), packing, placement with gaps,
               the one-time 2x2-to-1x1 layout migration, shapes, colors, storage,
               folder operations (FolderOps: pure create/add/remove/ungroup/rename)
  live/        LiveSource framework: sources → TileFace lists → FaceStack (resting/cycling/badge)
  clock/       clock face rules (which tiles, lines per size, alarm), system clock/alarm broadcasts
  colorthemes/ color themes: palettes (built-in and custom), deriving every Material role, storage
  musiccolors/ colors from music: a playing cover's colors for the theme (the music wallpaper reads covers here too), fades
  lockscreen/  "Music wallpaper" (Experimental): the live wallpaper, its kept picture, where it is set, placement math
  motion/      expressive motion: intensity, per-effect switches, pure numbers, LocalExpressiveMotion
  applist/     A–Z list, search, jump grid, in-place app card, "Tessera" section (Weather, Widget),
               folder selection mode (checkbox rows, action bar, add-to-folder sheet)
  apps/        LauncherApps catalog, icon loading and generated duotone icons, default handlers
  iconpacks/   icon pack discovery, appfilter.xml parsing, icons picked for single apps, icon resolution order, settings sync
  weather/     Open-Meteo client/parsing, WorkManager refresh, location, cache, weather screen
  notifications/ listener service, filtering, access, restricted-settings hint
  media/       media sessions → cover on the playing app's tile
  calendar/    the next event for calendar tiles
  stats/       battery, storage and app usage for tiles
  photos/      MediaStore slideshow, photo source setting, permission handling
  widgets/     AppWidgetHost, widget slots, sizing, binding, cleanup, touch-stealing host view
  pinning/     "Add to home screen" requests (pin shortcut / pin widget): confirmation activity, handler
  settings/    DataStore settings, settings screens
  onboarding/  first-run flow (home role, optional permissions)
  ui/          theme, system bars/scrim, shared permission UI, helpers
baselineprofile/   macrobenchmark module that generates the baseline profile
fastlane/metadata/ store texts and images (F-Droid reads them)
```

Persistence: DataStore only (tile layout as one JSON document via kotlinx.serialization,
settings as Preferences). Layout decoding is **tolerant per tile**: unknown kinds are skipped,
never a reset. Any new field must have a default so old layouts keep loading; add a test.

## Build and verify

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME=/Users/alex/Workspaces/Dev/SDK/Android
./gradlew spotlessCheck assembleDebug lintDebug testDebugUnitTest --console=plain
tail -1 app/build/reports/lint-results-debug.txt   # baseline: "No issues found."
```

A change is done only when this passes with all tests green and lint at the baseline (new-version
hints from lint are fine to leave for a separate update). `./gradlew spotlessApply` fixes formatting.
Add unit tests for new pure logic. Release build: `./gradlew :app:assembleRelease` (signed, see below).

### Testing on the emulator

- AVD `Medium_Phone_API_37.0` (Google Play image) is the default test target; `adb` at
  `$ANDROID_HOME/platform-tools/adb`.
- AVD `AOSP_API_37` ("AOSP API 37 (no Google)", image `android-37.0;default;arm64-v8a`) is for
  occasional checks without Google services, a stand-in for GrapheneOS and other de-Googled systems.
  Start it with `emulator -avd AOSP_API_37 -port 5556`; while both run, target it with
  `ANDROID_SERIAL=emulator-5556` (or `adb -s`).
- After installing: `adb shell cmd role add-role-holder android.app.role.HOME me.ax4w.tessera`.
- Notification access: `adb shell cmd notification allow_listener me.ax4w.tessera/me.ax4w.tessera.notifications.TesseraNotificationListener`.
- Test SMS: `adb emu sms send 5551234 "text"`. GPS: `adb emu geo fix <lon> <lat>`.
- Photos: `adb push img.png /sdcard/DCIM/Camera/` then a `MEDIA_SCANNER_SCAN_FILE` broadcast.
- Long-press/drag: `adb shell input swipe x y x y 1000`, or `input motionevent DOWN/MOVE/UP`.
- Read app data: `adb shell run-as me.ax4w.tessera cat files/datastore/<file>`.
- ANR stacks: `adb shell dumpsys dropbox --print data_app_anr`.
- **Don't wipe the owner's emulator setup** (`pm clear`, uninstall) without asking. To test a
  fresh install, create a temporary user (`pm create-user`, `pm install-existing --user N`,
  `am switch-user N`) and remove it afterwards.
- The release build is signed with a different key than debug builds, so switching between
  them needs an uninstall.

## Known pitfalls

- Never use `graphicsLayer { shadowElevation }` on concave tile shapes: the platform's concave
  shadow tessellation hangs the render thread (ANR). Use Compose `Modifier.dropShadow`.
- The wallpaper blur (`ui/WindowBlur.kt`) lives on the window's dim layer. Never drop the blur flags
  while the radius is above 0: the system fades the layer out with its blur intact and can leave the
  wallpaper blurred until a force stop. Radius to 0 first, flags off a moment later.
- A tile's live-faces flow is keyed on what the sources read (id, kind, size, `photoSlideshow`, `clockFace`).
  If a source starts reading another tile field, add it to that `remember` key in `StartScreen`
  (`GridTile`). A folder's face flow depends on its children through `kind`.
- Folder children are tiles with derived ids (`FolderApp.tileId`: folder tile id + app key). They
  appear only in the open panel's `StartUiState.openFolder`, never in `StartUiState.tiles`; the view
  model resolves such ids with `findFolderChild` before treating an id as a grid tile.
- `SettingsRepository.settings` decodes every setting for each collector. Anything collected per tile takes the shared reading in
  `AppContainer.liveSource`: with the cold one, every return to the home screen decoded them hundreds of times on the main thread.
- An open panel is a pass after packing (`start/PanelLayout.kt`): every tile not entirely above the
  insertion row shifts by `PanelPlan.shift` in `TileGrid` (the panel height, plus `lift` when a taller
  neighbour starts above the row). Anything that maps pixels to grid tiles while a panel is
  open (drag start) must add `PanelPlan.shiftOf`; dragging a grid tile closes the panel, while dragging an app
  inside the panel keeps it open (its drag coordinates are the panel grid's, see `panelDragBounds`).
- The dragged tile is placed on its own layer (`placeRelativeWithLayer` in `TileGrid`) and moves by
  translation only. Never move it through layout or recompose it per pointer event: its blurred shadow then
  redraws every frame, which made a drag about ten times slower on a slowed emulator (benchmark for !2).
- Widgets swallow touches: `TesseraWidgetHostView` steals vertical drags (→ grid scroll) and clear
  horizontal drags (→ pager); long-press (→ edit + drag, one continuous gesture) is detected in
  Compose by `widgetLongPressDrag` (Initial pass, `start/WidgetGestures.kt`) because the View
  loses the finger when edit mode starts mid-gesture. Keep all of that working.
- "Close apps into their tiles" shows a picture of the tile on its own surface, drawn separately from the launcher's
  window. Colors from music and covers only catch up once the launcher is visible, so `TileSurface` draws it again
  after every launcher frame; drawn once, it flies in with the last song's colors.
- Media covers override notification faces and the badge while playing (`FaceStack.of`). Media sessions are
  followed only while someone collects `nowPlaying` (its `subscriptionCount`, 5 s grace): tiles and colors from music
  while the launcher is visible, the music wallpaper while it is set. From the callbacks' own data; a cover is scaled
  only when it changes. Never re-query sessions per callback. Skipping and connecting count as playing, and the next
  item's cover shows only once it settled (`nextCoverStep`: a link or a see-through picture waits up to 1 s for an
  opaque cover, an opaque one 200 ms), because Spotify sends stand-ins first (a link answering with a placeholder
  record, and for the lock screen an empty or placeholder picture).
- Home signal (`home/HomeSignal`, `HomeSignalEffect`): UI resets snap (no animation) when the user
  returns to the launcher from another task, and animate only when the launcher was already on screen
  (`isAlreadyOnHome`, Launcher3 style); never animate under the system's own home transition. Settings
  has its own task (`taskAffinity=""`, started with NEW_TASK|CLEAR_TASK) so going home from it is a
  normal app-to-home transition.
- Live cycling runs only while the launcher is at least STARTED; nothing may poll in the
  background (no wake locks, no timers). Weather: WorkManager hourly, plus on foreground if
  older than 30 minutes, both only while a Weather tile exists, and the worker skips data that is still fresh;
  location only while visible, cheapest first (a recent cached fix, then low power, GPS last).

## Git, commits and releases

- Branches: `dev` is where all work goes and what the owner tests daily; `main` holds what is released and is
  the default branch. Merge requests target `dev` (a CI job fails others). Only `dev` and `hotfix/…` branches (urgent
  fixes, merged back into `dev` right after) go to `main`. A change users notice adds its line to the next
  changelog in the same commit; the first one after a release bumps the version.
- Weekly release: the owner merges `dev` into `main` by hand; a schedule on `main` (Sundays 16:00) runs
  `scripts/weekly-release.sh`, which tags and so releases `main` if the app changed since the last tag (owner's decision,
  2026-12-27) and the checks of that commit on `main` passed; schedule and tag pipelines don't repeat them. So only merge into `main` what may ship, with the version raised and its changelog written.
  Merge requests go into `dev` Monday to Friday only; the weekend is for testing (owner's decision, 2026-12-27).
- Commit locally after each verified step, with a descriptive message (what and why). End
  commit messages with the attribution lines the harness asks for.
- **Never push, tag or create releases** unless the owner explicitly asks. Pushing a `vX.Y.Z` tag
  publishes a release automatically, so tags need the owner's go too. The remote is
  `git@gitlab.com:tessera-foss/tessera.git`.
- Release signing material (the keystore and its Gradle properties) lives outside the repo in the
  owner's home directory. **Never read, print, copy or commit it.** Without it, release builds are
  unsigned on purpose (F-Droid). CI signs tagged releases with the same key from protected CI/CD
  variables; see RELEASING.md. Never print or echo those variables.
- Merging an outside MR: check it first for anything malicious (build files, CI, dependencies, hidden
  characters, test code that does more than test: tag pipelines run the tests), keep the contributor's
  commit as theirs (`git merge --no-ff`, follow-ups as separate commits), add them to `CONTRIBUTORS.md`
  with the version it ships in, and credit them in that release's changelog.
- Distribution: Obtainium from GitLab releases. F-Droid main repo from 2027-02-21: the merge request
  was closed until Tessera has 3 months of public development (inclusion policy, quality point 6),
  the recipe is ready (reproducible). IzzyOnDroid is out: its policy rejects apps written with
  generative AI. See RELEASING.md (local, git-ignored) for the release routine and F-Droid details.
- F-Droid ships our own signed APK only if its build of the tag is **identical apart from the
  signature** (reproducible build, verified for 0.10.1); otherwise that version never appears there.
  Never put build times, host names or absolute paths into the APK, never post-process it, keep
  dependency versions pinned, and never move or delete a `vX.Y.Z` tag; every tag needs a published
  release. After changing the build setup (Gradle, AGP, Kotlin, JDK, CI image), the owner reruns
  the reproducibility check in RELEASING.md.

## Working with subagents

- Larger milestones may be delegated to subagents in isolated git worktrees. Worktrees can be
  created from a stale `origin/main`: the first step in every worktree must be
  `git reset --hard dev` and a check of the expected commit hash.
- Subagents never touch the emulator or a device; the lead verifies on the emulator after
  merging (`git merge --no-ff`), then removes the worktree and branch.
- Report caveats honestly: what was verified on a device, what only compiles.

## Product decisions to respect

- Settings main list (`SettingsGroup`, `SettingsPage`): a search field, then four headed groups. Look: Colors (with
  the page "Colors from music"), Background, Icons, Animations (with the page "Effects"). Home screen: Tiles, Start screen
  buttons, App list. On your tiles: Notifications, Live tiles, Weather. Tessera: Backup, Experimental, About. Sorted by what
  users think of, not by code area. The owner wants short pages: a topic that grows gets a page below it.
- Settings search (`settings/SettingsSearch.kt` pure, `SettingsIndex.kt` the list): fuzzy (typos, left out letters, cut
  short words) over titles, summaries and keywords (`strings_settings_search.xml`, never shown). **A new setting needs an entry
  in `SETTINGS_INDEX`**, with `dependsOn` if another one has to be set for it to show: the result then points at that one.
  A result opens its page, scrolls to the row and lights it up (`LocalFoundSetting`); back returns to the results.
- Edit mode's toolbar (`start/TileToolbar.kt`): one floating toolbar for every tile, right below the selected tile, else upright
  beside it, else above it, and never in the top quarter of the screen while below, for the thumb on tall phones
  (`start/ToolbarSpot.kt`), with Resize, Shape ("Choose widget" on a widget slot, "Remove from
  folder" on a folder's app), Unpin, "Tile color" (not on widgets) and "Tile options". No buttons on the tile itself. It hides
  during a drag. Tapping the selected tile, empty space or back leaves edit mode.
- A single tile's color (`Tile.color`, `TileColorChoice`, `start/TileColorMenu.kt`; kept on `FolderApp`): the theme's, one of the
  user's own colors by its number, or the app's. It wins over the color settings; null, or a color that was removed, follows them.
- Richer live tiles, each a switch, all off by default. Notifications (with Previews): sender photos, several messages on wide and
  large tiles, pictures. The listener reads photos, pictures and progress only while a setting wants them (`NotificationExtras`).
  Live tiles: music buttons, as many as the tile has room for and none on small tiles (a cover paused while the launcher is visible keeps its play button, `MediaSessionRepository.paused`;
  colors and wallpaper from music still see only what plays) and the calendar (date and next event, `calendar/`).
  Experimental, as they depend on what other apps and the phone hand out: live progress (ongoing notifications), people tiles (a pinned chat's
  tile shows the notifications with its shortcut id), battery and storage on the Settings app and screen time (usage access),
  both in `stats/`. No steps (owner of this fork, 2026-12-30). Everything is read only while the launcher is visible.
- Weather is Tessera's only own tile; clock, music and photos are the user's own app tiles,
  which become live (cover while playing, photo slideshow on gallery apps, time on clock apps).
- Tapping the Weather tile opens the weather screen (`weather/WeatherActivity`, own task like settings):
  two overlapping Material shapes (current weather in one that suits the sky, `heroShape`; today's high/low
  in a 4-sided cookie), a forecast card (24 hours,
  7 days collapsed under a tappable heading each time the screen opens, chance of rain from 10 %), details (wind, humidity, UV, rain today, sunrise, sunset; each left out if
  the data lacks it) and the place, in the launcher's theme; pull to refresh, gear to the weather settings. While the
  tile shows a prompt (no location, no permission) it opens the settings instead.
- Clock face (`clock/`, `live/ClockLiveSource.kt`, `start/ClockFaces.kt`): the default clock app's tile
  (`DefaultHandlers.clockIntent`, SHOW_ALARMS) rests on the time in place of its icon: time alone on
  small, plus the date on medium, plus the next alarm (within a week, weekday if not today) on wide and
  large. Big digits drop AM/PM. With 2 tiles per row a wide rounded-square clock uses slightly smaller
  text and a narrower centered row to leave more space at both sides.
  Per tile, "Show the icon"/"Show the time" in "Tile options"
  (`Tile.clockFace`, null = automatic: on for the default clock app, off for other clock apps; kept on
  `FolderApp` like `photoSlideshow`). No global setting. `ClockRepository` listens to TIME_TICK, time,
  zone and next-alarm broadcasts only while a clock tile is collected (so only while the launcher is
  visible) and drops its last reading on stop. `HandlerApps`/`HandlerInfo` (apps/) serve both the
  gallery and the clock app lookups and the per-tile "on for the default handler" rule.
- App tiles' "Tile options" menu (in edit mode's toolbar): Rename, "Add to folder" (on the grid), "Choose shortcuts" (large), the photo
  switch (gallery apps) and the clock switch (clock apps). Per-tile choices go through
  `StartViewModel.editAppTile` (grid tile or folder child).
- "Theme app icons" (key `theme_all_app_icons`, on by default) tints icons: the app's own
  monochrome glyph, else a generated duotone mask. Off shows every app's full-color icon. Tiles and
  list rows use the same icons. A third-party icon pack (setting "Icon pack", discovered through the
  common launcher intents, `appfilter.xml`) wins per app: tinted (duotone mask) while themed, in its
  own colors otherwise; uncovered apps follow the order pack, own glyph, duotone (themed) or colored
  icon (unthemed) in `iconpacks/IconSource`. Pack iconback/iconmask/iconupon and dynamic calendar
  icons are not supported. A pack that gets uninstalled resets the choice to none.
- Work and cloned apps (issue #13, `apps/ProfileMark.kt`): apps and pinned shortcuts of a work profile get a briefcase in
  their icon's bottom end corner, cloned apps two sheets (`ui/components/ProfileBadge.kt`), drawn by Tessera over every icon
  style (themed, pack, colored), in the list, on tiles, in folders and in the settings lists. Not on a small folder
  tile (its count is there) nor on shortcut buttons (the app is marked already). Android 15+ tells the profile's type;
  before, any second profile counts as work. No setting. Private space isn't supported: its apps are never listed
  (that needs `ACCESS_HIDDEN_PROFILES`, and a locked section of their own rather than a place in the normal list).
- Icons for single apps (Icons → Icon pack → "App icons", below the packs, issue #10, key `app_icons`, `iconpacks/ChosenIcons`): a list of
  every app and pinned shortcut (web apps are often such shortcuts; `IconTarget`), sorted together, with the
  icon it shows and a search on top that works like the app list's; tapping one opens a sheet with all icons of an installed pack (its
  `drawable.xml`, then what only its `appfilter.xml` names; never look all names up as resources: each lookup
  searches the whole pack, which took ages with the 15,000 icons of Arcticons), a search over their drawable names and, with several
  packs, a chip per pack. Any installed pack will do, also with "Icon pack" on None. One icon per `LaunchKey` (app or shortcut), stored
  as pack and drawable name; it wins over the selected pack and is themed the same way, and the sheet shows it
  like that. While its pack is gone the app shows its usual icon, and the choice stays stored.
- Notification previews: Previews / Count only / Off; silent, ongoing and summary notifications
  are skipped; sensitive ones show the sender only; message slides are text-only unless sender photos or pictures are on.
- Badge position (Notifications → "Notification badge position", `BadgeCorner`, key `badge_corner`, top end by default,
  hidden while notifications are off; outside contribution, !4): one corner for every tile. The badge sits on the
  shape's own outline in that corner (`BadgeAnchors`). In a bottom corner the tile's name moves beside the badge,
  or gets shorter, while there is one (`BadgeRoom`), so the count never covers it.
- Widget slots: pin "Widget" from the app list's Tessera section any number of times, then
  "Choose widget" in edit mode.
- Folders (`TileKind.Folder`, serial name `"folder"`): created Niagara-style from the app list, never
  by dragging. The round button at the list's bottom-right starts selection mode; "New folder" (name
  dialog) appends a medium folder tile at the end of the grid, "Add to folder" uses a sheet of
  existing folders. An app or shortcut tile's "Tile options" has "Add to folder" too (`AddToFolderDialog`):
  into an existing folder, or a new one that takes the tile's id, place, size and shape. Chosen apps that
  are pinned move into the folder (an app lives in one place: a
  grid tile or one folder). Children are apps and pinned shortcuts (small or medium), no nesting, no Weather/Widget.
  Face: mini grid of the children's icons (2x2 on medium/wide, 3x3 on large, first icon plus count
  on small); label is the folder name; the badge is the sum of the children's notification counts.
  Message previews and media covers of children are deliberately not shown on the folder.
  Tapping opens an inline panel right below the folder's row that pushes everything below it down;
  a taller neighbour reaching past that row (a large tile or widget beside the folder) moves down
  with the rest, as one piece, leaving a gap beside the folder while it is open. It closes on outside tap, scroll drag, back, home and launch, one at a time.
  Edit mode: a folder has Rename and Ungroup in the toolbar's menu; an app in the
  open panel can be unpinned or removed from the folder, and reordered by dragging within the panel (the
  drag is clamped to the panel, never leaves it; Move earlier/later actions work too). A folder emptied by removals disappears,
  uninstalled apps are hidden (not deleted) like app tiles. The options card of an app inside a
  folder shows "In folder X" and "Remove from folder".
- Pin requests from other apps (`ACTION_CONFIRM_PIN_SHORTCUT` / `_APPWIDGET`, `pinning/`): a pinned
  shortcut becomes a `TileKind.Shortcut` (serial name `"shortcut"`: package, shortcut id, user serial,
  label at pin time) appended like a pinned app; it has no live faces, and is
  hidden (not deleted) while the platform no longer reports it enabled (`launchableShortcuts`). Its icon
  follows the "Theme app icons" rules through `IconSubject.Shortcut` (duotone while themed); an icon pack never covers
  it on its own, but the user can pick an icon for it like for an app. It goes into
  folders like an app (issue #9: web apps are often such shortcuts; `FolderApp.kind`), only from its tile, as it
  isn't in the app list. Taken out again it always returns to the grid, as nothing else lists it. A pinned
  widget fills a new widget slot, bound to an id from Tessera's own host.
- Renaming apps: one name per app (`AppKey`, so per profile) in the setting `app_names` (JSON array,
  tolerant per entry, `apps/AppNames.kt`). `AppRepository.apps` applies it (`AppEntry.label` is the shown
  name, `originalLabel` the app's own) and sorts by it, so the list, tiles, folders and every other
  screen follow. Search matches both names (`ListEntry.searchAlias`). A blank name, or the app's own,
  removes the entry. Renamed from the open card's pencil button (beside the close chevron, not a fifth
  card button: three in a row break words at font scale 2.0) and from an app tile's "Tile options" menu in
  edit mode (also inside a folder), through the shared `AppNameDialog`. That menu now always exists on
  app tiles, so the gallery tile's photo switch lives there too. Pinned shortcut tiles can't be renamed.
- Every tile the user adds (pinned app, shortcut, Weather, widget slot, new folder) gets a random shape
  among those its size allows (`randomShape`); starter tiles keep their defaults. The shape is stored
  like a picked one and can be changed in edit mode. Folder children have no shape of their own.
- App list: pulling the list down while it is already at the top focuses search and opens the keyboard
  (`applist/PullToSearch.kt`; drags only, once per gesture, never flings).
- Letter slider (App list page, "Letter slider", on by default; asked for as Niagara's "app slider"): a strip
  of the sections that have entries, packed and centered down the list's end edge (`applist/LetterSlider.kt`),
  beside the list rather than over it, kept above the round folder button. The touch area is the whole edge
  beside the list (above the letters picks the first, below the last); the letters stay compact. Touch and slide: the list jumps live to the
  letter under the thumb (with a segment tick), a bubble beside the thumb shows it; the slider consumes the
  whole gesture (no list scroll, no page swipe). Hidden while searching or choosing apps for a folder; search,
  pull to search and the jump grid stay. Letters shrink to fit their slot (font scale 2.0); screen readers
  get one adjustable element. Expressive effect `LetterSlider`: letters bulge out in a wave around the thumb.
- Expressive motion (Animations page, "Expressive motion" switch on top, on by default since 0.10.0; the stored key wins,
  so users who switched it off keep it off): springier, bouncier animations
  on top of the standard Material motion scheme. One "Bounciness" slider (Gentle, Lively, Bouncy, Wild:
  `MotionIntensity`, damping and size of every effect) and, on the page "Effects", one switch per effect (`ExpressiveEffect`:
  live tiles grow a little while one face gives way to the next, back to rest size once it shows, and faces pop in; folders spring open and their apps
  pop in; the app list stretches under a pull to search, which pops the search field; tiles squish on
  press and bounce into place; tiles spring in as a wave when the start screen comes back into view,
  `start/HomeEntrance.kt`: armed on stop, played once the system finished animating the launcher in (`home/EnterAnimationSignal`,
  `onEnterAnimationComplete`, or 200 ms after start, whichever is first: starting on start hid it under the
  closing app, waiting for the whole animation felt late), so unlock, return from an app or settings, and
  screen on alike; outward ring by ring from the tile an app opened from or closes into, which settles from
  its grown size); "Opening apps" (`OpenApps`, `start/HomeMotion.kt`, the one opt-in effect: `onByDefault = false`,
  stored in `expressive_motion_on`, because it delays every launch): before an app or shortcut opens from
  a tile, the other tiles shrink and fade ring by ring while it grows, and only then does the launch start
  ("Delay before an app opens", a slider under the switch while it is on: 0.1 to 0.5 s in 0.1 s steps,
  default 0.2 s, key `open_apps_delay_ms`; the exit's own timeline `LAUNCH_EXIT_TOTAL_MS` is stretched to fit, `launchExitTimeline`), since Android 17 won't let a launcher animate the app window; the
  tiles stay gone until stop, and come back on resume or after 1 s if nothing covered the launcher.
  `HomeMotion` ties both to the lifecycle. Both live in the tile's own layer, inside its launch anchor, and the picture for
  "Close apps into their tiles" is recorded inside that layer, so both still see the tile at rest. Effects read `expressiveIntensity(effect)` (null = standard motion, also
  when system animations are off). New effects go into that enum, never as separate settings.
- Color themes (Colors → "Use wallpaper colors", on by default): off draws a `colorthemes/` theme
  instead of the dynamic scheme, in `TesseraTheme` only. Built-ins (`BuiltInColorTheme`, ids persisted)
  are MIT palettes plus our own Monochrome (black, greys and white only, errors and badges included; a test
  keeps it grey), each with a light and a dark flavor that follow the Theme setting; users can copy any
  theme into a custom one (both variants) and edit its seven colors in the editor's HSV/hex picker.
  A custom theme can also start from one picked color or a photo's main colors (system photo picker, no
  permission; `colorthemes/SeedColors.kt`): the seeds become the three tile colors (missing ones are the
  first hue turned ±60°, grey seeds give greys), background and text are tinted with the first hue, and
  the editor opens on the result. Only Tessera changes; unlike wallpaper colors it doesn't follow the wallpaper.
  Every Material role is derived from those seven (`deriveScheme`), with on-colors nudged to 4.5:1, so
  any palette stays legible. Custom themes are one JSON string in settings (tolerant per theme and per
  color). A color theme can't reach the system, other apps or their widgets; the theme list's info
  tooltip says so. No new third-party dependency: the color math is our own.
- Shortcuts on large tiles (Tiles page, "Shortcuts on large tiles", on by default): a large app tile
  shows its app's shortcuts (manifest and dynamic, `AppShortcuts.load` without a limit) as round buttons
  along the bottom of its face area (`start/TileShortcuts.kt`, `TileShortcutRow`), as many as fit, in
  the app's order; the face and text live faces reserve `StartDimens.ShortcutReserve` above them, photos
  and covers still fill the tile. Icons follow "Theme app icons" through `FittedShortcutIcon`, unless
  "Theme shortcut icons" (`themeTileShortcuts`, on by default, shown only while both apply) is off, which
  keeps the buttons in their own colors (`IconSubject.Shortcut.followTheme`) so contacts can be told
  apart; pinned shortcut tiles always follow "Theme app icons". A quick
  tap launches; a hold falls through to the tile (edit mode, drag), so the buttons never use
  `clickable`. Per tile, the toolbar's menu ("Tile options", which also takes a gallery app's
  photo switch) has "Choose shortcuts": a switch for the tile's buttons (`Tile.showShortcuts`) and a
  checklist stored as the *unchecked* ids (`Tile.hiddenShortcuts`), so shortcuts an app adds later
  (recent contacts) appear on their own. Screen readers get each shown shortcut as a custom action.
- Glass tiles (Background page, `glassTiles`, key `glass_tiles`, off by default, only with the wallpaper background): tiles
  and the open folder's panel at `GLASS_TILE_ALPHA`. Frosted glass is Glass plus "Blur wallpaper", the way Android's own
  shade blurs. A per-tile frosted look was tried and dropped (2026-12-16): real per-shape blur needs the blocked hidden
  `BackgroundBlurDrawable` (rounded rectangles only), and faking it (grain, then a milky veil with sheen and a light
  edge) looked dirty or like iOS/Fluent rather than Material.
- Colors from music (Colors → "Colors from music", issue #8; keys `music_colors` off by default, `music_tile_colors` on, shown only
  while the main switch is on; needs notification access): while something plays, the launcher (start screen, app
  list, folders; never Settings, the weather screen or the theme editor) takes the cover's main colors
  (`SeedColors.fromPixels`/`palette`, passed to `TesseraTheme` as `musicColors`). Nothing is stored, so the usual
  look comes back on its own, 1 s after playback stops (so skipping a song doesn't flash). The launcher draws no
  music background of its own (owner's decision, 2026-12-18): showing the cover behind the tiles is the music
  wallpaper's job (Experimental), since a launcher background flashes the normal wallpaper on the way home from an
  app. Its earlier versions (a glow of the cover colors, e794cdd; the blurred cover, ca66e1f; Mosaic, Hills and
  Material shapes, 1465f06) are in git history. Never the system wallpaper (can't be restored, recolors the whole
  phone). Covers give their
  own colors only: a mostly black-and-white picture is grey (`SeedColors.fromPixels`, under 3 % colorful pixels),
  and a cover with fewer than three colors gets shades of its first hue (`palette(shadeMissing = true)`), never
  the invented ±60° hues a theme from one picked color gets. New songs fade in
  (`MUSIC_LOOK_FADE_MS`) once the launcher has been resumed for `MUSIC_LOOK_SETTLE_MS`; changes found on the way
  home snap. For colors from music, covers are read only while the launcher is visible (the repository collects
  `nowPlaying` only while the setting is on and the launcher collects it), once per song, at 96 px. The music
  wallpaper is the one exception: it follows the music while it exists, hidden too (owner's decision, 2026-12-18),
  so it never shows the last song for a moment when it comes into view; still event-driven (session callbacks),
  never polling, one cover read per song, up to `MUSIC_COVER_SIDE` (640 px).
- Tile color (Colors page, `TileColorMode`, key `tile_color_mode`, first outside contribution, !1): "Mixed"
  (default, the neighbor-aware mix of `assignColorRoles`) or one of the three tile colors for every tile,
  the apps in an open folder and the start buttons. The choices are swatches in the current
  theme (`settings/TileColorSwatch.kt`), named like the color theme editor's slots for screen readers and
  the stacked rows at large font sizes; the supporting text says what the chosen one does.
- Tile gaps (Tiles page, "Keep tiles where you drop them", `tileGaps`, key `tile_gaps`, off by default;
  second outside contribution, !2). The grid is 1x1: every tile may start on any cell, so small tiles line
  up in rows and the next tiles follow a row of them directly, as on Windows 10 Mobile. Off packs the tiles in
  their stored order (`packTiles`: each takes the first free spot from the top, so later tiles fill holes,
  never above a full-width tile); on, each tile keeps the cell it was dropped on (`Tile.startCell`,
  `tiles/StartTilePlacement.kt`). Both modes drop a tile on a cell (`DragTarget.Cell`): a lone tile in the
  way swaps into the dropped tile's old spot if it fits, or trades places with it if it has the same size
  (a nudge toward a neighbor swaps them); several tiles in the way of a move along the row change sides with it
  (a medium tile goes between the columns of a block of four small ones, `slidBlockOrder`, with gaps `sidestep`); otherwise the tiles in the way move down together, in their order,
  below the dropped tile and push what they land on further down. Fully empty rows go, and a drop lands at
  most one row below the other tiles. Without gaps the result's reading order is packed again
  (`packedOrderAfterDrop`), so a wide tile dropped on a row of small tiles goes above the row. Only apps in
  an open folder move by position (`DragTarget.Index`). The drag previews live; there is no drop outline.
  Without saved cells the grid starts from the packing; new tiles, tiles that were hidden and apps taken
  out of a folder go below the arranged ones (their old cells are forgotten, so they never push aside tiles
  placed since); an ungrouped folder's first app takes the folder's cell. A move with gaps stores the tiles
  in reading order; switching gaps off forgets every cell, so switching back starts from what is on screen.
  Without gaps a drop changes the list order of the tiles it moved only, so tiles that filled a hole stay put.
  The drop target keeps its cell until the tile is clearly past it (`GridMetrics.dropCell`), so a nudge
  doesn't flicker. A medium or bigger tile dropped half onto others of that kind lines up with them (`linedUp`, at most one
  cell away), or one cell off would push nearly every tile. Without gaps, if packing pulls the dropped tile into a hole
  elsewhere, the order that keeps it nearest to the finger is used (`nearestOrder`). A drop in the tile's own row without
  gaps inserts it: the tiles between slide over (`slidOrder`; owner's decision, 2026-12-26); swapping is for other rows and gaps. Layouts from the old 2x2 grid (no `gridVersion` in `TileLayout`, also old backups) are
  reordered once by `StartViewModel` after the app list loads, into the reading order of their old placement
  of the *shown* tiles (`tiles/GridMigration.kt`; hidden tiles keep their list place), and are not shown
  before that; the result looks the same on the 1x1 grid wherever the old rows had no gaps.
- Tiles per row (Tiles page, `TilesPerRow`, key `tiles_per_row`, outside contribution, !5): 2, 3 (default) or 4 medium tiles
  side by side. Tiles keep their size names, so the grid has 4, 6 or 8 columns. With 2 the count badges grow with the
  tiles, without a setting. With gaps, moving a tile at one count stores the arrangement for that count: going back
  to another one starts from it. Widgets keep their tile size, so at 4 one can get smaller than it asks for.
- Start screen buttons (own page): Settings and "All apps" show by default, Search is optional (off) and opens the keyboard once
  the app list settles, independently of "Open keyboard for search". "Buttons beside tiles" (off, only with 2 tiles per row)
  puts them in a column beside the grid, which scrolls with it. Settings stays reachable by touching and holding empty
  space, the app list by swiping.
- App launches pass a clip-reveal from the tile (`ui/LaunchAnchor.kt`) for systems that honor it. Android 17
  (checked on the API 37 emulator) drops a non-system launcher's launch animation for new tasks (AOSP
  `Transition.shouldApplyAnimOptionsToTask` needs the hidden `overrideTaskTransition`), so an "opening
  animation" setting can't work there; the attempt is parked on the local branch `launch-animation-choice`.
- Settings > About > "What's new" shows the store changelogs (fastlane `changelogs/<versionCode>.txt`),
  bundled as assets by the `bundleChangelogs` task with `fastlane/changelog-versions.properties` for
  the version names: one text for the store, the release page and the app. Every release adds both.
- Units °C/°F (default °C), no "follow system". The scale also picks the wind unit (km/h or mph), no setting of its own.
- Settings → "Experimental" holds features that depend on undocumented system behavior, each off by
  default. First: "Close apps into their tiles" (`closeAppsIntoTiles`): Launcher3's recents (Pixel and
  AOSP Quickstep, also when a third-party launcher is home) puts a `GestureNavContract` into the home
  intent on swipe home; Tessera answers with the app's tile (exact activity, else same package, else the
  folder holding it; `start/CloseTarget.kt`). Current recents slides the window away and lands only the
  launcher's *surface*, so the answer includes a `SurfaceView` showing the tile's recorded picture
  (`start/CloseIntoTile.kt`); the tile hides meanwhile and comes back on the finish callback or after a
  1.5 s timeout. The answer must be sent synchronously in `onNewIntent` (through `ClosingAppRelay`): an
  answer a frame later is ignored. Tile bounds are predicted for the home state (pager on the start page,
  scrolled to the top) and must not be clipped to the window. Not gated by Android version (the contract
  exists since API 30); on systems whose recents never ask, nothing happens.
  Second: "Music wallpaper" (`lockscreen/`, Android 14+ only, hidden before: older versions don't tell a live
  wallpaper where it is set). Tessera's live wallpaper (`LockScreenWallpaperService`): the user's picture, and while
  music plays (any player, independent of "Colors from music", needs notification access) the cover, blurred and a
  little more colorful, filling the screen under a light shade at the top and bottom (`LockScreenScene`); blurred
  that much the cover's resolution doesn't matter. Its row on Experimental leads to its own page
  (`SettingsPage.LockScreenMusic`, `settings/LockScreenMusicSettings.kt`): "Your picture" (system photo picker, no
  permission; kept in Tessera's files at the upright screen's size, `PictureFit.keptSize`; the first time it then
  opens the system preview), "Where it shows" (lock, home or both, read from `getWallpaperInfo(FLAG_LOCK/FLAG_SYSTEM)`,
  `WallpaperPlaces`; touching it opens the preview again to add a screen, as apps can't set a live wallpaper or limit
  the preview's choices. The preview never takes a screen away, as it won't leave one without a wallpaper: on both,
  the row says to set another wallpaper on the other screen and opens the system's wallpaper picker), "Turn off" (the system's wallpaper picker: no stored switch, the system says whether it is set),
  notification access, "Show the cover" (`lock_screen_cover_screens`, `CoverScreens`: Off, Lock, Home or Both; off by
  default: the lock screen's media player shows the cover already. Set on both screens it is one wallpaper, which
  tells them apart by the keyguard: screen off, screen on and unlock broadcasts while it exists, registered exported
  because Android 17 doesn't deliver the unlock otherwise; both looks of a song are drawn ahead, so the cover goes in a
  quick 200 ms fade on unlock) and "Cover position" (`lock_screen_cover_height`, percent from top to bottom, default 70; no
  left/right, the lock screen is centered). The sharp cover is screen-wide, its top and bottom fading into its own
  blur (a smaller one fading into the glow pools looked cheap). It follows the music while hidden too (see Colors
  from music). On the lock screen alone it reports the colors it shows, so the clock stays readable; on the home screen it reports the
  picture's colors only (`Engine.getWallpaperFlags`), so Material You, built from the home wallpaper, never follows
  the music (each change would make apps start over). Its look (blur, color boost, shade) is `lockscreen/CoverBlur`.
  Making the
  system's colors follow the music through the home wallpaper was tried (branch `live-wallpaper-spike`) and
  dropped: Android applies a live wallpaper's colors only on screen off, if at all.
- The home screen never rotates on phones (and a foldable's cover screen): `MainActivity` is locked to
  portrait. Android 16+ ignores that on large screens (tablets, a foldable's inner screen), which follow
  the system's auto-rotate switch. No in-app rotation setting: apps can't lock large screens, and the
  system's per-app "App default" aspect ratio only letterboxes the launcher.
- Floating search (Start screen buttons, `HomeSearch`, key `home_search`, off by default): a bar, or a round button on the left or
  right, at the bottom of the home screen. It slides away while scrolling down and turns into the app list's own field during the
  swipe (`applist/HomeSearchBar.kt`), which is at the bottom while anything floats and at the top otherwise. Opened from it, search
  offers apps only, no web search. Its look (Colors: grey, frosted color, solid color) is translucency, not a real blur.
- App list icon colors (App list): theme, up to five own colors down the list, or each app's color (`ListIconStyle`).
  "Solid colors" (Colors) makes tiles opaque despite glass and puts app list icons on filled circles.
- Resizing by the handles on a selected tile is instant, without springs. "Add apps to home screen" (Tiles page and
  first run) pins several apps at once.
