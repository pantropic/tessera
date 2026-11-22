# Releasing Tessera

Releases are built and signed on the maintainer's machine and uploaded by hand. CI does not sign
anything and holds no keys.

## Versioning

- `versionName` follows `MAJOR.MINOR.PATCH` (`0.1.0`). It is shown to users.
- `versionCode` is a plain integer that goes up by one with every release (`1`, `2`, ...). Android
  and every store use it to decide what is newer, and it can never go down.
- Both live in `app/build.gradle.kts` (`defaultConfig`).
- The git tag is `v` plus the version name: `v0.1.0`. F-Droid and Obtainium both read it.
- `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` holds the release notes
  (500 characters at most). Add one per release.

## Release checklist

1. Bump `versionCode` and `versionName`, add `changelogs/<versionCode>.txt`.
2. Regenerate the baseline profile if the UI changed a lot (see below).
3. `./gradlew assembleDebug lintDebug testDebugUnitTest assembleRelease`
4. Commit, then tag: `git tag -a v0.1.0 -m "Tessera 0.1.0"`, `git push origin main v0.1.0`.
5. Build the signed APK, verify it, create the GitLab release.

## Local signed build

The release key stays outside the repository. `app/build.gradle.kts` reads its location and
passwords from your user-level `~/.gradle/gradle.properties`:

```properties
TESSERA_STORE_FILE=/path/to/tessera-release.jks
TESSERA_STORE_PASSWORD=...
TESSERA_KEY_ALIAS=...
TESSERA_KEY_PASSWORD=...
```

Without these properties the release build is simply unsigned, which is what F-Droid's build
server and CI get.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # macOS
./gradlew assembleRelease
```

The APK is `app/build/outputs/apk/release/app-release.apk`. Rename it for the release page, e.g.
`tessera-0.1.0.apk`. Verify the signature and check that the certificate is your release key:

```sh
$ANDROID_HOME/build-tools/<version>/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

**Back up the keystore and its passwords** (password manager plus an offline copy). Android only
installs an update if it is signed with the same key, so losing it means every user has to
uninstall and start over. Never commit the keystore or the properties file, and never paste them
into an issue or CI variable.

## GitLab release

Upload the APK to a release of the tag `vX.Y.Z`.

**Web UI:** Deploy > Releases > New release. Choose the tag, put the changelog in the
description, and under "Release assets" add a link to the APK (type "Package"). The web form
takes links, not files, so first upload the APK somewhere it can be linked, e.g. the project's
package registry or a comment attachment. The `glab` command below uploads the file for you and
is the easier route.

**Command line** with [glab](https://gitlab.com/gitlab-org/cli):

```sh
glab release create v0.1.0 tessera-0.1.0.apk \
  --name "Tessera 0.1.0" \
  --notes-file fastlane/metadata/android/en-US/changelogs/1.txt
```

Attaching the APK as a release asset (rather than leaving it only in the repository) is what
Obtainium and IzzyOnDroid look for.

## Obtainium

[Obtainium](https://obtainium.imranr.dev/) installs and updates apps straight from release pages,
which is the way to test Tessera before it is in a store.

1. In Obtainium choose "Add app" and enter `https://gitlab.com/ax4w/tessera` as the source URL.
2. Source type: GitLab (detected automatically). If the repository is private, add a GitLab
   personal access token with `read_api` under the GitLab settings in Obtainium. A public
   repository needs no token.
3. Turn on "Include prereleases" while releases are tagged as pre-releases (for example
   `0.x` versions you flag that way), otherwise they are skipped.
4. The APK must be attached to the release as an asset. Obtainium compares the release tag with
   the installed version.

## IzzyOnDroid

[IzzyOnDroid](https://apt.izzysoft.de/fdroid/) is a third-party F-Droid repository that takes
APKs straight from the developer's releases. Requirements:

- Open-source license, no proprietary or tracking dependencies (Tessera has none).
- A signed APK attached to the GitLab release for every version, signed with the same key each
  time.
- Fastlane metadata in the repository (`fastlane/metadata/android/`): title, descriptions,
  changelogs, icon and screenshots. Present in this repository.

To submit, open an inclusion request at
<https://gitlab.com/IzzyOnDroid/repo/-/issues> (the "Inclusion request" template), giving the
repository URL and the package name `me.ax4w.tessera`. Their bot then checks new releases on its
own. Users get the app signed with your key, so they can switch between Obtainium and IzzyOnDroid
freely.

## F-Droid main repository

F-Droid builds the app from source on its own server, so it needs a build recipe in
[fdroiddata](https://gitlab.com/fdroid/fdroiddata). Submit a merge request that adds
`metadata/me.ax4w.tessera.yml`. This is a draft to start from (verify it with `fdroid lint` and
`fdroid build` as described in the
[contributing guide](https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md)):

```yaml
Categories:
  - System
  - Theming
License: Apache-2.0
SourceCode: https://gitlab.com/ax4w/tessera
IssueTracker: https://gitlab.com/ax4w/tessera/-/issues

RepoType: git
Repo: https://gitlab.com/ax4w/tessera.git

Builds:
  - versionName: 0.1.0
    versionCode: 1
    commit: v0.1.0
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
```

Release builds are unsigned unless the `TESSERA_*` properties exist, so F-Droid's server builds
cleanly. The committed baseline profile is part of the source, so nothing needs a device.

**Signing key:** F-Droid signs the APK with its own key unless the build is reproducible and you
publish your signature next to it (`Binaries:` in the recipe). Without that, the F-Droid build
and your own builds carry different signatures, and Android refuses to update one into the other.
Users who move between Obtainium or IzzyOnDroid and F-Droid must uninstall first (which clears the
launcher's settings and tiles). Say so in the release notes when F-Droid goes live. Reproducible
builds are worth setting up later so the two can be unified.

## Baseline profile

The baseline profile precompiles startup and scrolling. It is generated on a device and the
result is committed, so normal and F-Droid builds never run the generator.

1. Start an emulator or connect a device with a release-like setup (API 33+ recommended). Install
   a debug build once and open it, finishing onboarding, so the start screen is what the
   generator sees.
2. Run:

   ```sh
   ./gradlew :app:generateBaselineProfile
   ```

   This builds a non-minified release of the app, runs `BaselineProfileGenerator` from the
   `:baselineprofile` module on the connected device and copies the result to
   `app/src/main/generated/baselineProfiles/`.
3. Commit the generated `baseline-prof.txt` (and `startup-prof.txt`). `assembleRelease` packages
   it automatically, and the profile installer applies it on first launch.

Regenerate after big UI changes, not every release.
