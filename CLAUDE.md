# M3 Wallpaper

An Android wallpaper app: images, animated images, videos and playlists. Kotlin and Jetpack Compose, one Gradle module (`app`), package `io.gitlab.kazualex.m3wallpaper`, Android 8 (API 26) or later. `README.md` covers the commands and the release.

For now it has a launch screen and three tabs with a placeholder (`TabPlaceholder`).

Its sister app, M3 Clock (`../m3-clock`), has the same architecture, tools and conventions. Look there first for how to build something: settings, About page, launcher icons, translations.

## Working here

- Commit after each finished step. Never push: the user does it.
- One change per commit, with a short English subject in the imperative ("Show the playlists").
- Every change comes with tests. Before each commit, run:

  ```sh
  ./gradlew spotlessApply spotlessCheck lintDebug testDebugUnitTest assembleDebug
  ```

- A change that users can notice also gets a line under "Unreleased" in `CHANGELOG.md`.
- For a visible change, also look at it on an emulator. Use `adb -s emulator-5554`: the user's own phone may be connected.
- The code, comments, commits and `README.md` are in English.
- The screens follow a design named "M3 Wallpaper" in the user's claude.ai artifacts. The logo is the one named "Deux écrans"; the other icons there were not chosen.

## Architecture

The app's whole state is one immutable `AppState`, saved as JSON with DataStore. Everything else is derived from it.

| Package | Role |
|---|---|
| `model` | The state and its rules, as pure functions. No Android classes. |
| `data` | `WallpaperRepository` changes and saves the state, `AppStateStore` reads and writes the file. |
| `ui` | The Compose screens. `M3WallpaperApp` holds the navigation, `ui/components` the shared parts. |

- Every change goes through `WallpaperRepository.update`.
- There is no dependency injection library: `M3WallpaperApplication` creates the shared objects, reached with `context.wallpaperApplication`.

## Easy to break

- **Saved state.** New fields of `AppState` need a default value, and once a version is released, existing names must not change.
- **Colors in XML.** `values*/colors.xml` and `values*/icon_colors.xml` repeat colors of `ThemeColors.kt`. `ThemeColorsInXmlTest` compares them.
- **F-Droid.** Only free libraries, no Google services, no tracking, no Internet permission.
- **Launcher icons.** One `activity-alias` per main color in the manifest, only one turned on at a time (`system/LauncherIcon.kt`). Their colors are in `values*/icon_colors.xml`, compared with the theme by `LauncherIconTest`.
- **Languages.** The seven of M3 Clock. Lint fails when a text is missing in a `strings.xml`. The design has English and French only.
- **Version.** The release jobs raise `versionCode` and `versionName`: do not do it by hand.
