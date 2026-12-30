# Roadmap

Where the project actually stands and what's worth doing next. Written 2026-08-01.

## Finish the Icons and Saints catalog

Both screens have been showing since 2026-12-29, with 1,198 saints and 20 icons (catalog
version 4), and were checked on a phone. Still to do:

- **Publish the icon images.** All 20 addresses return 404, so the app shows its
  placeholder. In `ortho_scraper`, commit `published/` and turn on GitHub Pages (source:
  GitHub Actions).
- **Fix the icon names.** Some are file names ("DSC_7965") or repeats ("Byzantine icon,
  14th Ct.").
- **Link icons to saints.** There are no links yet, so saint pages have no picture.
- **Check the saints.** A rule in the scraper approved 923 of them without a person
  looking, and 206 have no feast day.
- **Check the feast days.** Some look like Old Calendar dates moved 13 days: Jason of
  Thessalonica shows May 11 and January 17, for April 28 and January 4.

**To update the catalog:**

1. In `ortho_scraper`: `main.py curate`, then `main.py export --output app.db`.
2. Here: raise `CATALOG_VERSION`, build once, then run
   `python3 tools/import_catalog.py <app.db>`.

The collected icons are thin: many are Western paintings or church buildings. Better icon
sources may matter more than anything in the app.

## Prayer-hours text

`FixedHourTextProvider` returns the literal words `"first"`, `"third"`, and so on. The
real source is undecided.

## Follow alerts: known limits

Alerts work, and were seen firing on an API 36 emulator on 2026-12-30. Running the whole
catalog against orthocal's 2026 gave 469 alerts for 391 saints, 398 of them on a feast day
in the catalog. Most of the other 71 are relics, synaxes and canonizations. What's left:

- **People who share a full name.** "John of Constantinople" matches several patriarchs.
- **About 800 catalog saints never alert.** Many aren't in orthocal at all.
- **Feast days matter.** One-word names alert only on a feast day in the catalog, so
  correcting those dates corrects alerts too.

Keep **the existing single global toggle**: no splitting favorite from alert, per-saint
lead times, or per-saint notifications without a reason from real use.

## Reminder timing

Android 16 can hold a due reminder up to 31 minutes to batch it with other jobs. This
affects every reminder, and matters most for prayer hours. Exact timing would need
`AlarmManager` instead of WorkManager.

## Calendar coherence

Home, the daily notification and follow alerts all use `OrthoRepository.load`'s
Gregorian default. The Julian option exists only per-widget. Adding an app-wide
setting now means changing that one default (and Settings).

An Old Calendar user therefore gets a Julian widget and a Gregorian everything-else —
their followed saints alert on the wrong day, 13 days off. This is currently a
deliberate deferral (there is no app-global calendar setting) but it reads as a bug
to the user experiencing it. Worth resolving while in the notification code.

## News feed: before a public release

`news.json` is served from GitHub Pages, and its address is compiled into the app.
Point `NEWS_URL` in `News.kt` (and `PUBLISHED_URL` in `news/build.py`) at a domain we
own, and `IMAGE_BASE_URL` in `CatalogEntry.kt` likewise, before other people install it. After that, changing hosts is a DNS change instead
of an app update.

The Serbian Orthodox Church feed fails from GitHub because `spc.rs` sends the wrong
intermediate certificate. It will start working by itself if they fix it.

## Housekeeping

- `ExampleUnitTest` and `ExampleInstrumentedTest` are Android Studio scaffolding.
  Delete them.
- `versionCode 1` / `versionName "1.0"` are untouched defaults. Set them deliberately
  before any release build.
- Release builds have `optimization { enable = false }` — R8 is off. Fine for now,
  revisit before shipping to Play.

## Done and not worth revisiting

The calendar core is finished: fetch, cache, parse, format, widget
render, responsive sizing, midnight/timezone refresh, the day browser, per-widget
config, and the daily notification. Nine host-side test classes cover parsing,
caching, formatting, scheduling, and matching. The hard problems — the Glance
stale-config trap, the edge-to-edge inset conflict, the AGP/Kotlin/KSP version
pinning — are solved and documented in `CLAUDE.md`.
