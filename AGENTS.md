# Liftbook - agent rules

Personal Android gym tracker. `PLAN.md` is the product spec, kept locally and not in the repo; this file holds the durable engineering rules.

## Product

- Lazy tracking: fewest taps possible, prefill with the last lifted values, no targets, no nagging, no progression engine.
- Infer instead of asking: sessions start and stop from logged sets; the session button only corrects.
- Offline only: no network, no accounts, no analytics, ads or crash SDKs, no Google Play services.
- Undo snackbars instead of confirm dialogs.

## Stack

- Kotlin, compiled by AGP's built-in Kotlin support (no `kotlin-android` plugin, no kapt).
- Gradle Kotlin DSL; every dependency and plugin version lives in `gradle/libs.versions.toml`.
- Use the latest stable versions. Check Google Maven / Maven Central before adding or bumping anything; never guess a version. Pre-releases only when a needed feature ships there, with a comment saying why.
- Jetpack Compose + Material 3 Expressive, single activity, Navigation 3.
- MVVM + unidirectional data flow: ViewModel exposes one immutable UI state via `StateFlow`.
- Room 3 (`androidx.room3`) with the bundled SQLite driver, KSP only. DAOs are `suspend` or `Flow`.
- DataStore Preferences for settings.
- Manual DI through `AppContainer`. No Hilt, Koin or Metro.
- Charts are drawn with Compose `Canvas`; no chart library.
- minSdk 35, compile/target SDK 37.

## Architecture

- Package by feature under `app.liftbook`: `data` (Room entities, DAOs, repositories, seed), `ui/<feature>` (screen + ViewModel), `ui/theme`, `ui/components`.
- Weights are integer grams everywhere; kg/lb is display-only. No floating point in storage or math.
- Weeks are derived from `Workout.date` (ISO week), never stored.
- Workouts are copy-on-write from the program template; past workouts are never rewritten by template edits.
- Markdown (`liftbook/1`) is a projection of the DB, never its source of truth.

## Performance budget (hard requirement)

Measured on release builds (R8 full mode, Baseline Profile installed) on the Samsung Galaxy S24 (SM-S921B, 120 Hz):

| Metric | Target |
|---|---|
| Cold start to full display (`reportFullyDrawn` after today's workout is on screen) | < 400 ms |
| Warm start | < 150 ms |
| Pager swipe, row expand, value swipe, drag reorder | Missed vsyncs < 1% (SurfaceFlinger present timestamps), P95 frame CPU < 10 ms; value swipe is exempt from the CPU line (glass blur re-renders per step, accepted) |
| Set confirm tap to UI update | < 16 ms |
| Stats screen open (full history) | < 100 ms |

- No main-thread I/O. The database opens off the main thread; Health Connect initializes after the first frame.
- Compose: immutable UI state, stable `key`s in lazy layouts and pagers, read fast-changing values (offsets, drag) in lambdas / `graphicsLayer` / `Modifier.offset { }`, `derivedStateOf` for derived values, no allocations in draw.
- No precomputed aggregates until a benchmark shows a need.
- Every milestone ends with `:benchmark` runs on the S24 and a regenerated Baseline Profile. A budget regression blocks the milestone.
- Judge smoothness by frames actually presented, not Macrobenchmark's `frameOverrunMs`: its P99 counts buffer-stuffed frames that still present on time.

## Visual rules

- Dark monochrome custom scheme, no dynamic color. Near-white only for small state marks; tonal grey `#48484d` for selected segments; soft light grey `#c9c9ce` for primary buttons.
- Muted color only where it carries meaning: muscle groups Legs `#5e97d0`, Back `#c39553`, Shoulders `#906eb5`, Arms `#36ada1`, Chest `#ac5859`.
- Glass (translucent + blur) for the top bar, floating nav, menus and bottom sheets; surfaces inside glass are white overlays at 6-8%.
- Spacing: containers on an 8 dp gutter with 12 dp inner padding, so text sits on one 20 dp keyline. Floating nav bar is compact and icon-only: 56 dp tall, 4 dp padding, 12 dp from the screen edges; tab names live in content descriptions.
- One card radius (24 dp); inner radii are concentric (outer minus padding).
- Text contrast >= 4.5:1; touch targets >= 48 dp (44 dp minimum for inline checks).

## Build and verify

- Build: `./gradlew assembleRelease`.
- Unit tests: `./gradlew testDebugUnitTest`.
- Benchmarks (device connected): `./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest`. Benchmark and Baseline Profile builds install as `app.liftbook.bench`, so they never touch the real app's data; keep it that way.
- Baseline Profile: `./gradlew :app:generateReleaseBaselineProfile`.
- Missed vsyncs during flings: `scripts/present_jank.sh app.liftbook .MainActivity`; add `8 pages` against `app.liftbook.bench` for pager swipes. Value swipes change per step, so their present gaps are input cadence, not jank.
- Environment on the dev machine: `JAVA_HOME=~/.jdks/jdk-21.0.13.1+2`, SDK in `~/Android/Sdk` (set in `local.properties`).

## Conventions

- When `PLAN.md` is present, keep it and `README.md` in sync when behavior changes; never commit `PLAN.md`.
- Comments explain why, not what.
- Commit titles are short and natural, no prefixes, no body.
- Every release needs a `## <version>` section in `CHANGELOG.md`, written for users: what is new, changed or fixed, in plain words, not a list of commits. The release workflow publishes it as the notes and fails without it. Raise `versionCode` and `versionName` before tagging.
