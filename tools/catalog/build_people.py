#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Builds SCARY's people index: the directors and actors of the films in the film feed, from Wikidata (CC0), so the app
can offer "films by this director" and "films with this actor" without a key of any kind. Run in CI or on a developer
machine, never on the TV:

    python3 -I tools/catalog/build_people.py --feed dist/feed.json --out dist/people.json
    python3 -I tools/catalog/build_people.py --feed dist/feed.json --out dist/people.json --check   # only check the file

For every film of the feed Wikidata is asked for its directors (P57) and cast members (P161), by the film's IMDb id;
that each is a person (P31 human) is asked later, of the people kept only (see credits_query). A person is kept with at least MIN_DIRECTED films directed or MIN_ACTED films acted in,
among the feed's films: fewer makes a page with nothing to browse. Each person has Wikidata's id (two people of the same
name stay two people), the name in SCARY's five languages where Wikidata has one, and the feed's films they directed
and acted in. Public facts about public work only: no photo, no birth date, nothing else about the person.

Facts only, never made up: a film Wikidata lists no cast for has none here. Wikidata does not keep the order of a
film's credits, so the index says who was in a film, not who starred in it.

What a film's people were is kept between runs (tools/catalog/.cache, not committed) and asked again after
REFRESH_DAYS, a part of the films each day, so one run stays short and Wikidata is not asked for everything daily.
It is written down as the run goes, so a run Wikidata cuts short is carried on by the next one, not started again.
"""
import datetime
import importlib.util
import json
import os
import re
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(HERE, ".cache", "wikidata-people.json")
OVERRIDES = os.path.join(HERE, "overrides.json")
VERSION = 1
SOURCE = "Wikidata (CC0 1.0), https://www.wikidata.org"
LANGS = ["en", "he", "ru", "pt", "ar"]
IMDB = re.compile(r"^tt\d{7,8}$")
QID = re.compile(r"^Q[1-9]\d{0,11}$")
MAX_NAME = 80
MIN_DIRECTED = 3
MIN_ACTED = 4
# A runaway answer (an edit that lists a thousand "cast members" on one film) is cut, not followed.
MAX_FILM_PEOPLE = 60
MAX_PERSON_FILMS = 250
MAX_PEOPLE = 8_000
MIN_PEOPLE = 200
# A build with far fewer people than the one before is refused, as the feed is when it shrinks.
MAX_DROP = 0.10
REFRESH_DAYS = 30
BATCH = 120
ROLES = ("d", "a")
PROPERTIES = {"d": "P57", "a": "P161"}
# A batch Wikidata does not answer for is passed over and asked again by the next run; after more than this many in
# one run Wikidata is taken to be down, and the run stops with what it learned kept.
MAX_FAILED_BATCHES = 5


def load_index_tools():
    """build_index.py's helpers (sparql, clean, the script checks of names), loaded from the file beside this one."""
    spec = importlib.util.spec_from_file_location("scary_build_index", os.path.join(HERE, "build_index.py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


INDEX = load_index_tools()


def credits_query(imdb_ids, role):
    """
    One role of a batch of films, asked as plainly as build_index.by_imdb asks for the films themselves. The first
    shape asked both roles in one question (a UNION with BIND) and "is a human" of every cast member: on 24 and 25 Dec
    2026, its first real runs, Wikidata cut the first batch off at its 60-second limit every time, so no people index
    was ever published. Who is a person is asked in names_query instead, of the people kept only.
    """
    values = " ".join(f'"{i}"' for i in imdb_ids)
    return f"""
        SELECT ?imdb ?p WHERE {{
          VALUES ?imdb {{ {values} }}
          ?f wdt:P345 ?imdb.
          ?f wdt:{PROPERTIES[role]} ?p.
        }}"""


def credits_of(imdb_ids):
    """Both roles of a batch, as collect() reads them: each answer's rows with the role they were asked for."""
    rows = []
    for role in ROLES:
        rows += [{**row, "role": {"value": role}} for row in INDEX.sparql(credits_query(imdb_ids, role), attempts=2)]
    return collect(rows)


def names_query(qids):
    """The names of people only (P31 human): a band or a character listed as a cast member gets none, and is left out."""
    values = " ".join("wd:" + q for q in qids)
    langs = ", ".join(f'"{lang}"' for lang in LANGS)
    return f"""
        SELECT ?p ?label WHERE {{
          VALUES ?p {{ {values} }}
          ?p wdt:P31 wd:Q5.
          ?p rdfs:label ?label.
          FILTER(LANG(?label) IN ({langs}))
        }}"""


def collect(rows):
    """
    Wikidata's answer for a batch of films, as {imdb: {"d": [qid, ...], "a": [qid, ...]}}. Rows that are not what was
    asked for (another kind of id, another role) are dropped; a film's people are cut at MAX_FILM_PEOPLE a role.
    """
    films = {}
    for row in rows:
        imdb = (row.get("imdb") or {}).get("value", "")
        person = INDEX.qid((row.get("p") or {}).get("value", ""))
        role = (row.get("role") or {}).get("value", "")
        if not IMDB.match(imdb) or not QID.match(person) or role not in ROLES:
            continue
        people = films.setdefault(imdb, {"d": [], "a": []})[role]
        if person not in people and len(people) < MAX_FILM_PEOPLE:
            people.append(person)
    return films


def collect_names(rows):
    """{qid: {lang: name}} from Wikidata's labels, each cleaned; a name in the wrong script for its language is dropped."""
    names = {}
    for row in rows:
        person = INDEX.qid((row.get("p") or {}).get("value", ""))
        label = row.get("label") or {}
        lang = label.get("xml:lang", "")
        name = INDEX.clean(label.get("value", ""), MAX_NAME)
        if not QID.match(person) or lang not in LANGS or not name or INDEX.NOT_A_NAME.match(name):
            continue
        script = INDEX.SCRIPTS.get(lang)
        # "he": "John Carpenter" is the English name filed under Hebrew, not a Hebrew name.
        if script and not script.search(name):
            continue
        names.setdefault(person, {})[lang] = name
    return names


def due(imdb, fetched, today):
    """Whether a film's people are asked for again: never asked, or REFRESH_DAYS old, each film on its own day."""
    if not fetched:
        return True
    try:
        age = (today - datetime.date.fromisoformat(fetched)).days
    except ValueError:
        return True
    # Spread over the period by the id's digits, so a day asks for a thirtieth of the films, not for all on one day.
    return age >= REFRESH_DAYS + int(imdb[2:]) % REFRESH_DAYS - REFRESH_DAYS // 2


def left_out(path=OVERRIDES):
    """
    The people overrides.json keeps out of the index, by Wikidata id ('excludePeople'): a wrong or vandalised entry,
    or a person who asked not to be listed. Only ids are read; anything that is not an id is ignored.
    """
    if not os.path.exists(path):
        return set()
    with open(path, encoding="utf-8") as handle:
        listed = json.load(handle).get("excludePeople", [])
    return {q for q in listed if isinstance(q, str) and QID.match(q)}


def select(credits, feed_ids, excluded=frozenset()):
    """
    The people worth a page: {qid: {"d": [imdb, ...], "a": [imdb, ...]}} for those with enough films among [feed_ids],
    each list in the feed's own order (best known first) and cut at MAX_PERSON_FILMS. Nobody in [excluded] is kept.
    """
    order = {imdb: n for n, imdb in enumerate(feed_ids)}
    people = {}
    for imdb, roles in credits.items():
        if imdb not in order:
            continue
        for role in ROLES:
            for person in roles.get(role, []):
                films = people.setdefault(person, {"d": [], "a": []})[role]
                if imdb not in films:
                    films.append(imdb)
    kept = {}
    for person, roles in people.items():
        if person in excluded:
            continue
        if len(roles["d"]) >= MIN_DIRECTED or len(roles["a"]) >= MIN_ACTED:
            kept[person] = {role: sorted(roles[role], key=order.get)[:MAX_PERSON_FILMS] for role in ROLES}
    return kept


def assemble(kept, names, today):
    """The file: people with an English name, the ones with the most films first, at most MAX_PEOPLE."""
    people = []
    for person, roles in kept.items():
        name = names.get(person, {})
        if not name.get("en"):
            continue
        entry = {"id": person, "n": {lang: name[lang] for lang in LANGS if lang in name}}
        for role in ROLES:
            if roles[role]:
                entry[role] = roles[role]
        people.append(entry)
    people.sort(key=lambda p: (-(len(p.get("d", [])) + len(p.get("a", []))), p["n"]["en"], p["id"]))
    return {"version": VERSION, "source": SOURCE, "generated": today.isoformat(), "people": people[:MAX_PEOPLE]}


def check(index, feed_ids):
    """The rules the app enforces when it reads the file, so a bad one is never published."""
    people = index["people"]
    assert index["version"] == VERSION and MIN_PEOPLE <= len(people) <= MAX_PEOPLE, f"{len(people)} people"
    assert re.match(r"^\d{4}-\d{2}-\d{2}$", index["generated"]), index["generated"]
    known = set(feed_ids)
    seen = set()
    for person in people:
        pid = person["id"]
        assert QID.match(pid) and pid not in seen, pid
        seen.add(pid)
        assert set(person) <= {"id", "n", "d", "a"}, pid
        assert set(person["n"]) <= set(LANGS) and person["n"].get("en"), pid
        assert all(INDEX.clean(n, MAX_NAME) == n for n in person["n"].values()), pid
        directed, acted = person.get("d", []), person.get("a", [])
        assert len(directed) >= MIN_DIRECTED or len(acted) >= MIN_ACTED, pid
        for films in (directed, acted):
            assert len(films) <= MAX_PERSON_FILMS and len(set(films)) == len(films) and set(films) <= known, pid
    print(f"OK: {len(people)} people; who directed: {sum('d' in p for p in people)}; who acted: {sum('a' in p for p in people)}; "
          f"with a Hebrew name: {sum('he' in p['n'] for p in people)}", file=sys.stderr)


def fetch(feed_ids, today):
    """Every film's people, from the cache where it is fresh and from Wikidata where it is not."""
    cache = read_cache()
    films = cache.get("films", {})
    asked = [imdb for imdb in feed_ids if due(imdb, films.get(imdb, {}).get("at"), today)]
    print(f"Wikidata people: {len(feed_ids) - len(asked)} films kept from before, {len(asked)} to ask", file=sys.stderr)
    failed = 0
    for done, batch in enumerate(INDEX.chunks(asked, BATCH), 1):
        try:
            answer = credits_of(batch)
        except Exception as error:
            # Not marked as asked: the next run asks for these films again.
            failed += 1
            print(f"  no answer for {len(batch)} films ({error}); they are asked again by the next run", file=sys.stderr)
            if failed > MAX_FAILED_BATCHES:
                save(films, cache.get("names", {}), feed_ids)
                sys.exit(f"Wikidata did not answer for {failed} batches. What was learned is kept; the next run carries on.")
            time.sleep(1)
            continue
        for imdb in batch:
            # A film with no people on Wikidata is remembered as that, and not asked again tomorrow.
            films[imdb] = {**answer.get(imdb, {"d": [], "a": []}), "at": today.isoformat()}
        if done % 10 == 0:
            print(f"  {done * BATCH}/{len(asked)}", file=sys.stderr)
            save(films, cache.get("names", {}), feed_ids)
        time.sleep(1)
    # Before the names are asked for: a run that stops there has still learned every film's people.
    save(films, cache.get("names", {}), feed_ids)
    if failed:
        # Said where a person looks (the job's summary): the index goes out without these films' people today.
        print(f"::warning::Wikidata gave no answer for {failed} batches of up to {BATCH} films; their people are asked again by the next run")
    credits = {imdb: films[imdb] for imdb in feed_ids if imdb in films}
    kept = select(credits, feed_ids, left_out())
    names = {q: n for q, n in cache.get("names", {}).items() if q in kept}
    missing = [q for q in kept if q not in names]
    for batch in INDEX.chunks(missing, 200):
        try:
            found = collect_names(INDEX.sparql(names_query(batch)))
        except Exception as error:
            # No index without everyone's name; the names that did come are kept, so the next run asks for the rest.
            save(films, names, feed_ids)
            sys.exit(f"Wikidata did not give the people's names ({error}). What was learned is kept; the next run carries on.")
        for person in batch:
            names[person] = found.get(person, {})
        time.sleep(1)
    save(films, names, feed_ids)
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
        sys.exit("Give --feed FEED.json (from build_feed.py) and --out PEOPLE.json.")
    with open(feed_path, encoding="utf-8") as handle:
        feed_ids = [film["imdb"] for film in json.load(handle)["films"]]
    if "--check" in sys.argv:
        with open(out, encoding="utf-8") as handle:
            check(json.load(handle), feed_ids)
        return
    today = datetime.date.today()
    kept, names = fetch(feed_ids, today)
    index = assemble(kept, names, today)
    check(index, feed_ids)
    previous_path = argument("--previous")
    if previous_path and os.path.exists(previous_path):
        with open(previous_path, encoding="utf-8") as handle:
            before = len(json.load(handle).get("people", []))
        if len(index["people"]) < before * (1 - MAX_DROP):
            sys.exit(f"The people index shrank from {before} to {len(index['people'])}: not written. Look at Wikidata.")
    with open(out, "w", encoding="utf-8") as handle:
        json.dump(index, handle, ensure_ascii=False, separators=(",", ":"))
        handle.write("\n")
    print(f"Wrote {out} ({os.path.getsize(out) // 1024} KB)", file=sys.stderr)


if __name__ == "__main__":
    main()
