"""python3 -m unittest discover -s tools"""
import os
import re
import sqlite3
import tempfile
import unittest

import import_catalog as ic

SAINT = ("saint:Q1", "saint", "Nicholas", "Nikolaos", "Bio", "12-06", None, "Wikipedia")
ICON = ("icon:a", "icon", "Icon", "", "", "", "a.webp", "Museum")
DAO = os.path.join(ic.ROOT, "app/src/main/java/app/patinaandpolish/simplyorthodox/data/catalog/CatalogDao.kt")


class ImportTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.dir = tmp.name

    def build(self, entries, links=(), version=2, out="out.db"):
        export = os.path.join(self.dir, "export.db")
        if os.path.exists(export):
            os.remove(export)
        db = sqlite3.connect(export)
        db.execute("CREATE TABLE entries (id, category, name, alt_names, body, feast_days, image, credit)")
        db.execute("CREATE TABLE icon_saints (icon_id, saint_id)")
        db.executemany("INSERT INTO entries VALUES (?,?,?,?,?,?,?,?)", entries)
        db.executemany("INSERT INTO icon_saints VALUES (?,?)", links)
        db.commit()
        db.close()
        path = os.path.join(self.dir, out)
        ic.build(export, path, {**ic.latest_schema(), "version": version})
        return path

    def test_links_read_both_ways_with_the_apps_own_query(self):
        with open(DAO) as f:
            query = re.search(r"@Query\(((?:(?!@Query).)*?)\)\s*suspend fun linkedTo", f.read(), re.S)[1]
        sql = "".join(re.findall(r'"([^"]*)"', query))
        db = sqlite3.connect(self.build([SAINT, ICON], [("icon:a", "saint:Q1")]))
        self.addCleanup(db.close)
        self.assertEqual([("icon:a", "Icon", "a.webp")], db.execute(sql, {"id": "saint:Q1"}).fetchall())
        self.assertEqual([("saint:Q1", "Nicholas", None)], db.execute(sql, {"id": "icon:a"}).fetchall())

    def test_refuses_bad_exports(self):
        for entries, links in (
            ([SAINT], [("icon:gone", "saint:Q1")]),
            ([SAINT[:4] + ("",) + SAINT[5:]], []),     # saint without text
            ([ICON[:6] + (None,) + ICON[7:]], []),     # icon without image
            ([SAINT[:7] + (" ",)], []),                # no credit
        ):
            with self.subTest(entries=entries, links=links), self.assertRaises(SystemExit):
                self.build(entries, links)

    def test_a_changed_catalog_needs_a_new_version(self):
        old = self.build([SAINT], out="old.db")
        ic.check_version(self.build([SAINT]), old)
        ic.check_version(self.build([SAINT, ICON], version=3), old)
        with self.assertRaises(SystemExit):
            ic.check_version(self.build([SAINT, ICON]), old)


if __name__ == "__main__":
    unittest.main()
