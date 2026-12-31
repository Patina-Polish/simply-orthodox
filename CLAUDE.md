# Simply Orthodox

Android home-screen widget that shows the day's Orthodox Christian calendar
information — fasting rules, feasts, commemorated saints, and scripture readings —
from the **orthocal.info** API (`https://orthocal.info/api`). Each widget is
independently configurable, and an optional daily notification summarizes the day.

- **Package / namespace:** `app.patinaandpolish.simplyorthodox`
- **minSdk 31, targetSdk/compileSdk 36**
- **Widget UI:** Jetpack **Glance** (Compose-based)
- **App UI (launcher + config):** Views + Material 3

> **Always make code changes from the perspective of the `ponytail` skill** —
> apply it before writing or modifying any code in this repo.

## Build & test

```bash
./gradlew :app:testDebugUnitTest   # host-side unit tests
./gradlew :app:assembleDebug       # build the APK
```

Tests are plain JVM unit tests (no instrumentation). `org.json` is added as a
`testImplementation` so the parser runs on the host. Widget/notification behavior
(RemoteViews, WorkManager, notifications) is **not** covered by unit tests — it
must be checked on a device/emulator.

`.github/workflows/tests.yml` runs these, a build, and the Python tests on every pull
request and push to `main`.

## ⚠️ Toolchain gotcha: Kotlin version is owned by AGP

This project uses **AGP's built-in Kotlin** (no `org.jetbrains.kotlin.android`
plugin). The Kotlin compiler version is whatever AGP bundles — currently **2.2.10**
for AGP 9.2.1.

- The Compose Compiler plugin pin **must equal** that Kotlin version. It's wired as
  `compose-compiler = { id = "...plugin.compose", version.ref = "kotlin" }` with
  `kotlin = "2.2.10"` in `gradle/libs.versions.toml`.
- The serialization plugin (`kotlin-serialization`) is pinned to the same version ref.
- **You cannot bump Kotlin independently.** Setting the Compose pin higher is a
  no-op — AGP overrides it back to its built-in version.
- Opting out via `android.builtInKotlin=false` + the standard Kotlin plugin
  fails ("plugin already on the classpath with an unknown version").
- To actually move to a newer Kotlin, bump **AGP** to a release whose built-in
  Kotlin is that version. As of this writing, no AGP release (incl.
  `9.4.0-alpha01`) bundles Kotlin 2.4.0 — they all still ship 2.2.10.

### KSP under built-in Kotlin

Room's annotation processor runs via **KSP**, which registers its generated
sources through the `kotlin.sourceSets` DSL — and built-in Kotlin forbids that
("Using kotlin.sourceSets DSL to add Kotlin sources is not allowed"). The fix is
`android.disallowKotlinSourceSets=false` in `gradle.properties` (currently an
*experimental* flag; it prints a warning but works). The KSP plugin version is
`<kotlin>-<ksp>` and its kotlin half **must equal** AGP's built-in Kotlin
(`2.2.10-…`), same rule as the Compose pin.

## Architecture

Data flows: **API → parse → cache → format → render**. The render targets (widget,
notification) share the same data, caching, and formatting layers.

### `data/` — data, caching, config
- `OrthoDay` / `Reading` — domain model (only the fields the app uses).
- `OrthocalApiClient` (`DaySource`) — fetches raw JSON via `HttpURLConnection`.
  Two calendars: `gregorian` and `julian`. Always call them that, never "New"/"Old Calendar".
- `OrthocalParser` — JSON → `OrthoDay`. Pure, host-testable (uses `org.json`).
- `OrthoRepository` — the only way to get a day: `load(date, useJulian)`. It owns
  threading and the app's calendar (`useJulian`, chosen in Settings, Gregorian until
  then; only widgets pass their own),
  and returns null when a day can't be loaded. `loadMonth(month)` gets a whole Gregorian
  month in one request, kept apart because its days lack verses and saints' lives. This
  month and next are saved in their own file for offline, and fetched again after a week.
  **Two caching layers:**
  1. **In-memory** parsed `OrthoDay` (process-wide singleton via `create()`), so
     repeated renders (cosmetic config changes) skip disk + JSON parse.
  2. **On-disk** `DayCache` — raw JSON per calendar for the **7 dates nearest today**
     (`KeyValueStore`/`PrefsKeyValueStore`), so browsing never evicts today.
  Only successful, parseable responses are cached, so failures retry.
- `DayContent.kt` — `OrthoDay.title(style)` and `OrthoDay.sections()`: what a day has to
  show, shared by the widget, Home and the daily notification. Sections keep their
  items as separate lines (`DayLine`), each with the reading or fast it's about. Renderers
  pick `stacked` or `oneLine`, or draw the lines themselves; they don't go back to the day.
  `SectionKind` owns each section's name and icon. Pure, host-testable.
- `Fasting.kt` — `OrthoDay.fastRule()`: what the day's fast avoids and allows, only when
  orthocal's list, level and wording all agree. Otherwise null, and the UI shows orthocal's
  wording: **never guess**. A new wording needs a row in `ALLOWED`. `fastKind` is the month
  view's mark, `greatFeast` names its great feasts. Pure, host-testable.
- `Passage.kt` — `Reading.label` and `Reading.paragraphs()`, for the reading page. Verses
  come with the day (King James, asked for by name in `OrthocalApiClient` because the page
  credits it), in the order they're read, so don't sort them. ⚠️ `OrthocalParser` drops a
  passage whose verses have **no book**: those are Archimandrite Ephrem Lash's translations,
  which are under copyright. Don't go by the word "Composite"; some of those are King James.
- `Coming.kt` — `coming(today, useJulian)`: the next great feast or start of a long fast, for
  Home's "Theophany in 7 days". Uses the Hours' feast table, so it works offline. Pure,
  host-testable.
- `Vestment` + `OrthoDay.vestment(kind)`: the liturgical color of a day's section, each
  color with **one meaning only** (see the table in
  `docs/superpowers/specs/2026-12-28-liturgical-icon-colors-design.md`). Goes by the
  wording of feast and saint names. Pure, host-testable. Drawn as a
  disc behind the section icon: on widgets whose `liturgicalColors` is on, and always
  on Home, which also washes the card in it.
- `WidgetConfig` + `WidgetPreferences` — per-`appWidgetId` settings, saved as one JSON
  value per widget (kotlinx.serialization) and deleted when the widget is removed. A
  new setting is a property with a default; no storage code. Property and enum names
  are the saved format, so renaming one resets it on people's widgets. Enums: `WidgetTheme` (System/Light/Dark/Transparent),
  `DateStyle` (Full/Long/Medium/Short/None, mapping to `java.text.DateFormat`,
  except Short, which is always dd/MM/yy),
  `FontScale`.
- `News.kt` — `NewsRepository` / `NewsParser` / `NewsItem`. Reads only our published
  `news.json` (see "News feed" below), at most every 2 hours, and falls back to the
  saved copy when a fetch fails.
- `Hour` — enum of the four canonical prayer hours (`FIRST`/`THIRD`/`SIXTH`/`NINTH`),
  each with a default time, its name and the verse its reminder shows.
- `Hours.kt` — the rules for **what to pray when**: `hourPlan(hour, date, useJulian, day)`
  names the texts an Hour uses, and is all `HourText.blocks(plan)` needs. Pure, host-testable. Everything but the saint is worked
  out from the date, so it works offline. The table is in
  `docs/superpowers/specs/2026-12-30-prayer-hours-design.md`. `saintOf` reads the kind of
  saint from orthocal's wording. When that is unclear it returns null and the day gets the
  weekday's hymns: **never guess**, a wrong hymn is worse.
- `HourText` — the words, all in `assets/hours.txt`: a `[key]` line, then the text. A text
  used twice has both keys (`[trop.mon trop.angels]`), so a correction is made once.
  `blocks(...)` puts an Hour together, under
  headings. A paragraph in (brackets) belongs to the prayer before it: "(Say 3 times)" is
  its count, anything else is what to do after it. Prayers are from Shann's *Euchology* (1891) and
  psalms from Brenton (1851), both public domain. **Don't paste in a modern
  translation**: most are copyrighted. A new hymn set needs a table entry and its texts,
  and `HourTextTest` fails if either is missing.

### `widget/` — Glance widget
- `OrthoGlanceWidget` (`GlanceAppWidget`) + `OrthoGlanceWidgetReceiver`. Responsive
  via `SizeMode.Responsive` (compact / medium / large size buckets).
- `WidgetUi` — the Glance composables; theme colors, tinted section icons,
  size-aware section trimming.
- `RefreshScheduler` + `WidgetRefreshWorker` — WorkManager refresh: daily at local
  midnight (network-constrained, so it fires on reconnect after offline/airplane),
  on timezone/clock change (`TimeChangeReceiver`), and a retry on connectivity.
- Section icons (`ic_section_*`) are tintable vector drawables.

### `data/catalog/` — browsable Icons & Saints catalogs
Backs the **Icons** and **Saints** hamburger panes. A **Room** DB that ships whole in
`assets/catalog.db` and is never written by the app. Text, links and credits work
offline; only images need a connection.
- **Where it comes from:** the `ortho_scraper` repo. You approve entries there
  (`main.py curate`), run its `export`, then here
  `python3 tools/import_catalog.py <export.db>`. Its tests:
  `python3 -m unittest discover -s tools`.
- ⚠️ **Raise `CATALOG_VERSION` whenever the content changes**, not just the columns:
  phones keep their copy until it goes up. Then build once (Room writes the new
  `app/schemas/.../N.json` the import reads). The import refuses a changed catalog with
  the committed version.
- `CatalogEntryEntity` / `IconSaintEntity` / `CatalogDao` / `CatalogDatabase` — Room
  layer. `linkedTo(id)` reads the icon-saint pairs from either side. New columns also
  need `import_catalog.py` and the scraper's `export.py`.
- Ids are `saint:<Wikidata id>` and `icon:<hash of its source address>`. Favorites are
  saved by id, so never change how they're made.
- Images are WebP files on the scraper repo's GitHub Pages (`IMAGE_BASE_URL`), loaded and
  cached by Coil.
- **Every entry's `credit` must be shown.** The licenses require it. A saint page that
  borrows an icon's image shows that icon's credit too (`CatalogRepository.detail`).

### Favorites / follow + commemoration alerts
A single **star** = favorite *and* follow (one combined action). Following an item
makes it eligible for a daily alert when it's commemorated.
- `data/FollowPreferences` — followed item ids (SharedPreferences). The global
  "alert me" switch shares the file but belongs to `Reminders`. ⚠️ Deliberately **outside** `catalog.db` so swapping the
  seeded catalog never wipes the user's favorites. Keyed by catalog item id.
- `notify/FollowMatcher` — **pure, host-testable.** Matches a followed item's name and
  other names against the day's `titles`/`feasts`/`saints` from orthocal, which already
  computes movable feasts. The catalog's `feast_days` decide how strict it is: loose on
  the item's own feast day (one word is enough, one letter may differ), strict on any
  other day (two words that aren't ranks, same spelling, in order). It never alerts on a
  feast day alone; orthocal has to list the saint. So a wrong feast day in the catalog
  costs a one-word name its alert.
- `FollowAlertWorker` — loads today's `OrthoDay`, matches follows, and posts **one**
  alert listing them (channel `followed_days`). Scheduled by `Reminders` at the
  daily-notification time, but **independent of the daily-notification toggle**.
  Tapping it opens the saint; with several, each has a button. It has its own
  notification group, because Android 16 otherwise bundles it with the daily one, and
  tapping a bundle only opens the app. Not covered by unit tests, so check on a device.
  Uses the app's calendar. Orthocal labels a Julian day with its Julian date, so the
  catalog's feast days match on both calendars.

### `ui/catalog/` — catalog UI (Views)
- `AlphabetScrollView` — self-contained compound view: a `RecyclerView`
  (`CatalogAdapter`) plus an `AlphabetIndexBar` A–Z fast-scroll rail, with its own
  loading/empty/message states. Sliding on the rail shows the letter in a bubble beside
  the finger. `search(query)` filters by name and other names (`matching`, ignores accents and titles such as "saint"); the toolbar
  search field in `MainActivity.setupSearch` drives it. Owning its children means the two pane instances
  (Icons, Saints) coexist without view-id collisions. Lazy-loaded on first reveal
  by `CatalogPane.show`. Rows have **no star**: a row tap opens the item,
  a **long-press** raises a one-item favorites popup (`CatalogPane.showFavoriteMenu`).
  **Favorited items float to the top** — the adapter keeps the alphabetical base
  and applies a *stable* favorites-first sort (`resort()`), so each group stays
  A→Z. `isFollowed` supplies order; `refresh()` re-sorts on return from detail
  (`CatalogPane.show`).
- `CatalogDetailActivity` — opened on item tap: image, feast days, text, the linked
  saints or icons (each opens its own page), and credits. The **orans**
  (`ic_orans_praying`) stands in while an image loads or if it can't. A toolbar **star**
  menu item (`catalog_detail_menu`) toggles follow.

### `notify/` — notifications
- `OrthoNotifications` — builds/posts the notifications (daily summary uses
  `DayContent`; `showHour` posts a prayer hour's verse, and tapping it opens that
  Hour, so it has its own notification group as the follow alert does; `showFollowAlert` lists followed items commemorated today).
  Owns three channels: `daily_calendar`, `prayer_hours`, and `followed_days`.
- `Reminders` — every reminder's on/off setting, time and schedule. Three kinds
  (`DAILY`, `FOLLOW`, `HOURS`) and six chained alarms (`ReminderJob`, one per prayer
  hour). **Never schedule or cancel reminders anywhere else**: changing a setting re-arms
  what depends on it (daily and follow share one time), and receivers call `rearmAll()`.
  Preference file/key and `ReminderJob` names are saved on phones, so don't rename them.
  To the minute once the user allows exact alarms (the card in Settings asks), within a
  10-minute window until then. `needExactAlarms()` says whether to show that card, and
  re-arms if the user took them back. Not WorkManager: Android 16 holds a due job up to 31
  minutes to batch it with others. To see them: `adb shell dumpsys alarm`.
- `ReminderReceiver` — an alarm went off: re-arms it for tomorrow, then shows the prayer
  hour or starts the worker that loads the day (`DailyNotificationWorker`,
  `FollowAlertWorker`).
- `BootReceiver` — on `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`, and when exact alarms are
  allowed, re-arms everything
  (as `TimeChangeReceiver` does on a clock or time zone change). **By design it does NOT
  re-arm after a user force-stop** — that deliberately kills scheduled work and we
  honor it; only reboots/updates restore.

### App UI
- `MainActivity` — a `DrawerLayout` shell (hamburger via `ActionBarDrawerToggle`)
  with six swappable panes toggled by visibility (`showPane`), not fragments —
  Home, News, Widgets, Icons, Saints, Settings (the catalog panes are described above).
  It holds only the drawer, toolbar and Home's wiring. Each other pane has a `…Pane` class
  that sets itself up in `onCreate`. **Put a pane's behavior there, not in `MainActivity`.**
  A new pane needs an entry in `setupPanes`, a view and a drawer item:
  - **Home** — `HomeView` + `HomeViewModel` (`ui/home/`). The model owns the shown date
    and its load: a new date cancels the previous load, and the date survives rotation.
    The view shows the date small, the day's name (`OrthoDay.headline`), then
    `OrthoDay.homeSections()` as cards (`item_day_section`), what's celebrated first.
    `OrthoDay.celebration` adds a line only for what no card already says.
    **Any date is browsable:** a horizontal fling steps ±1 day, the toolbar calendar
    icon opens the month view, and "Today" (hidden while on today) returns.
    The Fasting card shows its line's `fastText` (`ui/FastText.kt`), shared with the month view; the
    widget and daily notification keep orthocal's wording.
    A feast or saint in the catalog is a link to its page
    (`FollowMatcher.byCommemoration`); a line naming several opens a menu.
    The "What's coming" line shows only on today. The share icon sends `OrthoDay.asText`,
    which follows Home's order and wording.
    The toolbar items live in `home_menu` and stay in `MainActivity`. Home shows
    the Gregorian date, with the Julian one under it when on Julian (`dateHeading`, shared with the Hours); widgets and the
    daily notification show only the Julian one. A saint's page gives both
    (`JulianDate.kt`).
  - **News** — `NewsView` (`ui/news/`), a self-contained list with its own states.
    `NewsFilter.kt` (`data/`) decides what shows and in what order; pure, host-testable.
    Picked outlets and topics are remembered (`NewsRepository`); sort and time reset when
    the app reopens. Posts with no topic are filtered as `UNLABELED`. Here a color means
    the outlet, not its liturgical meaning.
    `NewsPane` loads when the pane opens and on resume; the repository decides whether to fetch.
    Tapping an item opens the outlet's page in the browser.
  - **Widgets** — `WidgetsPane` (`ui/widgets/`): pin-a-widget (which then opens that widget's settings) + the "edit existing widgets" list.
  - **Settings** — `SettingsPane` (`ui/settings/`): the app's calendar (Home, the notifications, and any widget with no
    saved settings, such as one added from the app), then a switch per `ReminderKind`
    and a time button per reminder time, all bound to `Reminders` by one shared flow
    (which requests POST_NOTIFICATIONS). Hour rows are built at runtime from
    `ReminderJob`.
- `MonthActivity` + `MonthViewModel` (`ui/month/`) — a month's fasts and great feasts.
  Tapping a day, or picking a distant one in its `MaterialDatePicker`, returns the date to
  Home. Every `FastKind` has its own shape and each day a content description, so color is
  never the only sign. Its colors are the theme's, not liturgical ones. Days stay gray until
  loaded, so they can't pass for days without a fast.
- `ReadingActivity` (`ui/reading/`) — the text of one reading, opened from Home by its place
  in the day's readings. A reading marked "LXX" gets a note that the King James follows the
  Hebrew text. A reading with no text stays a plain line on Home, and a `copyrighted` one says why.
- `HoursActivity` (`ui/hours/`) — today's four Hours, one to a tab, opened from the menu or
  a reminder. The bar under the tabs names the section on screen and opens the table of
  contents. Shows at once without the day, then again if the day's saint changes the
  hymns.
- `OrthoWidgetConfigureActivity` — the widget configuration screen.
- `OrthoApp` — `Application`; applies Material You dynamic color, holds a
  process-wide `appScope`.

## News feed (`news/`, `.github/workflows/news.yml`)

A GitHub Action runs `news/build.py` every 2 hours. It fetches the RSS/Atom feeds in
`news/sources.json` and publishes one `news.json` to GitHub Pages
(`https://patina-polish.github.io/simply-orthodox/news.json`).

- **The app must never contact a news outlet itself**: no feeds, images, or
  prefetching. Many are small sites; one request per run has to stay the total
  whatever the install count.
- Add or remove an outlet by editing `sources.json`. Treat an `id` as permanent. Each
  needs a `short` badge (1-4 characters) and a `color` that white text reads on; the
  tests check both. The app gets them from `news.json`, so no app release is needed.
- `topics.json` maps outlets' tags to our topics; a source's optional `topic` is its
  default when no tag matches. Topics are worked out on every run, so a changed rule
  relabels old posts and needs no app release. Treat a topic `id` as permanent too.
- The published file is also the archive: each run adds to it and keeps two weeks per
  outlet (at least 10 posts), because feeds list only their latest few. So a failed feed
  keeps its items, and the run fails without publishing if every feed fails or the
  published file can't be read. A 404 counts as a first run.
- If an outlet refuses the job, drop it. Don't disguise the User-Agent.
- GitHub disables the schedule after 60 days without repo activity. Re-enable it in
  the Actions tab.
- Tests: `python3 -m unittest discover -s news` (standard library only).

## Non-obvious behaviors (read before changing these)

- **Glance config must be read inside the composition.** `OrthoGlanceWidget`
  reads `WidgetPreferences.load(...)` *inside* `provideContent { }`, not before it.
  Reading config before `provideContent` captures stale values, so setting changes
  wouldn't appear on refresh. Glance also keeps a composition alive for a while after
  a render, and updates in that time don't re-run `provideGlance`. So `save` bumps a
  Compose state that `load` reads, and the day reloads when the calendar changes or
  `reloadDay()` is called, which a refresh or a tap must do before updating. To check: save
  two different settings in a row, within a few seconds; and go offline, tap the widget,
  then reconnect.
- **Refresh-on-save is in-process, not WorkManager.** `OrthoWidgetConfigureActivity`
  renders via `lifecycleScope` + `updateAll(...)` and only calls `finish()` after
  the render is pushed (with a timeout guard). This is what makes saves feel
  instant; routing saves through WorkManager added perceptible latency.
- **Avoid `getGlanceIdBy(...)` in fire-and-forget scopes** — it can throw and the
  exception is swallowed, silently skipping the update. Use `updateAll(context)`.
- **Date formatting is locale-aware** (`DateFormat` styles). Locale-sensitive tests
  pass `Locale.US` for determinism.
- **`MainActivity`'s `DrawerLayout` must NOT set `fitsSystemWindows="true"`.** With
  targetSdk 36 edge-to-edge is forced; `fitsSystemWindows` on the `DrawerLayout`
  installs its own inset listener that *consumes* the insets, so child
  `OnApplyWindowInsetsListener`s never fire and content draws under the status bar.
  Instead `applyEdgeToEdgeInsets()` pads the app bar (top) and content (bottom), both at
  the sides too (landscape bars and the camera cutout), and
  pads the `NavigationView` header manually — `NavigationView` only insets its menu
  items, not the header. Every other page calls `padForSystemBars` (`ui/Insets.kt`).

## Examples

See `docs/` for a representative API response and the rendered widget/notification
output it produces:
- `docs/sample-api-response.json`
- `docs/EXAMPLES.md`

## Where things stand

`docs/ROADMAP.md` is the current state of play — read it before picking up work.
The short version: the calendar core (fetch → cache → format → widget/notification)
is finished and tested. **Icons and Saints show a first catalog**, but the icon images
aren't published, and no icon is linked to a saint. Followed-saint alerts work.
**The Hours have real text, but no priest or reader has checked them yet**, and a release
waits for that. Don't add configuration on top of these until they're proven to work with
real content.

`README.md` is the public-facing description of what the app does.
