#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Packs what the "film-feed" release serves beside feed.json: the second generation of SCARY's catalog files.

    python3 -I tools/catalog/publish.py --feed dist/feed.json --people dist/people.json --series dist/series.json --out dist/v2
    python3 -I tools/catalog/publish.py --check dist/v2          # the files there agree with their manifest

Why a second generation. feed.json (version 1) is read by every SCARY up to 0.6.x, whose reader refuses the whole
file over 40 rows, 12,000 films or 3,000,000 characters, drops a film dated after this year, and knows nothing of
people. The feed of December 2026 stands at 40 rows and about 10,200 films: it cannot grow. So feed.json stays as it
is, for those TVs, and newer versions of the app read these files instead:

  catalog-v2.json.gz   the films and rows (today the same as feed.json, marked version 2; its reader has higher limits)
  people-v1.json.gz    the directors and actors of those films (build_people.py), when there is one
  series-v1.json.gz    the film series those films belong to (build_series.py), when there is one
  manifest.json        each file's SHA-256, size and counts, and the day they were built

The TV asks for the small manifest first, downloads a file only when its hash changed, and uses it only when its
bytes match the hash. Each .gz is written without a timestamp, so the same content gives the same bytes and hash.
Nothing here is fetched from anywhere: the inputs are the files the builders wrote.
"""
import gzip
import hashlib
import io
import json
import os
import re
import sys

MANIFEST_VERSION = 1
CATALOG_VERSION = 2
CATALOG_NAME = "catalog-v2.json.gz"
PEOPLE_NAME = "people-v1.json.gz"
SERIES_NAME = "series-v1.json.gz"
MANIFEST_NAME = "manifest.json"
# What every SCARY up to 0.6.x accepts in feed.json (core FilmFeed of that version). Never raise these: they describe
# apps already installed.
V1_MAX_ROWS = 40
V1_MAX_FILMS = 12_000
V1_MAX_CHARS = 3_000_000
# The app's limits for the files of this generation (core CatalogFiles); a file over them is refused there.
MAX_GZ_BYTES = 4_000_000
MAX_RAW_BYTES = 16_000_000
DATE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
SHA256 = re.compile(r"^[0-9a-f]{64}$")


def compact(value):
    return (json.dumps(value, ensure_ascii=False, separators=(",", ":")) + "\n").encode("utf-8")


def gz(raw):
    """Gzip with no file name and no time in its header: the same content always gives the same bytes."""
    buffer = io.BytesIO()
    with gzip.GzipFile(filename="", mode="wb", fileobj=buffer, compresslevel=9, mtime=0) as handle:
        handle.write(raw)
    return buffer.getvalue()


def v1_problems(feed, text_length, this_year):
    """Why an app up to 0.6.x would refuse [feed] as a whole or lose films from it; empty when it would not."""
    problems = []
    if feed.get("version") != 1:
        problems.append(f"version {feed.get('version')}")
    if len(feed.get("rows", [])) > V1_MAX_ROWS:
        problems.append(f"{len(feed['rows'])} rows (at most {V1_MAX_ROWS})")
    if len(feed.get("films", [])) > V1_MAX_FILMS:
        problems.append(f"{len(feed['films'])} films (at most {V1_MAX_FILMS})")
    if text_length > V1_MAX_CHARS:
        problems.append(f"{text_length} characters (at most {V1_MAX_CHARS})")
    future = [f.get("imdb") for f in feed.get("films", []) if f.get("y", 0) > this_year]
    if future:
        problems.append(f"{len(future)} films dated after {this_year}, first {future[0]}")
    return problems


def catalog_v2(feed):
    """The feed as the second generation's catalog. The same films and rows today; only this file may grow past version 1's limits."""
    return {**feed, "version": CATALOG_VERSION}


def entry(packed, raw, **counts):
    assert len(packed) <= MAX_GZ_BYTES and len(raw) <= MAX_RAW_BYTES, f"{len(packed)} bytes packed, {len(raw)} raw"
    return {"sha256": hashlib.sha256(packed).hexdigest(), "size": len(packed), "rawSize": len(raw), **counts}


def build(feed, people=None, series=None):
    """{file name: bytes} for the release, the manifest among them."""
    assert DATE.match(feed.get("generated", "")), "feed without a date"
    files = {}
    listed = {}
    raw = compact(catalog_v2(feed))
    files[CATALOG_NAME] = gz(raw)
    listed[CATALOG_NAME] = entry(files[CATALOG_NAME], raw, films=len(feed["films"]), rows=len(feed["rows"]))
    if people is not None:
        known = {film["imdb"] for film in feed["films"]}
        for person in people["people"]:
            assert set(person.get("d", [])) | set(person.get("a", [])) <= known, f"{person['id']} names a film the catalog lacks"
        raw = compact(people)
        files[PEOPLE_NAME] = gz(raw)
        listed[PEOPLE_NAME] = entry(files[PEOPLE_NAME], raw, people=len(people["people"]))
    if series is not None:
        known = {film["imdb"] for film in feed["films"]}
        for one in series["series"]:
            assert set(one.get("f", [])) <= known, f"{one['id']} names a film the catalog lacks"
        raw = compact(series)
        files[SERIES_NAME] = gz(raw)
        listed[SERIES_NAME] = entry(files[SERIES_NAME], raw, series=len(series["series"]))
    manifest = {"version": MANIFEST_VERSION, "generated": feed["generated"], "files": listed}
    files[MANIFEST_NAME] = (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
    return files


def check(folder):
    """The files in [folder] are the ones their manifest names: same size, same hash, and each unpacks to JSON."""
    with open(os.path.join(folder, MANIFEST_NAME), encoding="utf-8") as handle:
        manifest = json.load(handle)
    assert manifest["version"] == MANIFEST_VERSION and DATE.match(manifest["generated"]), "manifest head"
    assert CATALOG_NAME in manifest["files"] and set(manifest["files"]) <= {CATALOG_NAME, PEOPLE_NAME, SERIES_NAME}, sorted(manifest["files"])
    for name, listed in manifest["files"].items():
        with open(os.path.join(folder, name), "rb") as handle:
            packed = handle.read()
        assert SHA256.match(listed["sha256"]) and hashlib.sha256(packed).hexdigest() == listed["sha256"], f"{name}: hash"
        assert len(packed) == listed["size"] <= MAX_GZ_BYTES, f"{name}: size"
        raw = gzip.decompress(packed)
        assert len(raw) == listed["rawSize"] <= MAX_RAW_BYTES, f"{name}: unpacked size"
        content = json.loads(raw)
        if name == CATALOG_NAME:
            assert content["version"] == CATALOG_VERSION and content["generated"] == manifest["generated"], name
            assert len(content["films"]) == listed["films"] and len(content["rows"]) == listed["rows"], name
        elif name == PEOPLE_NAME:
            assert len(content["people"]) == listed["people"], name
        else:
            assert len(content["series"]) == listed["series"], name
    print("OK: " + ", ".join(f"{name} {listed['size'] // 1024} KB" for name, listed in manifest["files"].items()), file=sys.stderr)


def argument(name):
    return sys.argv[sys.argv.index(name) + 1] if name in sys.argv else None


def main():
    if "--check" in sys.argv:
        check(argument("--check"))
        return
    feed_path, out = argument("--feed"), argument("--out")
    if not feed_path or not out:
        sys.exit("Give --feed FEED.json and --out FOLDER (and --people PEOPLE.json, --series SERIES.json when there are any).")
    with open(feed_path, encoding="utf-8") as handle:
        text = handle.read()
    feed = json.loads(text)
    import datetime
    problems = v1_problems(feed, len(text), datetime.date.today().year)
    if problems:
        # Said loudly, not fatal here: build_feed.py's own check is what keeps a bad feed.json from being published.
        print("feed.json would not be read by SCARY up to 0.6.x: " + "; ".join(problems), file=sys.stderr)
    people = None
    people_path = argument("--people")
    if people_path and os.path.exists(people_path):
        with open(people_path, encoding="utf-8") as handle:
            people = json.load(handle)
    series = None
    series_path = argument("--series")
    if series_path and os.path.exists(series_path):
        with open(series_path, encoding="utf-8") as handle:
            series = json.load(handle)
    files = build(feed, people, series)
    os.makedirs(out, exist_ok=True)
    for name, data in files.items():
        with open(os.path.join(out, name), "wb") as handle:
            handle.write(data)
    check(out)


if __name__ == "__main__":
    main()
