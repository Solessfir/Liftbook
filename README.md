<h1 align="center"><img src=".github/Liftbook.svg" width="40" alt=""> Liftbook</h1>

<p align="center">A fast, offline gym notebook for Android. Log a whole exercise in one tap.</p>

![Today's workout, the muscles an exercise works, stats and an exercise's history](.github/Liftbook.png)

## Features

**Logging**
- Every set starts from what you lifted last time; one tap logs the whole exercise, a double tap logs one set
- Swipe a weight or rep count to change it, or tap to type
- Swipe an exercise or a set away to skip it this time, with undo
- Gym time is worked out from your sets, no timer to start
- Plates per side for barbell lifts, from the plates your gym has

**Program**
- Starts with a three-day full-body program; edit it, or make your own
- Drag to reorder, swap an exercise for one that works the same muscle, or drop one in from the library
- Do the days in any order; past workouts never change when the program does

**Stats**
- Strength, volume, consistency, body weight and personal records
- Which muscles and lifts could use more work

**Your data**
- No account, no ads, no analytics, no network access
- Export and import as Markdown, with a preview and undo
- Export a report for any AI chat, then import its reply as program changes
- Optional automatic backup to a folder, and optional Health Connect sync

Also: a home screen widget with today's workout, and English and Russian.

## Install

Needs Android 15 or later on an arm64 phone. Download the APK from [Releases](../../releases), or build it yourself.

## Build

Requires JDK 21 and the Android SDK (platform `android-37.2`, build-tools `37.0.0`), with `sdk.dir` set in `local.properties`.

```sh
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # unit tests
```

Without a release key the build is signed with the debug key. To use your own, add it to `local.properties`, which is never committed:

```properties
liftbook.keystore=/path/to/release.jks
liftbook.keystorePassword=...
liftbook.keyAlias=liftbook
liftbook.keyPassword=...
```

Pushing a `v*` tag tests, builds and publishes a signed release. Its notes come from that version's section in [CHANGELOG.md](CHANGELOG.md). The workflow reads the key from the repository secrets `LIFTBOOK_KEYSTORE_BASE64`, `LIFTBOOK_KEYSTORE_PASSWORD`, `LIFTBOOK_KEY_ALIAS` and `LIFTBOOK_KEY_PASSWORD`.

[AGENTS.md](AGENTS.md) holds the engineering rules and benchmarks.

## License

Licensed under the [MIT License](LICENSE).
