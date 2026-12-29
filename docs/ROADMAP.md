# Roadmap

Where the project actually stands and what's worth doing next. Written 2026-08-01.

## Fill the Icons and Saints catalog

**On hold and hidden in the app since 2026-12-28.** The first review showed that scraping
every link on Wikipedia's saint lists brings in towns, events and doctrines, and the bios,
feast days and icons were uneven. The plan is to start from a list of about 100 chosen
saints, fetch only those, clean them up, and find an icon for each by name.

**To show it again:** remove `android:visible="false"` from `nav_icons` and `nav_saints`
in `drawer_menu.xml`, and `android:visibility="gone"` from the followed-saints card in
`content_settings.xml`.

Everything is built (2026-12-28, see
`docs/superpowers/specs/2026-12-28-saints-icons-delivery-design.md`) and checked on a
phone with test data. The shipped catalog is **empty** because nothing is approved yet.

1. In `ortho_scraper`: `main.py curate`, saints first, then icons.
2. `main.py export --output app.db`, commit `curation.json` and `published/`, and turn on
   GitHub Pages for that repo (source: GitHub Actions).
3. Here: `python3 tools/import_catalog.py <app.db>`. If an empty catalog was already
   committed, raise `CATALOG_VERSION` and build first.

The collected icons are thin: many are Western paintings or church buildings. Better icon
sources may matter more than anything in the app.

## Prayer-hours text

`FixedHourTextProvider` returns the literal words `"first"`, `"third"`, and so on. The
real source is undecided.

## Verify the follow-alert pipeline end to end

Follow alerts are wired but have never been confirmed to fire. There is no unit test
that can confirm it — WorkManager, notification posting, and the daily chain are all
device-only.

Once the real catalog lands: star a saint whose name you have confirmed appears in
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
