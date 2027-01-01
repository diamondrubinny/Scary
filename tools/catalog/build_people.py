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
    python3 -I tools/catalog/build_people.py --feed dist/feed.json --credits dist/credits.json --out dist/people.json

For every film of the feed Wikidata is asked for its directors (P57) and cast members (P161), by the film's IMDb id;
that each is a person (P31 human) is asked later, of the people kept only (see credits_query). A person is kept with at least MIN_DIRECTED films directed or MIN_ACTED films acted in,
among the feed's films: fewer makes a page with nothing to browse. Each person has Wikidata's id (two people of the same
name stay two people), the name in SCARY's five languages where Wikidata has one, and the feed's films they directed
and acted in. Since the second people release it also has, where Wikidata has them, the year the person was born,
the year they died, and the person's number at TMDB (so the TV, with the viewer's own TMDB key, can ask TMDB for a
photo; no photo and no address of one is in this file). Years only, never a day or a month; nobody who may be under
MIN_AGE_FOR_YEAR gets a year. Public facts about public work, and nothing else about the person.

With --credits (build_feed.py's), the directors and top-billed cast Cinemeta gives each film are added where
Wikidata left them out, each name matched to its Wikidata person (see chosen): Wikidata's cast lists are often partial
(docs/PEOPLE_CREDITS_PLAN.md). Facts only, never made up: a film neither source lists a cast for has none here. Wikidata does not keep the order of a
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
import zlib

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
# The short facts of a person (see facts_query): asked in batches of the people kept, never of everyone.
FACTS_BATCH = 200
MIN_YEAR = 1800
MAX_LIFE = 125
# A birth year is not published for a person who may be younger than this (the year alone does not say whether this
# year's birthday has passed, so the year they turn it is still too early): a child actor's age is theirs.
MIN_AGE_FOR_YEAR = 18
# A year of birth with no death recorded is published only this far back: Wikidata does not know of every death, and
# "born 1885" alone would list the long dead among the living.
MAX_AGE_ALONE = 110
# A person's facts are asked for again sooner than a film's people: it is how a death is learned.
FACTS_REFRESH_DAYS = 14
TMDB_ID = re.compile(r"^[1-9]\d{0,8}$")
YEAR = re.compile(r"^(\d{4})-\d{2}-\d{2}T")
PROPERTIES = {"d": "P57", "a": "P161"}
# A batch Wikidata does not answer for is passed over and asked again by the next run; after more than this many in
# one run Wikidata is taken to be down, and the run stops with what it learned kept.
MAX_FAILED_BATCHES = 5
# Cinemeta's credits (docs/PEOPLE_CREDITS_PLAN.md): the names a film's page gives, matched to Wikidata's people by an
# exact English label, a human, whose work is acting or directing. What a name matched is asked again this often.
NAME_REFRESH_DAYS = 60
NAME_BATCH = 150
MAX_CREDIT_NAMES = 12
# The work (P106) a name of each role is matched by: a name in a cast only to someone who acts, a director's only to
# someone who directs, writes or produces for the screen (a film's director is often filed as its writer or producer).
CREDIT_JOBS = {
    "a": (
        "Q33999",      # actor
        "Q10800557",   # film actor
        "Q10798782",   # television actor
        "Q2405480",    # voice actor
        "Q2259451",    # stage actor
        "Q970153",     # child actor
    ),
    "d": (
        "Q2526255",    # film director
        "Q2059704",    # television director
        "Q3455803",    # director
        "Q28389",      # screenwriter
        "Q3282637",    # film producer
    ),
}
# A name that is asked for as it is: letters of any script, spaces and the marks names use. Anything else (a quote, a
# backslash, a line break) is not a name and is never put into a query.
CREDIT_NAME = re.compile(r"^[^\W\d_][\w .'’\-]{0,79}$")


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


def facts_query(qids):
    """
    The short facts of a batch of people: the year of birth (P569), the year of death (P570) and the number at TMDB
    (P4985). Dates are asked with their precision and only those exact to the year or better are taken: "born in the
    1940s" is not a year of birth. ?gone is the statement of a death itself, so a person whose death is recorded
    without a usable year is still known to have died (see collect_facts).
    """
    values = " ".join("wd:" + q for q in qids)
    return f"""
        SELECT ?p ?born ?gone ?died ?tmdb WHERE {{
          VALUES ?p {{ {values} }}
          OPTIONAL {{
            ?p p:P569 ?bs. ?bs a wikibase:BestRank. ?bs psv:P569 ?bv.
            ?bv wikibase:timeValue ?born. ?bv wikibase:timePrecision ?bp. FILTER(?bp >= 9)
          }}
          OPTIONAL {{
            ?p p:P570 ?gone. ?gone a wikibase:BestRank.
            OPTIONAL {{
              ?gone psv:P570 ?dv.
              ?dv wikibase:timeValue ?died. ?dv wikibase:timePrecision ?dp. FILTER(?dp >= 9)
            }}
          }}
          OPTIONAL {{ ?p wdt:P4985 ?tmdb. }}
        }}"""


def name_query(names):
    """Which people (P31 human, acting or directing by P106) have each of [names] as their English label, and that work."""
    values = " ".join(f'"{name}"@en' for name in names)
    jobs = " ".join("wd:" + q for role in ROLES for q in CREDIT_JOBS[role])
    return f"""
        SELECT ?name ?p ?job WHERE {{
          VALUES ?name {{ {values} }}
          VALUES ?job {{ {jobs} }}
          ?p rdfs:label ?name.
          ?p wdt:P31 wd:Q5.
          ?p wdt:P106 ?job.
        }}"""


def collect_matches(rows, asked):
    """
    {name: {"a": [qid], "d": [qid]}} for each name of [asked]: the people Wikidata gave for it by the role their work
    fits, both empty for a name it gave nobody.
    """
    found = {name: {role: [] for role in ROLES} for name in asked}
    for row in rows:
        name = (row.get("name") or {}).get("value", "")
        person = INDEX.qid((row.get("p") or {}).get("value", ""))
        job = INDEX.qid((row.get("job") or {}).get("value", ""))
        if name not in found or not QID.match(person):
            continue
        for role in ROLES:
            if job in CREDIT_JOBS[role] and person not in found[name][role]:
                found[name][role].append(person)
    return {name: {role: sorted(people) for role, people in roles.items()} for name, roles in found.items()}


def read_credits(path):
    """
    Cinemeta's credits from build_feed.py --credits: {imdb: {"d": [name], "a": [name]}}. Untrusted like any answer:
    only IMDb ids, only names a query may hold, at most MAX_CREDIT_NAMES a role. No file, or a bad one, is no credits.
    """
    try:
        with open(path, encoding="utf-8") as handle:
            films = json.load(handle).get("films", {})
    except (OSError, ValueError, AttributeError):
        print(f"No Cinemeta credits read from {path}: the index is Wikidata's alone", file=sys.stderr)
        return {}
    out = {}
    for imdb, roles in (films.items() if isinstance(films, dict) else []):
        if not IMDB.match(str(imdb)) or not isinstance(roles, dict):
            continue
        kept = {}
        for role in ROLES:
            names = [n for n in roles.get(role, []) if isinstance(n, str) and CREDIT_NAME.match(n)] if isinstance(roles.get(role), list) else []
            if names:
                kept[role] = list(dict.fromkeys(names))[:MAX_CREDIT_NAMES]
        if kept:
            out[imdb] = kept
    return out


def name_due(name, fetched, today):
    """Whether what a name matched is asked for again: never asked, or NAME_REFRESH_DAYS old, spread by the name."""
    return turn_has_come(zlib.crc32(name.encode("utf-8")), fetched, today, NAME_REFRESH_DAYS)


def match_names(names, known, today):
    """
    What each of [names] matched on Wikidata: from the cache where it is fresh ([known], {name: {"a": [qid], "d": [qid], "at"}}),
    asked where it is not. A batch Wikidata does not answer for is asked again by the next run; after
    MAX_FAILED_BATCHES the names left wait for it too. The index never waits for names: it goes out with what is known.
    """
    matches = {n: m for n, m in known.items() if isinstance(m, dict) and all(isinstance(m.get(role), list) for role in ROLES)}
    asked = [n for n in names if name_due(n, matches.get(n, {}).get("at"), today)]
    print(f"Cinemeta's names: {len(names) - len(asked)} matched before, {len(asked)} to ask Wikidata", file=sys.stderr)
    failed = 0
    for batch in INDEX.chunks(asked, NAME_BATCH):
        try:
            found = collect_matches(INDEX.sparql(name_query(batch), attempts=2), batch)
        except Exception as error:
            failed += 1
            print(f"  no answer for {len(batch)} names ({error}); they are asked again by the next run", file=sys.stderr)
            if failed > MAX_FAILED_BATCHES:
                break
            time.sleep(1)
            continue
        for name, roles in found.items():
            matches[name] = {**roles, "at": today.isoformat()}
        time.sleep(1)
    if failed:
        print(f"::warning::Wikidata did not match {failed} batches of up to {NAME_BATCH} of Cinemeta's names; they are asked again by the next run")
    return matches


def chosen(candidates, credited):
    """
    The person a name is, or None: the only one of that name, or the only one of them already credited on a title of
    the catalog by Wikidata. Two people of one name are never guessed between.
    """
    if len(candidates) == 1:
        return candidates[0]
    known = [q for q in candidates if q in credited]
    return known[0] if len(known) == 1 else None


def with_cinemeta(credits, cinemeta, matches):
    """
    [credits] (Wikidata's, {imdb: {"d": [qid], "a": [qid]}}) with the people of Cinemeta's credits added where Wikidata
    left them out. A new dict: the cache keeps what Wikidata said. Returns it and how many credits were added.
    """
    credited = {q for roles in credits.values() for role in ROLES for q in roles.get(role, [])}
    merged = {imdb: {role: list(roles.get(role, [])) for role in ROLES} for imdb, roles in credits.items()}
    added = 0
    for imdb, roles in cinemeta.items():
        if imdb not in merged:
            continue
        for role in ROLES:
            for name in roles.get(role, []):
                person = chosen((matches.get(name) or {}).get(role, []), credited)
                people = merged[imdb][role]
                if person and person not in people and len(people) < MAX_FILM_PEOPLE:
                    people.append(person)
                    added += 1
    return merged, added


def year_of(binding):
    """The year of a date Wikidata gave ("1948-01-16T00:00:00Z"), or None: a year before the common era is not one."""
    found = YEAR.match((binding or {}).get("value", ""))
    return int(found.group(1)) if found else None


def collect_facts(rows, today):
    """
    {qid: {"b": year, "x": year, "t": number}} from Wikidata's answer, each key only where the fact is sure:

    - a year of birth only when Wikidata has exactly one, from MIN_YEAR on, and the person is surely
      MIN_AGE_FOR_YEAR or older;
    - a year of death only beside a year of birth, when Wikidata has exactly one and it makes a life of 0 to MAX_LIFE;
    - a person whose death Wikidata records without one usable year gets no year at all: with a year of birth alone
      the app would list the dead among the living. For the same reason a year of birth more than MAX_AGE_ALONE
      years back is not given alone;
    - the TMDB number only when Wikidata has exactly one.

    Everyone asked about gets an entry, empty when nothing is sure, so what is not known is not asked again daily.
    """
    seen = {}
    for row in rows:
        person = INDEX.qid((row.get("p") or {}).get("value", ""))
        if not QID.match(person):
            continue
        entry = seen.setdefault(person, {"born": set(), "died": set(), "gone": False, "tmdb": set()})
        born, died = year_of(row.get("born")), year_of(row.get("died"))
        if born is not None:
            entry["born"].add(born)
        if died is not None:
            entry["died"].add(died)
        if (row.get("gone") or {}).get("value"):
            entry["gone"] = True
        tmdb = (row.get("tmdb") or {}).get("value", "")
        if tmdb:
            # Something that is not a number counts as a second answer: one that cannot be trusted either.
            entry["tmdb"].add(tmdb if TMDB_ID.match(tmdb) else "")
    facts = {}
    for person, entry in seen.items():
        fact = {}
        born = next(iter(entry["born"])) if len(entry["born"]) == 1 else None
        died = next(iter(entry["died"])) if len(entry["died"]) == 1 else None
        if born is not None and MIN_YEAR <= born < today.year - MIN_AGE_FOR_YEAR:
            if not entry["gone"]:
                if born >= today.year - MAX_AGE_ALONE:
                    fact["b"] = born
            elif died is not None and born <= died <= min(today.year, born + MAX_LIFE):
                fact["b"], fact["x"] = born, died
        if len(entry["tmdb"]) == 1 and "" not in entry["tmdb"]:
            fact["t"] = int(next(iter(entry["tmdb"])))
        facts[person] = fact
    return facts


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
    return turn_has_come(int(imdb[2:]), fetched, today, REFRESH_DAYS)


def due_person(person, fetched, today):
    """
    The same for a person's short facts, by the digits of the Wikidata id and every FACTS_REFRESH_DAYS: a death
    Wikidata records reaches the index a week to three weeks later.
    """
    return turn_has_come(int(person[1:]), fetched, today, FACTS_REFRESH_DAYS)


def turn_has_come(number, fetched, today, period):
    if not fetched or not isinstance(fetched, str):
        return True
    try:
        age = (today - datetime.date.fromisoformat(fetched)).days
    except ValueError:
        return True
    # Spread over the period by the id's digits, so a day asks for a part of them, not for all on one day.
    return age >= period + number % period - period // 2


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


def sure_facts(fact, today):
    """
    A person's facts as they go into the file, checked once more: what the cache holds was written by an earlier run,
    and a year that was fine then (a 17-year-old's is never kept, but a file can be edited) is held to today's rules.
    """
    if not isinstance(fact, dict):
        return {}
    out = {}
    born, died, tmdb = fact.get("b"), fact.get("x"), fact.get("t")
    whole = lambda v: isinstance(v, int) and not isinstance(v, bool)
    if whole(born) and MIN_YEAR <= born < today.year - MIN_AGE_FOR_YEAR:
        if died is None:
            if born >= today.year - MAX_AGE_ALONE:
                out["b"] = born
        elif whole(died) and born <= died <= min(today.year, born + MAX_LIFE):
            out["b"], out["x"] = born, died
    if whole(tmdb) and TMDB_ID.match(str(tmdb)):
        out["t"] = tmdb
    return out


def assemble(kept, names, today, facts=None):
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
        entry.update(sure_facts((facts or {}).get(person), today))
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
        assert set(person) <= {"id", "n", "d", "a", "b", "x", "t"}, pid
        born, died, tmdb = person.get("b"), person.get("x"), person.get("t")
        this_year = int(index["generated"][:4])
        assert all(v is None or (isinstance(v, int) and not isinstance(v, bool)) for v in (born, died, tmdb)), pid
        assert born is None or MIN_YEAR <= born < this_year - MIN_AGE_FOR_YEAR, pid
        assert born is None or died is not None or born >= this_year - MAX_AGE_ALONE, pid
        assert died is None or (born is not None and born <= died <= min(this_year, born + MAX_LIFE)), pid
        assert tmdb is None or TMDB_ID.match(str(tmdb)), pid
        assert set(person["n"]) <= set(LANGS) and person["n"].get("en"), pid
        assert all(INDEX.clean(n, MAX_NAME) == n for n in person["n"].values()), pid
        directed, acted = person.get("d", []), person.get("a", [])
        assert len(directed) >= MIN_DIRECTED or len(acted) >= MIN_ACTED, pid
        for films in (directed, acted):
            assert len(films) <= MAX_PERSON_FILMS and len(set(films)) == len(films) and set(films) <= known, pid
    print(f"OK: {len(people)} people; who directed: {sum('d' in p for p in people)}; who acted: {sum('a' in p for p in people)}; "
          f"with a Hebrew name: {sum('he' in p['n'] for p in people)}; with a year of birth: {sum('b' in p for p in people)}; "
          f"with a year of death: {sum('x' in p for p in people)}; with a TMDB number: {sum('t' in p for p in people)}", file=sys.stderr)


def fetch(feed_ids, today, cinemeta=None):
    """
    Every film's people, from the cache where it is fresh and from Wikidata where it is not; with [cinemeta]
    (read_credits), the names Cinemeta gives matched to Wikidata's people and added where Wikidata left them out.
    """
    cache = read_cache()
    films = cache.get("films", {})
    facts = cache.get("facts", {})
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
                save(films, cache.get("names", {}), feed_ids, facts)
                sys.exit(f"Wikidata did not answer for {failed} batches. What was learned is kept; the next run carries on.")
            time.sleep(1)
            continue
        for imdb in batch:
            # A film with no people on Wikidata is remembered as that, and not asked again tomorrow.
            films[imdb] = {**answer.get(imdb, {"d": [], "a": []}), "at": today.isoformat()}
        if done % 10 == 0:
            print(f"  {done * BATCH}/{len(asked)}", file=sys.stderr)
            save(films, cache.get("names", {}), feed_ids, facts)
        time.sleep(1)
    # Before the names are asked for: a run that stops there has still learned every film's people.
    save(films, cache.get("names", {}), feed_ids, facts)
    if failed:
        # Said where a person looks (the job's summary): the index goes out without these films' people today.
        print(f"::warning::Wikidata gave no answer for {failed} batches of up to {BATCH} films; their people are asked again by the next run")
    credits = {imdb: films[imdb] for imdb in feed_ids if imdb in films}
    if cinemeta:
        names_asked = sorted({n for imdb in feed_ids for roles in [cinemeta.get(imdb, {})] for role in ROLES for n in roles.get(role, [])})
        by_name = match_names(names_asked, cache.get("byName", {}), today)
        cache["byName"] = {n: by_name[n] for n in names_asked if n in by_name}
        save(films, cache.get("names", {}), feed_ids, facts, cache["byName"])
        credits, added = with_cinemeta(credits, cinemeta, cache["byName"])
        print(f"Cinemeta's credits added {added} credits Wikidata did not list", file=sys.stderr)
    kept = select(credits, feed_ids, left_out())
    names = {q: n for q, n in cache.get("names", {}).items() if q in kept}
    missing = [q for q in kept if q not in names]
    for batch in INDEX.chunks(missing, 200):
        try:
            found = collect_names(INDEX.sparql(names_query(batch)))
        except Exception as error:
            # No index without everyone's name; the names that did come are kept, so the next run asks for the rest.
            save(films, names, feed_ids, facts)
            sys.exit(f"Wikidata did not give the people's names ({error}). What was learned is kept; the next run carries on.")
        for person in batch:
            names[person] = found.get(person, {})
        time.sleep(1)
    save(films, names, feed_ids, facts)
    facts = fetch_facts(kept, facts, today)
    save(films, names, feed_ids, facts)
    return kept, names, facts


def fetch_facts(kept, known, today):
    """
    The short facts of the people kept: from the cache where they are fresh, from Wikidata where they are not. Unlike
    the names, the index goes out without them: a batch Wikidata does not answer for keeps what was known before (or
    nothing) and is asked again by the next run. Returns the facts of the people kept only.
    """
    facts = {q: f for q, f in known.items() if q in kept and isinstance(f, dict)}
    asked = [q for q in kept if due_person(q, facts.get(q, {}).get("at"), today)]
    print(f"Wikidata facts: {len(kept) - len(asked)} people kept from before, {len(asked)} to ask", file=sys.stderr)
    failed = 0
    for batch in INDEX.chunks(asked, FACTS_BATCH):
        try:
            found = collect_facts(INDEX.sparql(facts_query(batch), attempts=2), today)
        except Exception as error:
            failed += 1
            print(f"  no facts for {len(batch)} people ({error}); they are asked again by the next run", file=sys.stderr)
            if failed > MAX_FAILED_BATCHES:
                break
            time.sleep(1)
            continue
        for person in batch:
            facts[person] = {**found.get(person, {}), "at": today.isoformat()}
        time.sleep(1)
    if failed:
        print(f"::warning::Wikidata gave no years or TMDB numbers for {failed} batches of up to {FACTS_BATCH} people; they are asked again by the next run")
    return facts


def read_cache():
    """What earlier runs kept, or nothing when there is no file or it cannot be read (a run cut off while writing)."""
    try:
        with open(CACHE, encoding="utf-8") as handle:
            cache = json.load(handle)
    except (OSError, ValueError):
        return {}
    if not isinstance(cache, dict) or not isinstance(cache.get("films", {}), dict) or not isinstance(cache.get("names", {}), dict):
        return {}
    if not isinstance(cache.get("facts", {}), dict):
        # A cache from before the facts, or one with something else under that name: the rest of it is still good.
        cache["facts"] = {}
    return cache


def save(films, names, feed_ids, facts, by_name=None):
    """
    What Wikidata said so far, for the next run: the feed's films only, the names and the short facts already known,
    and what Cinemeta's names matched ([by_name]; kept as it was when not given).
    """
    if by_name is None:
        by_name = read_cache().get("byName", {})
    os.makedirs(os.path.dirname(CACHE), exist_ok=True)
    # Written beside the file and put in its place whole: it is written many times a run, and half a file is no cache.
    with open(CACHE + ".part", "w", encoding="utf-8") as handle:
        json.dump({"films": {i: films[i] for i in feed_ids if i in films}, "names": names, "facts": facts, "byName": by_name}, handle)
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
    credits_path = argument("--credits")
    kept, names, facts = fetch(feed_ids, today, read_credits(credits_path) if credits_path else None)
    index = assemble(kept, names, today, facts)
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
