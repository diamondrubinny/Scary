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

Wikidata names no series for many well-known films (Psycho, Hellraiser) but does name the franchise they belong to
(P8345, "media franchise"), so that is asked too, in a question of its own. A franchise is wider than a series and is
never taken as one just because it is there: [with_franchises] says when its films join a series and when it is listed.

Facts only, never made up: a film Wikidata puts in no series and no franchise is in none here, and the order is the order of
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
# Wikidata's one name for all languages ("default values"). An entry may have it and no English name.
ANY_LANGUAGE = "mul"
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
# After this many batches Wikidata did not answer for, a run stops asking about franchises; the series go out without.
FRANCHISE_FAILURES = 3
# A franchise is listed on its own only when this part of its films, and two at least, carry its name.
NAMED_AFTER_IT = 1 / 3
# What the name of a franchise or a series says beside the films' own ("The Conjuring Universe", "Psycho tetralogy").
KIND_OF_FRANCHISE = re.compile(r"\s+(?:(?:cinematic |shared )?universe|(?:media )?franchise|(?:film )?series|films|trilogy|tetralogy)$", re.IGNORECASE)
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


def franchise_query(imdb_ids):
    """The franchise each film of a batch belongs to, in the shape of [series_query]."""
    values = " ".join(f'"{i}"' for i in imdb_ids)
    return f"""
        SELECT ?imdb ?s WHERE {{
          VALUES ?imdb {{ {values} }}
          ?f wdt:P345 ?imdb.
          ?f wdt:P8345 ?s.
        }}"""


def names_query(qids):
    """The names of the series kept, in SCARY's languages, and the one for all languages."""
    values = " ".join("wd:" + q for q in qids)
    langs = ", ".join(f'"{lang}"' for lang in LANGS + [ANY_LANGUAGE])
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
        if not QID.match(series) or lang not in LANGS + [ANY_LANGUAGE] or not name or INDEX.NOT_A_NAME.match(name):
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
    """
    One series' names, each as [series_name] leaves it; a language left with no name of its own has none. The name for
    all languages stands in for a missing English one when it is written in Latin letters, and for nothing else.
    """
    kept = {}
    spare = names.get(ANY_LANGUAGE)
    if not names.get("en") and spare and INDEX.LATIN.search(spare):
        names = {**names, "en": spare}
    for lang, text in names.items():
        if lang not in LANGS:
            continue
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


def series_of(entry, field="s"):
    """
    The series ("s") or the franchises ("w") a cached entry names; the cache is a file, so what it holds is checked
    like an answer.
    """
    listed = known(entry).get(field, [])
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


def plain_name(text):
    """A name or a title for comparing: "The Conjuring Universe" and "Conjuring" are one."""
    return re.sub(r"^the\s+", "", KIND_OF_FRANCHISE.sub("", text).casefold())


def carries_name(film, name):
    """Whether a film's English title starts with a franchise's name: "Hellraiser: Inferno", "The Conjuring 2"."""
    title = re.sub(r"^the\s+", "", ((film.get("t") or {}).get("en") or "").casefold())
    start = plain_name(name)
    return bool(start) and re.match(re.escape(start) + r"(?!\w)", title) is not None


def with_franchises(kept, franchises, names, feed_films):
    """
    [kept] with what the franchises ({qid: [imdb, ...]}, from [select]) add, and what was done with each, for the log.
    A franchise can hold more than one series of films, and things that are none, so its films are taken only when:

    - it is itself one of the series kept: its films join it;
    - it is one of the series kept under another entry (more than half of the films of each are the same, or it holds
      all the films of the only series of its name): its films that are in no series yet and carry that series' name
      join it ("Psycho" beside "Psycho II" and "Psycho III", but not "The Batman" in the Dark Knight trilogy);
    - it is a series Wikidata has no other entry for: half its films or more are in no series, and NAMED_AFTER_IT of
      them, two at least, carry its name ("Hellraiser"), which no series has. It is then listed itself.

    Any other franchise is left out.
    """
    place = {film["imdb"]: n for n, film in enumerate(feed_films)}
    by_id = {film["imdb"]: film for film in feed_films}
    series = {qid: list(films) for qid, films in kept.items()}
    placed = {imdb for films in kept.values() for imdb in films}
    called = {qid: series_names(names.get(qid, {})).get("en") for qid in {**kept, **franchises}}
    told = []

    def put(qid, films):
        series[qid] = sorted(films, key=lambda imdb: release_key(by_id[imdb], place[imdb]))
        placed.update(films)

    for qid in sorted(franchises, key=lambda q: (q not in kept, -len(franchises[q]), int(q[1:]))):
        films = franchises[qid]
        loose = [imdb for imdb in films if imdb not in placed]
        name = called[qid]
        # Dracula is two series here, one of each studio, and one subject: a franchise of that name is neither.
        namesakes = [q for q in kept if name and called[q] and plain_name(called[q]) == plain_name(name)]
        if qid in kept:
            alike, new = qid, [imdb for imdb in films if imdb not in series[qid]]
        else:
            def same(other):
                return len(set(kept[other]) & set(films))
            alike = max(kept, key=lambda q: (same(q), -int(q[1:])), default=None)
            if alike and not (same(alike) * 2 > len(films) and same(alike) * 2 > len(kept[alike])):
                alike = namesakes[0] if len(namesakes) == 1 and set(kept[namesakes[0]]) <= set(films) else None
            new = [imdb for imdb in loose if alike and called[alike] and carries_name(by_id[imdb], called[alike])]
        if alike:
            if new and len(series[alike]) + len(new) <= MAX_FILMS:
                put(alike, series[alike] + new)
                told.append(("joined", alike, new))
            continue
        named = sum(carries_name(by_id[imdb], name) for imdb in films) if name and not namesakes else 0
        if len(loose) * 2 >= len(films) and named >= max(MIN_FILMS, len(films) * NAMED_AFTER_IT):
            put(qid, films)
            told.append(("listed", qid, films))
        else:
            told.append(("left out", qid, films))
    return series, told


def tell_franchises(told, names, feed_films):
    """What [with_franchises] did, in the log, for a person to look over: a wrong one goes into 'excludeSeries'."""
    titles = {film["imdb"]: (film.get("t") or {}).get("en") or film["imdb"] for film in feed_films}
    for what in ("joined", "listed", "left out"):
        some = [(qid, films) for done, qid, films in told if done == what]
        print(f"Franchises {what}: {len(some)}; films: {sum(len(films) for _, films in some)}", file=sys.stderr)
        for qid, films in some[:NAMED_IN_LOG]:
            name = series_names(names.get(qid, {})).get("en") or "no name"
            more = f" and {len(films) - 4} more" if len(films) > 4 else ""
            print(f"  {name} ({qid}): {'; '.join(titles[imdb] for imdb in films[:4])}{more}", file=sys.stderr)


def without_a_series(memberships, kept, feed_films):
    """
    The films a person would look for in a series and not find: in none of [kept], while another film of the feed has
    the same name before its number ("Psycho" beside "Psycho II"). Each with why: [] when Wikidata names no series for
    it, or the series and franchises it names, which do not list the film: no second film of the feed, no English name, left out
    by [with_franchises], or kept out.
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
          f"and for {len(found) - unnamed} one that is not listed (no other film here, no English name, a franchise left out, or kept out)", file=sys.stderr)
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
            films[imdb] = {**known(films.get(imdb)), "s": answer.get(imdb, []), "at": today.isoformat()}
        if done % 10 == 0:
            print(f"  {done * BATCH}/{len(asked)}", file=sys.stderr)
            save(films, cache.get("names", {}), feed_ids)
        time.sleep(1)
    # Before the names are asked for: a run that stops there has still learned every film's series.
    save(films, cache.get("names", {}), feed_ids)
    if failed:
        # Said where a person looks (the job's summary): the index goes out without these films today.
        print(f"::warning::Wikidata gave no answer for {failed} batches of up to {BATCH} films; their series are asked for again by the next run")
    fetch_franchises(films, cache.get("names", {}), feed_ids, today)
    memberships = {imdb: series_of(films.get(imdb)) for imdb in feed_ids}
    franchises = {imdb: series_of(films.get(imdb), "w") for imdb in feed_ids}
    excluded = left_out()
    kept = select(memberships, feed_films, excluded)
    wide = select(franchises, feed_films, excluded)
    wanted = {**kept, **wide}
    names = {q: n for q, n in cache.get("names", {}).items() if q in wanted}
    # One with no English name is asked about every time: it is not listed until it has one.
    missing = [q for q in wanted if not series_names(names.get(q, {})).get("en")]
    for batch in INDEX.chunks(missing, 200):
        try:
            found = collect_names(INDEX.sparql(names_query(batch)))
        except Exception as error:
            if not any(qid in kept and qid not in names for qid in batch):
                # Only franchises, and series that had no English name before: the index can go out without them.
                print(f"  no names for {len(batch)} franchises ({error}); they are asked for again by the next run", file=sys.stderr)
                continue
            # No index without every series' name; the names that did come are kept, so the next run asks for the rest.
            save(films, names, feed_ids)
            sys.exit(f"Wikidata did not give the series' names ({error}). What was learned is kept; the next run carries on.")
        for qid in batch:
            names[qid] = found.get(qid, {})
        time.sleep(1)
    save(films, names, feed_ids)
    # A series assemble() leaves out for want of an English name holds no film back from a franchise.
    kept = {q: one for q, one in kept.items() if series_names(names.get(q, {})).get("en")}
    kept, told = with_franchises(kept, wide, names, feed_films)
    names = {q: n for q, n in names.items() if q in kept or q in wide}
    tell_franchises(told, names, feed_films)
    named = {imdb: memberships[imdb] + [q for q in franchises[imdb] if q not in memberships[imdb]] for imdb in feed_ids}
    tell_without_a_series(without_a_series(named, kept, feed_films))
    return kept, names


def fetch_franchises(films, names, feed_ids, today):
    """
    Asks for the franchise of every film not asked about it yet, or long ago, into the same cache ([films]). It has a
    date of its own, and a run it fails in loses nothing else: what is known stays, and the next run asks again.
    """
    asked = [imdb for imdb in feed_ids if due(imdb, known(films.get(imdb)).get("wat"), today)]
    print(f"Wikidata franchises: {len(feed_ids) - len(asked)} films kept from before, {len(asked)} to ask", file=sys.stderr)
    failed = 0
    for done, batch in enumerate(INDEX.chunks(asked, BATCH), 1):
        try:
            answer = collect(INDEX.sparql(franchise_query(batch), attempts=2))
        except Exception as error:
            failed += 1
            print(f"  no franchises for {len(batch)} films ({error}); they are asked again by the next run", file=sys.stderr)
            if failed >= FRANCHISE_FAILURES:
                break
            time.sleep(1)
            continue
        for imdb in batch:
            films[imdb] = {**known(films.get(imdb)), "w": answer.get(imdb, []), "wat": today.isoformat()}
        if done % 10 == 0:
            save(films, names, feed_ids)
        time.sleep(1)
    save(films, names, feed_ids)
    if failed:
        print(f"::warning::Wikidata gave no franchises for {failed} batches of up to {BATCH} films; the next run asks again")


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
