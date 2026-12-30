#!/usr/bin/env python3
"""
Turns the scraper's export into the catalog the app ships (assets/catalog.db).

    python3 tools/import_catalog.py path/to/export.db

When the content has changed since the last commit, first raise CATALOG_VERSION in
CatalogDatabase.kt and build once, so Room writes the new schema file this reads.
"""
import glob
import json
import os
import sqlite3
import subprocess
import sys
import tempfile

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SCHEMAS = os.path.join(ROOT, "app", "schemas",
                       "app.patinaandpolish.simplyorthodox.data.catalog.CatalogDatabase")
ASSET = "app/src/main/assets/catalog.db"


def latest_schema(folder=SCHEMAS):
    newest = max(glob.glob(os.path.join(folder, "*.json")),
                 key=lambda p: int(os.path.basename(p)[:-len(".json")]))
    with open(newest) as f:
        return json.load(f)["database"]


def contents(path):
    """(version, rows) of a database, to tell whether anything changed."""
    db = sqlite3.connect(path)
    try:
        version = db.execute("PRAGMA user_version").fetchone()[0]
        tables = [r[0] for r in db.execute(
            "SELECT name FROM sqlite_master WHERE type = 'table' "
            "AND name != 'room_master_table' ORDER BY name")]
        return version, {t: sorted(db.execute(f"SELECT * FROM {t}"), key=repr) for t in tables}
    finally:
        db.close()


def problems(entries, links):
    found = []
    category = {e["id"]: e["category"] for e in entries}
    for e in entries:
        wanted = {"saint": ["name", "body", "credit"], "icon": ["name", "image", "credit"]}
        if e["category"] not in wanted:
            found.append(f"{e['id']}: unknown category {e['category']!r}")
            continue
        found += [f"{e['id']}: no {field}" for field in wanted[e["category"]]
                  if not (e[field] or "").strip()]
    for icon, saint in links:
        if category.get(icon) != "icon" or category.get(saint) != "saint":
            found.append(f"link {icon} -> {saint} doesn't join an icon to a saint")
    return found


def build(export_path, out_path, schema):
    # Read-only, so a mistyped path is an error and not a new empty file.
    source = sqlite3.connect(f"file:{os.path.abspath(export_path)}?mode=ro", uri=True)
    source.row_factory = sqlite3.Row
    entries = [dict(r) for r in source.execute("SELECT * FROM entries ORDER BY id")]
    links = [tuple(r) for r in source.execute(
        "SELECT icon_id, saint_id FROM icon_saints ORDER BY 1, 2")]
    source.close()
    found = problems(entries, links)
    if found:
        raise SystemExit("Not imported:\n  " + "\n  ".join(found))

    if os.path.exists(out_path):
        os.remove(out_path)
    db = sqlite3.connect(out_path)
    for table in schema["entities"]:
        db.execute(table["createSql"].replace("${TABLE_NAME}", table["tableName"]))
    for sql in schema["setupQueries"]:
        db.execute(sql)
    db.executemany(
        "INSERT INTO catalog_entries (id, category, name, alt_names, body, feast_days, image, credit) "
        "VALUES (:id, :category, :name, :alt_names, :body, :feast_days, :image, :credit)", entries)
    db.executemany("INSERT INTO icon_saints (icon_id, saint_id) VALUES (?, ?)", links)
    db.execute(f"PRAGMA user_version = {int(schema['version'])}")
    db.commit()
    db.close()
    return entries, links


def check_version(new_path, committed_path):
    """Phones only replace their copy when the version goes up."""
    old_version, old = contents(committed_path)
    version, new = contents(new_path)
    if new != old and version <= old_version:
        raise SystemExit(
            f"Not imported: the catalog changed but is still version {version}, so phones "
            "would keep the old one.\nRaise CATALOG_VERSION in CatalogDatabase.kt, build, "
            "and run this again.")


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    with tempfile.TemporaryDirectory() as tmp:
        new, committed = os.path.join(tmp, "new.db"), os.path.join(tmp, "committed.db")
        entries, links = build(sys.argv[1], new, latest_schema())
        show = subprocess.run(["git", "show", f"HEAD:{ASSET}"], cwd=ROOT, capture_output=True)
        if show.returncode == 0:
            with open(committed, "wb") as f:
                f.write(show.stdout)
            check_version(new, committed)
        with open(new, "rb") as src, open(os.path.join(ROOT, ASSET), "wb") as dst:
            dst.write(src.read())
    saints = sum(e["category"] == "saint" for e in entries)
    print(f"Wrote {ASSET}: {saints} saints, {len(entries) - saints} icons, {len(links)} links")


if __name__ == "__main__":
    main()
