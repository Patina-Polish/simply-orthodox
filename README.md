# Simply Orthodox

An Android home-screen widget showing the day's Orthodox Christian calendar —
fasting rules, feasts, commemorated saints, and scripture readings — sourced from
[orthocal.info](https://orthocal.info).

No account, no tracking, no ads. Calendar data takes one network call per calendar per
day, cached on disk, and one for each month you look at.

---

## What it does

**Home-screen widget.** Add one or several. Each widget is configured independently:

| Setting | Options |
|---|---|
| Calendar | Gregorian or Julian; a new widget starts with the app's |
| Theme | System, Light, Dark, Transparent |
| Date style | Full, Long, Medium, Short, or hidden |
| Font scale | Small → Large |
| Sections | Fasting, feasts, saints, readings — toggle individually |

The widget resizes responsively: at small sizes it trims to the essentials, at
larger sizes it shows the full day. It refreshes at local midnight, on timezone or
clock changes, and retries on reconnect if the device was offline.

**In-app day browser.** Open the app for the same content in full. Fling left/right
to step a day, tap "Today" to come back. The fasting card says what to avoid and what is
allowed.

**Scripture readings.** Tap a reading on Home to read it in the King James Version. Works
offline for days you've already opened. A few Vespers readings show only their reference,
because that translation is under copyright.

**Month view.** Tap the calendar icon to see a month's fasts and great feasts at a glance,
and tap a day to open it. Each kind of fast has its own shape and color, with a key below.
This month and next work offline once you've opened them; other months need a connection.

**News.** Headlines from Orthodox outlets across jurisdictions, each with its own color.
Pick the outlets and topics you follow, sort them, or show only today or this week. Tap
a headline to read it on the outlet's own site. The app reads a single file that a
scheduled job rebuilds every two hours, so it never puts load on the outlets. The list of
outlets is [news/sources.json](news/sources.json).

**Daily notification.** Optional summary at a time you pick.

**Prayer hours.** The First, Third, Sixth and Ninth Hours in full, with the hymns for
the day on either calendar: the tone, the feast, the fast or the saint. Works offline,
apart from the saint. Optional reminders at each hour, each with its own time.

**Icons & Saints catalogs.** Browsable A–Z lists with a fast-scroll rail. Tap an
entry for its detail page and image. Long-press to favorite — favorites float to
the top of the list, and you can opt into a daily alert when one of them is
commemorated.

---

## Project status

The app builds, runs, and the calendar side of it is complete and covered by tests.

**The Icons and Saints catalog is a first pass**: 1,198 saints and 20 icons. The icon
images aren't published yet, so a placeholder shows instead, and no icon is linked to its
saint. The Hours still need checking by a priest or experienced reader. See [docs/ROADMAP.md](docs/ROADMAP.md).

---

## Building

Requires JDK 11+ and the Android SDK (compileSdk 36).

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

Tests are plain host-side JVM tests — no emulator needed. Widget rendering,
notifications, and background scheduling are **not** unit-testable here and must be
verified on a device or emulator.

| | |
|---|---|
| Package | `app.patinaandpolish.simplyorthodox` |
| minSdk / targetSdk | 31 / 36 |
| Widget UI | Jetpack Glance (Compose) |
| App UI | Views + Material 3 with dynamic color |
| Storage | Room (catalog), SharedPreferences (settings) |
| Background work | WorkManager; alarms for reminders |
| Images | Coil |

> **Toolchain note:** the Kotlin version is owned by AGP's built-in Kotlin and
> cannot be bumped independently. See [CLAUDE.md](CLAUDE.md) before touching
> `gradle/libs.versions.toml`.

---

## Architecture

Data flows **API → parse → cache → format → render**. The widget, the in-app Home
pane, and notifications all share the same fetching, caching, and formatting layers,
so they can never disagree about what today is.

Each day is cached twice: parsed in memory, and as raw JSON on disk for the seven
dates nearest today. Only successful responses are cached, so failures retry rather
than sticking.

`docs/EXAMPLES.md` shows a real API response and the widget and notification output
it produces. `CLAUDE.md` documents the module layout and the non-obvious behaviors
worth reading before changing anything.

---

## Credits

Calendar data from the [orthocal.info](https://orthocal.info) API. The Hours are from
G. V. Shann's *Euchology* (1891), transcribed by the
[Christian Classics Ethereal Library](https://ccel.org), with psalms from L. C. L.
Brenton's Septuagint (1851). Headlines and excerpts
belong to the outlets listed in [news/sources.json](news/sources.json).
