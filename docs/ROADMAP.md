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

## Verify the follow-alert pipeline end to end

Follow alerts are wired but have never been confirmed to fire. There is no unit test
that can confirm it — WorkManager, notification posting, and the daily chain are all
device-only.

The switch is hidden for now: remove `android:visibility="gone"` from the followed-saints
card in `content_settings.xml` to show it. Then star a saint whose name you have confirmed appears in
today's orthocal response, enable *Settings → Followed saints & icons → "Alert me
when one is commemorated"*, set the daily-notification time a couple of minutes out,
and watch.

If it does not fire, suspect `FollowMatcher` first. It requires **all** significant
name tokens of a followed item to appear in one commemoration string — deliberately
precision-over-recall, which means differently-worded entries silently miss. With the
real catalog you can finally measure this: run every catalog name against a year of
orthocal responses and count the misses. Right now the miss rate is a guess.

Only after that is it worth adding configuration on top. A prior design pass
considered splitting favorite from alert, per-saint lead times, and per-saint
notifications, and concluded that **the existing single global toggle is the right
scope** until the pipeline is proven to fire at all.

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
