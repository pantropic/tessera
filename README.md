# Tessera

An open-source Android home screen with a tile layout: resizable tiles that show live content,
and an alphabetical app list one swipe away. It's styled entirely in Material You, so colors come
from your wallpaper and everything follows Android's own design language.

> **Status:** early development. Nothing is released yet.

## Features (planned for 0.1)

- Start screen of tiles in four sizes. Pin, unpin, resize and reorder them.
- Tiles in a mix of primary, secondary and tertiary tones taken from the wallpaper
- A–Z app list with search and letter jump
- Folders: pick apps in the app list (round button, bottom right) to make a folder tile, which
  opens inline on the start screen and shows the total notification count of its apps
- Tiles in Material You shapes (squircle, circle, flower, clover, cookie and more), chosen per tile
- Live content:
  - notification previews and counts on app tiles
  - now-playing media on the playing app's own tile
  - photo slideshow on the gallery app's tile, from your recent photos or a folder you choose
  - a weather widget tile, with automatic or chosen location
- Settings: tile labels on or off, matching themed icons for apps that lack one

## Requirements

- Android 12 (API 31) or newer
- No Google Play services needed

## Install

- **Obtainium:** add `https://gitlab.com/ax4w/tessera` as the source and it installs and updates
  from the GitLab releases.
- **IzzyOnDroid:** coming soon.
- **F-Droid:** coming soon.

Apps installed from a file may find notification access marked as a restricted setting; Tessera
shows how to allow it. For how releases are built and published, see [RELEASING.md](RELEASING.md).

## Building

1. Install [Android Studio](https://developer.android.com/studio). It provides the Android SDK
   and a suitable JDK.
2. Clone the repository and open it in Android Studio, or build from a terminal:

   ```sh
   export JAVA_HOME="/path/to/Android Studio/jbr"   # macOS: /Applications/Android Studio.app/Contents/jbr/Contents/Home
   ./gradlew assembleDebug
   ./gradlew installDebug   # with an emulator running or a device connected
   ```

3. Press the home button and choose **Tessera** as your home app.

Run the unit tests with `./gradlew test`.

## Permissions

Every permission is optional. A tile that's missing its permission says so and lets you grant it.

| Permission | Used for |
| --- | --- |
| Notification access | Notification counts and previews on app tiles, and the cover of what's playing on the playing app's tile |
| Photos | Slideshow on gallery app tiles. You can allow just selected photos. |
| Approximate location | Local weather. You can pick a city by hand instead. |
| Internet | Fetching weather. Nothing else is sent anywhere. |

## About this project

Built with AI assistance (Claude Code), directed, reviewed and tested by the maintainer.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

Weather data by [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0).
