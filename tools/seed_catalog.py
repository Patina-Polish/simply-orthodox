#!/usr/bin/env python3
"""
Generates the throwaway pre-seeded `catalog.db` for the Icons/Saints catalogs.

This stands in for the real database the user will provide later. It is built to
match Room's exported schema EXACTLY (see
`app/schemas/...CatalogDatabase/1.json`) so Room accepts it via createFromAsset:
the same CREATE TABLE, the `room_master_table` identity hash, and user_version=1.

All rows are pre-cached (content populated, cached_at = build time) so the full
UI flow — list -> tap -> loading -> content — works offline straight away.
Re-run after a schema change: refresh IDENTITY_HASH/CREATE_SQL from the JSON.

    python3 tools/seed_catalog.py
"""
import os
import sqlite3
import time

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "catalog.db")

# --- Must mirror app/schemas/...CatalogDatabase/1.json ----------------------
IDENTITY_HASH = "5178da54a058e748ec42bd3ca42dbdf2"
CREATE_SQL = (
    "CREATE TABLE IF NOT EXISTS `catalog_entries` ("
    "`id` TEXT NOT NULL, `category` TEXT NOT NULL, `name` TEXT NOT NULL, "
    "`api_path` TEXT NOT NULL, `content` TEXT, `image_url` TEXT, "
    "`cached_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
)

SAINTS = [
    "Athanasius the Great", "Andrew the First-Called", "Anna the Prophetess",
    "Basil the Great", "Catherine of Alexandria", "Demetrius of Thessaloniki",
    "Ephrem the Syrian", "George the Trophy-Bearer", "Gregory the Theologian",
    "Herman of Alaska", "Ignatius of Antioch", "John Chrysostom",
    "Macarius the Great", "Mary of Egypt", "Nicholas of Myra",
    "Paul the Apostle", "Photini the Samaritan", "Seraphim of Sarov",
    "Spyridon of Trimythous", "Xenia of Petersburg",
]
ICONS = [
    "Christ Pantocrator", "The Annunciation", "The Ascension",
    "Christ the Bridegroom", "The Dormition of the Theotokos",
    "The Holy Trinity", "The Hospitality of Abraham",
    "The Ladder of Divine Ascent", "The Nativity of Christ",
    "The Resurrection (Anastasis)", "The Sign (Znamenie)",
    "Theotokos of Kazan", "Theotokos of Vladimir", "The Theophany",
    "The Transfiguration",
]


def slug(name):
    keep = "".join(c.lower() if c.isalnum() else "-" for c in name)
    while "--" in keep:
        keep = keep.replace("--", "-")
    return keep.strip("-")


def content_for(category, name):
    if category == "saint":
        return (
            f"{name} is commemorated by the Church for a life of holiness and "
            f"witness. (Throwaway placeholder text — the real life of {name} "
            "will be supplied by the seeded database or fetched from the API.)\n\n"
            "Through their prayers, O Lord, have mercy on us."
        )
    return (
        f"“{name}” is a traditional Orthodox icon. (Throwaway "
        "placeholder description — the real iconographic notes will come from "
        "the seeded database or the detail API.)\n\n"
        "An icon is a window into the Kingdom, written in line and color."
    )


def rows(now_ms):
    out = []
    for name in SAINTS:
        s = slug(name)
        out.append((f"saint-{s}", "saint", name, f"saints/{s}",
                    content_for("saint", name),
                    f"https://placehold.co/600x400?text={s}", now_ms))
    for name in ICONS:
        s = slug(name)
        out.append((f"icon-{s}", "icon", name, f"icons/{s}",
                    content_for("icon", name),
                    f"https://placehold.co/600x400?text={s}", now_ms))
    return out


def main():
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    if os.path.exists(OUT):
        os.remove(OUT)
    now_ms = int(time.time() * 1000)

    db = sqlite3.connect(OUT)
    cur = db.cursor()
    cur.execute(CREATE_SQL)
    cur.execute(
        "CREATE TABLE IF NOT EXISTS room_master_table "
        "(id INTEGER PRIMARY KEY, identity_hash TEXT)"
    )
    cur.execute(
        "INSERT OR REPLACE INTO room_master_table (id, identity_hash) "
        "VALUES (42, ?)", (IDENTITY_HASH,)
    )
    cur.executemany(
        "INSERT INTO catalog_entries "
        "(id, category, name, api_path, content, image_url, cached_at) "
        "VALUES (?, ?, ?, ?, ?, ?, ?)", rows(now_ms)
    )
    # Room uses the framework SQLiteOpenHelper, which keys off user_version.
    cur.execute("PRAGMA user_version = 1")
    db.commit()
    db.close()

    print(f"Wrote {OUT}")
    print(f"  {len(SAINTS)} saints + {len(ICONS)} icons, cached_at={now_ms}")


if __name__ == "__main__":
    main()
