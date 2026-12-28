# News filtering, sorting and source colors: design

Status: approved in conversation 2026-12-28. Nothing is built yet.

## Why

Let people settle on the outlets they follow, reorder the headlines, and recognize
an outlet at a glance. Topics come later.

## What people see

```
[All] [● OCA] [● OT] [● IOCC] …   ⇅
Updated 2 hours ago · This week · Oldest first
┃ [OCA]  Headline…
```

- **Outlet chips:** tap one or more to show only those. "All" clears the choice. The
  choice is remembered between launches.
- **⇅ menu:** sort by newest, oldest or outlet (A–Z, newest first within each); show
  any time, today (since local midnight) or this week (the last 7 days). Survives
  rotation, but goes back to newest and any time when the app is reopened.
- **The "Updated" line** names any sort or time choice that isn't the default, since
  the menu hides it.
- **No matches:** a message and a "Clear filters" button, with the chips still there.
  It resets outlets and time, and leaves the sort alone.
- **Cards:** the stripe and a short badge take the outlet's color. The full name stays
  on the card, so color is never the only clue.

## Colors

Set by hand in `news/sources.json` with the badge text, and published in `news.json`,
so a new outlet needs no app update. White text must read on each (contrast 4.5:1 or
better; tested). In dark mode the app mixes in 45% white and uses black text. In News a
color means the outlet only, never the liturgical meaning it has on Home.

| id | short | color |
|---|---|---|
| orthochristian | OC | `#1F5FAE` |
| orthodox-times | OT | `#B3262E` |
| oca | OCA | `#2E7D32` |
| orthodox-observer | OO | `#6B3FA0` |
| serbian | SOC | `#6D4C41` |
| rocor-eastern | EAD | `#00707A` |
| basilica | BAS | `#8A6100` |
| assembly | AOB | `#455A64` |
| iocc | IOCC | `#AD1457` |

About 8 colors can be told apart, so past that the badge does the work and colors may
be close or repeat.

## Two weeks of posts

Ten posts per outlet covers under two days for busy ones, so "this week" would miss
posts. The job now adds each fetch to what it already published and keeps, per outlet,
posts from the last 14 days, always at least the newest 10, and at most 150. It fills
in over the first two weeks. Still one request per outlet per run.

Because the published file now holds posts the feeds no longer do, a run that can't
read it must fail without publishing. A missing file (404) still counts as a first run.

## Approaches

- **Color and badge set in the source list (chosen):** hand-picked, no app release.
- **Color computed from the outlet's id:** no upkeep, but colors clash at random.
- **Colors in the app:** a new outlet would need an app update.

For filtering, chips were chosen over a filter dialog because the choice stays visible.

## Not included, best first

1. **Topics.** Outlets' own tags mapped to a short list: Parish life, Statements,
   Saints & feasts, Humanitarian, Ecumenism, Theology. Eight of nine outlets tag posts,
   but the tags are messy.
2. A "new since your last visit" divider.
3. Hiding Basilica's daily-saint posts, which repeat Home. Topics would cover it.
4. Save for later, and share.

## Known limits

- A post an outlet deletes can stay listed for up to two weeks.
- If the published file is ever corrupt, runs fail until someone replaces it.
