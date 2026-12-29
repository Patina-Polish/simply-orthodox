# Saints and icons delivery: implementation plan

**Goal:** Hand-approved saints and icons, linked both ways, shipped as text in the app
with images on a static host.

**Architecture:** The scraper gains `curate` (a local approval page writing
`curation.json`) and a rewritten `export` (approved items to a small SQLite file plus WebP
files). The app imports that file as its Room asset and loads images from GitHub Pages.

**Spec:** `docs/superpowers/specs/2026-12-28-saints-icons-delivery-design.md`

**Execution:** native, in one session. Changes stay uncommitted until the user asks.

## Global constraints

- Scraper: Python 3.9 (its venv), flat modules, both storage backends kept in step.
- App: ponytail rules; no new dependencies; Kotlin owned by AGP.
- Ids: `saint:<QID>`, `icon:<first 12 hex of sha1(uri)>`.
- Images: WebP, quality 75, longest side 1200 px, named by the original's content hash.
- Nothing undecided is exported.

## Review focus

- `curation.json` is damaged: stop with an error, never start over with an empty file.
- A decision names an item no longer in the database: keep the decision, don't crash.
- An icon links to a saint that is later rejected: the link is dropped, the icon stays.
- An image can't be read (one approved file is an SVG): warn and leave that icon out.
- Another website posts to the approval page: refused.
- The catalog changes but the Room version doesn't: the import stops.

## Task 1: approval page (scraper)

Files: create `curation.py`, `curate.py`, `test_curation.py`; modify `storage*.py`
(`export_saints` adds `bio_attribution`; `export_icons` adds `uri`), `main.py`.

- `curation.saint_key(qid) -> str`, `icon_key(uri) -> str`
- `curation.load(path) -> dict`, `save(path, decisions)` (atomic replace, sorted keys)
- Entry: `{"status": "approved"|"rejected", "name": str, "saints": [key]}`; `saints` on
  icons only
- `curate.build_items(saints, icons, links) -> list[dict]`, saints first
- `curate.serve(items, path, port)` on 127.0.0.1, checking `Host` and `Origin`

Tests: keys are stable, damaged file raises, save then load matches, server refuses a
foreign origin, a bad status and an unknown item, and saves a good decision.

## Task 2: export and publishing (scraper)

Files: rewrite `export.py`; create `test_export.py`, `.github/workflows/pages.yml`;
modify `main.py`, `requirements.txt` (Pillow), and drop the unused tag exports.

- `export.build(saints, icons, decisions, images_dir) -> (entries, links)`
- `export.write(entries, links, path)` with tables
  `entries(id, category, name, body, feast_days, image, credit)` and
  `icon_saints(icon_id, saint_id)`
- Images go to `published/icons/`. A rejected icon's file is deleted; others stay.

Tests: only approved items export, corrected names are used, links to unapproved saints
drop, unreadable images drop, rejecting removes the file, row numbers don't affect ids.

## Task 3: catalog format and import (app)

Files: modify `CatalogEntry.kt`, `CatalogDao.kt`, `CatalogDatabase.kt` (version 2),
`CatalogRepository.kt`, `CatalogRepositoryTest.kt`; create `tools/import_catalog.py`,
`tools/test_import_catalog.py`; delete `CatalogDetailSource.kt`, `CatalogDetailParser.kt`,
`CatalogDetailParserTest.kt`, `tools/seed_catalog.py`.

- Tables `catalog_entries` (columns as exported) and `icon_saints`
- `CatalogRepository.detail(id): CatalogItemDetail?` with `linked: List<CatalogListItem>`
- The import reads table SQL and identity hash from the newest `app/schemas/.../N.json`

Tests: links read both ways, unknown id gives null; the import refuses dangling links,
missing fields and an unchanged version, and accepts a good file.

## Task 4: linked pages (app)

Files: modify `CatalogDetailActivity.kt`, `activity_catalog_detail.xml`, `strings.xml`.

Image (with the praying figure as placeholder), feast days, text, linked entries, credit
with tappable links. Loading and error states go.

## Task 5: verify and document

Real-data run against a copy of the database, all tests, device check, then CLAUDE.md,
ROADMAP.md and the scraper's README and CLAUDE.md.
