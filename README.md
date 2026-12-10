# Liftbook

A personal, offline Android gym notebook: log a full-body workout in about one tap per exercise, see what you lifted last time, and keep everything on the phone. See `PLAN.md` for the product spec and `AGENTS.md` for engineering rules.

## Markdown and AI

Export and import in the ⋮ menu work offline through files, the clipboard and the share sheet:

- **Export Markdown**: the program, a week or the full history in the `liftbook/1` format (PLAN.md section 3.6).
- **Export for AI**: one report with the program, recent logs and summaries, plus instructions for the reply. Paste it into any AI chat.
- **Import**: share the AI's reply to Liftbook, or import from the clipboard or a file. A preview shows every change before it is applied, and Undo reverts it.
- **Backup folder**: keeps `program.md` and one file per ISO week up to date in a folder you pick.

## Settings

- **Health Connect** (optional): writes each finished gym session as strength training and reads body weight for Stats. Off until you switch it on.
- **Backup folder**: the folder for the Markdown backup.
- **Plates**: the plates your gym has, used for the per-side hint.

## Widget and language

- **Today's workout widget**: today's exercises with what's done (`3 / 8`). Tap it to open the app; it refreshes when you leave the app.
- **Language**: English or Russian, chosen per app in system Settings > Apps > Liftbook > Language.

## Build

Requirements: JDK 21 and the Android SDK (platform `android-37.2`, build-tools `37.0.0`). Point `local.properties` at the SDK:

```properties
sdk.dir=/path/to/Android/Sdk
```

```sh
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tests
```

## Signing

Release builds use a release key when one is configured, otherwise the debug key. Configure it in `local.properties` (never committed):

```properties
liftbook.keystore=/path/to/release.jks
liftbook.keystorePassword=...
liftbook.keyAlias=liftbook
liftbook.keyPassword=...
```

CI reads the same values from the `LIFTBOOK_KEYSTORE*` / `LIFTBOOK_KEY_*` environment variables. Use the same key everywhere, or Android refuses to update an installed build.

## Performance

Benchmarks run on a connected device (the target is a Galaxy S24), unlocked and with the screen on:

```sh
./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest   # startup, scroll, row expand, value swipe
./gradlew :app:generateReleaseBaselineProfile               # refresh the Baseline Profile
```

Both install a separate `app.liftbook.bench` copy of the app, so real training data is never touched.

Smoothness is judged by missed vsyncs during flings, counted from SurfaceFlinger's present timestamps:

```sh
scripts/present_jank.sh app.liftbook .MainActivity          # list flings; needs adb, SERIAL=<device> if several are connected
scripts/present_jank.sh app.liftbook.bench app.liftbook.MainActivity 8 pages   # pager swipes (the bench build has weeks of history)
```

## Releases

Pushing a `v*` tag runs `.github/workflows/release.yml`: unit tests, a signed release build, and a GitHub release with the APK attached. It needs these repository secrets:

| Secret | Value |
|---|---|
| `LIFTBOOK_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `LIFTBOOK_KEYSTORE_PASSWORD` | keystore password |
| `LIFTBOOK_KEY_ALIAS` | key alias |
| `LIFTBOOK_KEY_PASSWORD` | key password |
