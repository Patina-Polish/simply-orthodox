# News feed: design

Status: approved 2026-12-27. Nothing is built yet.

## Why

Show Orthodox news in the app without the app ever becoming a traffic problem for
the outlets, many of which could not absorb it. There is one user today; the rule
has to hold if that grows.

**The rule: the app only talks to our URL, never to a news site.** An outlet sees
about 12 fetches a day no matter how many installs exist.

## How it works

```
news/sources.json → GitHub Action (every 2 h) → news.json on GitHub Pages → app
```

### 1. The source list: `news/sources.json`

The single place sources are defined. Adding or removing an outlet is an edit to
this file: no script change and no app release.

```json
[
  { "id": "oca", "name": "Orthodox Church in America", "feed": "https://www.oca.org/news/feed" }
]
```

`id` is permanent once used. It is carried on every item, so per-user source
choices could be added later without changing the format.

### 2. The job: `news/build.py` + `.github/workflows/news.yml`

- Runs every 2 hours (off the top of the hour, when GitHub is busiest), when
  `news/` changes on `main`, and on demand.
- Python standard library only. Reads RSS and Atom (OCA publishes Atom).
- One request per feed per run, no retries, with a descriptive User-Agent that
  links to this public repo. No email address in it.
- Sends `If-None-Match` / `If-Modified-Since` where the outlet supports them.
- Starts from the previously published `news.json`. If a feed fails, its last good
  items are kept and the other feeds are unaffected.
- If the previous file can't be read and any feed fails, the job fails without
  publishing, so a bad run never replaces good data. The first-ever run is exempt.
  If every feed fails, nothing is published, so the "updated" time stays honest.
- Skips items dated more than a day ahead, so a wrong date can't pin one to the top.
- Keeps the newest 10 items per source. Titles and excerpts become plain text, with
  excerpts cut to about 200 characters and WordPress's "The post … appeared first on …"
  footer removed.
- Feeds are untrusted input: cap response size, reject DOCTYPE declarations, accept
  only `http(s)` links.

```json
{
  "updated": "2026-12-27T18:17:00Z",
  "sources": [{ "id": "oca", "name": "...", "feed": "...", "etag": null, "lastModified": null }],
  "items": [{ "source": "oca", "title": "...", "url": "...", "published": "...", "excerpt": "..." }]
}
```

### 3. The app: a News pane in the hamburger menu

- Newest first: headline, source, date, and excerpt when there is one (Assembly of
  Bishops sends none). Tapping opens the article in the browser.
- Checks for news when the pane opens, at most every 2 hours. No background work.
- Keeps the last good copy for offline use and shows when it was updated.
- No images and no prefetching, since either would send app traffic to the outlets.

## Proposed starting list

Each feed was fetched successfully on 2026-12-27 from a home connection, using Python
and the kind of User-Agent the job will send. GitHub's
servers may be treated differently, so the first job run is the real test.
Affiliations are from general knowledge, for you to correct.

| Source | Affiliation | Feed |
|---|---|---|
| OrthoChristian | Sretensky Monastery, Moscow Patriarchate | `https://orthochristian.com/xml/rss.xml` |
| Orthodox Times | Independent, Greek-based | `https://orthodoxtimes.com/feed/` |
| Orthodox Church in America | OCA | `https://www.oca.org/news/feed` |
| Orthodox Observer | Greek Orthodox Archdiocese of America | `https://orthodoxobserver.org/feed/` |
| Serbian Orthodox Church (English) | Serbian Patriarchate | `https://spc.rs/en/feed/` |
| Eastern American Diocese | ROCOR | `https://eadiocese.org/news/index.rss?cid=2` |
| Basilica.ro (English) | Romanian Patriarchate | `https://basilica.ro/en/feed/` |
| Assembly of Bishops | Pan-jurisdictional, USA | `https://www.assemblyofbishops.org/news/rss` |
| IOCC | Pan-Orthodox charity | `https://iocc.org/feed/` |

**Left out**
- **Union of Orthodox Journalists**: the feed works, but it takes a strong side in
  the Ukrainian church dispute. Your call.
- **Orthodoxia News Agency**: the feed works, but it is in Greek.
- **Public Orthodoxy**: the feed works, but it is commentary and essays rather than
  news. Your call.
- **OCMC**: the feed works, but its newest post is from March 2026.
- **Pravmir (English)**: the feed works, but its newest post is from August 2023.
- **Antiochian Archdiocese, ROCOR Synod, Moscow Patriarchate (English)**: their home
  pages advertise no feed.

## Not included

Notifications, widget headlines, full article text, images, search, per-user source
choices.

## Approaches considered

- **Scheduled job + static file (chosen):** free, no server, same load on outlets at
  any scale. News can be a couple of hours old.
- **Crawler + Redis + API:** only needed for per-user feeds or search. Costs money
  and needs looking after.
- **App reads feeds directly:** the traffic problem this design exists to avoid.

## Known limits

- GitHub may delay or skip scheduled runs, and disables them after 60 days without
  repo activity. The app's "updated" time makes stale news visible.
- Before a public release, serve the file from a domain we own, so the host can
  change without an app update.

## Checks

- `news/test_build.py`: RSS, Atom, a missing excerpt, a failed feed keeping old
  items, and an unsafe link being dropped.
- JVM unit tests for the app's parser and the 2-hour cache rule.
- On a device: open the pane online, then offline, and tap through to an article.

## Setup needed

GitHub Pages is not enabled on this repo. It must be turned on with "GitHub Actions"
as its source.
