<p align="center"><img src="fastlane/metadata/android/en-US/images/icon.png" alt="" width="96"></p>

<h1 align="center">Tessera</h1>

<p align="center">A home screen built from live tiles. A free and open-source launcher for Android.</p>

Resize the tiles, shape them, group them into folders, and keep an alphabetical app list one swipe
away. Everything is styled in Material You: colors come from your wallpaper, and the look follows
Android's own design.

<p align="center">
  <img src="assets/tessera.gif" alt="Tessera in action: live tiles cycle through weather, photos and messages, a folder opens in place, pulling the app list down opens search, and tiles are dragged and resized" width="360">
</p>

<p align="center"><a href="assets/tessera-keynote.mp4">Watch the 27-second tour (video)</a></p>

## About this version

This is AK's fork of [Tessera](https://gitlab.com/tessera-foss/tessera) by ax4w, with its own releases and signing
key. It can't update an installed copy of the original: back up under **Settings → Backup**, uninstall it, then
install this one.

It changes often and is not tested on many phones. If something looks or works wrong,
[open an issue](https://github.com/pantropic/tessera/issues/new) with your phone's model and Android version.

## Features

- **Live tiles:** notification previews and counts, the cover of what's playing on your music
  app's tile, a photo slideshow on your gallery's tile, the time (and next alarm) on your clock's
  tile, and a weather tile
- **Playing tiles:** with **Music buttons** on, play, skip, rewind, cast and the app's own buttons (shuffle, like)
  sit on the tile of whatever is playing
- **More on tiles** (optional): sender photos, several messages on big tiles, pictures from notifications and your
  next calendar event. Experimental: live progress, people tiles, battery and storage, and screen time
- **Weather screen:** tap the weather tile for the next 24 hours and 7 days, what it feels like,
  the chance of rain, wind, humidity, UV, sunrise and sunset; pull to refresh
- **Your layout:** four tile sizes, two to four medium tiles per row, Material You shapes (squircle, circle, flower, cookie and more;
  new tiles get a random one), and Android widgets right between the tiles. Tiles
  move up to fill empty spots, or stay where you drop them if you prefer gaps. Drag a tile's handles to resize
  it, or choose its width and height freely
- **Floating search** (optional): a search bar or a round button at the bottom of the home screen
- **Shortcuts on large tiles:** a large app tile shows the app's shortcuts (new message, recent
  contacts…) as buttons; choose them per tile
- **Folders:** a folder is a tile that opens in place on the start screen and adds up the
  notifications of its apps. Web apps and other shortcuts you add to the start screen go in too
- **Icons that match:** themed icons for every app, any installed icon pack, or every app in its own
  colors. Pick a different icon from your packs for any single app or web app
- **A–Z app list** with search, a letter slider along the edge, letter jump and app shortcuts. Pull
  the list down at the top to start typing. Give any app a name of your own; it shows in the list
  and on its tiles. It can have folders of its own, or show as a grid of icons with your column count and size.
- **Color themes** (optional): turn off wallpaper colors to give Tessera a Gruvbox, Catppuccin,
  Rosé Pine, Tokyo Night, Everforest, Nord, Solarized or black-and-white Monochrome look, or make your own. They recolor Tessera
  only; Android doesn't let apps change the system's colors.
- **Tiles in your style** (optional): color tiles with the theme, your own colors or each app's color,
  give one tile its own color, or make them see-through glass or solid
- **Colors from music** (optional): while something plays, Tessera takes on the colors of its cover
- **Music wallpaper** (experimental, Android 14 and newer): a wallpaper with your own picture that
  turns into the blurred cover of what's playing, on the lock screen, the home screen or both
- **Expressive motion** (on by default): springy, bouncy animations for live tiles, folders, pull to
  search and tiles coming back home, with one bounciness slider and a switch for each effect
- **Private:** no Google Play services, no tracking. Only weather requests leave your phone, plus loading a cover
  when the playing app gives just a web address for it. If you use your current location, Android also looks up the name of the town, on many phones through Google;
  pick a city by hand to avoid that.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_folder.png" alt="An open folder" width="200">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_applist.png" alt="The app list" width="200">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_edit.png" alt="Editing a tile" width="200">
</p>

## How to use

- **Pin an app:** swipe left to the app list, long-press the app, then tap **Pin**.
- **Search:** swipe left to the app list and type. When the list is at the top, pull it down to open
  the keyboard.
- **Home menu:** hold an empty spot on the start screen to change the wallpaper, add widgets or open the settings.
- **Edit the start screen:** long-press any tile. Drag tiles to move them, drag the handles to resize them, and use
  the bar beside the tile to resize the selected tile, change its shape or color, or unpin it. For an app, its **⋮** button
  renames the app or adds it to a folder. Tap **Back** when you're done.
- **Make a folder:** in the app list, tap the round button at the bottom right. Tick the apps you
  want, then tap **New folder** and give it a name. **Add to folder** puts the apps into a folder
  you already have.
- **Put a tile into a folder:** long-press the tile, tap **⋮**, then **Add to folder**. Pick a folder,
  or make a new one in the tile's place. This works for apps and for shortcuts, like a website your
  browser added to the start screen.
- **Use a folder:** tap it to open it right on the start screen. In edit mode, the **⋮** button in
  the bar renames or ungroups it, and an app inside can be dragged into place or removed. A
  removed app goes back to its old spot if it was on the start screen before; a shortcut always goes
  back to the start screen.
- **Add a widget:** pin **Widget** from the Tessera section at the top of the app list, then
  long-press the empty slot and tap **Choose widget**.
- **Settings:** the gear button next to **All apps**. Settings are grouped by topic: colors,
  start screen, icons, motion, app list, live tiles, weather, backup and experimental features.

## Install

Tessera needs Android 12 or newer. Google Play services are not required.

[![Get it on Obtainium](assets/badge_obtainium.png)](obtainium://app/%7B%22id%22%3A%22me.ax4w.tessera%22%2C%22url%22%3A%22https%3A%2F%2Fgitlab.com%2Fpantropic%2Ftessera%22%2C%22author%22%3A%22pantropic%22%2C%22name%22%3A%22Tessera%22%7D)

- **Obtainium:** tap the badge on your phone, or add `https://gitlab.com/pantropic/tessera` as a
  source. It installs and updates from the GitLab releases.
- **APK:** download it from the [GitHub releases](https://github.com/pantropic/tessera/releases/latest).

When the app is installed from a file, Android may mark notification access as a restricted
setting. Tessera shows you how to allow it.

## Permissions

Every permission is optional. A tile that's missing its permission says so and lets you grant it.

| Permission | Used for |
| --- | --- |
| Notification access | Notification counts and previews on tiles, the cover of what's playing and music buttons |
| Photos | The slideshow on your gallery's tile. You can allow just selected photos. |
| Approximate location | Local weather. You can pick a city by hand instead. |
| Calendar | The next event on your calendar app's tile |
| Usage access | Screen time on tiles (experimental) |
| Internet | Fetching the weather, and covers that are only given as a web address. |

## Building

1. Install [Android Studio](https://developer.android.com/studio). It brings the Android SDK and a
   suitable JDK.
2. Clone the repository and open it in Android Studio, or build from a terminal:

   ```sh
   export JAVA_HOME="/path/to/Android Studio/jbr"   # macOS: /Applications/Android Studio.app/Contents/jbr/Contents/Home
   ./gradlew assembleDebug
   ./gradlew installDebug   # with an emulator running or a device connected
   ```

3. Press the home button and choose **Tessera** as your home app.

Run the unit tests with `./gradlew test`. Changes follow [CODE_STYLE.md](CODE_STYLE.md); `./gradlew spotlessCheck`
checks the formatting and `./gradlew spotlessApply` fixes most of it.

## About this project

Found a bug? [Open an issue](https://github.com/pantropic/tessera/issues/new). The people who contributed are in [CONTRIBUTORS.md](CONTRIBUTORS.md).

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

Weather data by [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0).
