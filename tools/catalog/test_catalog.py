#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Checks of the catalog tools that need no network: the people index's rules (build_people.py), the film series
index's (build_series.py), the second generation's files (publish.py), against the feed packed with the app, and
where a film's Hebrew name comes from (build_index.py).

    python3 -I tools/catalog/test_catalog.py
"""
import contextlib
import datetime
import gzip
import hashlib
import importlib.util
import io
import json
import os
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
FEED = os.path.join(ROOT, "app/src/main/assets/feed.json")


def load(name):
    spec = importlib.util.spec_from_file_location("scary_" + name, os.path.join(HERE, name + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


PEOPLE = load("build_people")
SERIES = load("build_series")
PUBLISH = load("publish")
INDEX = load("build_index")
WD = "http://www.wikidata.org/entity/"
HEBREW_WIKIPEDIA = "https://he.wikipedia.org/"


def row(imdb, person, role):
    return {"imdb": {"value": imdb}, "p": {"value": WD + person}, "role": {"value": role}}


def label(person, lang, name):
    return {"p": {"value": WD + person}, "label": {"xml:lang": lang, "value": name}}


def fact(person, born=None, died=None, gone=None, tmdb=None):
    """One row of facts_query's answer. A death with a year is a statement too, so [died] sets ?gone unless told not to."""
    out = {"p": {"value": WD + person}}
    if born:
        out["born"] = {"value": born}
    if died:
        out["died"] = {"value": died}
    if gone if gone is not None else bool(died):
        out["gone"] = {"value": WD + "statement/" + person + "-death"}
    if tmdb:
        out["tmdb"] = {"value": tmdb}
    return out


def article(film, name, site=HEBREW_WIKIPEDIA):
    return {"f": {"value": WD + film}, "name": {"value": name}, "site": {"value": site}}


class HebrewNames(unittest.TestCase):
    def test_an_article_name_is_cleaned_and_must_be_written_in_hebrew(self):
        names = INDEX.wikipedia_names([
            article("Q1", "המנסרים מטקסס (סרט, 1974)"),          # Wikipedia's disambiguation is no part of the name
            article("Q2", "Saw"),                                 # the English name: no Hebrew name
            article("Q3", "1408 (סרט)"),                          # nothing Hebrew is left once it is cleaned
            article("Q4", "א" * 200),                             # too long to be a name
            article("Q5", "השיבה\u202e (סרט) (סרט, 2005)"),       # a direction override, and two disambiguations
            article("Q6", "הצעקה", "https://ru.wikipedia.org/"),  # a Wikipedia nobody asked for
            article("Q7", "הצעקה"),
            article("Q7", "צעקה אחרת"),                           # the first answer for a film stands
            {"f": {"value": WD + "Q8"}},                          # a row cut short
            # Whatever Wikipedia puts in brackets at the end tells articles apart; it is never part of the name.
            article("Q9", "מרתה (סדרת טלוויזיה)"),
            article("Q10", "המסור (סדרת סרטים)"),
            article("Q11", "פסיכו (סרט, 1960) (גרסה)"),
            article("Q12", "From (סדרת טלוויזיה)"),               # the Hebrew letters were the brackets' alone
            article("Q13", "(סרט)"),                              # nothing but brackets
        ])
        self.assertEqual(names, {
            "Q1": {"he": "המנסרים מטקסס"}, "Q5": {"he": "השיבה"}, "Q7": {"he": "הצעקה"},
            "Q9": {"he": "מרתה"}, "Q10": {"he": "המסור"}, "Q11": {"he": "פסיכו"},
        })
        for film in names.values():
            self.assertTrue(all(INDEX.title_of(name) == name for name in film.values()))

    def test_a_name_with_two_disambiguations_loses_both(self):
        # Once was not enough: what title_of gave back was not a name it would leave alone, and check() refuses that.
        self.assertEqual(INDEX.title_of("פסיכו (סרט) (2005)"), "פסיכו")
        self.assertEqual(INDEX.title_of("Psycho (1960 film) (1998)"), "Psycho")
        # Brackets that say something else stay, as they always did: the published feed holds such names.
        self.assertEqual(INDEX.title_of("ורה (סדרת טלוויזיה)"), "ורה (סדרת טלוויזיה)")

    def test_an_article_name_only_fills_what_wikidata_lacks(self):
        missing = {"en": "Saw"}
        self.assertEqual(INDEX.fill_names(missing, {"he": "המסור"}), 1)
        self.assertEqual(missing, {"en": "Saw", "he": "המסור"})
        # Wikidata's own Hebrew name stands.
        named = {"en": "Scream", "he": "צעקה"}
        self.assertEqual(INDEX.fill_names(named, {"he": "הצעקה"}), 0)
        self.assertEqual(named, {"en": "Scream", "he": "צעקה"})
        # The English name filed under Hebrew is no Hebrew name (clean_titles would drop it): the article's name wins.
        english = {"en": "Saw", "he": "Saw"}
        self.assertEqual(INDEX.fill_names(english, {"he": "המסור"}), 1)
        self.assertEqual(english, {"en": "Saw", "he": "המסור"})
        # A name of digits alone is kept, as clean_titles keeps it.
        digits = {"en": "1408", "he": "1408"}
        self.assertEqual(INDEX.fill_names(digits, {"he": "חדר 1408"}), 0)
        self.assertEqual(digits, {"en": "1408", "he": "1408"})
        # No article, nothing changes; and a language no Wikipedia is asked for is never written.
        self.assertEqual(INDEX.fill_names(missing, {}), 0)
        self.assertEqual(INDEX.fill_names({"en": "Saw"}, {"fr": "Décadence"}), 0)

    def test_what_the_two_sources_give_together_passes_the_index_rules(self):
        titles = {"en": "The Texas Chain Saw Massacre", "he": "The Texas Chain Saw Massacre", "ru": "Техасская резня бензопилой"}
        INDEX.fill_names(titles, INDEX.wikipedia_names([article("Q1", "המנסרים מטקסס (סרט, 1974)")])["Q1"])
        kept, dropped = INDEX.clean_titles(titles)
        self.assertEqual((kept["he"], dropped), ("המנסרים מטקסס", 0))


class DescribeWithArticles(unittest.TestCase):
    """describe() against a Wikidata that is played here: what each of its queries is given back."""

    def setUp(self):
        self.real = (INDEX.sparql, INDEX.time.sleep)
        INDEX.time.sleep = lambda seconds: None
        self.asked = []

    def tearDown(self):
        INDEX.sparql, INDEX.time.sleep = self.real

    def films(self, count):
        return {f"Q{n}": {"imdb": f"tt{n:07d}", "p": 1, "y": 2000, "t": {}, "d": None, "s": set()} for n in range(1, count + 1)}

    def play(self, articles):
        def answer(query, attempts=4):
            if "schema:about" in query:
                self.asked.append(query)
                return articles(query)
            if "rdfs:label ?l." in query and "wd:Q1 " in query + " ":
                return [
                    {"f": {"value": WD + "Q1"}, "l": {"value": "Saw"}, "lang": {"value": "en"}},
                    {"f": {"value": WD + "Q1"}, "l": {"value": "Saw"}, "lang": {"value": "he"}},
                    {"f": {"value": WD + "Q2"}, "l": {"value": "Scream"}, "lang": {"value": "en"}},
                    {"f": {"value": WD + "Q2"}, "l": {"value": "צעקה"}, "lang": {"value": "he"}},
                ]
            return []
        INDEX.sparql = answer

    def test_an_article_name_reaches_the_film_wikidata_did_not_name(self):
        self.play(lambda query: [article("Q1", "המסור (סרט)"), article("Q2", "הצעקה"), article("Q999", "סרט אחר")])
        films = INDEX.describe(self.films(3))
        self.assertEqual(films["Q1"]["t"], {"en": "Saw", "he": "המסור"})
        self.assertEqual(films["Q2"]["t"], {"en": "Scream", "he": "צעקה"})
        self.assertEqual(films["Q3"]["t"], {})
        self.assertIn("<https://he.wikipedia.org/>", self.asked[0])

    def test_wikipedia_not_answering_never_stops_the_run(self):
        def down(query):
            raise OSError("query service is down")
        self.play(down)
        films = INDEX.describe(self.films(1300))   # six batches
        self.assertEqual(films["Q1"]["t"], {"en": "Saw", "he": "Saw"})
        self.assertEqual(films["Q2"]["t"], {"en": "Scream", "he": "צעקה"})
        # One batch that fails is passed over; after a few the run stops asking instead of waiting on every batch.
        self.assertEqual(len(self.asked), INDEX.ARTICLE_FAILURES)

    def test_one_batch_wikipedia_fails_does_not_cost_the_others_their_names(self):
        def first_fails(query):
            if len(self.asked) == 1:
                raise OSError("timed out")
            return [article("Q300", "השיבה")]
        self.play(first_fails)
        films = INDEX.describe(self.films(600))    # three batches; Q300 is in the second
        self.assertEqual(films["Q300"]["t"], {"he": "השיבה"})
        self.assertEqual(len(self.asked), 3)


class PeopleRules(unittest.TestCase):
    def test_collect_keeps_only_what_was_asked_for(self):
        films = PEOPLE.collect([
            row("tt0077651", "Q95008", "d"),
            row("tt0077651", "Q95008", "d"),          # the same row twice
            row("tt0077651", "Q106997", "a"),
            row("tt0077651", "L123", "a"),            # not a person's id
            row("nm0000118", "Q95008", "d"),          # not a film's id
            row("tt0077651", "Q5", "writer"),         # a role nobody asked for
            {"imdb": {"value": "tt0077651"}},         # a row cut short
        ])
        self.assertEqual(films, {"tt0077651": {"d": ["Q95008"], "a": ["Q106997"]}})

    def test_collect_cuts_a_runaway_cast(self):
        rows = [row("tt0077651", f"Q{n}", "a") for n in range(1, 500)]
        self.assertEqual(len(PEOPLE.collect(rows)["tt0077651"]["a"]), PEOPLE.MAX_FILM_PEOPLE)

    def test_names_are_cleaned_and_must_be_in_their_script(self):
        names = PEOPLE.collect_names([
            label("Q95008", "en", "  John   Carpenter "),
            label("Q95008", "he", "ג'ון קרפנטר"),
            label("Q95008", "ru", "John Carpenter"),      # the English name filed under Russian
            label("Q95008", "fr", "John Carpenter"),      # not one of SCARY's languages
            label("Q1", "en", "Q1"),                      # an id, not a name
            label("Q2", "en", "x" * 200),                 # too long to be a name
            label("Q3", "en", "Evil\u202eName"),          # a direction override is taken out
        ])
        self.assertEqual(names["Q95008"], {"en": "John Carpenter", "he": "ג'ון קרפנטר"})
        self.assertNotIn("Q1", names)
        self.assertNotIn("Q2", names)
        self.assertEqual(names["Q3"], {"en": "EvilName"})

    def test_select_needs_enough_films_and_follows_the_feed_order(self):
        feed_ids = [f"tt000000{n}" for n in range(1, 9)]
        credits = {
            "tt0000003": {"d": ["Q10"], "a": ["Q20", "Q30"]},
            "tt0000001": {"d": ["Q10"], "a": ["Q20"]},
            "tt0000002": {"d": ["Q10"], "a": ["Q20"]},
            "tt0000004": {"d": ["Q11"], "a": ["Q20"]},
            "tt9999999": {"d": ["Q11", "Q11"], "a": ["Q30", "Q30", "Q30"]},   # not in the feed
        }
        kept = PEOPLE.select(credits, feed_ids)
        self.assertEqual(kept["Q10"], {"d": ["tt0000001", "tt0000002", "tt0000003"], "a": []})
        self.assertEqual(kept["Q20"]["a"], ["tt0000001", "tt0000002", "tt0000003", "tt0000004"])
        self.assertNotIn("Q11", kept)   # one film in the feed
        self.assertNotIn("Q30", kept)   # one film in the feed

    def test_a_person_overrides_leave_out_is_not_listed(self):
        feed_ids = [f"tt000000{n}" for n in range(1, 5)]
        credits = {imdb: {"d": ["Q10"], "a": ["Q20"]} for imdb in feed_ids}
        self.assertEqual(set(PEOPLE.select(credits, feed_ids)), {"Q10", "Q20"})
        self.assertEqual(set(PEOPLE.select(credits, feed_ids, {"Q20"})), {"Q10"})
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "overrides.json")
            with open(path, "w", encoding="utf-8") as handle:
                json.dump({"excludePeople": ["Q20", "tt0000001", "Q0", 7, "Q20; rm"]}, handle)
            self.assertEqual(PEOPLE.left_out(path), {"Q20"})
            self.assertEqual(PEOPLE.left_out(os.path.join(folder, "none.json")), set())
        # The file in the repository is one both builders read.
        self.assertEqual(PEOPLE.left_out(), set())

    def test_a_film_is_asked_again_only_when_its_turn_comes(self):
        today = datetime.date(2026, 12, 19)
        self.assertTrue(PEOPLE.due("tt0077651", None, today))
        self.assertTrue(PEOPLE.due("tt0077651", "not a date", today))
        self.assertFalse(PEOPLE.due("tt0077651", "2026-12-18", today))
        self.assertTrue(PEOPLE.due("tt0077651", "2026-09-01", today))
        # Films fetched on one day do not all come due on one day.
        fetched = (today - datetime.timedelta(days=PEOPLE.REFRESH_DAYS)).isoformat()
        asked = sum(PEOPLE.due(f"tt{n:07d}", fetched, today) for n in range(1, 301))
        self.assertTrue(0 < asked < 300, asked)

    def test_assemble_and_check(self):
        feed_ids = [f"tt{n:07d}" for n in range(1, 2001)]
        kept, names = {}, {}
        for n in range(1, PEOPLE.MIN_PEOPLE + 6):
            person = f"Q{n}"
            kept[person] = {"d": feed_ids[n:n + 3], "a": []}
            names[person] = {"en": f"Person {n}"}
        names.pop("Q1")              # no English name: left out
        kept["Q2"]["a"] = feed_ids[100:110]
        index = PEOPLE.assemble(kept, names, datetime.date(2026, 12, 19))
        self.assertEqual(index["people"][0]["id"], "Q2")   # the most films first
        self.assertNotIn("Q1", [p["id"] for p in index["people"]])
        self.assertNotIn("a", index["people"][1])          # an empty list is not written
        PEOPLE.check(index, feed_ids)
        index["people"][3]["d"] = ["tt9999999"] * 3        # a film the feed lacks
        with self.assertRaises(AssertionError):
            PEOPLE.check(index, feed_ids)

    def test_years_are_kept_only_where_they_are_sure(self):
        today = datetime.date(2026, 12, 25)
        facts = PEOPLE.collect_facts([
            fact("Q1", born="1948-01-16T00:00:00Z", tmdb="11770"),                       # living: the year of birth
            fact("Q2", born="1939-08-02T00:00:00Z", died="2015-08-30T00:00:00Z"),        # both years
            fact("Q3", born="1940-01-01T00:00:00Z"), fact("Q3", born="1941-01-01T00:00:00Z"),   # two years of birth: none
            fact("Q4", born="1930-05-05T00:00:00Z", gone=True),                          # died, no usable year: no year at all
            fact("Q5", born="1930-05-05T00:00:00Z", died="2001-01-01T00:00:00Z"),
            fact("Q5", born="1930-05-05T00:00:00Z", died="2002-01-01T00:00:00Z"),        # two years of death: no year at all
            fact("Q6", born="2012-03-03T00:00:00Z", tmdb="77"),                          # a child: no year, the number stays
            fact("Q7", born="1950-01-01T00:00:00Z", died="1949-01-01T00:00:00Z"),        # died before born
            fact("Q8", born="1850-01-01T00:00:00Z", died="1990-01-01T00:00:00Z"),        # a life of 140 years
            fact("Q9", born="-0044-03-15T00:00:00Z"),                                    # before the common era
            fact("Q10", died="1999-01-01T00:00:00Z"),                                    # a death and no birth
            fact("Q11", born="1960-01-01T00:00:00Z", tmdb="5"), fact("Q11", born="1960-01-01T00:00:00Z", tmdb="6"),
            fact("Q12", born="1970-06-01T00:00:00Z", tmdb="12; rm -rf"),                 # not a number
            fact("Q13", born="1799-01-01T00:00:00Z"),
            fact("Q14"),                                                                 # nothing known
            fact("Q15", born="1885-02-01T00:00:00Z"),                                    # long ago, and no death recorded
            {"p": {"value": "not an id"}, "born": {"value": "1950-01-01T00:00:00Z"}},
        ], today)
        self.assertEqual(facts["Q1"], {"b": 1948, "t": 11770})
        self.assertEqual(facts["Q2"], {"b": 1939, "x": 2015})
        for person in ("Q3", "Q4", "Q5", "Q7", "Q8", "Q9", "Q10", "Q13", "Q14", "Q15"):
            self.assertEqual(facts[person], {}, person)
        self.assertEqual(facts["Q6"], {"t": 77})
        self.assertEqual(facts["Q11"], {"b": 1960})      # two TMDB numbers: none
        self.assertEqual(facts["Q12"], {"b": 1970})
        self.assertEqual(len(facts), 15)
        # A year does not say whether this year's birthday has passed: born in 2008, a person may still be 17 in
        # 2026 and gets no year; born in 2007 they are surely 18.
        edge = PEOPLE.collect_facts([fact("Q1", born="2007-12-31T00:00:00Z"), fact("Q2", born="2008-01-01T00:00:00Z")], today)
        self.assertEqual(edge, {"Q1": {"b": 2007}, "Q2": {}})
        # A year of birth alone goes back 110 years and no further; with a year of death it may be older.
        old = PEOPLE.collect_facts([fact("Q1", born="1916-06-01T00:00:00Z"), fact("Q2", born="1915-06-01T00:00:00Z"),
                                    fact("Q3", born="1885-02-01T00:00:00Z", died="1969-02-02T00:00:00Z")], today)
        self.assertEqual(old, {"Q1": {"b": 1916}, "Q2": {}, "Q3": {"b": 1885, "x": 1969}})

    def test_dates_are_asked_with_their_precision(self):
        query = PEOPLE.facts_query(["Q95008", "Q223992"])
        self.assertIn("VALUES ?p { wd:Q95008 wd:Q223992 }", query)
        # "Born in the 1940s" (precision 8) is not a year of birth; a year (9) or better is.
        self.assertEqual(query.count("FILTER(?bp >= 9)"), 1)
        self.assertEqual(query.count("FILTER(?dp >= 9)"), 1)
        self.assertEqual(query.count("wikibase:BestRank"), 2)
        self.assertIn("?p wdt:P4985 ?tmdb.", query)
        self.assertEqual(query.count("{"), query.count("}"))

    def test_facts_reach_the_file_and_pass_its_rules(self):
        feed_ids = [f"tt{n:07d}" for n in range(1, 2001)]
        today = datetime.date(2026, 12, 25)
        kept = {f"Q{n}": {"d": feed_ids[n:n + 3], "a": []} for n in range(1, PEOPLE.MIN_PEOPLE + 6)}
        names = {person: {"en": "Person " + person} for person in kept}
        facts = {
            "Q1": {"b": 1948, "t": 11770, "at": "2026-12-25"},
            "Q2": {"b": 1939, "x": 2015, "at": "2026-12-25"},
            "Q3": {"b": 2012, "at": "2026-12-25"},                 # a cache from before the person's age was looked at
            "Q4": {"b": "1950", "x": True, "t": -3},               # an edited cache
            "Q5": {"x": 2001},                                     # a death without a birth
            "Q6": "1950",
            "Q8": {"b": 1885},                                     # a year of birth alone, too long ago
            "Q9": {"b": 2008},                                     # may still be seventeen
        }
        index = PEOPLE.assemble(kept, names, today, facts)
        by_id = {p["id"]: p for p in index["people"]}
        self.assertEqual((by_id["Q1"]["b"], by_id["Q1"]["t"]), (1948, 11770))
        self.assertNotIn("x", by_id["Q1"])
        self.assertEqual((by_id["Q2"]["b"], by_id["Q2"]["x"]), (1939, 2015))
        self.assertNotIn("at", by_id["Q1"])                        # when it was asked stays in the cache
        for person in ("Q3", "Q4", "Q5", "Q6", "Q7", "Q8", "Q9"):
            self.assertEqual(set(by_id[person]) - {"id", "n", "d", "a"}, set(), person)
        PEOPLE.check(index, feed_ids)
        self.assertEqual(PEOPLE.assemble(kept, names, today)["people"][0].get("b"), None)   # no facts: the first release's file
        for bad in ({"b": 2012}, {"b": 2008}, {"b": 1915}, {"x": 2015}, {"b": 1950, "x": 1949}, {"b": "1950"}, {"t": 0}, {"b": 1850, "x": 1990}, {"photo": "x"}):
            broken = json.loads(json.dumps(index))
            next(p for p in broken["people"] if p["id"] == "Q10").update(bad)    # Q10 has no facts of its own
            with self.assertRaises(AssertionError, msg=str(bad)):
                PEOPLE.check(broken, feed_ids)

    def test_a_person_is_asked_about_again_only_when_their_turn_comes(self):
        today = datetime.date(2026, 12, 25)
        self.assertTrue(PEOPLE.due_person("Q95008", None, today))
        self.assertTrue(PEOPLE.due_person("Q95008", 20261224, today))
        self.assertFalse(PEOPLE.due_person("Q95008", "2026-12-24", today))
        self.assertTrue(PEOPLE.due_person("Q95008", "2026-09-01", today))


class PeopleFromWikidata(unittest.TestCase):
    """fetch() against a Wikidata that is played here. The first real runs (24 and 25 Dec 2026) never got an answer."""

    def setUp(self):
        self.real = (PEOPLE.INDEX.sparql, PEOPLE.time.sleep, PEOPLE.CACHE)
        PEOPLE.time.sleep = lambda seconds: None
        self.folder = tempfile.TemporaryDirectory()
        PEOPLE.CACHE = os.path.join(self.folder.name, "cache", "people.json")
        self.asked = []

    def tearDown(self):
        PEOPLE.INDEX.sparql, PEOPLE.time.sleep, PEOPLE.CACHE = self.real
        self.folder.cleanup()

    def play(self, credits, names=lambda query: [], facts=lambda query: []):
        def answer(query, attempts=4):
            self.asked.append(query)
            if "P569" in query:
                return facts(query)
            return names(query) if "rdfs:label" in query else credits(query)
        PEOPLE.INDEX.sparql = answer

    def three_directors(self):
        """A feed of three films that Q1, Q2 and Q3 directed together, so all three are kept."""
        feed = [f"tt{n:07d}" for n in range(1, 4)]
        def credits(query):
            if "wdt:P57" not in query:
                return []
            return [{"imdb": {"value": imdb}, "p": {"value": WD + person}} for imdb in feed for person in ("Q1", "Q2", "Q3")]
        names = lambda query: [label(person, "en", "Person " + person) for person in ("Q1", "Q2", "Q3")]
        return feed, credits, names

    def cached(self):
        with open(PEOPLE.CACHE, encoding="utf-8") as handle:
            return json.load(handle)

    def test_each_role_is_asked_for_plainly(self):
        # One plain question a role, the shape build_index.by_imdb asks every day. The first shape (a UNION with
        # BIND, and "is a human" for every cast member) ran into Wikidata's 60-second limit on its first batch.
        for role, property_id in (("d", "wdt:P57"), ("a", "wdt:P161")):
            query = PEOPLE.credits_query(["tt0077651", "tt0078748"], role)
            self.assertIn('VALUES ?imdb { "tt0077651" "tt0078748" }', query)
            self.assertIn("?f wdt:P345 ?imdb.", query)
            self.assertIn(f"?f {property_id} ?p.", query)
            for slow in ("UNION", "BIND", "P31"):
                self.assertNotIn(slow, query)
        # Who is a person is asked where it is cheap: of the few thousand people kept, not of every cast member.
        self.assertIn("?p wdt:P31 wd:Q5.", PEOPLE.names_query(["Q95008"]))

    def test_directors_and_actors_come_from_their_own_answers(self):
        def credits(query):
            person = "Q95008" if "wdt:P57" in query else "Q106997"
            return [{"imdb": {"value": "tt0077651"}, "p": {"value": WD + person}}]
        self.play(credits, lambda query: [label("Q95008", "en", "John Carpenter")])
        feed = ["tt0077651"] + [f"tt{n:07d}" for n in range(1, 4)]
        today = datetime.date(2026, 12, 25)
        kept, names, facts = PEOPLE.fetch(feed, today)
        films = self.cached()["films"]
        self.assertEqual(films["tt0077651"], {"d": ["Q95008"], "a": ["Q106997"], "at": "2026-12-25"})
        # A film Wikidata lists nobody for is remembered as that.
        self.assertEqual(films["tt0000001"], {"d": [], "a": [], "at": "2026-12-25"})
        self.assertEqual(kept, {})   # one film is not enough for a page

    def test_a_batch_wikidata_does_not_answer_for_is_asked_again_another_day(self):
        feed = [f"tt{n:07d}" for n in range(1, 3 * PEOPLE.BATCH + 1)]
        def credits(query):
            if '"tt0000001"' in query:
                raise OSError("timed out")
            return []
        self.play(credits)
        PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        films = self.cached()["films"]
        self.assertNotIn("tt0000001", films)                       # not marked as asked
        self.assertIn(f"tt{PEOPLE.BATCH + 1:07d}", films)          # the batches after it were
        self.assertEqual(len(films), 2 * PEOPLE.BATCH)

    def test_a_wikidata_that_is_down_stops_the_run_but_keeps_what_was_learned(self):
        feed = [f"tt{n:07d}" for n in range(1, 30 * PEOPLE.BATCH + 1)]
        def credits(query):
            if f'"tt{13 * PEOPLE.BATCH + 1:07d}"' in query or len(self.failed) > 0:
                self.failed.append(query)
                raise OSError("down")
            return []
        self.failed = []
        self.play(credits)
        with self.assertRaises(SystemExit):
            PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        # The thirteen batches answered before it went down are in the cache for the next run.
        self.assertEqual(len(self.cached()["films"]), 13 * PEOPLE.BATCH)
        self.assertEqual(len(self.failed), PEOPLE.MAX_FAILED_BATCHES + 1)

    def test_a_run_that_is_killed_keeps_what_it_wrote_down_on_the_way(self):
        class Killed(BaseException):
            """What a cancelled job looks like: nothing in fetch() catches it."""
        feed = [f"tt{n:07d}" for n in range(1, 20 * PEOPLE.BATCH + 1)]
        def credits(query):
            if f'"tt{12 * PEOPLE.BATCH + 1:07d}"' in query:
                raise Killed()
            return []
        self.play(credits)
        with self.assertRaises(Killed):
            PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        self.assertEqual(len(self.cached()["films"]), 10 * PEOPLE.BATCH)

    def test_names_that_do_not_come_do_not_cost_the_films_that_did(self):
        # Four groups of three films, each group directed by its own sixty people: 240 people, two batches of names.
        feed = [f"tt{n:07d}" for n in range(1, 13)]
        def credits(query):
            if "wdt:P57" not in query:
                return []
            return [{"imdb": {"value": imdb}, "p": {"value": f"{WD}Q{group * 60 + n}"}}
                    for index, imdb in enumerate(feed) for group in [index // 3] for n in range(1, 61) if f'"{imdb}"' in query]
        def names(query):
            if "wd:Q240 " in query + " ":
                raise OSError("timed out")
            return [label("Q1", "en", "John Carpenter")]
        self.play(credits, names)
        with self.assertRaises(SystemExit):
            PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        cache = self.cached()
        self.assertEqual(len(cache["films"]), 12)
        # The names that did come are kept too, so the next run asks only for the rest.
        self.assertEqual(cache["names"]["Q1"], {"en": "John Carpenter"})
        self.assertNotIn("Q240", cache["names"])

    def test_years_and_tmdb_numbers_are_asked_of_the_people_kept_and_remembered(self):
        feed, credits, names = self.three_directors()
        answer = lambda query: [fact("Q1", born="1948-01-16T00:00:00Z", tmdb="11770"),
                                fact("Q2", born="1939-08-02T00:00:00Z", died="2015-08-30T00:00:00Z")]
        self.play(credits, names, answer)
        kept, found, facts = PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        self.assertEqual(facts["Q1"], {"b": 1948, "t": 11770, "at": "2026-12-25"})
        self.assertEqual(facts["Q2"], {"b": 1939, "x": 2015, "at": "2026-12-25"})
        self.assertEqual(facts["Q3"], {"at": "2026-12-25"})        # nothing known is remembered as that
        self.assertEqual(self.cached()["facts"], facts)
        asked = [query for query in self.asked if "P569" in query]
        self.assertEqual(len(asked), 1)
        self.assertIn("VALUES ?p { wd:Q1 wd:Q2 wd:Q3 }", asked[0])
        # The next day nobody's turn has come: Wikidata is not asked about them again.
        self.asked.clear()
        kept, found, again = PEOPLE.fetch(feed, datetime.date(2026, 12, 26))
        self.assertEqual([query for query in self.asked if "P569" in query], [])
        self.assertEqual(again, facts)

    def test_years_that_do_not_come_never_cost_the_index(self):
        feed, credits, names = self.three_directors()
        def down(query):
            raise OSError("timed out")
        self.play(credits, names, down)
        kept, found, facts = PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        self.assertEqual(set(kept), {"Q1", "Q2", "Q3"})
        self.assertEqual(facts, {})                                # asked again by the next run
        index = PEOPLE.assemble(kept, found, datetime.date(2026, 12, 25), facts)
        self.assertEqual([set(p) for p in index["people"]], [{"id", "n", "d"}] * 3)

    def test_what_was_known_stays_when_wikidata_does_not_answer(self):
        feed, credits, names = self.three_directors()
        self.play(credits, names, lambda query: [fact("Q1", born="1948-01-16T00:00:00Z")])
        PEOPLE.fetch(feed, datetime.date(2026, 9, 1))
        def down(query):
            raise OSError("timed out")
        self.play(credits, names, down)
        kept, found, facts = PEOPLE.fetch(feed, datetime.date(2026, 12, 25))
        self.assertEqual(facts["Q1"], {"b": 1948, "at": "2026-09-01"})

    def test_a_cache_from_before_the_facts_is_still_used(self):
        os.makedirs(os.path.dirname(PEOPLE.CACHE))
        with open(PEOPLE.CACHE, "w", encoding="utf-8") as handle:
            json.dump({"films": {"tt0000001": {"d": [], "a": [], "at": "2026-12-24"}}, "names": {}, "facts": ["not", "facts"]}, handle)
        self.play(lambda query: self.fail("the film was asked for yesterday"))
        kept, found, facts = PEOPLE.fetch(["tt0000001"], datetime.date(2026, 12, 25))
        self.assertEqual((kept, facts), ({}, {}))
        self.assertEqual(self.cached()["facts"], {})

    def test_a_cache_that_cannot_be_read_is_started_again(self):
        os.makedirs(os.path.dirname(PEOPLE.CACHE))
        with open(PEOPLE.CACHE, "w", encoding="utf-8") as handle:
            handle.write('{"films": {"tt00')
        self.play(lambda query: [])
        PEOPLE.fetch(["tt0000001"], datetime.date(2026, 12, 25))
        self.assertEqual(list(self.cached()["films"]), ["tt0000001"])


def part(imdb, series):
    """One row of series_query's answer."""
    return {"imdb": {"value": imdb}, "s": {"value": WD + series}}


def series_label(series, lang, name):
    return {"s": {"value": WD + series}, "label": {"xml:lang": lang, "value": name}}


def feed_film(number, year, released=None):
    film = {"imdb": f"tt{number:07d}", "y": year}
    if released:
        film["rel"] = released
    return film


class FilmSeriesRules(unittest.TestCase):
    """build_series.py's rules, on answers written by hand."""

    def test_the_question_is_plain_and_asks_only_for_the_series(self):
        query = SERIES.series_query(["tt0000001", "tt0000002"])
        self.assertIn('VALUES ?imdb { "tt0000001" "tt0000002" }', query)
        self.assertIn("wdt:P345 ?imdb", query)
        self.assertIn("wdt:P179 ?s", query)
        for word in ("UNION", "OPTIONAL", "BIND", "SERVICE", "P31"):
            self.assertNotIn(word, query)

    def test_rows_that_are_not_what_was_asked_for_are_dropped(self):
        rows = [part("tt0000001", "Q10"), part("tt0000001", "Q10"), part("nm0000001", "Q10"), part("tt0000002", "P179"),
                {"imdb": {"value": "tt0000003"}}, part("tt0000002", "Q11")]
        self.assertEqual(SERIES.collect(rows), {"tt0000001": ["Q10"], "tt0000002": ["Q11"]})

    def test_a_film_is_in_a_few_series_at_most(self):
        rows = [part("tt0000001", f"Q{n}") for n in range(10, 20)]
        self.assertEqual(len(SERIES.collect(rows)["tt0000001"]), SERIES.MAX_FILM_SERIES)

    def test_films_stand_in_the_order_they_came_out(self):
        feed = [feed_film(1, 2007), feed_film(2, 1978), feed_film(3, 1981, "1981-10-30"), feed_film(4, 1981, "1981-01-02"),
                feed_film(5, 1981), feed_film(6, 1990)]
        memberships = {f["imdb"]: ["Q10"] for f in feed[:5]}
        kept = SERIES.select(memberships, feed)
        # 1978, then 1981 by the day where there is one, a film with no day after those, then 2007.
        self.assertEqual(kept, {"Q10": ["tt0000002", "tt0000004", "tt0000003", "tt0000005", "tt0000001"]})

    def test_one_film_is_no_series_and_too_many_are_something_else(self):
        feed = [feed_film(n, 1950 + n) for n in range(1, SERIES.MAX_FILMS + 4)]
        memberships = {f["imdb"]: ["Q20"] for f in feed}
        memberships[feed[0]["imdb"]] = ["Q20", "Q21"]
        memberships[feed[1]["imdb"]] = ["Q20", "Q22"]
        memberships[feed[2]["imdb"]] = ["Q20", "Q22"]
        self.assertEqual(SERIES.select(memberships, feed), {"Q22": ["tt0000002", "tt0000003"]})

    def test_a_film_the_feed_lacks_counts_for_nothing(self):
        feed = [feed_film(1, 1990), feed_film(2, 1991)]
        memberships = {"tt0000001": ["Q30"], "tt0000009": ["Q30"], "tt0000002": ["Q31"], "tt0000008": ["Q31"]}
        self.assertEqual(SERIES.select(memberships, feed), {})

    def test_two_series_with_the_same_films_are_one_and_the_older_entry_stays(self):
        feed = [feed_film(1, 1990), feed_film(2, 1991), feed_film(3, 1992)]
        memberships = {"tt0000001": ["Q500", "Q40"], "tt0000002": ["Q40", "Q500"], "tt0000003": ["Q41"]}
        self.assertEqual(SERIES.select(memberships, feed), {"Q40": ["tt0000001", "tt0000002"]})

    def test_what_overrides_keeps_out_stays_out(self):
        feed = [feed_film(1, 1990), feed_film(2, 1991)]
        memberships = {"tt0000001": ["Q40"], "tt0000002": ["Q40"]}
        self.assertEqual(SERIES.select(memberships, feed, {"Q40"}), {})
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "overrides.json")
            with open(path, "w", encoding="utf-8") as handle:
                json.dump({"excludeSeries": ["Q40", "tt0000001", 7, "Q0"], "excludePeople": ["Q99"]}, handle)
            self.assertEqual(SERIES.left_out(path), {"Q40"})
        self.assertEqual(SERIES.left_out(os.path.join(folder, "none.json")), set())

    def test_names_are_cleaned_and_held_to_their_script(self):
        rows = [series_label("Q10", "en", "  Halloween  "), series_label("Q10", "he", "Halloween"), series_label("Q10", "he", "ליל המסכות"),
                series_label("Q10", "fr", "Halloween"), series_label("Q11", "en", "Q11"), series_label("Q12", "en", "x" * 200),
                series_label("Q13", "ru", "Пила"), series_label("nope", "en", "Saw")]
        self.assertEqual(SERIES.collect_names(rows), {"Q10": {"en": "Halloween", "he": "ליל המסכות"}, "Q13": {"ru": "Пила"}})

    def titled(self, *titles):
        return [{"imdb": f"tt{n:07d}", "t": {"en": title}, "y": 1970 + n} for n, title in enumerate(titles, 1)]

    def ids(self, *numbers):
        return [f"tt{n:07d}" for n in numbers]

    def test_the_franchise_question_is_as_plain(self):
        query = SERIES.franchise_query(["tt0000001"])
        self.assertIn("wdt:P8345 ?s", query)
        self.assertNotIn("P179", query)
        for word in ("UNION", "OPTIONAL", "BIND", "SERVICE"):
            self.assertNotIn(word, query)
        self.assertIn('"mul"', SERIES.names_query(["Q10"]))

    def test_the_name_for_all_languages_stands_in_for_english_only(self):
        self.assertEqual(SERIES.collect_names([series_label("Q10", "mul", "Jaws")]), {"Q10": {"mul": "Jaws"}})
        self.assertEqual(SERIES.series_names({"mul": "Jaws", "ru": "Челюсти"}), {"en": "Jaws", "ru": "Челюсти"})
        self.assertEqual(SERIES.series_names({"mul": "Jaws (film series)"}), {"en": "Jaws"})
        self.assertEqual(SERIES.series_names({"en": "Halloween", "mul": "Something"}), {"en": "Halloween"})
        # Not Latin letters: no English name is made of it. And the file never holds "mul".
        self.assertEqual(SERIES.series_names({"mul": "リング"}), {})

    def test_a_title_carries_a_name(self):
        for title, name, carries in [("Hellraiser: Inferno", "Hellraiser", True), ("The Conjuring 2", "The Conjuring Universe", True),
                                     ("Conjuring Tales", "The Conjuring", True), ("Psycho", "Psycho tetralogy", True),
                                     ("American Psycho", "Psycho", False), ("Italian Ghosts", "It", False), ("It", "It", True),
                                     ("Annabelle", "The Conjuring Universe", False)]:
            self.assertEqual(SERIES.carries_name({"t": {"en": title}}, name), carries, (title, name))
        self.assertFalse(SERIES.carries_name({"imdb": "tt0000001"}, "It"))

    def test_a_franchise_completes_the_series_it_is(self):
        feed = self.titled("Psycho", "Psycho II", "Psycho III", "Psycho IV", "A Making Of")
        kept = {"Q10": self.ids(2, 3, 4)}
        series, told = SERIES.with_franchises(kept, {"Q90": self.ids(1, 2, 3, 4, 5)}, {"Q10": {"en": "Psycho tetralogy"}, "Q90": {"en": "Psycho"}}, feed)
        # The first film joins, in its place by year; a film without the name does not; no second Psycho is listed.
        self.assertEqual(series, {"Q10": self.ids(1, 2, 3, 4)})
        self.assertEqual(told, [("joined", "Q10", self.ids(1))])
        self.assertEqual(kept, {"Q10": self.ids(2, 3, 4)})

    def test_a_franchise_that_is_a_series_already_brings_its_films(self):
        feed = self.titled("The Conjuring", "The Conjuring 2", "Annabelle", "The Conjuring: Last Rites", "Annabelle 2")
        kept = {"Q10": self.ids(4, 5), "Q11": self.ids(3, 5)}
        series, _ = SERIES.with_franchises(kept, {"Q10": self.ids(1, 2, 3, 4)}, {"Q10": {"en": "The Conjuring Universe"}, "Q11": {"en": "Annabelle"}}, feed)
        self.assertEqual(series, {"Q10": self.ids(1, 2, 3, 4, 5), "Q11": self.ids(3, 5)})

    def test_a_franchise_with_no_series_is_listed_when_its_films_carry_its_name(self):
        feed = self.titled("Hellraiser", "Hellbound: Hellraiser II", "Hellraiser III", "Hellraiser: Inferno")
        names = {"Q90": {"mul": "Hellraiser"}}
        series, told = SERIES.with_franchises({}, {"Q90": self.ids(1, 2, 3, 4)}, names, feed)
        self.assertEqual(series, {"Q90": self.ids(1, 2, 3, 4)})
        self.assertEqual(told[0][0], "listed")
        # With no name at all it is not.
        self.assertEqual(SERIES.with_franchises({}, {"Q90": self.ids(1, 2, 3, 4)}, {}, feed)[0], {})

    def test_a_wide_franchise_completes_the_only_series_of_its_name(self):
        feed = self.titled("The Conjuring", "The Conjuring 2", "The Conjuring 3", "The Conjuring 4", "Annabelle", "The Nun", "The Nun II")
        kept = {"Q10": self.ids(3, 4)}
        names = {"Q10": {"en": "The Conjuring"}, "Q90": {"en": "The Conjuring Universe"}}
        series, _ = SERIES.with_franchises(kept, {"Q90": self.ids(1, 2, 3, 4, 5, 6, 7)}, names, feed)
        self.assertEqual(series, {"Q10": self.ids(1, 2, 3, 4)})
        # A film of the series outside the franchise: they are not one thing, and there is no second one of the name.
        self.assertEqual(SERIES.with_franchises(kept, {"Q90": self.ids(1, 2, 3, 5, 6, 7)}, names, feed)[0], kept)

    def test_a_subject_filmed_many_times_is_no_third_series_of_its_name(self):
        feed = self.titled(*["Dracula"] * 20)
        kept = {"Q10": self.ids(1, 2, 3), "Q11": self.ids(4, 5, 6)}
        names = {"Q10": {"en": "Dracula"}, "Q11": {"en": "Dracula"}, "Q90": {"en": "Dracula"}}
        self.assertEqual(SERIES.with_franchises(kept, {"Q90": self.ids(*range(1, 21))}, names, feed)[0], kept)

    def test_a_franchise_of_films_that_have_their_series_is_not_listed_beside_them(self):
        feed = self.titled("Saw", "Saw II", "Saw: Jigsaw", "Saw: Spiral", "Saw Again")
        kept = {"Q10": self.ids(1, 2), "Q11": self.ids(3, 4)}
        names = {"Q10": {"en": "The First Two"}, "Q11": {"en": "The Later Ones"}, "Q90": {"en": "Saw"}}
        self.assertEqual(SERIES.with_franchises(kept, {"Q90": self.ids(1, 2, 3, 4, 5)}, names, feed)[0], kept)

    def test_what_is_no_series_does_not_come_back_as_a_franchise(self):
        feed = self.titled("Memento", "Mulholland Drive", "The Dark Knight", "The Dark Knight Rises", "The Batman", "Frankenstein", "Frankenstein II",
                           "Frankenstein's Curse", "Frankenstein's Revenge", "Frankenstein Now", "Batman")
        kept = {"Q10": self.ids(3, 4), "Q11": self.ids(6, 7), "Q12": self.ids(8, 9)}
        names = {"Q10": {"en": "The Dark Knight trilogy"}, "Q11": {"en": "Frankenstein"}, "Q12": {"en": "Frankenstein"}, "Q90": {"en": "100 Greatest Films"},
                 "Q91": {"en": "Batman"}, "Q92": {"en": "Frankenstein"}, "Q93": {"en": "List of films"}}
        wide = {"Q90": self.ids(1, 2, 3), "Q91": self.ids(3, 4, 5), "Q92": self.ids(6, 7, 8, 9, 10), "Q93": self.ids(1, 2)}
        series, told = SERIES.with_franchises(kept, wide, names, feed)
        # A list, a wider subject around a trilogy, two series of one name under one franchise: nothing changes.
        self.assertEqual(series, kept)
        self.assertEqual({what for what, _, _ in told}, {"left out"})
        # And an id a person took out stays out: select() is what makes the franchises too.
        self.assertEqual(SERIES.select({i: ["Q2111133"] for i in self.ids(3, 4)}, feed, SERIES.left_out()), {})

    def test_a_series_never_grows_past_its_limit(self):
        feed = self.titled(*["Saw"] * (SERIES.MAX_FILMS + 1))
        kept = {"Q10": self.ids(*range(1, SERIES.MAX_FILMS + 1))}
        series, _ = SERIES.with_franchises(kept, {"Q10": self.ids(1, SERIES.MAX_FILMS + 1)}, {"Q10": {"en": "Saw"}}, feed)
        self.assertEqual(series, kept)

    def test_what_overrides_json_leaves_out_today(self):
        # A BBC list of films, an article about Batman films, and the films from one writer's books: no film series.
        self.assertEqual(SERIES.left_out(), {"Q26705935", "Q2111133", "Q1283730"})

    def test_a_name_loses_what_kind_of_entry_it_is(self):
        for label, name in {
            "האויב שבפנים (סדרת סרטים)": "האויב שבפנים", "מוות אכזרי (זיכיון)": "מוות אכזרי",
            "Пиранья (серия фильмов)": "Пиранья", "Фантазм (франшиза)": "Фантазм", "Призрак (телесериал, 2018)": "Призрак",
            "سجين (سلسلة أفلام)": "سجين", "المفترس (امتياز)": "المفترس", "في الظلام (مسلسل)": "في الظلام",
            "It (film series)": "It", "Pânico (série de filmes)": "Pânico", "Saw (franchise) (film series)": "Saw",
            # Brackets that say something else may tell two series apart, and a name that is only brackets stays.
            "Halloween (Rob Zombie)": "Halloween (Rob Zombie)", "[REC]": "[REC]", "(film series)": "(film series)",
            "Psycho tetralogy": "Psycho tetralogy", "The Vengeance Trilogy": "The Vengeance Trilogy",
        }.items():
            self.assertEqual(SERIES.series_name(label), name)

    def test_the_name_of_a_list_is_no_name(self):
        self.assertIsNone(SERIES.series_name("Lista de personagens de I Know What You Did Last Summer"))
        self.assertIsNone(SERIES.series_name("List of Saw films"))
        self.assertEqual(SERIES.series_name("Listen"), "Listen")
        # The series stays under its other names; in the language of the list it has none.
        self.assertEqual(SERIES.series_names({"en": "Saw", "pt": "Lista de filmes"}), {"en": "Saw"})

    def test_a_language_left_without_a_letter_of_its_own_has_no_name(self):
        self.assertEqual(SERIES.series_names({"en": "REC", "he": "REC (סדרת סרטים)", "ru": "Репортаж (франшиза)"}), {"en": "REC", "ru": "Репортаж"})

    def test_names_kept_by_an_earlier_run_are_cleaned_too(self):
        kept = {"Q10": ["tt0000001", "tt0000002"]}
        index = SERIES.assemble(kept, {"Q10": {"en": "Piranha", "he": "פיראניה (סדרת סרטים)"}}, datetime.date(2026, 12, 27))
        self.assertEqual(index["series"][0]["n"], {"en": "Piranha", "he": "פיראניה"})

    def test_films_that_look_like_a_part_of_a_series_are_told_with_why(self):
        def film(n, title, year=1990):
            return {"imdb": f"tt{n:07d}", "t": {"en": title}, "y": year}
        feed = [film(1, "Psycho", 1960), film(2, "Psycho II", 1983), film(3, "Psycho III: More", 1986), film(4, "Alone"),
                film(5, "Twin"), film(6, "Twin"), film(7, "Hellraiser"), film(8, "Hellraiser: Part 2"), {"imdb": "tt0000009", "t": {"he": "בלי"}, "y": 1990}]
        memberships = {"tt0000001": [], "tt0000002": ["Q10"], "tt0000003": ["Q10"], "tt0000007": ["Q20"], "tt0000004": ["Q30"]}
        found = SERIES.without_a_series(memberships, {"Q10": ["tt0000002", "tt0000003"]}, feed)
        # Two films of one name with no number (Twin) are two films; one film alone (Alone) misses nothing.
        self.assertEqual([(f["imdb"], why) for f, why in found], [("tt0000001", []), ("tt0000007", ["Q20"]), ("tt0000008", [])])

    def test_the_file_holds_only_named_series_and_the_largest_first(self):
        kept = {"Q10": ["tt0000001", "tt0000002"], "Q11": ["tt0000003", "tt0000004", "tt0000005"], "Q12": ["tt0000006", "tt0000007"]}
        names = {"Q10": {"en": "Saw", "he": "המסור"}, "Q11": {"en": "Halloween"}, "Q12": {"he": "בלי שם באנגלית"}}
        index = SERIES.assemble(kept, names, datetime.date(2026, 12, 26))
        self.assertEqual(index["version"], 1)
        self.assertEqual(index["generated"], "2026-12-26")
        self.assertEqual(index["series"], [
            {"id": "Q11", "n": {"en": "Halloween"}, "f": ["tt0000003", "tt0000004", "tt0000005"]},
            {"id": "Q10", "n": {"en": "Saw", "he": "המסור"}, "f": ["tt0000001", "tt0000002"]},
        ])

    def index(self, count=SERIES.MIN_SERIES):
        return {"version": 1, "source": "test", "generated": "2026-12-26",
                "series": [{"id": f"Q{n}", "n": {"en": f"Series {n}"}, "f": [f"tt{n:07d}", f"tt{n + 1000:07d}"]} for n in range(1, count + 1)]}

    def feed_ids(self, count=SERIES.MIN_SERIES):
        return [f"tt{n:07d}" for n in range(1, count + 1)] + [f"tt{n + 1000:07d}" for n in range(1, count + 1)]

    def test_a_good_file_passes_and_each_broken_rule_is_caught(self):
        SERIES.check(self.index(), self.feed_ids())
        def broken(change):
            index = self.index()
            change(index)
            with self.assertRaises(AssertionError):
                SERIES.check(index, self.feed_ids())
        broken(lambda i: i.update(version=2))
        broken(lambda i: i.update(generated="yesterday"))
        broken(lambda i: i.update(series=i["series"][:SERIES.MIN_SERIES - 1]))
        broken(lambda i: i["series"][0].update(id="tt0000001"))
        broken(lambda i: i["series"][1].update(id=i["series"][0]["id"]))
        broken(lambda i: i["series"][0].update(n={"he": "בלי אנגלית"}))
        broken(lambda i: i["series"][0].update(n={"en": "Fine", "fr": "Non"}))
        broken(lambda i: i["series"][0].update(n={"en": " spaced "}))
        broken(lambda i: i["series"][0].update(n={"en": "Saw (film series)"}))
        broken(lambda i: i["series"][0].update(f=["tt0000001"]))
        broken(lambda i: i["series"][0].update(f=["tt0000001", "tt0000001"]))
        broken(lambda i: i["series"][0].update(f=["tt0000001", "tt9999999"]))
        broken(lambda i: i["series"][0].update(extra=1))


class FilmSeriesFromWikidata(unittest.TestCase):
    """fetch(): what is asked, what is kept between runs, and what a failing Wikidata costs. No network: sparql is played."""

    def setUp(self):
        self.real = (SERIES.INDEX.sparql, SERIES.time.sleep, SERIES.CACHE)
        SERIES.time.sleep = lambda seconds: None
        self.folder = tempfile.TemporaryDirectory()
        SERIES.CACHE = os.path.join(self.folder.name, "cache", "series.json")
        self.asked = []

    def tearDown(self):
        SERIES.INDEX.sparql, SERIES.time.sleep, SERIES.CACHE = self.real
        self.folder.cleanup()

    def play(self, parts, names=lambda query: [], franchises=lambda query: []):
        def answer(query, attempts=4):
            self.asked.append(query)
            if "P8345" in query:
                return franchises(query)
            return names(query) if "rdfs:label" in query else parts(query)
        SERIES.INDEX.sparql = answer

    def cached(self):
        with open(SERIES.CACHE, encoding="utf-8") as handle:
            return json.load(handle)

    def feed(self):
        return [feed_film(1, 1978), feed_film(2, 1981), feed_film(3, 2004), feed_film(4, 1999)]

    def halloween(self, query):
        return [part("tt0000002", "Q10"), part("tt0000001", "Q10"), part("tt0000003", "Q11")]

    def test_films_are_asked_once_and_remembered(self):
        today = datetime.date(2026, 12, 26)
        self.play(self.halloween, lambda query: [series_label("Q10", "en", "Halloween")])
        kept, names = SERIES.fetch(self.feed(), today)
        self.assertEqual(kept, {"Q10": ["tt0000001", "tt0000002"]})
        self.assertEqual(names, {"Q10": {"en": "Halloween"}})
        self.assertEqual(len(self.asked), 3)   # one batch of films for the series, one for the franchises, one of names
        # A film in no series is remembered as that.
        self.assertEqual(self.cached()["films"]["tt0000004"], {"s": [], "at": "2026-12-26", "w": [], "wat": "2026-12-26"})
        self.asked.clear()
        again, names_again = SERIES.fetch(self.feed(), today + datetime.timedelta(days=1))
        self.assertEqual((again, names_again), (kept, names))
        self.assertEqual(self.asked, [])

    def test_the_log_tells_why_a_film_is_in_no_series(self):
        feed = [{**feed_film(n, 1980 + n), "t": {"en": title}} for n, title in
                enumerate(["Psycho", "Psycho II", "Jaws", "Jaws 2", "Saw", "Saw II"], 1)]
        self.play(lambda query: [part("tt0000001", "Q10"), part("tt0000005", "Q12"), part("tt0000006", "Q12"), part("tt0000003", "Q11"), part("tt0000004", "Q11")],
                  lambda query: [series_label("Q12", "en", "Saw"), series_label("Q11", "ru", "Челюсти")])
        said = io.StringIO()
        with contextlib.redirect_stderr(said):
            SERIES.fetch(feed, datetime.date(2026, 12, 27))
        # Psycho's series holds no other film, Jaws' has no English name, Psycho II is in none; Saw is where it belongs.
        self.assertIn("in none: 4; Wikidata names no series for 1, and for 3 one that is not listed", said.getvalue())
        self.assertIn("Psycho (1981, tt0000001): Q10", said.getvalue())
        self.assertIn("Psycho II (1982, tt0000002): no series", said.getvalue())
        self.assertIn("Jaws 2 (1984, tt0000004): Q11", said.getvalue())
        self.assertNotIn("Saw", said.getvalue())

    def franchise_feed(self):
        return [{**feed_film(n, 1980 + n), "t": {"en": title}} for n, title in enumerate(["Psycho", "Psycho II", "Psycho III", "Jaws", "Jaws 2"], 1)]

    def test_a_first_film_joins_and_a_series_with_one_name_for_all_languages_is_listed(self):
        parts = lambda query: [part("tt0000002", "Q10"), part("tt0000003", "Q10"), part("tt0000004", "Q11"), part("tt0000005", "Q11")]
        names = lambda query: [series_label("Q10", "en", "Psycho tetralogy"), series_label("Q11", "mul", "Jaws"), series_label("Q90", "mul", "Psycho")]
        self.play(parts, names, lambda query: [part(f"tt000000{n}", "Q90") for n in (1, 2, 3)])
        today = datetime.date(2026, 12, 28)
        kept, found = SERIES.fetch(self.franchise_feed(), today)
        self.assertEqual(kept, {"Q10": ["tt0000001", "tt0000002", "tt0000003"], "Q11": ["tt0000004", "tt0000005"]})
        index = SERIES.assemble(kept, found, today)
        self.assertEqual([s["n"] for s in index["series"]], [{"en": "Psycho tetralogy"}, {"en": "Jaws"}])
        # All of it is remembered, names too: the next day asks nothing.
        self.asked.clear()
        self.assertEqual(SERIES.fetch(self.franchise_feed(), today + datetime.timedelta(days=1))[0], kept)
        self.assertEqual(self.asked, [])

    def test_the_cache_of_the_version_before_is_carried_on(self):
        """0.8.7 kept no franchises, and an empty name for a series it found no English one for."""
        os.makedirs(os.path.dirname(SERIES.CACHE))
        with open(SERIES.CACHE, "w", encoding="utf-8") as handle:
            json.dump({"films": {f"tt000000{n}": {"s": ["Q11"] if n > 3 else [], "at": "2026-12-27"} for n in range(1, 6)}, "names": {"Q11": {}}}, handle)
        self.play(lambda query: self.fail("the series are known"), lambda query: [series_label("Q11", "mul", "Jaws")])
        kept, _ = SERIES.fetch(self.franchise_feed(), datetime.date(2026, 12, 28))
        self.assertEqual(kept, {"Q11": ["tt0000004", "tt0000005"]})
        self.assertEqual(len(self.asked), 2)

    def test_the_series_go_out_when_the_franchises_do_not_come(self):
        def down(query):
            raise OSError("timed out")
        parts = lambda query: [part("tt0000002", "Q10"), part("tt0000003", "Q10")]
        self.play(parts, lambda query: [series_label("Q10", "en", "Psycho tetralogy")], down)
        kept, _ = SERIES.fetch(self.franchise_feed(), datetime.date(2026, 12, 28))
        self.assertEqual(kept, {"Q10": ["tt0000002", "tt0000003"]})
        self.assertNotIn("wat", self.cached()["films"]["tt0000001"])
        # The franchises come the next day, their names do not: the series still go out.
        self.play(parts, down, lambda query: [part(f"tt000000{n}", "Q90") for n in (4, 5)])
        kept, _ = SERIES.fetch(self.franchise_feed(), datetime.date(2026, 12, 29))
        self.assertEqual(kept, {"Q10": ["tt0000002", "tt0000003"]})

    def test_a_film_is_asked_about_again_after_a_month(self):
        today = datetime.date(2026, 12, 26)
        self.play(self.halloween, lambda query: [series_label("Q10", "en", "Halloween")])
        SERIES.fetch(self.feed(), today)
        self.asked.clear()
        SERIES.fetch(self.feed(), today + datetime.timedelta(days=SERIES.REFRESH_DAYS * 2))
        self.assertEqual(len([q for q in self.asked if "P179" in q]), 1)

    def test_a_batch_wikidata_does_not_answer_is_asked_again_next_time(self):
        today = datetime.date(2026, 12, 26)
        def down(query):
            raise OSError("timed out")
        self.play(down, franchises=down)
        kept, names = SERIES.fetch(self.feed(), today)
        self.assertEqual((kept, names), ({}, {}))
        self.assertEqual(self.cached()["films"], {})
        self.play(self.halloween, lambda query: [series_label("Q10", "en", "Halloween")])
        kept, names = SERIES.fetch(self.feed(), today)
        self.assertEqual(kept, {"Q10": ["tt0000001", "tt0000002"]})

    def test_no_names_means_no_file_and_what_was_learned_is_kept(self):
        today = datetime.date(2026, 12, 26)
        def down(query):
            raise OSError("timed out")
        self.play(self.halloween, down)
        with self.assertRaises(SystemExit):
            SERIES.fetch(self.feed(), today)
        self.assertEqual(self.cached()["films"]["tt0000001"]["s"], ["Q10"])

    def test_a_cache_cut_short_or_edited_is_read_as_untrusted(self):
        today = datetime.date(2026, 12, 26)
        os.makedirs(os.path.dirname(SERIES.CACHE))
        with open(SERIES.CACHE, "w", encoding="utf-8") as handle:
            handle.write('{"films": {"tt00')
        self.play(self.halloween, lambda query: [series_label("Q10", "en", "Halloween")])
        kept, _ = SERIES.fetch(self.feed(), today)
        self.assertEqual(kept, {"Q10": ["tt0000001", "tt0000002"]})
        with open(SERIES.CACHE, "w", encoding="utf-8") as handle:
            json.dump({"films": {"tt0000001": {"s": ["Q10", "not an id", 5], "at": "2026-12-26"}, "tt0000002": {"s": "Q10", "at": "2026-12-26"},
                                 "tt0000003": ["Q10"], "tt0000004": {"s": ["Q10"], "at": "2026-12-26"}}, "names": {"Q10": {"en": "Halloween"}}}, handle)
        self.asked.clear()
        self.play(lambda query: [], lambda query: [])
        kept, _ = SERIES.fetch(self.feed(), today)
        # tt0000002's entry is not a list and tt0000003's is not an entry: only what reads as ids counts.
        self.assertEqual(kept, {"Q10": ["tt0000001", "tt0000004"]})


class SecondGenerationFiles(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with open(FEED, encoding="utf-8") as handle:
            cls.text = handle.read()
        cls.feed = json.loads(cls.text)

    def people(self):
        films = [film["imdb"] for film in self.feed["films"]]
        return {"version": 1, "source": "test", "generated": self.feed["generated"],
                "people": [{"id": f"Q{n}", "n": {"en": f"Person {n}"}, "d": films[n:n + 3]} for n in range(1, 301)]}

    def test_the_packed_feed_is_still_one_every_installed_app_reads(self):
        self.assertEqual(PUBLISH.v1_problems(self.feed, len(self.text), datetime.date.today().year), [])

    def test_what_the_old_reader_refuses_is_named(self):
        grown = {**self.feed, "rows": self.feed["rows"] + [{"id": "one_more", "films": self.feed["rows"][0]["films"]}] * 5}
        late = {**self.feed, "films": self.feed["films"] + [{**self.feed["films"][0], "imdb": "tt9999999", "y": 2999}]}
        self.assertTrue(any("rows" in p for p in PUBLISH.v1_problems(grown, len(self.text), 2026)))
        self.assertTrue(any("dated after" in p for p in PUBLISH.v1_problems(late, len(self.text), 2026)))
        self.assertTrue(any("characters" in p for p in PUBLISH.v1_problems(self.feed, 3_000_001, 2026)))

    def test_files_match_their_manifest_and_are_reproducible(self):
        files = PUBLISH.build(self.feed, self.people())
        self.assertEqual(sorted(files), ["catalog-v2.json.gz", "manifest.json", "people-v1.json.gz"])
        self.assertEqual(files, PUBLISH.build(self.feed, self.people()))   # no time in the bytes
        manifest = json.loads(files["manifest.json"])
        self.assertEqual(manifest["generated"], self.feed["generated"])
        listed = manifest["files"]["catalog-v2.json.gz"]
        self.assertEqual(listed["sha256"], hashlib.sha256(files["catalog-v2.json.gz"]).hexdigest())
        catalog = json.loads(gzip.decompress(files["catalog-v2.json.gz"]))
        self.assertEqual(catalog["version"], 2)
        self.assertEqual(catalog["films"], self.feed["films"])
        self.assertEqual(catalog["rows"], self.feed["rows"])
        self.assertEqual(listed["films"], len(self.feed["films"]))
        with tempfile.TemporaryDirectory() as folder:
            for name, data in files.items():
                with open(os.path.join(folder, name), "wb") as handle:
                    handle.write(data)
            PUBLISH.check(folder)
            # One byte changed in a file: its manifest no longer vouches for it.
            path = os.path.join(folder, "people-v1.json.gz")
            with open(path, "rb") as handle:
                data = bytearray(handle.read())
            data[-1] ^= 1
            with open(path, "wb") as handle:
                handle.write(bytes(data))
            with self.assertRaises(AssertionError):
                PUBLISH.check(folder)

    def series(self):
        films = [film["imdb"] for film in self.feed["films"]]
        return {"version": 1, "source": "test", "generated": self.feed["generated"],
                "series": [{"id": f"Q{n}", "n": {"en": f"Series {n}"}, "f": films[n:n + 3]} for n in range(1, 41)]}

    def test_the_series_file_is_listed_beside_the_others_and_checked(self):
        files = PUBLISH.build(self.feed, self.people(), self.series())
        self.assertEqual(sorted(files), ["catalog-v2.json.gz", "manifest.json", "people-v1.json.gz", "series-v1.json.gz"])
        self.assertEqual(files, PUBLISH.build(self.feed, self.people(), self.series()))   # no time in the bytes
        listed = json.loads(files["manifest.json"])["files"]["series-v1.json.gz"]
        self.assertEqual(listed["sha256"], hashlib.sha256(files["series-v1.json.gz"]).hexdigest())
        self.assertEqual(listed["series"], 40)
        self.assertEqual(json.loads(gzip.decompress(files["series-v1.json.gz"])), self.series())
        with tempfile.TemporaryDirectory() as folder:
            for name, data in files.items():
                with open(os.path.join(folder, name), "wb") as handle:
                    handle.write(data)
            PUBLISH.check(folder)
            path = os.path.join(folder, "series-v1.json.gz")
            with open(path, "rb") as handle:
                data = bytearray(handle.read())
            data[-1] ^= 1
            with open(path, "wb") as handle:
                handle.write(bytes(data))
            with self.assertRaises(AssertionError):
                PUBLISH.check(folder)

    def test_series_without_people_and_people_without_series(self):
        only_series = json.loads(PUBLISH.build(self.feed, None, self.series())["manifest.json"])["files"]
        self.assertEqual(sorted(only_series), ["catalog-v2.json.gz", "series-v1.json.gz"])
        only_people = json.loads(PUBLISH.build(self.feed, self.people())["manifest.json"])["files"]
        self.assertEqual(sorted(only_people), ["catalog-v2.json.gz", "people-v1.json.gz"])

    def test_series_must_name_films_of_the_catalog(self):
        series = self.series()
        series["series"][0]["f"] = ["tt9999999", "tt9999998"]
        with self.assertRaises(AssertionError):
            PUBLISH.build(self.feed, None, series)

    def test_without_people_only_the_catalog_is_listed(self):
        files = PUBLISH.build(self.feed)
        self.assertEqual(sorted(json.loads(files["manifest.json"])["files"]), ["catalog-v2.json.gz"])

    def test_people_must_name_films_of_the_catalog(self):
        people = self.people()
        people["people"][0]["d"] = ["tt9999999"]
        with self.assertRaises(AssertionError):
            PUBLISH.build(self.feed, people)


if __name__ == "__main__":
    unittest.main()
