# M3 Wallpaper

An open source wallpaper app for Android, with Material 3 design.

No ads, no tracking, and no access to the Internet.

- Images, animated GIFs and WebPs, and videos, on the home screen, the lock screen or both
- Playlists that change with a timer, at every unlock or on a double tap
- Brightness and blur, with a preview
- Files resized for the screen and compressed with the best codec of the phone, without touching the originals
- Videos that pause on low battery
- Light and dark themes, twelve main colors, seven languages

## Install

M3 Wallpaper needs Android 8.0 or later. For now you have to build it.

You need JDK 21 and the Android SDK. With a phone connected and USB debugging on:

```sh
git clone https://gitlab.com/KazuAlex/m3-wallpaper.git
cd m3-wallpaper
./gradlew installDebug
```

## Develop

The app is written in Kotlin with Jetpack Compose.

| Command | What it does |
|---|---|
| `./gradlew testDebugUnitTest` | Runs the tests, without a phone |
| `./gradlew spotlessApply` | Formats the code |
| `./gradlew spotlessCheck lintDebug` | Checks the format and runs Android Lint |
| `./gradlew assembleRelease` | Builds the release APK, unsigned |

The code is in `app/src/main/kotlin/io/gitlab/kazualex/m3wallpaper`:

- `model`: the state and the rules of the app, without anything from Android
- `data`: saves the state of the app
- `media`: reads, resizes and compresses the files
- `render`: draws the wallpapers with OpenGL
- `system`: the live wallpaper, and the other links with Android
- `ui`: the screens

To add a language, translate `app/src/main/res/values/strings.xml` into a new `values-xx` folder, and `app/src/main/res/raw/changelog.md` into a new `raw-xx` folder.

GitLab runs the tests, the format check and Android Lint on every push and merge request.

### Commits

The commit messages follow [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/): `<type>[optional scope]: <description>`, in English.

| Type | For | Example |
|---|---|---|
| `feat` | Something new for the users | `feat(playlists): add a shuffle mode` |
| `fix` | A bug fix | `fix: keep the wallpaper after an update` |
| `docs`, `test`, `refactor`, `build`, `ci`, `chore`… | Everything else | `docs: explain how to add a language` |

A breaking change has a `!` before the colon, like `feat!: require Android 10`, or a `BREAKING CHANGE:` footer.

### Release

Push to `main`, wait for the tests to pass, then start one of these jobs by hand in the pipeline:

| Job | For | Example |
|---|---|---|
| `release-patch` | Fixes | 0.1.0 → 0.1.1 |
| `release-minor` | New features | 0.1.0 → 0.2.0 |
| `release-major` | A big change | 0.1.0 → 1.0.0 |

It raises `versionCode` and `versionName`, moves the "Unreleased" changes of the [changelog](CHANGELOG.md) under the new version, commits all this to `main`, builds and signs the app, creates the tag and publishes the APK in the [releases](https://gitlab.com/KazuAlex/m3-wallpaper/-/releases). Run `git pull` afterwards to get the commit.

A version that was never released keeps its number, whatever the job.

The job has to be allowed to push: in Settings > CI/CD > Job token permissions, select "Allow Git push requests to the repository".

It also needs a signing key, created only once:

```sh
keytool -genkeypair -keystore m3-wallpaper.jks -alias m3-wallpaper -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 m3-wallpaper.jks; echo
```

Keep the file and its password somewhere safe: without them, the app can no longer be updated. Then add two variables in Settings > CI/CD > Variables, both masked and protected, with "Expand variable reference" off:

- `RELEASE_KEYSTORE`: what the second command printed
- `RELEASE_KEYSTORE_PASSWORD`: the password of the key

To also copy the releases to a GitHub mirror, `KazuAlex/m3-wallpaper`, add a third variable, masked and protected:

- `GITHUB_TOKEN`: a fine-grained token limited to the repository, with read and write access to its contents

## License

Copyright © 2026 KazuAlex

M3 Wallpaper is free software under the [GNU Affero General Public License](LICENSE), version 3 or later. It comes with no warranty.

The icons are [Material Symbols](https://fonts.google.com/icons) by Google, under Apache 2.0.
