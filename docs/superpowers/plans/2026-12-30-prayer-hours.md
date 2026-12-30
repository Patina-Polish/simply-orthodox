# Prayer hours: implementation plan

> **For agentic workers:** use superpowers:executing-plans or
> superpowers:subagent-driven-development, task by task. Tick the boxes as you go.

**Goal:** the four Hours as full text, right for the day, offline, opened from the menu or
a reminder.

**Architecture:** `Hours.kt` decides which form and hymns a date gets, as names only.
`HourText.kt` reads the words from one asset and puts an Hour together. `HoursActivity`
shows the result. Only the saint of the day needs orthocal.

**Tech stack:** Kotlin, Views, Material 3 `TabLayout`, JUnit 4. Nothing new.

**Spec:** `docs/superpowers/specs/2026-12-30-prayer-hours-design.md`. Read it first; its
table "What to pray when" is the source for Task 2.

## Global constraints

- Apply the `ponytail` skill before writing code. No new library, database or setting.
- Say "Gregorian" and "Julian", never "Old" or "New Calendar".
- Headings say "Kontakion", not "Condakion". Otherwise keep Shann's wording.
- Psalms: Brenton, Septuagint numbers, without titles.
- Never guess a saint's type or sex. Unclear means the weekday's hymns.
- Preference keys, `ReminderJob` names and `Hour` names are saved on phones. Don't rename.
- Changes stay uncommitted until the user asks.
- Package `app.patinaandpolish.simplyorthodox`; `$SRC` and `$TEST` below are its folders
  under `app/src/main/java` and `app/src/test/java`.

## Review focus

- "Holy Martyr Agatha" gets a man's hymn. Expected: the woman's, or the weekday's. (Task 3)
- Orthocal's rank comes from a forefeast, so a minor saint looks major. Expected: the
  weekday's hymns. (Task 2)
- The Annunciation falls in Holy Week or Bright Week, as it can on Julian. Expected: Holy
  Week or Pascha wins. (Task 2)
- The page stays open past midnight. Expected: the new day's text on return. (Task 5)
- The day never loads. Expected: the Hour shows at once, then only the saint's part
  changes if it arrives. (Task 5)

---

## Task 1: the ordinary text

**Files:** create `app/src/main/assets/hours.txt`, `$SRC/data/HourText.kt`,
`$TEST/HourTextTest.kt`

**Produces:**

```kotlin
class HourText private constructor(private val texts: Map<String, String>) {
    operator fun get(key: String): String?          // null when there is no such text
    val keys: Set<String>
    companion object {
        fun parse(source: String): HourText         // throws on a repeated key or an empty text
        fun load(context: Context): HourText        // assets/hours.txt, kept after the first read
    }
}
```

**File format:** `[key]` alone on a line, then its paragraphs, separated by blank lines. A
line starting `# ` is a comment. `{N}` is the saint's name. A paragraph in `(brackets)` is an
instruction.

**Keys:**

| Keys | Text | Shann page |
|---|---|---|
| `opening`, `heavenly-king`, `trisagion`, `come-worship`, `glory`, `both-now`, `alleluia` | Shared prayers | 45-46 |
| `psalm.5` and so on, for the 12 psalms | Brenton, from eBible.org's `eng-Brenton` | |
| `theotokion.first`, `verses.first`, `closing.first`; the same for `third`, `sixth`, `ninth` | The Hour's own | 108-123, 67 |
| `lent.verses.first` and so on | Fasting verses, step 4 | 109-121 |
| `lent.kontakia.first.mtt`, `.wf`; `lent.kontakia.third`, `sixth`, `ninth` | Fasting hymns, step 7 | 110-122 |
| `prayer-of-hours`, `more-honorable`, `ending` | Shared | 76, 85, 395 |
| `ephraim` | With its bows, as instructions | 59 |
| `paschal` | The whole Paschal Hour | 394-395, 28, 382, 384 |
| `christ-is-risen` | The troparion of Pascha | 391 |

- [ ] **Write the failing tests** in `HourTextTest`. Read the real file from
  `src/main/assets/hours.txt`.
  - `parse_readsKeysAndParagraphs`: `"[a]\nOne\n\nTwo\n[b]\nThree"` gives `a` = `"One\n\nTwo"`
    and `b` = `"Three"`.
  - `parse_refusesARepeatedKeyAndAnEmptyText`: both throw `IllegalArgumentException`.
  - `file_hasEveryFixedText`: every key in the table is there.
  - `file_hasNoScanLeftovers`: no text contains `Vide`, `....`, `. . . .`, `style=`, `&`,
    `'Ä`, a digit, or a lone capital on its own line. Bracketed instructions may have digits.
- [ ] **Run:** `./gradlew :app:testDebugUnitTest --tests '*HourTextTest'`. Expected: fails to
  compile.
- [ ] **Write `HourText.kt`.** Then the parse tests pass and the file tests fail.
- [ ] **Write the file.** Take Shann from CCEL's plain text
  (`https://www.ccel.org/ccel/shann/euchology/cache/euchology.txt`). Join split first letters
  and hyphenated words, and write out every "as above". Leave out priest's parts. The ending
  is "Through the prayers of our holy Fathers...".
- [ ] **Proofread each passage against CCEL's page images**, on the pages in the table.
  Known slips: "earnest" for "camest", "hot" for "not", "ctpndard" for "standard".
- [ ] **Run the tests again.** Expected: pass.

## Task 2: the rules

**Files:** create `$SRC/data/Hours.kt`, `$TEST/HoursTest.kt`; modify `$SRC/data/OrthoDay.kt`,
`OrthocalParser.kt`

**Produces:**

```kotlin
enum class HourForm { ORDINARY, LENTEN, HOLY_WEEK, PASCHAL }

/** Which texts an Hour uses, by name. A set "x" means the texts "trop.x" and "kont.x". */
data class HourPlan(
    val form: HourForm,
    val troparia: List<String>,       // sets, one or two; empty when LENTEN or PASCHAL
    val kontakion: List<String>,      // sets in order of preference; the first with a text wins
    val ephraim: Boolean,
    val opening: Opening,
    val saint: Saint? = null,         // when a shared hymn is used
    val saintMissing: Boolean = false,
    val royalHours: Boolean = false,
)
enum class Opening { HEAVENLY_KING, CHRIST_IS_RISEN, NEITHER }

fun pascha(year: Int): LocalDate                  // Gregorian date
fun daysFromPascha(date: LocalDate): Int          // to this year's; negative before it
fun tone(date: LocalDate): Int                    // from the most recent Pascha
fun hourPlan(hour: Hour, date: LocalDate, useJulian: Boolean, day: OrthoDay?): HourPlan
```

`Saint` and `saintOf` come from Task 3. Until then, declare
`data class Saint(val set: String, val name: String)` and have `saintOf` return null.

`OrthoDay` gains a last property, `val feastLevel: Int = 0`, read from `feast_level`. The
default keeps existing tests compiling.

**Pascha:** `a=y%4, b=y%7, c=y%19, d=(19c+15)%30, e=(2a+4b-d+34)%7, n=d+e+114`. The Julian date
is month `n/31`, day `n%31+1`. Add `DAYS_BEHIND` from `JulianDate.kt`, made `internal`.

**Fixed dates.** Subtract `DAYS_BEHIND` first when on Julian.

| Great feast, to its last day | Set |
|---|---|
| Sep 8-12 | `nativity-theotokos` |
| Sep 14-21, Lord | `cross` |
| Oct 1 | `protection` |
| Nov 21-25 | `entry` |
| Dec 25-31, Lord | `nativity` |
| Jan 1 | `circumcision` |
| Jan 6-14, Lord | `theophany` |
| Feb 2-9 | `meeting` |
| Mar 25-26 | `annunciation` |
| Jun 24 | `nativity-forerunner` |
| Jun 29 | `peter-paul` |
| Aug 6-13, Lord | `transfiguration` |
| Aug 15-23 | `dormition` |
| Aug 29 | `beheading` |

By day from Pascha: `palms` -7 (Lord), `ascension` 39-47 (Lord), `pentecost` 49-55 (Lord).

**Other fixed dates (row 7):** Sep 26 and May 8 `john-divine`, Nov 8 `angels`, Nov 13
`chrysostom`, Nov 24 `katharine`, Nov 30 `andrew`, Dec 6 `nicholas`, Jan 30 `three-hierarchs`,
Apr 23 `george`, Jul 20 `elijah`.

**Days from Pascha with their own hymns:**

| Days | Sets |
|---|---|
| Holy Week, -6 to -1 | `holy-monday` to `holy-saturday` |
| Sundays, after the tone | -70 `publican`, -63 `prodigal`, -56 `judgment`, -49 `forgiveness`, -42 `orthodoxy`, -35 `palamas`, -28 `veneration`, -21 `climacus`, -14 `mary-egypt`, 14 `myrrhbearers`, 21 `paralytic`, 28 `samaritan`, 35 `blind-man`, 42 `fathers`, 56 `all-saints` |
| Sunday, alone | 7 `thomas` |
| Row 7 | -57 and 48 `departed`, -50 `ascetics`, -43 `theodore`, -15 `akathist`, -8 `lazarus`, 24 `mid-pentecost`, 38 `tone5` with `blind-man` |

**Weekdays:** `mon`, `tue`, `wed` (also Friday), `thu-apostles` with `thu-nicholas`, `sat-saints` with
`sat-departed`. Tones are `tone1` to `tone8`.

**Two sets:** both troparia, in order. The First and Sixth Hours prefer the first set's
kontakion, the Third and Ninth the second's. Day 42 follows the spec: the tone, then
`ascension` (First, Sixth) or `fathers` (Third, Ninth), with that second set's kontakion.

**Opening:** `CHRIST_IS_RISEN` on days 7-38, `NEITHER` on 39-48, else `HEAVENLY_KING`.

**Royal Hours:** true on day -2, and on Dec 24 and Jan 5, or the Friday before when that eve is
a Saturday or Sunday.

- [ ] **Write the failing tests** in `HoursTest`. Pascha is May 2 in 2027. `G` is Gregorian, `J`
  Julian; `day` is null unless given.

| Test | Input | Expected |
|---|---|---|
| `pascha_onKnownYears` | 2026, 2027 | Apr 12, May 2 |
| `tone_onKnownSundays` | 2027-01-17, 03-21, 06-20, 11-14 | 8, 1, 7, 4 |
| `brightWeek_isPaschal` | G 2027-05-04 | `PASCHAL` |
| `holyWednesday_...` | G 2027-04-28 | `HOLY_WEEK`, `holy-wednesday`, St. Ephraim |
| `holyThursday_...` | G 2027-04-29 | no St. Ephraim |
| `lentenWeekday_...` | G and J 2027-03-16 | `LENTEN`, St. Ephraim, no troparia |
| `annunciationInLent_...` | G 2027-03-25, J 2027-04-07 | `ORDINARY`, `annunciation`, no St. Ephraim |
| `annunciationInHolyWeek_yields` | J 2026-04-07 | `HOLY_WEEK`, `holy-tuesday` |
| `lordsFeastOnSunday_...` | G 2030-01-06 | `theophany` only |
| `otherFeastOnSunday_...` | G 2027-08-15 | `tone7`, `dormition` |
| `afterfeast_...` | G 2027-08-10 | `transfiguration` |
| `sundayAfterAscension_...` | G 2027-06-13, First and Third | `ascension`, then `fathers`, after the tone |
| `thomasSunday_standsAlone` | G 2027-05-09 | `thomas` |
| `plainSunday_...` | G 2027-11-14 | `tone4`, `saintMissing` |
| `ownDay_...` | G 2027-12-06, J 2027-12-19 | `nicholas`; on J, a Sunday, after the tone |
| `weekday_...` | G 2027-07-06 | `tue`, `saintMissing` |
| `thursday_splitsKontakia` | G 2027-07-08, First and Third | `thu-apostles` first, then `thu-nicholas` |
| `lowRankSaint_...` | a weekday, level 0, a clear martyr | the weekday's, not `saintMissing` |
| `forefeast_hidesTheSaint` | level 2, feasts "Forefeast of Dormition", saint "Micah" | the weekday's |
| `royalHours_...` | G 2027-04-30, 2027-12-24; G 2028-12-22 | true |

- [ ] **Run:** `./gradlew :app:testDebugUnitTest --tests '*HoursTest'`. Expected: fails to
  compile.
- [ ] **Write the rules** as one `when`, in the spec's row order, and `feastLevel` with a line in
  `OrthocalParserTest`.
- [ ] **Run** the same command, then all tests. Expected: pass.

## Task 3: the saint of the day

**Files:** modify `$SRC/data/Hours.kt`, `$TEST/HoursTest.kt`

**Produces:** `fun saintOf(day: OrthoDay): Saint?`. It tries the first of `feasts`, then the first
of `saints`.

**Sets, after Shann's headings:** `prophet`, `apostle(s)`, `hierarch(s)`, `venerable(s)`,
`martyr(s)`, `priest-martyr(s)`, `venerable-martyr(s)`, `woman-martyr`, `women-martyrs`,
`venerable-woman`, `venerable-women`, `venerable-woman-martyr`, `confessor`, `unmercenary`, each
starting `common.`.

**Rules, first match wins:** Hieromartyr; Venerable or Monk Martyr; Martyr, Greatmartyr,
Protomartyr; Prophet; Apostle; Unmercenary; Confessor; Ven. or Venerable; then a "St" or "Holy
Father" who is a bishop, archbishop, metropolitan or patriarch. Relics, icons, synaxes,
"Conception" and "Finding" are unclear. " and ", "Companions" or a plural title means several;
several prophets or confessors are unclear.

**Sex:** "Virgin", "Mother", or a first name in `WOMEN` means a woman. Otherwise a first name
ending in "a", "ia" or "e" that isn't in `MEN` is unclear. Fill both lists from the year's review
below.

- [ ] **Write the failing test** `saintOf_goesByTheWording`:

| Name from orthocal | Set | Name |
|---|---|---|
| Greatmartyr Artemius at Antioch | `martyr` | Artemius |
| Greatmartyr Theodore Stratelates | `martyr` | Theodore Stratelates |
| Holy Martyr Agatha of Palermo in Sicily (251) | `woman-martyr` | Agatha |
| Martyr Zzyzxa | none | |
| Martyr Leontius and Companions | `martyrs` | |
| Hieromartyr Blaise of Sebaste | `priest-martyr` | Blaise |
| Monk Martyr and Confessor Stephen the New | `venerable-martyr` | Stephen the New |
| Ven. Euthymius the Great | `venerable` | Euthymius the Great |
| Ven. Mary of Egypt | `venerable-woman` | Mary |
| St Cyril, Archbishop of Jerusalem | `hierarch` | Cyril |
| Prophet Joel | `prophet` | Joel |
| Unmercenaries Cyrus and John | `unmercenary` | |
| St Nino of Georgia | none | |
| Trans. Rel. Protomartyr Stephen | none | |

- [ ] **Add** `rankedSaint_replacesTheWeekday`: G 2027-10-20, level 2, Artemius gives
  `common.martyr`, and `rankedSaint_followsTheTone` for a Sunday.
- [ ] **Run them.** Expected: fail. **Write `saintOf`. Run again.** Expected: pass.
- [ ] **Read a whole year.** In the scratchpad, save orthocal's twelve months of 2027 for both
  calendars. Run them through `saintOf` in a temporary test that prints each day's name, set and
  filled-in name for rank 2 and up. Read every line, extend the lists, add each mistake to the
  table above, and delete the temporary test.

## Task 4: the changing hymns, and putting an Hour together

**Files:** modify `assets/hours.txt`, `$SRC/data/HourText.kt`, `$TEST/HourTextTest.kt`

**Consumes:** `HourPlan`, `hourPlan`. **Produces:**

```kotlin
enum class BlockKind { HEADING, PRAYER, INSTRUCTION }
data class HourBlock(val kind: BlockKind, val text: String)
fun HourText.blocks(hour: Hour, plan: HourPlan, date: LocalDate): List<HourBlock>
```

**Text to add:** `trop.` and `kont.` for every set named in Tasks 2 and 3. Shann's pages: tones
417-426, weekdays 427-432, feasts 433-460, shared 461-470, Triodion 261-276, Pentecostarion
403-416, and 52, 85, 350 and 384 for texts he points to. Some Sundays have only a kontakion.
`mary-egypt` has only a troparion.

**Order:** the spec's ten steps. `Glory` and `Both now` go around the troparia as it describes. In
Lent, `lent.kontakia.first.mtt` is for Monday, Tuesday and Thursday, `.wf` for Wednesday and
Friday.

- [ ] **Write the failing tests:**
  - `everySet_hasAText`: each set in the rules has a `trop.` or a `kont.`, and the file has no key
    that nothing uses. Expose the sets as `internal val HOUR_SETS: Set<String>` in `Hours.kt`.
  - `everyDay_isComplete`: every day from 2026 to 2046, both calendars, four Hours, `day` null.
    Outside Lent and Bright Week there is at least one troparion and exactly one kontakion. No
    block is blank or contains `{N}`, `N.` or `Vide`.
  - `sharedHymns_takeTheName`: every `common.` set, with the name Artemius, leaves no `{N}` or
    `N.`. `common.martyr` contains "Artemius".
  - `order_ofAnOrdinaryHour`: the Third Hour on G 2027-07-06 has headings Psalm 16, Psalm 24,
    Psalm 50, Troparion, Kontakion, in that order.
  - `ephraim_onlyWhenPlanned`: there on G 2027-03-16, absent on G 2027-07-06.
- [ ] **Run them.** Expected: fail.
- [ ] **Add the text, proofread it against the page images, and write `blocks`.**
- [ ] **Run all tests.** Expected: pass, with `everyDay_isComplete` under ten seconds.

## Task 5: the screen

**Files:** create `$SRC/ui/hours/HoursActivity.kt`, `res/layout/activity_hours.xml`,
`res/drawable/ic_nav_hours.xml`; modify `AndroidManifest.xml`, `res/menu/drawer_menu.xml`,
`res/values/strings.xml`, `MainActivity.kt`, `$SRC/notify/Reminders.kt`, `$TEST/RemindersTest.kt`

**Produces:** `HoursActivity.intent(context: Context, hour: Hour? = null): Intent`, and
`Reminders.latestHour(): Hour`, which uses the `now` it already has.

- [ ] **Write the failing test** `latestHour_isTheLastOneWhoseTimeHasPassed`: with the default
  times, 05:00 gives `FIRST`, 06:00 `FIRST`, 11:59 `THIRD`, 23:00 `NINTH`.
  With the First Hour moved to 10:00, 09:30 gives `THIRD`.
- [ ] **Write `latestHour`.** Expected: pass.
- [ ] **Build the screen**, following `CatalogDetailActivity` for the toolbar, insets, manifest
  entry and `NestedScrollView`.
  - A `TabLayout` with the four Hours. The chosen one survives rotation. Changing tab scrolls to
    the top.
  - One `TextView` per block. Headings set `accessibilityHeading`. Instructions are italic in
    `colorOnSurfaceVariant`.
  - Under the tabs: the date, the season or feast, and the saint's name when used.
  - Show the Hour at once with `day = null`, then again when `OrthoRepository.load()` returns. Keep
    the scroll position, and redraw only if the plan changed.
  - Show "Couldn't load today's saint." only when loading has finished without a day and
    `saintMissing` is true.
  - On `royalHours`: "The Royal Hours are appointed today. This is the ordinary form."
  - `onResume` redraws if the date or calendar has changed.
  - Credits: "Prayers from G. V. Shann, Euchology (1891), transcribed by the Christian Classics
    Ethereal Library. Psalms from L. C. L. Brenton's Septuagint (1851)."
- [ ] **Add the menu item** `nav_hours`, "Hours", after Home, tinted `accent_purple`. It starts the
  activity and returns false, so the current pane stays selected.
- [ ] **Run** all tests and `./gradlew :app:assembleDebug`. Expected: both succeed.
- [ ] **Check on an emulator:** the four tabs, rotation, largest text, dark theme, TalkBack
  headings, airplane mode with cleared data, and the clock moved past midnight.

## Task 6: reminders and cleanup

**Files:** modify `$SRC/notify/OrthoNotifications.kt`, `MainActivity.kt`, `strings.xml`,
`CLAUDE.md`, `README.md`, `docs/ROADMAP.md`; delete `$SRC/data/HourTextProvider.kt`

- [ ] **Reminder text:** strings `hour_verse_first` and so on, with Shann's words: "Order my steps
  according to thy word", "Blessed be the Lord God, blessed be the Lord day by day", "Let thy
  compassions soon overtake us, O Lord", "O cast us not away at the last for thy name's sake". On
  days 0-6, `hour_verse_paschal`: "Christ is risen from the dead".
- [ ] **Reminder tap:** open `HoursActivity.intent(context, hour)` with the app behind it, as
  `openItemPendingIntent` does. Keep one request code per Hour.
- [ ] **Settings rows:** only the Hour's name.
- [ ] **Delete `HourTextProvider.kt`.** `grep -rn "HourTextProvider\|HourText.provider" app/src`
  finds nothing.
- [ ] **Update the docs:** the architecture notes, "Where things stand", the roadmap's prayer-hours
  section (now the reader's questions and known gaps) and the README.
- [ ] **Run** all tests and the build. Expected: both succeed.
- [ ] **On an emulator:** set each Hour's reminder a minute ahead. Each notification shows its
  verse and opens its own tab, and Back returns to the app.

## Task 7: pages for the reader

**Files:** create `docs/hours-review.md`

- [ ] **Write out eight Hours** with a temporary test: G 2027-07-06 (weekday), 2027-11-14 (Sunday),
  2027-10-20 with Artemius (saint), 2027-08-15 (feast), 2027-03-16 (Lent), 2027-04-28 (Holy Week),
  2027-05-04 (Bright Week) and 2027-08-10 (after a feast). Use a different Hour where it can vary.
- [ ] **Put the rules table and the spec's open questions first**, St. Ephraim in Holy Week among
  them, in words a priest can answer without knowing the app.
- [ ] **Delete the temporary test and run all tests.** Expected: pass.

The answers come back as changes to one table or one text. Release waits for them.
