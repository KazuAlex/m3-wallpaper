# M3 Wallpaper

An Android wallpaper app: images, animated images, videos and playlists. Kotlin and Jetpack Compose, one Gradle module (`app`), package `io.gitlab.kazualex.m3wallpaper`, Android 8 (API 26) or later. `README.md` covers the commands and the release.

Its sister app, M3 Clock (`../m3-clock`), has the same architecture, tools and conventions. Look there first for how to build something: settings, About page, launcher icons, translations.

## Working here

- Commit after each finished step. Never push: the user does it.
- One change per commit. The messages follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/), see `README.md`: a short English description in the imperative ("feat: show the playlists").
- Every change comes with tests. Before each commit, run:

  ```sh
  ./gradlew spotlessApply spotlessCheck lintDebug testDebugUnitTest assembleDebug
  ```

- A change that users can notice also gets a line under "Unreleased" in `CHANGELOG.md`, see [Changelog](#changelog).
- For a visible change, also look at it on an emulator. Use `adb -s emulator-5554`: the user's own phone may be connected.
- The code, comments, commits and `README.md` are in English.
- The screens follow a design named "M3 Wallpaper" in the user's claude.ai artifacts. The logo is the one named "Deux écrans"; the other icons there were not chosen.

## Architecture

The app's whole state is one immutable `AppState`, saved as JSON with DataStore. Everything else is derived from it.

| Package | Role |
|---|---|
| `model` | The state and its rules, as pure functions. No Android classes. |
| `data` | `WallpaperRepository` changes and saves the state, `AppStateStore` reads and writes the file. |
| `media` | Optimizes the imported files: `Optimizer` runs the job of the state, in `system/OptimizerService`. |
| `render` | `WallpaperPlayer` draws a wallpaper with OpenGL, for `LiveWallpaper` and for the preview of the app. |
| `system` | The links with Android, behind `WallpaperSystem`. The tests use `FakeWallpaperSystem`. |
| `ui` | The Compose screens. `M3WallpaperApp` holds the navigation, `ui/components` the shared parts. |

- Every change goes through `WallpaperRepository.update`.
- There is no dependency injection library: `M3WallpaperApplication` creates the shared objects, reached with `context.wallpaperApplication`.

## Easy to break

- **Saved state.** New fields of `AppState` need a default value, and once a version is released, existing names must not change.
- **Live wallpaper.** A single one, `system/LiveWallpaper`, draws what the state says. Android runs it once or twice (one engine for both screens, or one each), and also for its own preview.
- **Wallpaper lost.** `adb shell am force-stop` makes Android put back its default wallpaper. Install over the running app instead.
- **Optimized files.** They never overwrite each other: a new file has a new name, since the wallpaper may be showing the old one.
- **Colors in XML.** `values*/colors.xml` and `values*/icon_colors.xml` repeat colors of `ThemeColors.kt`, for the icons and the launch screen (one style per main color in `themes.xml`). `ThemeColorsInXmlTest` compares them.
- **F-Droid.** Only free libraries, no Google services, no tracking, no Internet permission.
- **Launcher icons.** One `activity-alias` per main color in the manifest, only one turned on at a time (`system/LauncherIcon.kt`). Their colors are in `values*/icon_colors.xml`, compared with the theme by `LauncherIconTest`.
- **Languages.** The seven of M3 Clock. Lint fails when a text is missing in a `strings.xml`. Each language also has its `raw-xx/changelog.md` and its texts for the app stores in `fastlane/metadata/android/xx-XX`, compared by `StoreTextsTest`. The design has English and French only.
- **Version.** The release jobs raise `versionCode` and `versionName`, and name the versions in the changelog: do not do it by hand.

## Changelog

The app shows it after an update, and in Settings > M3 Wallpaper. The release jobs move "Unreleased" under the new version (`scripts/release-changelog.sh`).

- Add each line to `CHANGELOG.md`, to its copy `app/src/main/res/raw/changelog.md`, and translated to every `raw-xx/changelog.md`, in the same order. `ChangelogTest` compares them.
- Only the lines are translated. The titles (`## Unreleased`, `### Added`, `### Changed`, `### Fixed`) stay in English: the app reads them.
- Write for the users: what they see, in one or two short sentences, on a single line. No tests, tools or refactoring.
