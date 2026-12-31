# Ideas

Features we thought of and haven't built, in the order we'd take them. Written 2026-12-30.
Problems and release blockers in what's already built are in `ROADMAP.md`.

From the same list, already built: the prayer Hours' text, the scripture reader, the month
view, fasting at a glance, the "What's coming" line, and sharing the day.

## 1. Today's saints' lives

Tap the Saints card on Home to read the day's lives, on a page like the scripture reader.

- orthocal's response for a day already has them in `stories`, and the saved copy keeps
  them, so this needs no new request. The parser drops them today.
- It also covers saints missing from our catalog.
- **First:** find out who wrote the texts and whether we may republish them. Ask orthocal's
  author in the same message as the translation questions in `ROADMAP.md`.

## 2. Name days

Pick your patron saint, and those of family and godchildren, and get a reminder a few days
ahead.

- Builds on following a saint. `ROADMAP.md` rules out per-saint lead times until real use
  calls for them, so **ask a few users first**.

## Smaller follow-ups

- **Save the coming days ahead of time.** The nightly refresh could fetch the next few days,
  so their readings open offline. Today only days the app has loaded are saved. An ordinary
  day is about 3 KB to download.
- **Fetch next month ahead of time.** It's saved only once opened.
- **A small fasting widget**, using `fastRule()`.
