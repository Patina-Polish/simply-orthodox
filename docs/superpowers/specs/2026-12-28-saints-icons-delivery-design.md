# Saints and icons delivery: design

Status: approved 2026-12-28 and built. The catalog is empty until entries are approved.

## Why

The scraper (`ortho_scraper`) finds saints and icons. The app has screens for them but
only placeholder data. This is how the real content gets chosen, delivered and linked.

**Goals:** hand-approved content; text that works offline; saints and icons linked both
ways; every bio and image credited; no server to run.

**Not now:** the ~1,600 calendar commemorations that have a name and date but no bio;
updating text without an app release; search; tags; prayer-hours text.

**Would make it a failure:** showing something that isn't a saint or an icon, showing
anyone's work without credit, or losing people's favorites in an update.

## What we measured

From the scraper database on this Mac, last changed June 30, 2026.

| | |
|---|---|
| Saints passing the export's rules | 470, all with a bio; 226 have a feast day |
| Their text | 0.5 MB |
| Icons that passed the license check | 344 |
| Their images | 493 MB as collected, about 34 MB as WebP, 1200 px, quality 75 |
| Saint-icon links | 2 |
| Bios with a stored credit | 470 of 470, but the export drops it |

License checks say nothing about subject: "Islam", "Sin" and "Wessex" pass as saints, and
a Spanish duke's portrait passes as an icon.

## What people see

```
Nicholas of Myra                 ☆      Saint Nicholas, 13th c.          ☆
[ image of the first linked icon ]      [ image ]
December 6                              Shows: Nicholas of Myra  >
Bio text…
Icons:  [img] [img] [img]               Photo by …, CC BY 2.0
Text: Wikipedia, CC BY-SA 4.0
```

- Tapping a linked saint or icon opens its page.
- Lists, bios, dates, links and credits work offline. An image needs a connection the
  first time, then usually comes from the phone's image cache.
- Without the image, the page still shows everything else.
- Credits are always visible, and their source and license links open in the browser.

## Choosing content (scraper)

A new `curate` command opens a page served only on this computer. It shows one item at a
time with **Approve**, **Reject** and **Skip**:

- **Saints:** name, feast days, bio.
- **Icons:** image, title, credit, and a box to pick one or more approved saints, with any
  scraper suggestion filled in. Zero saints is fine: feasts and the Theotokos may have none.
- The display name can be corrected in both.

It covers about 814 items once, then only new ones. Saints come first, so icons have
something to link to.

- Decisions go in `curation.json`, committed to the scraper repo, and not in the database.
  The database can be rebuilt from its sources; your decisions can't.
- **Nothing undecided is exported.** The license check still applies on top.
- Items are identified by something that survives a rebuild: `saint:<Wikidata id>` and
  `icon:<first 12 hex of the SHA-1 of its source address>`. Database row numbers don't
  survive one, and saints and icons use the same numbers.

This replaces the idea of accepting saints by calendar match. The scraper's own test
matched only 26 of 1,631 calendar names, and one of those was the wrong person.

## Delivering it

1. `export` applies `curation.json` and writes a small database (text, links, credits,
   image file names, no image data) plus a folder of resized WebP images.
2. Images are published on GitHub Pages from the scraper's repo. The news job replaces
   its whole site on every run, so images can't share it.
3. An image's file name comes from its contents, so a changed image gets a new name.
   Files stay up for older app versions, unless one is being taken down.
4. A script here, replacing `tools/seed_catalog.py`, turns the exported database into
   `assets/catalog.db`. It fails if a link points nowhere, or if an entry has no name,
   text (saints), image (icons) or credit.

Credits hold author, license name, license link and source link. Image credits also say
"resized", since CC licenses ask for changes to be noted.

## App changes

- `CatalogEntryEntity` gets the real columns: id, category, name, body, feast days, image
  file name, credit. A second table holds icon-saint pairs.
- The detail page reads from the database and lists linked entries.
- **Deleted:** `CatalogApiClient`, `CatalogDetailSource`, `CatalogDetailParser`, the
  14-day cache, the page's loading and error states, and the tests for those. The praying
  figure stays, as the placeholder while an image loads.
- Raise the Room version whenever the catalog changes, or phones keep the old copy.
- Favorites stay outside the catalog. Placeholder favorites won't match the new ids and
  are ignored.
- Follow alerts keep matching by name. With real names, their miss rate can be measured.

## Approaches

- **Text in the app, images on a static host (recommended):** offline where it matters,
  a small app, and nothing to run. Text changes wait for an app release.
- **Everything in the app:** simplest and fully offline, but adds up to 34 MB now and more
  with each icon, and removing an image needs a release.
- **A live service:** instant changes, but a server to run and pay for, and pages that
  fail offline.

For approving: a local page was chosen over editing a file by hand, because icons have to
be seen.

## Order of work

1. Scraper: `curate`, `curation.json`, the new export, image publishing.
2. You approve a first batch. About 20 saints and 20 icons is enough to build against.
3. App: schema, import script, linked pages, deletions.
4. Check on a device: offline text, images, links, credits, and that favorites survive a
   catalog update.

Automated tests cover: undecided items never export, ids don't change after a rebuild,
the import script's failures, and links read both ways.

## Known limits

- The image address is built into the app. Before a public release, move it to a domain
  we own, as the roadmap already says for news.
- GitHub Pages sites are limited to 1 GB, roughly 10,000 images at this size.
- The database and original images are only in `~/tmp` on this Mac. Losing them means
  collecting them again, and some sources may have changed.
