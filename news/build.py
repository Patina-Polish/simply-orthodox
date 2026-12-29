"""Builds news.json from the feeds in sources.json, labeled by topics.json. Usage: python3 news/build.py OUT_PATH

The app reads only the published file, so each outlet sees one request per run
no matter how many phones there are.
"""
import html
import json
import re
import sys
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta, timezone
from email.utils import parsedate_to_datetime
from pathlib import Path

PUBLISHED_URL = "https://patina-polish.github.io/simply-orthodox/news.json"
USER_AGENT = "SimplyOrthodox-News/1.0 (+https://github.com/lilott8/simply-orthodox)"
TIMEOUT_SECONDS = 20
MAX_BYTES = 5_000_000
KEEP_DAYS = 14
MIN_PER_SOURCE = 10  # however old, so a quiet outlet still shows
MAX_PER_SOURCE = 150
MAX_TAGS = 20
TAG_LENGTH = 80
EXCERPT_LENGTH = 200


class BuildError(Exception):
    """Publishing this run would replace good data with worse data."""


def clean(text, limit=0):
    """HTML to one line of plain text, cut at a word if over [limit]."""
    text = " ".join(html.unescape(re.sub(r"<[^>]*>", " ", text)).split())
    text = re.sub(r"\s*The post .* appeared first on .*$", "", text)
    if limit and len(text) > limit:
        text = text[:limit - 1].rsplit(" ", 1)[0] + "…"
    return text


def _timestamp(moment):
    return moment.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def _date(text):
    """RFC 822 (RSS) or ISO 8601 (Atom) to an aware datetime; None if unreadable."""
    try:
        # fromisoformat only learned "Z" in Python 3.11.
        moment = datetime.fromisoformat(re.sub(r"Z$", "+00:00", text.strip()))
    except ValueError:
        try:
            moment = parsedate_to_datetime(text)
        except (TypeError, ValueError, IndexError):
            return None
    return moment if moment.tzinfo else moment.replace(tzinfo=timezone.utc)


def _local(element):
    return element.tag.rsplit("}", 1)[-1]


def parse_feed(body, source_id, now):
    """The usable items in an RSS or Atom document, newest first."""
    # Feeds need no DTD, and a DTD is how XML entity bombs get in.
    if b"<!doctype" in body.lower():
        raise ValueError("contains a DOCTYPE")
    items = []
    for entry in ET.fromstring(body).iter():
        if _local(entry) not in ("item", "entry"):
            continue
        fields, link = {}, ""
        for child in entry:
            name = _local(child)
            fields.setdefault(name, "".join(child.itertext()).strip())
            if name == "link" and not link and child.get("rel", "alternate") == "alternate":
                link = (child.get("href") or child.text or "").strip()
        title = clean(fields.get("title", ""))
        published = _date(fields.get("pubDate") or fields.get("published")
                          or fields.get("updated") or fields.get("date") or "")
        if not title or not published or not re.match(r"https?://", link):
            continue
        if published > now + timedelta(days=1):  # a wrong date would pin it to the top
            continue
        excerpt = fields.get("description") or fields.get("summary") or fields.get("content") or ""
        # RSS puts a tag in the element's text, Atom in its "term".
        tags = [clean((c.text or "").strip() or c.get("term") or "", TAG_LENGTH)
                for c in entry if _local(c) == "category"]
        items.append({"source": source_id, "title": title, "url": link,
                      "published": _timestamp(published), "excerpt": clean(excerpt, EXCERPT_LENGTH),
                      "tags": [t for t in tags if t][:MAX_TAGS]})
    return sorted(items, key=lambda i: i["published"], reverse=True)


def keep(fresh, old, now):
    """One outlet's posts to publish, newest first: [fresh] plus the recent past.

    Feeds list only their latest few posts, under two days' worth for busy outlets.
    """
    by_url = {i["url"]: i for i in old + fresh}  # fresh last, so an edited post wins
    items = sorted(by_url.values(), key=lambda i: i["published"], reverse=True)
    cutoff = _timestamp(now - timedelta(days=KEEP_DAYS))
    return [i for n, i in enumerate(items[:MAX_PER_SOURCE])
            if n < MIN_PER_SOURCE or i["published"] >= cutoff]


def topics_of(tags, source, rules):
    """Topic ids for a post's [tags], else the outlet's own default, else none."""
    found = set()
    for tag in map(str.lower, tags):
        found.add(rules["tags"].get(tag))
        found.update(topic for start, topic in rules["prefixes"].items() if tag.startswith(start))
    return [t["id"] for t in rules["topics"] if t["id"] in found] or (
        [source["topic"]] if "topic" in source else [])


def _get(url, headers):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, **headers})
    with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
        body = response.read(MAX_BYTES + 1)
        if len(body) > MAX_BYTES:
            raise ValueError("response is too large")
        return body, response.headers


def fetch(url, etag, last_modified):
    """Returns (body, etag, last_modified); body is None if nothing has changed."""
    headers = {}
    if etag:
        headers["If-None-Match"] = etag
    if last_modified:
        headers["If-Modified-Since"] = last_modified
    try:
        body, response_headers = _get(url, headers)
    except urllib.error.HTTPError as e:
        if e.code == 304:
            return None, etag, last_modified
        raise
    return body, response_headers.get("ETag"), response_headers.get("Last-Modified")


def load_previous(url):
    """The published file: {} if there isn't one yet, None if it can't be read."""
    try:
        return json.loads(_get(url, {})[0])
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return {}
        print(f"WARN previous file: {e}")
    except Exception as e:
        print(f"WARN previous file: {e}")
    return None


def build(sources, previous, fetch, now, rules):
    if previous is None:  # it holds posts the feeds have dropped
        raise BuildError("the published file can't be read, and publishing would lose its history")
    old = previous
    old_sources = {s["id"]: s for s in old.get("sources", [])}
    out_sources, out_items, failures = [], [], 0
    for source in sources:
        old_items = [i for i in old.get("items", []) if i["source"] == source["id"]]
        known = old_sources.get(source["id"], {})
        # Only claim to have a copy if we do, if it came from this address, and if it
        # has tags: posts published before we kept them need one full fetch.
        usable = known if old_items and known.get("feed") == source["feed"] and all(
            "tags" in i for i in old_items) else {}
        etag, last_modified = usable.get("etag"), usable.get("lastModified")
        try:
            body, new_etag, new_last_modified = fetch(source["feed"], etag, last_modified)
            items = old_items if body is None else parse_feed(body, source["id"], now)
            if not items:
                raise ValueError("no usable items")
            etag, last_modified = new_etag, new_last_modified
            for item in old_items:  # any still without have left the feed for good
                item.setdefault("tags", [])
            print(f"{source['id']}: {len(items)} items" + (" (unchanged)" if body is None else ""))
        except Exception as e:  # one bad outlet must not take down the rest
            failures += 1
            items = old_items
            print(f"WARN {source['id']}: {type(e).__name__}: {e}")
        out_sources.append({**source, "etag": etag, "lastModified": last_modified})
        # Worked out on every run, so a changed rule relabels old posts too.
        out_items += [{**i, "topics": topics_of(i.get("tags", []), source, rules)}
                      for i in keep(items, old_items, now)]
    if failures == len(sources):
        raise BuildError("every feed failed")
    out_items.sort(key=lambda i: i["published"], reverse=True)
    return {"updated": _timestamp(now), "sources": out_sources, "topics": rules["topics"],
            "items": out_items}


def main():
    sources, rules = (json.loads(Path(__file__).with_name(name).read_text("utf-8"))
                      for name in ("sources.json", "topics.json"))
    feed = build(sources, load_previous(PUBLISHED_URL), fetch, datetime.now(timezone.utc), rules)
    Path(sys.argv[1]).write_text(json.dumps(feed, ensure_ascii=False), "utf-8")


if __name__ == "__main__":
    main()
