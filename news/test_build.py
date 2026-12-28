"""Run from the repo root: python3 -m unittest discover -s news"""
import contextlib
import io
import json
import random
import unittest
from datetime import datetime, timedelta, timezone
from email.utils import format_datetime
from pathlib import Path

from build import BuildError, build, clean, keep, parse_feed

NOW = datetime(2026, 12, 27, 18, 17, tzinfo=timezone.utc)
A = {"id": "a", "name": "Site A", "feed": "https://a.example/feed"}
B = {"id": "b", "name": "Site B", "feed": "https://b.example/feed"}


def item(title="Title", link="https://a.example/1", date="Fri, 25 Dec 2026 08:39:30 +0300", desc="Text"):
    fields = (("title", title), ("link", link), ("pubDate", date), ("description", desc))
    return "<item>%s</item>" % "".join(
        "<%s><![CDATA[%s]]></%s>" % (k, v, k) for k, v in fields if v is not None)


def rss(*items):
    return ("<?xml version='1.0'?><rss version='2.0'><channel><title>Site</title>%s</channel></rss>"
            % "".join(items)).encode()


def old_item(source, title="Old"):
    return {"source": source, "title": title, "url": "https://x.example/old",
            "published": "2026-12-20T00:00:00Z", "excerpt": ""}


def previous(*sources):
    return {"updated": "2026-12-27T16:17:00Z",
            "sources": [dict(s, etag='"e1"', lastModified="lm1") for s in sources],
            "items": [old_item(s["id"]) for s in sources]}


def fetcher(bodies, calls=None):
    """Fake fetch: a body, None for 304, or an exception to raise, by feed URL."""
    def fetch(url, etag, last_modified):
        if calls is not None:
            calls[url] = (etag, last_modified)
        body = bodies[url]
        if isinstance(body, Exception):
            raise body
        return (None, etag, last_modified) if body is None else (body, '"e2"', "lm2")
    return fetch


def run(*args):
    """build() with its log lines kept out of the test output."""
    with contextlib.redirect_stdout(io.StringIO()):
        return build(*args)


def titles(feed, source):
    return [i["title"] for i in feed["items"] if i["source"] == source]


class CleanTest(unittest.TestCase):
    def test_plain_text(self):
        self.assertEqual(clean("It&#8217;s <b>new</b>\n now"), "It’s new now")

    def test_wordpress_footer(self):
        self.assertEqual(
            clean("<p>Text [&#8230;]</p><p>The post <a href='x'>X</a> appeared first on <a>Y</a>.</p>"),
            "Text […]")

    def test_long_excerpt(self):
        words = "alpha beta gamma " * 40
        out = clean(words, 200)
        self.assertLessEqual(len(out), 200)
        self.assertTrue(out.endswith("…"))
        self.assertIn(out[:-1].split()[-1], {"alpha", "beta", "gamma"})


class ParseFeedTest(unittest.TestCase):
    def test_rss(self):
        self.assertEqual(parse_feed(rss(item()), "a", NOW), [{
            "source": "a", "title": "Title", "url": "https://a.example/1",
            "published": "2026-12-25T05:39:30Z", "excerpt": "Text"}])

    def test_atom(self):
        body = b"""<feed xmlns="http://www.w3.org/2005/Atom"><title>Site</title>
          <entry><title>One</title><link rel="self" href="https://a.example/self"/>
            <link rel="alternate" href="https://a.example/one"/>
            <published>2026-12-23T01:33:01Z</published><updated>2026-12-24T00:00:00Z</updated>
            <summary>Sum</summary><content>Body</content></entry>
          <entry><title>Two</title><link href="https://a.example/two"/>
            <updated>2026-12-22T01:00:00+01:00</updated>
            <content type="html">&lt;p&gt;Body&lt;/p&gt;</content></entry></feed>"""
        self.assertEqual(parse_feed(body, "a", NOW), [
            {"source": "a", "title": "One", "url": "https://a.example/one",
             "published": "2026-12-23T01:33:01Z", "excerpt": "Sum"},
            {"source": "a", "title": "Two", "url": "https://a.example/two",
             "published": "2026-12-22T00:00:00Z", "excerpt": "Body"}])

    def test_missing_excerpt(self):
        self.assertEqual(parse_feed(rss(item(desc=None)), "a", NOW)[0]["excerpt"], "")

    def test_bad_items_dropped(self):
        body = rss(
            item("script", link="javascript:alert(1)"), item(None), item("undated", date=None),
            item("nonsense date", date="soon"),
            item("future", date=format_datetime(NOW + timedelta(days=1, minutes=1))),
            item("good"))
        self.assertEqual([i["title"] for i in parse_feed(body, "a", NOW)], ["good"])

    def test_newest_first(self):
        items = [item(str(n), date=format_datetime(NOW - timedelta(hours=n))) for n in range(12)]
        random.Random(1).shuffle(items)
        self.assertEqual([i["title"] for i in parse_feed(rss(*items), "a", NOW)],
                         [str(n) for n in range(12)])

    def test_doctype_rejected(self):
        with self.assertRaises(ValueError):
            parse_feed(rss(item()).replace(b"<rss", b"<!DOCTYPE rss><rss"), "a", NOW)


class KeepTest(unittest.TestCase):
    def posts(self, count, days_old=0):
        return [{"source": "a", "title": str(n), "url": "https://a.example/%s/%s" % (days_old, n),
                 "published": (NOW - timedelta(days=days_old, seconds=n)).strftime("%Y-%m-%dT%H:%M:%SZ"),
                 "excerpt": ""} for n in range(count)]

    def test_adds_to_history(self):
        fresh, old = self.posts(10), self.posts(1, days_old=13)
        self.assertEqual(keep(fresh, old, NOW), fresh + old)

    def test_drops_old_posts(self):
        fresh = self.posts(10)
        self.assertEqual(keep(fresh, self.posts(1, days_old=15), NOW), fresh)

    def test_quiet_outlet_keeps_ten(self):
        old = self.posts(12, days_old=30)
        self.assertEqual(keep([], old, NOW), old[:10])

    def test_edited_post(self):
        old = self.posts(1)
        edited = [dict(old[0], title="Edited")]
        self.assertEqual(keep(edited, old, NOW), edited)

    def test_caps_a_flood(self):
        self.assertEqual(keep(self.posts(200), [], NOW), self.posts(150))


class BuildFeedTest(unittest.TestCase):
    def test_failed_feed_keeps_old_items(self):
        out = run([A, B], previous(A, B),
                  fetcher({A["feed"]: OSError("down"), B["feed"]: rss(item("Fresh"))}), NOW)
        self.assertEqual(titles(out, "a"), ["Old"])
        self.assertEqual(titles(out, "b"), ["Fresh", "Old"])
        self.assertEqual(out["sources"], [dict(A, etag='"e1"', lastModified="lm1"),
                                          dict(B, etag='"e2"', lastModified="lm2")])
        self.assertEqual(out["updated"], "2026-12-27T18:17:00Z")
        self.assertEqual([i["title"] for i in out["items"]], ["Fresh", "Old", "Old"])

    def test_html_page_counts_as_failure(self):
        for body in (b"<html><body>Blocked</body></html>", b"<!doctype html><p>x", rss()):
            out = run([A, B], previous(A, B),
                      fetcher({A["feed"]: body, B["feed"]: rss(item())}), NOW)
            self.assertEqual(titles(out, "a"), ["Old"])

    def test_not_modified(self):
        calls = {}
        out = run([A], previous(A), fetcher({A["feed"]: None}, calls), NOW)
        self.assertEqual(titles(out, "a"), ["Old"])
        self.assertEqual(calls[A["feed"]], ('"e1"', "lm1"))
        self.assertEqual(out["sources"][0]["etag"], '"e1"')

    def test_changed_feed_url_sends_no_validators(self):
        calls = {}
        moved = dict(A, feed="https://a.example/new")
        run([moved], previous(A), fetcher({moved["feed"]: rss(item())}, calls), NOW)
        self.assertEqual(calls[moved["feed"]], (None, None))

    def test_removed_source_disappears(self):
        out = run([A], previous(A, B), fetcher({A["feed"]: rss(item())}), NOW)
        self.assertEqual([s["id"] for s in out["sources"]], ["a"])
        self.assertEqual(titles(out, "b"), [])

    def test_unreadable_previous(self):
        with self.assertRaises(BuildError):
            run([A], None, fetcher({A["feed"]: rss(item("Fresh"))}), NOW)

    def test_first_run_publishes_without_a_failed_feed(self):
        out = run([A, B], {}, fetcher({A["feed"]: OSError(), B["feed"]: rss(item("Fresh"))}), NOW)
        self.assertEqual([i["title"] for i in out["items"]], ["Fresh"])

    def test_all_feeds_fail(self):
        with self.assertRaises(BuildError):
            run([A], previous(A), fetcher({A["feed"]: OSError()}), NOW)


def contrast_with_white(color):
    """WCAG contrast ratio; the app puts white badge text on these."""
    channels = [int(color[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    r, g, b = [c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in channels]
    return 1.05 / (0.2126 * r + 0.7152 * g + 0.0722 * b + 0.05)


class SourceListTest(unittest.TestCase):
    def test_real_source_list(self):
        sources = json.loads(Path(__file__).with_name("sources.json").read_text("utf-8"))
        self.assertEqual(len({s["id"] for s in sources}), len(sources))
        self.assertEqual(len({s["short"] for s in sources}), len(sources))
        for s in sources:
            self.assertEqual(set(s), {"id", "name", "short", "color", "feed"})
            self.assertIn(len(s["short"]), range(1, 5), s)
            self.assertRegex(s["color"], r"^#[0-9A-F]{6}$")
            self.assertGreaterEqual(contrast_with_white(s["color"]), 4.5, s)
            self.assertTrue(s["feed"].startswith("https://"), s)


if __name__ == "__main__":
    unittest.main()
