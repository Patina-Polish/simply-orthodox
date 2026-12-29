# News Filter and Sort Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Filter news by outlet and time, sort it, and give each outlet a constant color and badge.

**Architecture:** The publishing job adds `short` and `color` per outlet and keeps two weeks of posts. The app parses them, applies a pure `NewsFilter`, and draws chips, a menu and badges in `NewsView`.

**Tech Stack:** Python standard library; Kotlin, Views + Material 3, `org.json`. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-28-news-filter-design.md`

## Global Constraints

- Apply the `ponytail` skill before writing code (CLAUDE.md).
- The app only talks to our URL. The job makes one request per feed per run.
- Python must run on 3.9 (this Mac) and 3.12 (the Action).
- All UI text goes in `strings.xml`. Touch targets are at least 48dp.
- Outlet ids and preference keys are saved on phones: don't rename them.
- Work on branch `news-filter`. The first commit is the spec and this plan.

## Review Focus

1. The remembered outlets have all been dropped from the source list: show everything, not an empty list. (Task 2)
2. The phone holds a saved `news.json` from before this change, with no `short` or `color`: it still parses and shows. (Task 2)
3. The published file can't be read while every feed works: don't publish, or two weeks of history is lost. (Task 1)
4. An outlet posts nothing for a month: its newest 10 stay. (Task 1)
5. A post is edited after publishing: one entry, with the new title. (Task 1)

---

### Task 1: Publish colors, badges and two weeks of posts

**Files:**
- Modify: `news/sources.json`, `news/build.py`, `CLAUDE.md` (News feed section)
- Test: `news/test_build.py`

**Interfaces:**
- Produces: each entry of `news.json` `sources` also has `"short"` (1–4 characters) and `"color"` (`"#RRGGBB"`).

- [ ] **Step 1: Write the failing tests**
  - `test_real_source_list`: keys are `{"id","name","short","color","feed"}`; `short` is 1–4 characters and unique; `color` matches `#[0-9A-F]{6}` and has WCAG contrast with white ≥ 4.5.
  - `KeepTest`, on the new `keep(fresh, old, now)`:
    - `test_adds_to_history`: a 13-day-old post missing from the feed is kept.
    - `test_drops_old_posts`: with 10 fresh posts, one 15 days old is dropped.
    - `test_quiet_outlet_keeps_ten`: 12 posts all 30+ days old give the newest 10.
    - `test_edited_post`: the same `url` in both gives one item, with the fresh title.
    - `test_caps_a_flood`: 200 posts from today give 150.
  - `test_unreadable_previous`: `run([A], None, ...)` raises `BuildError` even when the feed works.
- [ ] **Step 2: Update tests whose behavior changed**
  - Replace `test_ten_newest` with `test_newest_first`: `parse_feed` returns all 12, in order.
  - `test_failed_feed_keeps_old_items`: B is now `["Fresh", "Old"]`, and the full list is `["Fresh", "Old", "Old"]`.
- [ ] **Step 3:** Run `python3 -m unittest discover -s news`. Expected: FAIL, `keep` can't be imported.
- [ ] **Step 4: Implement**
  - `keep(fresh: list, old: list, now: datetime) -> list`, newest first. Constants `KEEP_DAYS = 14`, `MIN_PER_SOURCE = 10` (replaces `ITEMS_PER_SOURCE`), `MAX_PER_SOURCE = 150`. Published timestamps are fixed-width UTC, so compare them as strings.
  - `parse_feed` no longer cuts the list.
  - `build` raises `BuildError` first if `previous is None`, and passes every outlet's items through `keep`, whether fetched, unchanged or failed. An empty feed still counts as a failure.
  - `sources.json`: values from the spec's table.
  - `CLAUDE.md`: the run fails if the published file can't be read, and why; `short` and `color` are required for a new outlet.
- [ ] **Step 5:** Run the tests again. Expected: OK.
- [ ] **Step 6: Commit** `Publish outlet colors and two weeks of posts`

### Task 2: Filter and sort logic

**Files:**
- Create: `app/src/main/java/app/patinaandpolish/simplyorthodox/data/NewsFilter.kt`
- Modify: `app/src/main/java/app/patinaandpolish/simplyorthodox/data/News.kt`
- Modify: `app/src/main/java/app/patinaandpolish/simplyorthodox/ui/news/NewsView.kt` (only `item.source` → `item.source.name`)
- Test: `NewsFilterTest.kt` (new) and `NewsRepositoryTest.kt`, both in `app/src/test/java/app/patinaandpolish/simplyorthodox/`

**Interfaces:**
- Produces:

```kotlin
/** [color] is opaque ARGB meant for a light background, or null if not published. */
data class NewsSource(val id: String, val name: String, val short: String, val color: Int?)
data class NewsItem(val source: NewsSource, /* the rest unchanged */)
data class NewsFeed(val updated: Instant, val sources: List<NewsSource>, val items: List<NewsItem>)

enum class NewsSort { NEWEST, OLDEST, SOURCE }
enum class NewsPeriod { ANY, TODAY, WEEK }
/** No [sources] means all of them. */
data class NewsFilter(
    val sources: Set<String> = emptySet(),
    val period: NewsPeriod = NewsPeriod.ANY,
    val sort: NewsSort = NewsSort.NEWEST,
)
fun NewsFeed.matching(filter: NewsFilter, now: Instant, zone: ZoneId): List<NewsItem>

var NewsRepository.selectedSources: Set<String>  // a member; key "news_sources", ids joined by ","
```

- [ ] **Step 1: Write the failing tests**
  - `NewsFilterTest`: `noFilterIsNewestFirst`; `showsOnlyChosenSources` (two of three); `sortsBySourceNameThenNewest`; `sortsOldestFirst`; `todayStartsAtLocalMidnight` (zone `America/New_York`: 00:00 local is in, 23:59 the day before is out); `weekIsSevenDays` (exactly 7 days is in, one second more is out); `ignoresSourcesNoLongerListed` (only unknown ids chosen → every item; one known and one unknown → the known one's items).
  - `NewsRepositoryTest`: `parsesShortNameAndColor` (`"#2E7D32"` → `0xFF2E7D32.toInt()`); `oldFeedWithoutColors` (`short` falls back to the name, `color` is null); `badColorIsIgnored` (`"red"` → null); `remembersSelectedSources` (a new repository on the same store returns the set; an empty set reads back empty). Update the existing `source` assertions to `source.name`.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest`. Expected: compilation fails on the new names.
- [ ] **Step 3: Implement.** Check the color with the regex `#[0-9A-Fa-f]{6}`, not `android.graphics.Color`, which doesn't run in host tests. An item whose source isn't listed gets `NewsSource(id, id, id, null)`. Update the "~40 KB" note in `News.kt` to match the larger file.
- [ ] **Step 4:** Run the tests again. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `Add news filter and sort logic`

### Task 3: Chips, menu and badges

**Files:**
- Create: `app/src/main/res/menu/news_menu.xml`, `app/src/main/res/drawable/ic_sort.xml`, `app/src/main/res/drawable/news_badge.xml` (rounded rectangle, tinted in code)
- Modify: `content_news.xml`, `item_news.xml`, `strings.xml`, `values/colors.xml`, `NewsView.kt`, `MainActivity.kt`, `CLAUDE.md` (News pane), `README.md` if it describes News

**Interfaces:**
- Consumes: everything Task 2 produces.
- Produces: `NewsView.filter: NewsFilter` (setting it redraws) and `NewsView.onFilterChange: ((NewsFilter) -> Unit)?` (user changes only).

- [ ] **Step 1: Layout.** In `news_content`, above the "Updated" line: a `HorizontalScrollView` holding a single-line `ChipGroup`, then a 48dp `ImageButton` for the menu. Below it, the list or a no-match panel with a "Clear filters" button. In `item_news.xml`, put the badge before the outlet name, hidden from TalkBack because the name follows it.
- [ ] **Step 2: Strings.** `All`; `Sort and filter by time`; `Newest first`, `Oldest first`, `By outlet`; `Any time`, `Today`, `This week`; `No posts match.`; `Clear filters`.
- [ ] **Step 3: `NewsView`.** Filter chips show `short` with a color dot, and the full name as content description. Rebuild chips only when the source list changes, so a refresh doesn't lose the scroll position. Show the menu with `PopupMenu`: two single-choice groups with a divider. Scroll to the top when the filter changes, but not on refresh. In dark mode use `ColorUtils.blendARGB(color, WHITE, 0.45f)` with black text, otherwise the color with white text. A null color uses `?attr/colorPrimary` with `?attr/colorOnPrimary`.
- [ ] **Step 4: `MainActivity`.** Set `filter` from `selectedSources` plus the sort and period saved in `onSaveInstanceState` (by enum name, next to `KEY_PANE`). `onFilterChange` saves `selectedSources`.
- [ ] **Step 5: Clean up.** Delete the `news_accents` array and fix the comment above the accents.
- [ ] **Step 6:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 7: Check on a device,** in light and dark:
  - Pick two outlets, close and reopen the app: still picked.
  - Set "Oldest first" and rotate: kept. Reopen the app: back to newest.
  - Pick Assembly of Bishops and "Today": no-match message; "Clear filters" brings everything back.
  - TalkBack reads each chip's full name and whether it's selected.
  - Before the new `news.json` is live, cards still show, in the fallback color.
- [ ] **Step 8: Commit** `Filter and sort news, with a color per outlet`

## After merging

Merging to `main` runs the job. Check that the published `news.json` has `short` and `color`, and that Orthodox Times grows past 10 posts over the next day.
