#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Builds SCARY's film series index: which films of the film feed belong together (Halloween, Saw, Friday the 13th),
from Wikidata (CC0), so the app can show a series and its films in the order they came out without a key of any
kind (docs/FILM_SERIES_PLAN.md). Run in CI or on a developer machine, never on the TV:

    python3 -I tools/catalog/build_series.py --feed dist/feed.json --out dist/series.json
    python3 -I tools/catalog/build_series.py --feed dist/feed.json --out dist/series.json --check   # only check the file

For every film of the feed Wikidata is asked what it is a part of (P179, "part of the series"), by the film's IMDb
id: one plain question for a batch of films, the shape the people index asks in (build_people.credits_query). A
series is kept with at least MIN_FILMS and at most MAX_FILMS of the feed's films: one film is no series to browse,
and more than MAX_FILMS is something other than a series of films. Each series has Wikidata's id, its name in
SCARY's five languages where Wikidata has one, and its films in the order they came out (the feed's year, then the
feed's release date where it has one). Two series holding exactly the same films are one: the older entry is kept.

Facts only, never made up: a film Wikidata puts in no series is in none here, and the order is the order of
release, not the order of a story. P179 can also name things that are no series of films; the limits above, the
names printed at the end of a run (the largest series, for a person to look at) and 'excludeSeries' in
overrides.json are what keeps those out. A run also prints the films that look like a part of a series and are in
none, with what Wikidata said about each.

What Wikidata said about a film is kept between runs (tools/catalog/.cache, not committed) and asked again after
REFRESH_DAYS, a part of the films each day, so one run stays short. It is written down as the run goes, so a run
Wikidata cuts short is carried on by the next one, not started again.
"""
import datetime
import importlib.util
import json
import os
import re
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(HERE, ".cache", "wikidata-series.json")
OVERRIDES = os.path.join(HERE, "overrides.json")
VERSION = 1
SOURCE = "Wikidata (CC0 1.0), https://www.wikidata.org"
LANGS = ["en", "he", "ru", "pt", "ar"]
IMDB = re.compile(r"^tt\d{7,8}$")
QID = re.compile(r"^Q[1-9]\d{0,11}$")
DATE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
MAX_NAME = 80
MIN_FILMS = 2
MAX_FILMS = 60
# A film is rarely a part of more than two or three series; more is a wrong entry, and is cut.
MAX_FILM_SERIES = 4
MAX_SERIES = 3_000
# Fewer than this is a broken answer, not a catalog with almost no series: nothing is written then.
MIN_SERIES = 20
# How far the file may shrink from the one published before it without a person looking first.
MAX_DROP = 0.25
# What a label ends with in brackets to tell entries apart: what kind of entry it is ("Resident Evil (film series)",
# "מוות אכזרי (זיכיון)"), never part of the series' name. Other brackets stay: they may tell two series apart.
KIND_OF_ENTRY = re.compile(
    r"\s*\([^()]*(?:\b(?:films?|movies?|series|franchise|trilogy|filmes?|série|franquia|trilogia)\b"
    r"|סדרת|סדרה|סרטים|זיכיון|זכיינות|фильм|франшиза|сери[яи]|сериал|سلسلة|أفلام|فيلم|امتياز|مسلسل)[^()]*\)$",
    re.IGNORECASE)
# A list is no series, whatever entry its name was filed under ("Lista de personagens de ...").
LIST_OF = re.compile(r"^(?:list of|lista de)\b", re.IGNORECASE)
# "Psycho II", "Child's Play 2", "Prom Night III: The Last Kiss", "Fear Street Part 1: 1994": the name before the number.
NUMBERED = re.compile(r"^(.{2,}?\S)[\s:,–-]+(?:(?:part|chapter)\s+)?(?:\d{1,2}|I{1,3}|IV|VI{0,3}|IX|XI{0,3})(?=$|[\s:,–-])", re.IGNORECASE)
REFRESH_DAYS = 30
BATCH = 120
MAX_FAILED_BATCHES = 5
# How many of the largest series, and of the films left out of one, a run names in its log for a person to look over.
NAMED_IN_LOG = 30


def load_index_tools():
    """build_index.py's helpers (sparql, clean, the script checks of names), loaded from the file beside this one."""
    spec = importlib.util.spec_from_file_location("scary_build_index", os.path.join(HERE, "build_index.py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


INDEX = load_index_tools()


def series_query(imdb_ids):
    """What each film of a batch is a part of. Plain on purpose: nothing is asked about the series itself here."""
    values = " ".join(f'"{i}"' for i in imdb_ids)
    return f"""
        SELECT ?imdb ?s WHERE {{
          VALUES ?imdb {{ {values} }}
          ?f wdt:P345 ?imdb.
          ?f wdt:P179 ?s.
        }}"""


def names_query(qids):
    """The names of the series kept, in SCARY's languages."""
    values = " ".join("wd:" + q for q in qids)
    langs = ", ".join(f'"{lang}"' for lang in LANGS)
    return f"""
        SELECT ?s ?label WHERE {{
          VALUES ?s {{ {values} }}
          ?s rdfs:label ?label.
          FILTER(LANG(?label) IN ({langs}))
        }}"""


def collect(rows):
    """
    Wikidata's answer for a batch of films, as {imdb: [qid, ...]}. Rows that are not what was asked for (another kind
    of id) are dropped; a film's series are cut at MAX_FILM_SERIES.
    """
    films = {}
    for row in rows:
        imdb = (row.get("imdb") or {}).get("value", "")
        series = INDEX.qid((row.get("s") or {}).get("value", ""))
        if not IMDB.match(imdb) or not QID.match(series):
            continue
        listed = films.setdefault(imdb, [])
        if series not in listed and len(listed) < MAX_FILM_SERIES:
            listed.append(series)
    return films


def collect_names(rows):
    """{qid: {lang: name}} from Wikidata's labels, each cleaned; a name in the wrong script for its language is dropped."""
    names = {}
    for row in rows:
        series = INDEX.qid((row.get("s") or {}).get("value", ""))
        label = row.get("label") or {}
        lang = label.get("xml:lang", "")
        name = INDEX.clean(label.get("value", ""), MAX_NAME)
        if not QID.match(series) or lang not in LANGS or not name or INDEX.NOT_A_NAME.match(name):
            continue
        script = INDEX.SCRIPTS.get(lang)
        # "he": "Halloween" is the English name filed under Hebrew, not a Hebrew name.
        if script and not script.search(name):
            continue
        names.setdefault(series, {})[lang] = name
    return names


def series_name(text):
    """A series' name without what only tells Wikidata's entries apart, or None when it is the name of a list."""
    name = text
    while KIND_OF_ENTRY.search(name):
        shorter = KIND_OF_ENTRY.sub("", name).strip()
        if not shorter:
            break
        name = shorter
    return None if LIST_OF.match(name) else name


def series_names(names):
    """One series' names, each as [series_name] leaves it; a language left with no name of its own has none."""
    kept = {}
    for lang, text in names.items():
        name = series_name(text)
        script = INDEX.SCRIPTS.get(lang)
        if name and not INDEX.NOT_A_NAME.match(name) and (not script or script.search(name)):
            kept[lang] = name
    return kept


def due(imdb, fetched, today):
    """Whether a film is asked about again: never asked, or REFRESH_DAYS old, each film on its own day."""
    if not fetched or not isinstance(fetched, str):
        return True
    try:
        age = (today - datetime.date.fromisoformat(fetched)).days
    except ValueError:
        return True
    # Spread over the period by the id's digits, so a day asks for a part of the films, not for all on one day.
    return age >= REFRESH_DAYS + int(imdb[2:]) % REFRESH_DAYS - REFRESH_DAYS // 2


def known(entry):
    """A film's entry of the cache, or an empty one when what is kept under its id is something else."""
    return entry if isinstance(entry, dict) else {}


def series_of(entry):
    """The series a cached entry names; the cache is a file, so what it holds is checked like an answer."""
    listed = known(entry).get("s", [])
    if not isinstance(listed, list):
        return []
    return [q for q in listed if isinstance(q, str) and QID.match(q)][:MAX_FILM_SERIES]


def left_out(path=OVERRIDES):
    """
    The series overrides.json keeps out of the index, by Wikidata id ('excludeSeries'): an entry that is no series of
    films, or a wrong one. Only ids are read; anything that is not an id is ignored.
    """
    if not os.path.exists(path):
        return set()
    with open(path, encoding="utf-8") as handle:
        listed = json.load(handle).get("excludeSeries", [])
    return {q for q in listed if isinstance(q, str) and QID.match(q)}


def release_key(film, place):
    """Where a film stands in its series: the year, then the day it came out where the feed has one, then the feed's order."""
    year = film.get("y")
    released = film.get("rel")
    return (
        year if isinstance(year, int) and not isinstance(year, bool) else 9999,
        released if isinstance(released, str) and DATE.match(released) else "9999-99-99",
        place,
    )


def select(memberships, feed_films, excluded=frozenset()):
    """
    The series worth a page: {qid: [imdb, ...]} for those with MIN_FILMS to MAX_FILMS of the feed's films, each list
    in the order the films came out. Nothing in [excluded] is kept, and of two series with exactly the same films the
    one with the lower Wikidata number (the older entry) is.
    """
    place = {film["imdb"]: n for n, film in enumerate(feed_films)}
    by_id = {film["imdb"]: film for film in feed_films}
    series = {}
    for imdb, listed in memberships.items():
        if imdb not in place:
            continue
        for qid in listed:
            films = series.setdefault(qid, [])
            if imdb not in films:
                films.append(imdb)
    kept = {}
    taken = set()
    for qid in sorted(series, key=lambda q: int(q[1:])):
        films = series[qid]
        if qid in excluded or not MIN_FILMS <= len(films) <= MAX_FILMS:
            continue
        ordered = sorted(films, key=lambda imdb: release_key(by_id[imdb], place[imdb]))
        same = frozenset(ordered)
        if same in taken:
            continue
        taken.add(same)
        kept[qid] = ordered
    return kept


def without_a_series(memberships, kept, feed_films):
    """
    The films a person would look for in a series and not find: in none of [kept], while another film of the feed has
    the same name before its number ("Psycho" beside "Psycho II"). Each with why: [] when Wikidata names no series for
    it, or the series it names, which are not in the file: no second film of the feed, no English name, or kept out.
    For the log only: a remake or a film that happens to share a name is listed too, so nothing is added to a series from this.
    """
    placed = {imdb for films in kept.values() for imdb in films}
    names = {}
    for film in feed_films:
        title = (film.get("t") or {}).get("en") or ""
        numbered = NUMBERED.match(title)
        names[film["imdb"]] = ((numbered.group(1) if numbered else title).casefold(), bool(numbered))
    # A name counts once a film with a number after it carries it.
    counted = {}
    for name, numbered in names.values():
        total, any_number = counted.get(name, (0, False))
        counted[name] = (total + 1, any_number or numbered)
    found = []
    for film in feed_films:
        imdb = film["imdb"]
        total, any_number = counted[names[imdb][0]]
        if imdb not in placed and total > 1 and any_number:
            found.append((film, memberships.get(imdb, [])))
    return found


def tell_without_a_series(found):
    """[without_a_series] in the log: how many of each kind, and the best known by name (the feed's order)."""
    unnamed = sum(not series for _, series in found)
    print(f"Films that look like a part of a series and are in none: {len(found)}; Wikidata names no series for {unnamed}, "
          f"and for {len(found) - unnamed} one that is not listed (no other film here, no English name, or kept out)", file=sys.stderr)
    for film, series in found[:NAMED_IN_LOG]:
        print(f"  {film['t']['en']} ({film.get('y')}, {film['imdb']}): {', '.join(series) or 'no series'}", file=sys.stderr)


def assemble(kept, names, today):
    """The file: series with an English name, the ones with the most films first, at most MAX_SERIES."""
    series = []
    for qid, films in kept.items():
        # Here and not where the names come in: the names an earlier run kept are cleaned by today's rules too.
        name = series_names(names.get(qid, {}))
        if not name.get("en"):
            continue
        series.append({"id": qid, "n": {lang: name[lang] for lang in LANGS if lang in name}, "f": films})
    series.sort(key=lambda s: (-len(s["f"]), s["n"]["en"], s["id"]))
    return {"version": VERSION, "source": SOURCE, "generated": today.isoformat(), "series": series[:MAX_SERIES]}


def check(index, feed_ids):
    """The rules the app enforces when it reads the file, so a bad one is never published."""
    series = index["series"]
    assert index["version"] == VERSION and MIN_SERIES <= len(series) <= MAX_SERIES, f"{len(series)} series"
    assert DATE.match(index["generated"]), index["generated"]
    known = set(feed_ids)
    seen = set()
    for one in series:
        sid = one["id"]
        assert QID.match(sid) and sid not in seen, sid
        seen.add(sid)
        assert set(one) == {"id", "n", "f"}, sid
        assert set(one["n"]) <= set(LANGS) and one["n"].get("en"), sid
        assert all(INDEX.clean(n, MAX_NAME) == n and series_name(n) == n for n in one["n"].values()), sid
        films = one["f"]
        assert MIN_FILMS <= len(films) <= MAX_FILMS and len(set(films)) == len(films) and set(films) <= known, sid
    in_a_series = len({imdb for one in series for imdb in one["f"]})
    print(f"OK: {len(series)} film series; films in a series: {in_a_series}; with a Hebrew name: {sum('he' in s['n'] for s in series)}", file=sys.stderr)
    largest = "; ".join(f"{s['n']['en']} ({len(s['f'])})" for s in series[:NAMED_IN_LOG])
    print(f"The largest, for a look: {largest}", file=sys.stderr)


def fetch(feed_films, today):
    """What every film is a part of, from the cache where it is fresh and from Wikidata where it is not."""
    cache = read_cache()
    films = cache.get("films", {})
    feed_ids = [film["imdb"] for film in feed_films]
    asked = [imdb for imdb in feed_ids if due(imdb, known(films.get(imdb)).get("at"), today)]
    print(f"Wikidata series: {len(feed_ids) - len(asked)} films kept from before, {len(asked)} to ask", file=sys.stderr)
    failed = 0
    for done, batch in enumerate(INDEX.chunks(asked, BATCH), 1):
        try:
            answer = collect(INDEX.sparql(series_query(batch), attempts=2))
        except Exception as error:
            # Not marked as asked: the next run asks about these films again.
            failed += 1
            print(f"  no answer for {len(batch)} films ({error}); they are asked again by the next run", file=sys.stderr)
            if failed > MAX_FAILED_BATCHES:
                save(films, cache.get("names", {}), feed_ids)
                sys.exit(f"Wikidata did not answer for {failed} batches. What was learned is kept; the next run carries on.")
            time.sleep(1)
            continue
        for imdb in batch:
            # A film in no series is remembered as that, and not asked about again tomorrow.
            films[imdb] = {"s": answer.get(imdb, []), "at": today.isoformat()}
        if done % 10 == 0:
            print(f"  {done * BATCH}/{len(asked)}", file=sys.stderr)
            save(films, cache.get("names", {}), feed_ids)
        time.sleep(1)
    # Before the names are asked for: a run that stops there has still learned every film's series.
    save(films, cache.get("names", {}), feed_ids)
    if failed:
        # Said where a person looks (the job's summary): the index goes out without these films today.
        print(f"::warning::Wikidata gave no answer for {failed} batches of up to {BATCH} films; their series are asked for again by the next run")
    memberships = {imdb: series_of(films.get(imdb)) for imdb in feed_ids}
    kept = select(memberships, feed_films, left_out())
    names = {q: n for q, n in cache.get("names", {}).items() if q in kept}
    missing = [q for q in kept if q not in names]
    for batch in INDEX.chunks(missing, 200):
        try:
            found = collect_names(INDEX.sparql(names_query(batch)))
        except Exception as error:
            # No index without every series' name; the names that did come are kept, so the next run asks for the rest.
            save(films, names, feed_ids)
            sys.exit(f"Wikidata did not give the series' names ({error}). What was learned is kept; the next run carries on.")
        for qid in batch:
            names[qid] = found.get(qid, {})
        time.sleep(1)
    save(films, names, feed_ids)
    # The series the file will hold: assemble() leaves out one with no English name.
    listed = {q: one for q, one in kept.items() if series_names(names.get(q, {})).get("en")}
    tell_without_a_series(without_a_series(memberships, listed, feed_films))
    return kept, names


def read_cache():
    """What earlier runs kept, or nothing when there is no file or it cannot be read (a run cut off while writing)."""
    try:
        with open(CACHE, encoding="utf-8") as handle:
            cache = json.load(handle)
    except (OSError, ValueError):
        return {}
    if not isinstance(cache, dict) or not isinstance(cache.get("films", {}), dict) or not isinstance(cache.get("names", {}), dict):
        return {}
    return cache


def save(films, names, feed_ids):
    """What Wikidata said so far, for the next run: the feed's films only, and the names already known."""
    os.makedirs(os.path.dirname(CACHE), exist_ok=True)
    # Written beside the file and put in its place whole: it is written many times a run, and half a file is no cache.
    with open(CACHE + ".part", "w", encoding="utf-8") as handle:
        json.dump({"films": {i: films[i] for i in feed_ids if i in films}, "names": names}, handle)
    os.replace(CACHE + ".part", CACHE)


def argument(name):
    return sys.argv[sys.argv.index(name) + 1] if name in sys.argv else None


def main():
    feed_path, out = argument("--feed"), argument("--out")
    if not feed_path or not out:
        sys.exit("Give --feed FEED.json (from build_feed.py) and --out SERIES.json.")
    with open(feed_path, encoding="utf-8") as handle:
        feed_films = json.load(handle)["films"]
    feed_ids = [film["imdb"] for film in feed_films]
    if "--check" in sys.argv:
        with open(out, encoding="utf-8") as handle:
            check(json.load(handle), feed_ids)
        return
    today = datetime.date.today()
    kept, names = fetch(feed_films, today)
    index = assemble(kept, names, today)
    check(index, feed_ids)
    previous_path = argument("--previous")
    if previous_path and os.path.exists(previous_path):
        with open(previous_path, encoding="utf-8") as handle:
            before = len(json.load(handle).get("series", []))
        if len(index["series"]) < before * (1 - MAX_DROP):
            sys.exit(f"The series index shrank from {before} to {len(index['series'])}: not written. Look at Wikidata.")
    with open(out, "w", encoding="utf-8") as handle:
        json.dump(index, handle, ensure_ascii=False, separators=(",", ":"))
        handle.write("\n")
    print(f"Wrote {out} ({os.path.getsize(out) // 1024} KB)", file=sys.stderr)


if __name__ == "__main__":
    main()
