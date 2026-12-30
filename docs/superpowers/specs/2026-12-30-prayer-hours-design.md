# Prayer hours

**Status:** approved 2026-12-30.

**Why:** the hour reminders still say "first" and "third". Praying the Hours is the most
useful thing the app could offer, and other Orthodox apps already have it.

**What:** the First, Third, Sixth and Ninth Hours as full text, right for the day, for
one person praying without a priest. A reminder opens its Hour. It all works offline.

## Goals

- Someone with no service book can pray an Hour from start to finish, with nothing to
  look up: no "as above", no page references.
- The right form for the day: ordinary, Lenten, Holy Week or Paschal.
- When the app isn't sure, it uses the plainer hymn and never guesses.

**Not doing:** other services, a choice of translations or jurisdictions, audio, text
size settings (the phone's own setting applies), browsing other dates.

**It has failed if** it shows Lenten prayers in Bright Week, addresses a martyr as a
monastic, or leaves an "N." in a prayer.

## Approaches

**The words**

| Source | For | Against |
|---|---|---|
| **Shann's *Euchology*, 1891 (chosen)** | Has nearly everything below; old enough to be public domain | Victorian English; scan errors; few saints have their own hymns |
| AGES | Modern; many saints' own hymns | Mostly noncommercial and share-alike |
| Ponomar | Text and rules for the Hours | GPL data; some related texts say "All rights reserved" |

**The rules**

| Way | For | Against |
|---|---|---|
| **A small function in the app (proposed)** | Offline, any year, easy to test | We own the rules |
| Pages made ahead for each date | Nothing to work out on the phone | Runs out; large; saints change |
| Our own web service | Fixes need no app release | A server to run; needs a connection |

## What the user sees

```
←  Hours
   First   [Third]   Sixth   Ninth

   Wednesday, March 17 · Lent

   O come, let us worship God, our King.
   ...
   PSALM 16
   ...
   Lord, have mercy. (40 times)
```

- **Opening it:** a new "Hours" menu item opens the latest Hour whose reminder time has
  passed today, or the First Hour before that. A reminder opens its own Hour. Tabs
  switch between the four.
- **The page:** one scrolling text for today, on the app's calendar. Short headings mark
  psalms and hymns. Instructions such as "40 times" look different from words to pray.
  Repeated prayers are printed in full each time, except simple counts.
- **Under the date:** the season or feast, and the saint if one is used.
- **At the end:** credits for Shann, CCEL's transcription and Brenton.
- **Reminder text:** the title stays "Third Hour". The line under it is that Hour's own
  verse, such as "Blessed be the Lord God, blessed be the Lord day by day". In Bright
  Week it is "Christ is risen from the dead". Neither needs a connection.
- **Settings:** the rows show only the Hour's name and time.

## The order of an Hour

1. Opening prayers, then "O come, let us worship" three times
2. Three psalms (Septuagint numbers)
   - First: 5, 89, 100
   - Third: 16, 24, 50
   - Sixth: 53, 54, 90
   - Ninth: 83, 84, 85
3. Glory, Alleluia and "Lord, have mercy", each as printed
4. **Troparion of the day**
5. The Hour's own hymn to the Theotokos, and its verses
6. Trisagion through Our Father
7. **Kontakion of the day**
8. "Lord, have mercy" 40 times, then the Prayer of the Hours
9. On Lenten weekdays and Holy Monday to Wednesday, the Prayer of St. Ephraim
10. The Hour's closing prayer, and a reader's ending

Priest's parts are left out or replaced by what a reader says. The ending asks for "the
prayers of our holy Fathers", not Shann's priestly dismissal.

From day 7 to day 38, the leavetaking of Pascha, "Christ is risen" three times replaces
"O heavenly King" in the opening prayers. From Ascension until Pentecost, both are left out.

## What to pray when

Dates use the app's calendar: on Julian, a fixed feast falls 13 days later. "Day" below
counts from Pascha, which is day 0. **The first match wins.**

| # | When | Form | Hymns |
|---|---|---|---|
| 1 | Days 0 to 6 | Paschal Hours, the same for all four | Fixed |
| 2 | Days -6 to -1, Holy Week | Ordinary, plus St. Ephraim on Monday to Wednesday | The day's own |
| 3 | A great feast | Ordinary | The feast's; on Sunday, the tone's first unless it's a feast of the Lord |
| 4 | Days -48 to -9, Monday to Friday | **Lenten:** steps 4 and 7 use the Hour's fasting verses, plus St. Ephraim | Fixed |
| 5 | The days after a great feast, to its leavetaking, if it has one | Ordinary | The feast's; on Sunday, the tone's and the feast's |
| 6 | Sunday | Ordinary | The tone's, plus the Sunday's own or the saint's |
| 7 | Another day with its own hymns in Shann, by date (St. Nicholas) or counted from Pascha (Lazarus Saturday, Mid-Pentecost) | Ordinary | Its own |
| 8 | A saint of rank 2 or higher whose type is clear, except on a forefeast | Ordinary | The shared hymns for that type |
| 9 | Any other day | Ordinary | The weekday's |

- **Row 6 on a saint's day:** a Sunday with its own hymns uses those. Otherwise the saint
  comes from row 7 or 8. Thomas Sunday (day 7) uses only its own.
- **Great feasts** are the twelve, plus the Circumcision, the Nativity and Beheading of
  the Forerunner, Peter and Paul, and the Protection. Palm Sunday, Ascension and
  Pentecost go by day; the rest go by date. Each entry has its last day, which is the
  feast itself when it has no leavetaking.
- **Feasts of the Lord**, which replace the tone's hymns on a Sunday: the Exaltation,
  Nativity, Theophany, Palm Sunday, Transfiguration and Pentecost. The Meeting and the
  Circumcision keep the tone's hymns and add their own.
- **The Sunday after Ascension (day 42)** has three troparia in Shann: the tone's, the
  Fathers' and the feast's. An Hour fits two, so the tone's comes first, then the feast's at
  the First and Sixth Hours and the Fathers' at the Third and Ninth. Its kontakia follow the
  same split.
- **Rank** is orthocal's `feast_level`: 2 is a six-stichera service, 3 a doxology, 4 a
  polyeleos, 5 a vigil. Rows 1 to 5 come first, so a saint never displaces Holy Week,
  Lenten weekdays, a great feast or the days after it. On a forefeast the rank belongs to
  the forefeast, not the saint.
- **Tone:** `(day / 7 - 1) % 8 + 1`, counting days from the most recent Pascha.
- **Two troparia:** the first, "Glory", the second, "Both now".
- **Two kontakia:** an Hour has only one. The first goes to the First and Sixth Hours,
  the second to the Third and Ninth.

**The saint** is the only thing that comes from orthocal. Take the first name in `feasts`,
then the first in `saints`, that clearly says what kind of saint it is (prophet, apostle,
hierarch, martyr, venerable, unmercenary, and so on; one or several; man or woman). "St"
alone isn't clear, so the day gets the weekday's hymns. The name put in place of "N." drops
the title, dates in brackets, places ("of Sicily") and anything after a comma.

**Men and women** have different hymns, but orthocal often gives only "Martyr Agatha". A
short list of women's names settles the known ones. A name that looks like a woman's and
isn't on a list counts as unclear, so nobody is called by the wrong word.

**If the day can't be loaded**, rows 1 to 7 and 9 still work. The page adds: "Couldn't load
today's saint." It says this only when the rules needed the saint, in row 6 or 8.

## How it's built

- **`assets/hours.txt`:** every text once, under a `[key]` line, with `{N}` for a name. A
  plain file, so corrections are easy to read in a diff. Psalms are Brenton's, from
  eBible.org, without their titles.
- **`data/Hours.kt`:** pure and host-testable. The date, calendar and `OrthoDay?` go in, and
  the blocks to show come out. It holds Pascha, the tone, the feast table and the rules.
- **`OrthoDay`** gains `feastLevel`, from `feast_level`. The raw JSON is already cached.
- **`HoursActivity`:** the screen, built with Views like the rest of the app.
- **Deleted:** `HourTextProvider`, `FixedHourTextProvider` and `HourText`. There is one
  source, so the interface has no job.
- No new library, database or setting.

## Preparing the text

CCEL's file is a scan with errors ("thou that earnest to save the world" for "camest").
Copy only the parts used, join the split first letters, fill in every "Vide page", then
compare each passage with the page images. Keep Shann's wording. Use the app's own terms
for headings: "Kontakion", not "Condakion".

## Checks

**Unit tests**

- Pascha and tone on known dates.
- One date for each row, on both calendars, including the Annunciation in Lent, a feast on
  a Sunday, and Holy Week.
- Every day from 2026 to 2046, both calendars, all four Hours: every key exists, no text
  is empty, and no "N.", "{N}" or "Vide" is left.

**Once, by script:** list the saint, type and name chosen for a full year of orthocal, and
read through it.

**On a device:** the reminder opens the right Hour, tabs, large text, TalkBack, dark theme,
airplane mode.

**By a priest or experienced reader, before release:** the rules table and eight printed
Hours (ordinary weekday, Sunday, saint, great feast, Lent, Holy Week, Bright Week, and a
day after a feast).

## Already checked

- The Pascha rule matched orthocal on all 1,461 days compared: 2026 to 2028 Gregorian and
  2027 Julian. The tone differed only on days -8 to 5, where no row uses it.
- Orthocal's rank belongs to the day, not to a saint. A saint listed on a feast's
  leavetaking can look more important than they are. Row 5 comes first for that reason.
- Shann has the four Hours with fasting verses, the Paschal Hours, eight tones, weekdays,
  24 fixed dates, the Triodion and Pentecostarion Sundays, Holy Week, and 20 sets of
  shared hymns for saints.

## Known gaps

- **Royal Hours.** Shann has Good Friday's but not those before Nativity and Theophany. On
  these three days the page shows the ordinary form and says that Royal Hours are
  appointed. Good Friday's could come next.
- **Most saints share hymns.** Their own need another source.
- **Lent leaves out** the kathisma and the Sixth Hour's reading from Isaiah.
- **Wednesday and Friday before Lent** (days -53 and -51) use ordinary Hours, though St.
  Ephraim's prayer is said then too.

## Rubrics

**Settled by a source**

- **Two kontakia:** the OCA's order for [Sunday, February 2, 2025](https://oca.org/PDF/Music/Rubrics/2025-0202-order-services.docx)
  gives the Resurrection's at the First and Sixth Hours and the feast's at the Third and
  Ninth. The [Metropolitan Cantor Institute](https://mci.archpitt.org/singing/Hours.html),
  which is Byzantine Catholic, does the same for a Sunday with a polyeleos or vigil saint.
- **The Meeting on a Sunday:** the same OCA order uses both troparia, the tone's and the
  feast's.
- **St. Ephraim in Holy Week:** said on weekdays through Holy Wednesday, according to
  [Wikipedia](https://en.wikipedia.org/wiki/Prayer_of_Saint_Ephrem). Only an encyclopedia, so
  ask the reader too.

**For a priest or experienced reader to confirm**

1. The kontakion split for lesser saints, and for weekdays with two sets of hymns
   (Thursday, Saturday). The Institute's table differs for an ordinary saint on a Sunday.
2. Holy Monday to Wednesday using the day's own troparion and kontakion.
3. The Annunciation on a Lenten weekday: the feast's hymns, without St. Ephraim.
4. The opening prayers from Bright Week to Pentecost, and whether weekdays in that season
   keep their usual hymns.
5. The last day of each feast.
6. Rank 2 as the point where a saint replaces the weekday.
7. The Circumcision on a Sunday.
8. How the three troparia are shared on the Sunday after Ascension.

## Order of work

1. The text file, with ordinary, Lenten and Paschal forms.
2. The rules and their tests.
3. The screen, menu item and reminders.
4. The year of saints, read through.
5. Review by a priest or reader, then corrections.
