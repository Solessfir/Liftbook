# Liftbook - Personal Training App Plan

Project name: **Liftbook** - a training notebook. Package: `app.liftbook`.

Guiding principles:
- **Native and fast**. Every feature must keep cold start, frame timing, and logging latency within the budget in section 6.
- **Lazy tracking**. The user trains by feel, not by numbers. The app records what was done with the fewest taps possible, never pushes targets, and never nags about skipped sets or exercises.

## 1. Research summary

### Existing apps and what to borrow

| App | Strength | Take | Avoid |
|---|---|---|---|
| Strong | Cleanest minimal logger, fast set entry, CSV export | Set-row input UX, rest timer, "previous" column | Paywalled routines |
| Hevy | Polished logger, warm-up/drop/failure set tags, body heatmap, Strong import | Set type tags, muscle heatmap in stats | Social feed noise |
| FitNotes | Android-only, free, offline, no account | Offline-first, local data ownership | Dated UI |
| Jefit | Huge exercise library | Muscle group taxonomy | Clutter, ads |

Takeaways for a personal app:
- Speed of logging a set is the #1 UX metric. Target: 1 tap to confirm a set that matches last time, 2-3 taps to change weight.
- Show last week's numbers inline next to each set ("previous"). This is what makes progressive overload visible.
- No accounts, no cloud. Local DB plus file export. Markdown export doubles as backup.

### Exercise how-to sources

- **MuscleWiki API** (api.musclewiki.com): 1,900+ exercises with videos, API key required, free tier ~500 calls/month, direct API access needs a paid tier. Overkill for a personal app.
- **Recommended:** store a `howToUrl` per exercise and open it in a Custom Tab. Prefill with a MuscleWiki search URL or a YouTube link. No API key, no licensing issues, editable from Markdown.
- Optional later: ExerciseDB (open source) for a bundled offline library.

### Platform

- **Health Connect**: write the inferred `ExerciseSessionRecord` with `EXERCISE_TYPE_STRENGTH_TRAINING` (start/end time) so gym time shows up in Google Fit / watch apps. Read `WeightRecord` for body weight trend if a smart scale is used. Sets/reps/loads are not representable there, so the local DB stays the source of truth. Off by default; switched on in Settings, which requests the two permissions. Sync runs a couple of seconds after the app comes to the front and whenever a session ends. Bulk-logged sessions (no real duration) are never written. Weights are read for the last year, latest reading per day; a weight typed into Liftbook wins on the same day.

## 2. UX/UI guidelines (Android / Material 3)

- **Lazy by default.** A normal workout should take about one tap per exercise: values are prefilled with what was last lifted, and one tap logs them as-is.
- **Minimal by default.** Show only what is needed to log the next set. No timers, rest controls, durations or stats on the workout screen. Secondary info lives behind a tap or on the Stats tab.
- **Infer, don't ask.** Sessions start and stop on their own from logged sets (section 3.3). A single session button exists only for corrections; nothing requires it.
- **Material 3 Expressive** via Compose Material 3 (`MaterialExpressiveTheme`). Dark, monochrome custom color scheme: neutral greys with near-white as the only accent. No dynamic color.
- **Visual language** (reference: current Telegram for Android):
  - Translucent, blurred top bar, floating navigation bar, menus and bottom sheets; content scrolls underneath. Surfaces inside a glass layer are light overlays (white at 6-8%), not solid greys, so the blur reads through. Blur needs API 31+ (`Modifier.blur`/`RenderEffect`), which minSdk 35 covers.
  - Flat list rows on the background, no dividers, large type. Only an expanded exercise becomes a rounded card.
  - **App icon** (approved, "D1 Classic"): a straight barbell with two plates a side, `#ececee` on `#161618`, as an adaptive icon with a monochrome layer for themed icons. Geometry on the 108 dp grid, inside the 66 dp safe zone:
    - bar: rect x 22, y 52, 64 × 4, r 2
    - big plates next to the center: rects x 37 and 64, y 38, 7 × 32, r 3.5
    - small plates outside them: rects x 30 and 73, y 43, 5 × 22, r 2.5
  - **One card radius (24 px)** for every card on every screen.
  - **Spacing** (compact, Telegram-like): every container (cards, segmented controls, inputs, buttons, chip rows) sits on an 8 px screen gutter and pads its content by 12 px, so all text (headers, section captions, flat rows, card content) starts on one 20 px keyline. Header icon glyphs sit on the same keyline.
  - **Concentric corner radii** everywhere: inner radius = outer radius - padding (nav bar 56 tall, radius 28 with 4 padding / selected item 24, card 24 / chips 12, menu 24 / items 16). Labels inside a pill keep clear of its curved ends.
  - **Monochrome chrome**: neutral, untinted greys. Near-white marks state (done sets, selected tab, progress).
  - **No bright white surfaces**: selected segments and chips use a tonal grey (`#48484d`, white text); primary buttons and switches use a soft light grey (`#c9c9ce`, dark text). Near-white is only for small marks like the done check.
  - **Muted color only where it carries meaning**: one desaturated hue per muscle group, used for the muscle dot, filter chips, per-muscle volume bars and per-lift trend lines. Fixed order, validated for color-blind separation and contrast on the dark surface:
    Legs `#5e97d0`, Back `#c39553`, Shoulders `#906eb5`, Arms `#36ada1`, Chest `#ac5859`.
  - Intensity uses one hue at varying opacity (e.g. the visits calendar shaded by feel, with a low-high legend). Color is never the only cue: names and values are always shown as text.
  - **One check component**: a 24 px circle, outlined when open and filled near-white when done, inside a 44 px touch target. The same component marks a finished exercise.
  - **Muscle dot**: an 8 px dot in the muscle-group color starts the line under the exercise name (before the muscle text or tags).
  - **Equipment icon**: a white 24 dp line icon (barbell, dumbbell, EZ bar, machine, cable, bodyweight, kettlebell) leads each row in the workout and exercise lists, 12 dp before the name. Decorative for TalkBack, since the name already says it.
- **Edge-to-edge** (mandatory for targetSdk 35+), **predictive back** enabled; detail screens slide in and out horizontally (no shrink or fade), tab switches are instant.
- **Touch targets** >= 48dp. Gym use means sweaty thumbs, one hand, phone on a bench: primary actions in the lower half, large value chips that can be swiped or tapped.
- **Floating navigation bar** (M3 Expressive floating toolbar, hides on scroll down, returns on scroll up) with 3 icon-only destinations (names as content descriptions): *Workout*, *Stats*, *Exercises*. Everything else (edit program, export for AI, import, Markdown export, settings) lives in the header's overflow menu.
- **Undo over confirm**: destructive actions show a Snackbar with Undo instead of dialogs.
- **Haptics** on set completion and drag pickup/drop.
- **Keep screen on** while a session runs (section 3.3).
- **Gesture conflicts**: a horizontal swipe that starts on a weight/reps value adjusts the value; one that starts elsewhere on a set row adds or skips a set (section 3.1). An open card only swipes per set; a closed row swipes as a whole. Workouts page only from a swipe on the header bar, so swipes on the list never change the workout. In edit mode the pager is disabled and a right-to-left swipe on an exercise row removes it (with Undo). No delete buttons.
- **Localization**: EN and RU string resources. Exercise names are user data, so they stay in whatever language they are written.
- **Accessibility**: content descriptions on icon buttons, text contrast >= 4.5:1 (no grey darker than `#8e8e93` for text on the near-black background), TalkBack-friendly set rows ("Set 2, 60 kilograms, 8 reps, done") and week dots ("Workout 2 of 3 this week").

## 3. Features

### 3.1 Workout view (home)

Training is a full-body program done 3 times a week, so the home screen pages by **workout**, not by week.

- `HorizontalPager` of workouts, paged by swiping the header bar (no arrow buttons). Opens on today's (or the next planned) workout. Program days make rounds in any order: after the stored workouts come today's plans, one page per day not done yet this round (in program order), and the pager opens on today's stored workout or else the first open day. Tapping the header dots jumps to a day. A stored workout keeps the day it was done as. One page past the last day offers *Add workout* (an empty one joins the rotation, filled by dragging exercises in; nothing is tied to weekdays). A program keeps at most one empty workout: *Add workout* goes to it if there is one, and a never-done workout emptied while another is empty is deleted (Undo brings it back), *New program* (empty or a copy of the active one; it becomes active) and *Programs*. ⋮ → *Programs* lists every program: tap to switch the active one, ⋮ to rename, duplicate or delete (not the active one); tap a workout to rename it, swipe it left to delete, both with Undo. Past workouts keep their exercises when a program workout or a program goes. Long-press the header or re-tap the *Workout* tab to jump back to today.
- **Header**: one small, quiet line: the date and one dot per program day (`Wed, Dec 9 ● ● ○`), plus the overflow menu. The dots track a round, not a calendar week: each dot is one day and fills once that day has a workout with logged sets this round, so out-of-order days fill their own dot. The workout that completes a round shows all of them full, and the workout after it starts an empty round. The dot of the page's own day is drawn larger, done or not. The date is tinted when not viewing today.
- **Exercise list** styled like the original table: one rounded surface, one row per exercise with name, muscle subtitle and `3 × 8` target (a range like `3 × 6-8` when the template has one). While in progress the target turns into `2 / 3 × 8`; when all sets are done it becomes a check mark.
- **Log the whole exercise in one tap**: tapping the target logs all its sets with the prefilled values, with an Undo snackbar ("Bench Press logged · Undo").
- **How-to**: long-press an exercise row to open a glass sheet with a muscle map (schematic front and back figures drawn on `Canvas`, main muscles in their group color, secondary ones fainter), a Main / Also legend, the exercise's note, and a *How-to video* row. YouTube links try NewPipe first (no account, so how-to searches don't feed YouTube's recommendations; search links go to it as shared text, which it searches), then the official YouTube app, then ReVanced builds (`anddea.youtube`, `app.rvx.android.youtube`, `app.revanced.android.youtube`, listed in the manifest's `<queries>`), then a Custom Tab; other links go straight to a Custom Tab. The figures are the app's own shapes, so there's no image licensing and they work offline for any exercise, custom ones included.
- **Expanded row** (tap the name): one caption line with the last session ("Last time 60 × 8, 62.5 × 7, 6") then one line per set: `n | [62.5 kg] × [7]`. No checkboxes: double-tap a set row (outside its chips) to log it; the set number turns into a check that draws itself in. Values not yet logged are shown dimmer. Open exercises stay open across a trip to another tab.
- **Prefill** = the last lifted values for that exercise and set; an extra set, or a set with no history, takes the values of the set above it. A value changed today carries down to the untouched sets below it (lifted 95 on set 1 instead of last time's 90, so sets 2 and 3 show 95). The first time an exercise is done the values are empty and the first log opens the missing value for typing. Values swiped or typed on an open set are kept in memory until it is logged. No progression targets.
- **Changing the list without edit mode**: swipe an exercise row right to left to remove it (undo snackbar), or left to right to skip it in this workout only: it stays greyed out, can't open, and the same swipe brings it back (the program keeps it); the long-press sheet has *Swap exercise* above the how-to video. In the Exercises tab, long-press an exercise to carry it: the app switches to the workout last looked at, the rows part to open a gap under the finger (the list scrolls near its edges), and releasing drops it there. All of these use the default scope (today and later change the program; a past workout changes only itself).
- **Editing values**: weight and reps are separate chips on every set, so each set can differ (12, 12, 10). Swipe a chip left/right to decrement/increment (weight by the exercise's increment, reps by 1) with a haptic tick per step; tap it to type a number directly (Done on the weight jumps to reps when reps are empty); a touch anywhere else ends typing like Done (the same for every text field). Long-press a chip to go back to its prefilled value. Changing a value does not log the set; a double tap does.
- **Extra or skipped sets**: swipe a set row (outside its value chips) left-to-right to add one more set below it with the same values; right-to-left skips the set (greyed out, left out of "log all" and the done count; a done set is un-logged first) and the same swipe brings it back. Both apply to this workout only; the template keeps its set count. Fewer sets for good go through the edit sheet.
- **Plate hint**: for barbell and EZ-bar exercises the expanded row's caption adds the plates per side for the current weight, e.g. `Per side: 20 + 20` for 100 kg on a 20 kg bar. Greedy over the available plates (Settings, default 20 / 15 / 10 / 5 / 2.5 / 1.25 kg); a weight the plates can't make exactly gets a `≈`. Derived on the fly, nothing stored. Bar weight is per exercise (default 20 kg barbell, 10 kg EZ bar), set in the edit sheet.
- **Fixing mistakes**: double-tap a done set to un-log it (its values stay). Logged sets keep their editable chips, so a wrong weight or rep count is fixed in place.
- **Feel score**: today's workout opens with "How do you feel?" and a 1-10 row above the first exercise. One tap saves it (storing the workout) and the row goes away for that workout; skipping it is fine. Logged workouts from the last 7 days without a score show "How did it feel?" the same way, so a forgotten one can be filled in. Scores show in Stats and go to Markdown and the AI export.
- **First run**: with no history the value chips show `–` and the caption reads "First time · swipe or tap a value to set it". One-tap exercise logging is disabled until values exist.
- Skipped sets and exercises simply stay empty. No warnings.
- **History is editable**: past workouts show their logged data with the same chips, double tap and set swipes, so any session can be corrected later. Edits there never touch the template or other workouts; prefill and stats simply follow the corrected logs. Tapping a session in an exercise's history opens that workout. Pages are the stored workouts plus today's plan; the plan becomes a stored workout on its first write (copy-on-write). There is no schedule, so later days don't get pages yet.

### 3.2 Edit mode

Entered from the overflow menu (*Edit program*); a check icon button in the header (same style and spot as the overflow menu button) exits.
- Drag handle on each row, long-press to reorder (`sh.calvin.reorderable`).
- Tap a row to open the edit sheet: sets and rep range steppers, set types (one chip per set, tap cycles warm-up / working / drop / failure), swipe step (1 / 2.5 / 5 / 10 kg), bar weight (bar exercises only), note, Swap, scope (This workout only / All following), Save.
- **Swap exercise**: a full-screen picker with search; same-muscle exercises first, others below, disliked or Not in my gym exercises hidden, liked ones first (with a count). Scope choice and "Swap to X" at the bottom.
- Add exercise; remove one by swiping its row right-to-left (Undo snackbar, no trash icon). Adding or removing a program day goes through a Markdown import for now (one `##` section per day, matched by position).
- Scope on save: "This workout only" vs "All following workouts". Default: all following. Past workouts only offer "This workout only".
- Reorder, add and remove use the default scope; each shows an Undo snackbar that restores the exact rows and logs.
- "All following" edits the template and, if today's workout is already stored, that workout too. A swapped exercise drops the old exercise's logs from that workout.

### 3.3 Sessions

Only gym time is tracked; per-set and rest timing are not. A session works without any input, and one button allows corrections.

- **Session button**: a fourth, neutral item inside the floating navigation bar, after a thin divider. A muted green play icon when idle; while a session runs, a muted red stop icon with the elapsed time (`m:ss`, `h:mm` past an hour). Start is meant for the first working set and Stop for the last; warm-ups, sauna and the walk in stay out.
- **Auto-start**: the first logged set starts a session if none is running. Its start time is the first set's time. Pressing the button earlier sets an exact start.
- **Auto-stop**: 45 minutes without a new set, or a date change, ends the session with end time = last set + a typical rest. Pressing the button sets an exact end.
- **Bulk logging**: if all sets were logged within a few minutes and the button was not used, the duration is recorded as unknown rather than guessed.
- Keep screen on while a session runs.
- Only today's workout starts a session; editing history never does. Undoing every set of an auto-started session removes it; a button-started session with no sets is dropped after 3 hours. Sets logged before a button start don't count toward it.
- Auto-stop is checked whenever the app is open (on start and once a minute), so it needs no background work.
- On end, write an `ExerciseSessionRecord` to Health Connect (optional, permission-gated).
- A gym geofence (auto start/stop by location) was considered and dropped to avoid location permissions and Play services. It can be added later as an option.

### 3.4 Exercise library

- Built-in seed list of common lifts (name, aliases, primary/secondary muscles, equipment, weight increment, how-to URL).
- The Exercises tab lists *In your program* first; each of those rows ends with the days using it, shortened to what differs between day names ("A · C" for Workout A and Workout C).
- Custom exercises with free-form names (any language). Aliases let an imported name in another language match an existing exercise.
- Per-exercise history screen: top set per session chart, e1RM chart, PR list.
- **Rating**: like / dislike thumbs next to the exercise name on its screen (tap the active one again to clear). Not a tag. In lists a small grey thumb follows the name. Liked exercises are suggested first in the swap picker and sent to AI as preferred; disliked behave like Not in my gym.
- **Tags**, shown as tag labels (never a plain text line):
  - Info tags: the exercise's muscles (filled, neutral).
  - Built-in tag with behavior: **Not in my gym**. Tagged (and disliked) exercises are dimmed and sorted last in the library, skipped by the swap picker, and listed as "avoid" in the AI export.
  - Custom tags: "+ Tag" on the exercise screen creates any label (e.g. "Belt on top set", "Try later"). Toggle a tag by tapping it. Search matches tag text.

### 3.5 Metrics

| Metric | Visualization |
|---|---|
| Gym visits | Calendar heatmap, visits per week (consistency comes first on the Stats tab) |
| Time in gym | Inferred session duration per visit (bar), average per week (line) |
| Body weight | Line chart with 7-day moving average (manual entry or Health Connect `WeightRecord`) |
| Overall strength | Lifetime line: per week, the average change of every lift's best e1RM against its own first session; a lift keeps its last value in weeks it isn't done |
| Strength | Estimated 1RM per lift over time (Epley: `w × (1 + reps/30)`) |
| Body weight in lifts | Bodyweight exercises are logged as added weight only (0 for a plain pull-up). Stats and the exercise history add the latest weigh-in on or before the set: all of it for pull-ups, chin-ups and dips, 65% for push-ups, none for the rest (leg raises, planks, back extensions). Without any weigh-in, sets count as logged |
| Volume | Weekly sets per muscle group (stacked bar) and tonnage |
| PRs | List of recent personal records (weight, reps at weight, e1RM) |
| Feel | Workout feel (1-10) over time, alongside volume |
| Focus | At the top, independent of the range: up to three things to put more work into. Muscles under 10 weekly working sets (main muscle 1, secondary 0.5; Schoenfeld's dose-response range is about 10-20), a program lift with no new best e1RM (Epley) for 4+ weeks over 2+ sessions since, and pull vs push sets more than 20% apart. Last 4 weeks of logs, or the program at one round a week before there are two weeks of history. The same lines go into the AI export. Age and height aren't asked: they don't change which muscle lags |
| Muscle coverage | Front/back body heatmap of weekly sets (later) |

Charts drawn with Compose `Canvas` (no chart library). Time range selector: 4w / 12w / 1y / all.

- Tap or drag across a chart to read one week; tap the same week again to clear.
- Workouts per week averages over the weeks since the first workout in the range, so a new user isn't penalised for the empty weeks before it.
- Volume and records count working, drop and failure sets, never warm-ups. A record is a set that beats every earlier set of that exercise (heavier weight first, then higher e1RM); an exercise's first session only sets the baseline.
- Body weight: one manual entry per day (a second entry the same day replaces it, with undo), drawn with its 7-day average.
- Lifts, records and the exercise list open the exercise screen: rating, tags, top set / e1RM chart, records and history.

### 3.6 Markdown import/export

Goal: a plain-text format that a person or an AI can read and rewrite safely, and the app can parse strictly. Markdown is a projection of the DB, never its source of truth.

- **Manual**: export the program, a week, or full history via the Storage Access Framework (`CreateDocument` / `OpenDocument`) and the share sheet; import a file or shared text.
- **Auto-export (backup)**: optionally pick a folder once (persisted SAF tree permission). The app keeps `program.md` and one file per ISO week (`2026-W50.md`) up to date there: all weeks when the folder is picked, then the program and the last two weeks each time the app goes to the background.

```markdown
---
format: liftbook/1
type: program
name: Full Body
units: kg
---

## Full Body

1. Barbell Squat | Quads, Glutes | 3 × 6-8 | +2.5 kg
   - how-to: https://musclewiki.com/...
   - tags: Belt on top set
2. Bench Press | Chest | 3 × 6-8 | +2.5 kg
3. Chest-Supported Row | Back | 3 × 8-12
```

A week file has one section per workout with set lines:

```markdown
---
format: liftbook/1
type: week
week: 2026-W50
---

## Monday, 2026-12-07

1. Barbell Squat | Quads, Glutes | 3 × 6-8
   - 60 × 8
   - 62.5 × 7
   - 62.5 × 6 | failure
```

Rules:
- YAML front matter with a format version, so the parser can evolve.
- One exercise per numbered line, fields separated by `|`, fixed order: name, muscles, sets × reps, optional increment.
- **Lenient input, canonical output**: accept `x`, `X`, `×`, `*` and `-`, `–` when parsing; export always writes `×` and `-`.
- **Notes survive**: an unrecognized line under an exercise becomes that exercise's note; a `## Notes` section passes through untouched.
- Exercises are matched by name or alias (case-insensitive, singular or plural). Unknown names create a custom exercise, and the diff preview flags close matches ("new exercise - did you mean Bench Press?").
- Import shows a **diff preview** (added / removed / changed exercises and sets) before applying, with undo.
- Parse errors report the line number and keep the existing data untouched.
- A program import replaces the template day by day, matched by position: extra `##` sections add days, missing ones remove days (past workouts keep their logs). With more than one day, the diff preview prefixes each change with its day; an exercise whose note line is missing keeps its current note (`- note:` with nothing after it clears it). A week import only adds workouts on dates that have none, so logged history is never overwritten.
- Markdown is lossy (no IDs or timestamps). Android Auto Backup of the DB is the full-fidelity backup.
- Round-trip unit tests: `export(import(md)) == md` for canonical input.

### 3.7 AI round-trip

Low friction between the app and any AI chat, while the app stays fully usable without AI. No API keys, no network: everything goes through the share sheet and clipboard.

- **Export for AI** (overflow menu) builds one Markdown report and opens the share sheet (or copies it):
  - the current program,
  - the last 8-12 weeks of logs in compact form, with feel scores,
  - computed summaries: workouts per week, per-lift trend (top set and e1RM), stalled lifts, weekly sets per muscle, skipped exercises,
  - liked exercises, exercises to avoid (disliked / Not in my gym) and custom tags,
  - a short embedded instruction telling the AI how to answer: free-form advice, plus optional `liftbook/1` blocks for program changes and focus notes.
- **Import back**: Liftbook is a share target for text, and *Import* in the menu also reads the clipboard or a file.
  - Program changes go through the same diff preview and undo as Markdown import.
  - **Focus notes** are short items tied to an exercise ("Bench Press - stalled for 4 weeks, try 3 × 5"). They show as a small dot on that row and as text in its expanded caption, and expire after a set number of weeks or when dismissed.
  - Blocks are found anywhere in the reply, fenced or not; the text around them is shown once as advice in the preview.
  - Pasting the report itself back changes nothing.
- Reuses the section 3.6 parser and diff. Format: `type: ai-report` for the export (skipped on import); the reply carries ordinary `type: program` and `type: focus` blocks.

## 4. Tech stack

Latest stable versions, checked against Google Maven / Maven Central on 2026-12-09. Stay on stable; bump to a pre-release only when a needed feature ships there.

| Concern | Choice | Version | Why |
|---|---|---|---|
| Language | Kotlin | 2.5.0 | Compiled by AGP's built-in Kotlin support (no separate Kotlin Android plugin, no kapt) |
| Build | Gradle Kotlin DSL + version catalog, AGP | Gradle 9.9.3, AGP 9.5.3 | |
| Annotation processing | KSP | 2.3.15 | Room only |
| UI | Jetpack Compose + Material 3 Expressive | BOM 2026.12.00 (UI 1.13.1, Material 3 1.5.0) | `HorizontalFloatingToolbar` for the floating nav; Expressive opt-ins are acceptable |
| Architecture | Single activity, MVVM + UDF (ViewModel + `StateFlow`) | Lifecycle 2.11.1, Activity Compose 1.13.0 | Google's recommended app architecture |
| DB | Room 3 + bundled SQLite driver | Room 3.0.3, `sqlite-bundled` 2.7.1 | Kotlin-first rewrite, coroutines throughout, KSP only |
| Settings | DataStore (Preferences) | 1.3.0 | Health Connect switch, backup folder, available plates |
| DI | Manual (one `AppContainer`) | - | A handful of ViewModels and one DB; no annotation processing or startup cost |
| Navigation | Navigation 3 + `lifecycle-viewmodel-navigation3` | 1.2.2 / 2.11.1 | Compose-first, built-in predictive back; keys via kotlinx-serialization 1.13.0 |
| Async | Coroutines + Flow | 1.11.0 | |
| Workout paging | `HorizontalPager` | (Compose) | Built-in |
| Reorder | `sh.calvin.reorderable` | 3.1.0 | Best Compose drag-to-reorder for LazyColumn |
| Charts | Custom Compose `Canvas` | - | Sparklines, bars, calendar grid and one line chart; no dependency, full control over frame cost |
| How-to links | Custom Tabs (`androidx.browser`) | 1.10.0 | No API key |
| Health | Health Connect client (optional) | 1.1.0 | Gym time + body weight |
| Perf tooling | Macrobenchmark, Baseline Profile plugin, JankStats, profileinstaller | 1.5.0, 1.5.0, 1.0.0, 1.4.1 | Section 6 budget |
| Min SDK | 35 | Target/compile 37 | Personal phone only (Samsung S24, Android 17) |

Considered and rejected: Flutter / React Native / Compose Multiplatform (Android-only app, plain Compose is the native path), SQLDelight (no gain over Room 3), Hilt / Metro (overkill for this size), Vico (heavier than the charts need).

## 5. Data model

```
Exercise(id, name, aliases, primaryMuscles, secondaryMuscles, equipment, incrementGrams, barGrams?, howToUrl, isCustom, rating)
    -- rating = -1 dislike, 0 none, 1 like
Tag(id, name, kind)
    -- kind = UNAVAILABLE (built-in, one row) or CUSTOM
ExerciseTag(exerciseId, tagId)
    -- incrementGrams is the swipe step for weight
    -- barGrams is the empty bar for the plate hint; null for non-bar equipment
    -- muscles are a fixed MuscleGroup enum, not free text

Program(id, name, isActive)
ProgramDay(id, programId, order, name)
ProgramExercise(id, dayId, exerciseId, order, repMin, repMax, setTypes, note)
    -- the template; setTypes is the ordered list of set types, its size is the set count

Workout(id, date, dayId, order, feel?)
    -- one planned or done workout; created (copy-on-write) from the template when first shown or edited
WorkoutExercise(id, workoutId, exerciseId, order, repMin, repMax, setTypes, note)
    -- that workout's own copy of the plan

SetLog(id, workoutExerciseId, exerciseId, order, weightGrams, reps, type, rpe?, completedAt)

Session(id, workoutId, startedAt, endedAt?, startSource, endSource, healthConnectId?)
    -- sources: BUTTON or AUTO (section 3.3); endedAt null while running

FocusNote(id, exerciseId?, text, createdAt, expiresAt, dismissed)
    -- from AI imports (section 3.7)

BodyWeight(id, date, grams, source)
```

- **Copy-on-write workouts** replace per-week overrides and `effectiveFromWeek` versioning. "This workout only" edits that workout's rows. "All following workouts" edits the template and regenerates future workouts that have nothing logged. Past workouts are frozen by construction.
- **Weights are integer grams**; kg/lb is display-only. No floating point in storage or math.
- **Weeks** are derived from `Workout.date` (ISO week of the date), never stored as an integer key.
- **Previous / prefill** = the most recent logged sets of the same exercise, regardless of week or day.

No progression engine: the app records, it does not prescribe. Progression advice comes from the optional AI round-trip (section 3.7).

## 6. Performance budget

Measured on release builds only (R8 full mode, Baseline Profile installed), on the target device: Samsung Galaxy S24 (Exynos 2400, 120 Hz).

| Metric | Target |
|---|---|
| Cold start to full display (today's workout data on screen, `reportFullyDrawn`) | < 400 ms |
| Warm start | < 150 ms |
| Pager swipe, row expand, value swipe, drag reorder | Missed vsyncs < 1% of presented frames, P95 frame CPU time < 10 ms (the glass blur costs ~1.3 ms of it; 8.3 ms was only reachable without blur). Accepted exception: value swipe runs 11-19 ms P95 because every chip step makes both glass bars re-render their blur (8 ms with blur off); kept for the glass look |
| Set confirm tap to UI update | < 16 ms |
| Stats screen open (full history) | < 100 ms |

Practices:
- **Baseline Profiles** generated for startup, workout view, row expand, pager swipe, and edit-mode drag.
- **Compose discipline**: immutable UI state, stable `key`s in lazy layouts and pager, fast-changing values (drag offset) read in lambdas or `graphicsLayer`, `derivedStateOf` for computed values.
- **No main-thread I/O**: Room 3 via Flow and suspend functions, DB opened off the main thread, Health Connect initialized lazily after the first frame.
- **Indexes** on `SetLog(exerciseId, completedAt)`, `Workout(date)` and foreign keys.
- **No precomputed aggregates** until a benchmark shows a need. Years of personal logs are tens of thousands of rows, which indexed SQLite queries in milliseconds.
- **No heavy SDKs**: no analytics, ads, or crash SDKs. Minimal dependency list.
- **Tooling**: Macrobenchmark module (startup + frame timing) and JankStats from milestone 1. Benchmarks run on the physical device at the end of every milestone; a regression blocks the milestone. Smoothness is judged from SurfaceFlinger present timestamps (`scripts/present_jank.sh`), because Macrobenchmark's P99 frame overrun also counts buffer-stuffed frames that present on time.

## 7. Milestones

1. **Skeleton** - project setup, theme (dark, monochrome), floating nav bar, Room 3 schema, seed exercises, seed the program from the screenshot. Macrobenchmark module, Baseline Profile generator, JankStats, R8 full mode.
2. **Workout view** - pager by workout, rows with expand, one-tap exercise logging, swipe/tap value editing, set add/remove swipes, history editing, plate hint, last-session caption, `(?)` Custom Tab.
3. **Edit mode** - reorder, edit sets/reps/types/increment, swap, add/delete, apply-scope choice.
4. **Sessions** - session button, auto-start/stop, bulk-logging detection, keep-screen-on.
5. **Markdown + AI round-trip** - exporter, parser, diff preview, auto-export folder, round-trip tests, export for AI, share-target import, focus notes.
6. **Metrics** - visits heatmap, durations, e1RM, volume, body weight entry.
7. **Health Connect** - write sessions, read body weight.
8. **Polish** - haptics, EN/RU strings, home screen widget (Glance) with today's workout.

Every milestone ends with a benchmark run against the performance budget.

MVP = milestones 1-3 plus Markdown export. That already replaces the table in the screenshot.

### Seed program (first gym session)

One program, "Full Body", with three days done in any order. Every swipe step is 1 kg (loads never change by fractions); a seed version moves older installs to it. Existing installs get days B and C (and their new library exercises) once, through a seed version kept in settings, and only if the program still has a single day.

Workout A, 26 working sets. The values from the first session are seeded as a logged workout dated 2026-12-09, so prefill starts from real numbers. Its set times are unknown, so the session duration is unknown.

| # | Exercise | Muscles | Sets × reps | Logged | Swipe step | Note |
|---|---|---|---|---|---|---|
| 1 | Barbell Squat | Quads, glutes | 3 × 8 | 100 kg | 1 kg | |
| 2 | Bench Press | Chest | 3 × 10 | 80 kg | 1 kg | |
| 3 | Chest-Supported Row | Back | 3 × 8 | 110 kg | 1 kg | |
| 4 | Machine Leg Curl | Hamstrings | 3 × 12 | 80 kg | 1 kg | |
| 5 | Dumbbell Lateral Raise | Side delts | 3 × 12 | 5 kg | 1 kg | |
| 6 | EZ-Bar Curl | Biceps | 3 × 12 | 20 kg | 1 kg | |
| 7 | Cable Triceps Pushdown | Triceps | 3 × 12 | 32 kg | 1 kg | |
| 8 | Seated Calf Raise | Calves | 3 × 12 | 80 kg | 1 kg | Machine starting resistance: 43 kg |
| 9 | Machine Crunch | Abs | 2 × 12-15 | | 1 kg | |

Workout B (back, shoulders, hamstrings), 25 working sets.

| # | Exercise | Muscles | Sets × reps | Note |
|---|---|---|---|---|
| 1 | Romanian Deadlift | Hamstrings, glutes | 3 × 8-10 | |
| 2 | Lat Pulldown | Lats | 3 × 8-12 | Or pull-ups |
| 3 | Incline Dumbbell Press | Upper chest | 3 × 8-12 | |
| 4 | Leg Press | Quads, glutes | 3 × 10-12 | |
| 5 | Seated Dumbbell Press | Front delts | 2 × 8-12 | |
| 6 | Cable Lateral Raise | Side delts | 2 × 12-20 | |
| 7 | Reverse Pec Deck | Rear delts | 2 × 12-20 | |
| 8 | Hammer Curl | Biceps, forearms | 2 × 10-12 | |
| 9 | Seated Calf Raise | Calves | 3 × 12-20 | |
| 10 | Machine Crunch | Abs | 2 × 12-15 | |

Workout C (balanced, arms and isolation), 25 working sets.

| # | Exercise | Muscles | Sets × reps | Note |
|---|---|---|---|---|
| 1 | Bulgarian Split Squat | Quads, glutes | 3 × 8-12 | |
| 2 | Machine Chest Press | Chest | 3 × 10-12 | Or dumbbell bench press |
| 3 | Seated Cable Row | Upper back, lats | 3 × 10-12 | |
| 4 | Neutral-Grip Lat Pulldown | Lats | 2 × 10-12 | |
| 5 | Machine Leg Curl | Hamstrings | 3 × 10-15 | |
| 6 | Cable Lateral Raise | Side delts | 3 × 12-20 | |
| 7 | Machine Preacher Curl | Biceps | 2 × 10-12 | |
| 8 | Cable Triceps Pushdown | Triceps | 2 × 10-15 | |
| 9 | Reverse Pec Deck | Rear delts | 2 × 12-20 | |
| 10 | Seated Calf Raise | Calves | 2 × 15-20 | |

## 8. Risks

- **Template vs history drift**: editing the program must not rewrite past workouts. Solved by copy-on-write `Workout` rows and storing logs with `exerciseId`.
- **Wrong auto sessions**: a forgotten set logged hours later could stretch a session. Mitigated by the 45-minute inactivity split and bulk-logging detection; the button gives exact times when used.
- **Auto-stop timing**: ending a session 45 minutes after the last set must not need a running process. Use a WorkManager job scheduled on each logged set (or compute the end lazily on next app open).
- **Gesture conflicts** between pager, drag, set swipes and expandable rows. Solved by disabling pager swipe in edit mode, keeping drag on handles / long-press only, and paging only from the header bar. Set swipes need a clear horizontal start and a distance threshold, and both directions are undoable.
- **Accidental value changes** from swiping a chip while scrolling. Mitigated by requiring a clear horizontal start and touch slop before the chip claims the gesture, and by the fact that changing a value does not log it.
- **Markdown ambiguity**: AI output can be sloppy. Strict structure, lenient tokens, clear line-numbered errors, diff preview before applying.
- **Data loss** with no cloud: optional auto-export folder plus Android Auto Backup for the DB.
