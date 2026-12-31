# Fasting at a glance, and a month view

Home says what to avoid and what is allowed. A month view shows the same for every day, to
answer "can I plan dinner on the 14th?".

## What orthocal's data looks like

Checked on 2026-12-30 with 31 requests: all of 2026 on both calendars, plus six months
picked for awkward dates in 2010, 2024, 2025 and 2027. That is 913 days, covering every
fast, Holy Week, Bright Week, the fast-free weeks and the great feasts.

- `fast_abstentions` was present on all 913 days. It only ever holds `meat`, `fish`,
  `dairy`, `eggs`, `wine` and `oil`.
- It agreed with the fast level and the exception wording on **all 913**. Each wording
  always came with the same list:

| Wording | Allowed |
|---|---|
| none, "No overrides", "Strict Fast" | nothing on the list |
| "Wine is Allowed" (Holy Saturday) | wine |
| "Wine and Oil are Allowed", "Strict Fast (Wine and Oil)" | wine, oil |
| "Wine, Oil and Caviar are Allowed" (Lazarus Saturday) | wine, oil, caviar |
| "Fish, Wine and Oil are Allowed" | fish, wine, oil |
| "Meat Fast" (the week before Lent) | everything but meat |

- **Allowances on days with no fast.** 53 days say "No Fast" and also "Wine and Oil are
  Allowed" or "Fish, Wine and Oil are Allowed", with an empty list. They are feasts whose
  allowance has nothing to relax. None is a Wednesday or Friday. Shown as no fast.
- The list doesn't mention caviar or shellfish. Only the wording mentions caviar.
- A month's entry equals the day's own response, apart from the text of readings and
  stories, which it leaves out. (Six days compared.)
- On the Julian calendar the month in the address is Gregorian: entry 14 is the 14th in
  Gregorian, labeled with its Julian date.

**What this doesn't prove.** The list and the wording may well come from the same rule
inside orthocal, so their agreement shows consistency, not that a parish keeps that rule.

## The fasting row

`fastRule()` gives a rule only when the list, the level and the wording all agree with the
table above. Anything else (a new wording, a missing list, a mismatch) gives none, and Home
shows orthocal's own wording. **Don't guess**: a wrong rule is worse than none.

Home's Fasting card then reads:

    Apostles Fast
    Avoid: meat, dairy, eggs
    Allowed: fish, wine, oil

Wordings that are names ("Strict Fast", "Fast Free") stay in the first line. Allowances and
"No overrides" go, because the lines below say it. The widget and the daily notification
keep orthocal's wording.

## The month view

- **Entry point: the calendar icon on Home**, which used to open a date picker. People tap
  it to choose a day, and this is a better place to choose one. The picker moves into the
  month view's toolbar, for distant dates.
- A page of its own, like the Hours. Tapping a day returns to Home on that day.
- **Every kind of fast has its own shape as well as a color**, strongest for strict, and a
  key spells out each one in the month. TalkBack reads the date, the rule and the feast.
- The colors are the theme's. The liturgical colors each have one meaning, and purple means
  any fast, so it can't tell fish from no fish.
- A day with a rare or unclear rule (Holy Saturday, Lazarus Saturday) gets a question mark
  and "tap the day", not the nearest common rule.
- Great feasts (orthocal level 6 and up, the ones the app calls "Great feast") get a cross,
  and are named under the grid. Orthocal doesn't say which of a day's feasts is the great
  one, so all are named. It never lists Palm Sunday as a feast, so that comes from the title:
  in 2027 the only feast listed for it is the Evangelist Mark.
- Until a month has loaded its days are gray and have no key, so they can't pass for days
  without a fast.
- Days are numbered in Gregorian, as on Home. On Julian a line says so.

## Loading

`OrthoRepository.loadMonth` makes one request and keeps the month in memory. A response
counts only if it has every day of the month, each on the right weekday: a list out of step
would put a fast on the wrong day.

This month and next are also saved when opened, about 100 KB each on disk, in their own file so
reading a day doesn't load them. There are two slots per calendar, odd and even months, so a
new month replaces the one gone by. After a week a saved month is fetched again, and the old
copy still serves if that fails.

A month's days have no verses or saints' lives, so they never go where `load` looks, in
memory or on disk: opening the month view would replace today's full day. The cost is one
request for a tapped day, which then needs a connection unless it's already saved.

## Left out

- A fasting widget.
- Saving any other month, or fetching next month before it's opened.
- Swiping between months.
- Any rule of our own, or a setting for stricter or milder customs. The key says a parish
  may keep a different rule.
