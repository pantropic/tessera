# Design guidelines

How Tessera should look, move and read. For anyone designing a feature or reviewing one.
The rules for writing the code are in [CODE_STYLE.md](CODE_STYLE.md); decisions about single features
(folders, the clock face, the weather screen …) are under "Product decisions" in [DEVELOPMENT.md](DEVELOPMENT.md).
This file covers what holds for all of them.

## The idea

- **Windows Phone 8.1 structure, Material 3 Expressive look.** Borrow the layout and the behavior: the
  resizable tile grid, live tiles, the A–Z list one swipe away. Never borrow the visuals: no tile flips,
  no tilt on press, no Metro typography, no flat squares as the only shape.
- **It's a home screen.** It's seen a hundred times a day, so it should be fast, calm and readable at a
  glance. Opening an app quickly beats any decoration. The only effect that delays a launch ("Opening
  apps") is off by default for that reason.

## Color

- **Every color comes from the theme**, `MaterialTheme.colorScheme`. There are no hard-coded colors
  outside `colorthemes/`, and it should stay that way. The same screen has to work with wallpaper colors
  and with every color theme, in light and in dark.
- **Content on a color uses its matching on-color:** `onPrimaryContainer` on `primaryContainer`, and so on.
  Tiles use these pairs through `TileColorRole`.
- **Show colors, don't name them.** Users never see Material role names like "Primary" or "Tertiary".
  When a choice is about color, show the color (`settings/TileColorSwatch.kt`). Where a name is needed,
  for screen readers or a list row, use the color theme editor's names: Accent, Second tile color,
  Third tile color.
- **Color is never the only signal.** A selected option also gets a checkmark, a radio button, a ring
  or a change of shape.
- **The wallpaper is part of the screen.** Anything drawn on the start screen has to stay readable with
  glass tiles on and no dim.

## Shape

- **Expressive shapes are part of the look.** Tiles can be any `TileShape` that fits their size. Tiles
  the user adds get a random shape from those.
- **Surfaces are rounded.** Settings sections are cards with 24 dp corners. New surfaces use Material 3
  shapes, never sharp corners.
- **Shadows** use `Modifier.dropShadow`. Never use `graphicsLayer { shadowElevation }` on a tile shape:
  concave shapes hang the render thread (see "Known pitfalls" in DEVELOPMENT.md).

## Motion

- **Material's motion scheme is the base** (`MaterialTheme.motionScheme`). Expressive extras go on top:
  each one is an entry in `ExpressiveEffect` and reads `expressiveIntensity(effect)`. When that is null
  (the effect is switched off, or system animations are off), the standard motion plays. A new effect
  is a new enum entry, never a separate setting.
- **Snap when coming back, animate when already there.** The start screen snaps back when the user
  returns from another app, and animates only when they were already on it (`home/HomeSignal`).
- **Nothing moves while it can't be seen.** Animations and live tiles stop below STARTED.

## Words

- **Sentence case, short and friendly, in the user's words.** No Android or Material terms in the UI:
  not "container", "role", "intent" or "widget host".
- **Supporting text says what a choice does**, not how it works: "Tiles next to each other get
  different colors", not "Uses the neighbor-aware role assignment".
- **US spelling**, like the rest of the app ("color", "neighbor").

## Settings

- **Fewer settings.** A good default beats an option. Ask where a choice really belongs before adding a
  global setting:
  - per tile: in edit mode's "Tile options";
  - an animation: in `ExpressiveEffect`;
  - something that depends on undocumented system behavior: under "Experimental", off by default.
- **Never change the look of existing users.** A new setting defaults to how Tessera looked before it,
  unless the owner decides otherwise. Once a user has stored a choice, it wins over a new default.
- **Every setting can be found.** It gets an entry in `settings/SettingsIndex.kt`, with other words people may type for
  it. Pages stay short: a topic that grows gets a page below it.
- **Use the building blocks** in `settings/SettingsComponents.kt` instead of new row styles:
  - `SettingsSection` for groups of rows;
  - `SwitchSettingItem` for on and off;
  - `SingleChoiceSettingItem` for two to five short options, which shows segmented buttons and becomes
    a list of radio rows from font scale 1.5. A visual choice passes a `glyph`, such as a swatch, and
    keeps its `label` as the spoken name;
  - `SliderSettingItem` for a number;
  - `NavigationSettingItem` for a link to another page.

## Layout and accessibility

The rules are in CODE_STYLE.md ("Resources and accessibility"): font scale 2.0, right-to-left, a name
for every control. In practice that means:

- **Leave room for text to grow.** No fixed heights around text. Never put three buttons side by side
  on a card: at font scale 2.0 their words break.
- **Touch targets are at least 48 dp**, like the stacked choice rows.
- **Screen readers get one clear name per control,** and every edit-mode action also exists as a
  custom accessibility action.
- **Phones stay in portrait.** Large screens rotate with the system setting, so layouts must not
  assume portrait there.

## Lessons from reviews

Things reviews keep catching, each with the case it came from. Check your change against them before
asking for a review.

- **A name has to be true.** "Random" for the tile color mix was wrong: the mix is fixed, and it keeps
  neighbors apart. It's "Mixed" now. If a label needs an explanation to be correct, it's the wrong label.
- **Show the thing, not its technical name.** The first version of "Tile color" offered "Primary,
  Secondary, Tertiary". Nobody can tell which color that is, especially with wallpaper colors. It shows
  swatches now. The same goes for shapes, sizes and icons: if users choose a look, they should see it.
- **When the controls are pictures, words explain them.** A row of swatches says nothing about what
  happens. The supporting text under the title does ("Accent on every tile and the buttons below
  them").
- **Use the same name for the same thing everywhere.** The tile colors are called Accent, Second tile
  color and Third tile color in the color theme editor, so the tile color setting uses those names too.
- **Fix what you put into a shared component, don't weaken the component.** To fit four text options,
  a `compact` flag on `SingleChoiceSettingItem` dropped the checkmark, so selection showed by color
  alone, and let labels wrap, so words broke in the middle. Shorten the labels, show a picture, or give
  the component a real new ability (like `glyph`) that keeps it working for every screen that uses it.
- **Test just below the point where a layout switches.** Segmented choices turn into a list from font
  scale 1.5, so 1.3 to 1.49 on a narrow phone is where they're most cramped. "Font scale 2.0" alone
  misses that.
- **Update everything that describes what you changed:**
  - the page summary on the main settings screen (the Tiles page summary didn't mention color);
  - supporting text;
  - the feature's entry under "Product decisions" in DEVELOPMENT.md;
  - at release, the changelog.

  The code side of this (comments a change makes stale, tests that only repeat existing ones) is in
  CODE_STYLE.md.

## Before calling a design done

Look at it:
- in light and in dark;
- with wallpaper colors and with a color theme;
- with glass tiles on;
- at font scale 2.0, on a narrow phone;
- with TalkBack.

If one of these breaks, the design isn't done.
